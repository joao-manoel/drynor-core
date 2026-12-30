"""Read-only checks for a sealed local bundle; never stops, deploys or deletes services."""
from __future__ import annotations
import argparse
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re

CONTAINERS = {'world', 'lobby', 'api', 'progress-worker', 'email-worker', 'bot', 'cache'}
DESKTOP = {'client', 'launcher'}

class GuardError(ValueError):
    pass

def require(condition, message):
    if not condition:
        raise GuardError(message)

def digest(path):
    hash = hashlib.sha256()
    with path.open('rb') as source:
        for chunk in iter(lambda: source.read(1024 * 1024), b''):
            hash.update(chunk)
    return hash.hexdigest()

def load(path):
    value = json.loads(path.read_text(encoding='utf-8-sig'))
    require(isinstance(value, dict), 'Expected a JSON object')
    return value

def verify(manifest_path):
    manifest_path = Path(manifest_path)
    plan = load(manifest_path)
    require(type(plan.get('schemaVersion')) is int and plan['schemaVersion'] == 1, 'Unsupported manifest schema')
    require(isinstance(plan.get('releaseId'), str) and re.fullmatch(r'[a-z0-9][a-z0-9._-]{0,99}', plan['releaseId']), 'Invalid release identifier')
    require(isinstance(plan.get('target'), str) and bool(plan['target'].strip()), 'Missing deployment target')
    components = plan.get('components')
    require(isinstance(components, list) and components and all(isinstance(c, str) and c in CONTAINERS | DESKTOP for c in components), 'Unsupported local bundle component; Vercel frontends use Git deployments')
    require(len(components) == len(set(components)), 'Duplicate components')
    sources = plan.get('sources')
    require(isinstance(sources, list) and sources, 'Missing Git source revisions')
    for source in sources:
        require(isinstance(source, dict) and isinstance(source.get('name'), str) and bool(source['name']), 'Invalid Git source name')
        require(isinstance(source.get('commit'), str) and re.fullmatch(r'(?:[0-9a-f]{40}|[0-9a-f]{64})', source['commit']), 'Git commit must be a full SHA')
        require(source.get('buildInputsClean') is True and source.get('remoteRefVerified') is True, 'Git input/ref verification incomplete')
    build = plan.get('build')
    require(isinstance(build, dict) and build.get('location') == 'pc', 'VPS/desktop builds must be local on the PC')
    require(build.get('testsPassed') is True, 'Required tests did not pass')
    require(isinstance(build.get('platform'), str) and build['platform'] == build.get('targetPlatform'), 'Build and target platform differ')
    if set(components) & CONTAINERS:
        require(build['platform'].startswith('linux/') and build.get('linuxSmokePassed') is True, 'Linux runtime smoke required')
    artifacts = plan.get('artifacts')
    require(isinstance(artifacts, list) and artifacts, 'No sealed artifacts')
    root = manifest_path.parent.resolve()
    seen = set()
    for artifact in artifacts:
        require(isinstance(artifact, dict), 'Invalid artifact')
        relative = artifact.get('path')
        require(isinstance(relative, str) and relative and '\\' not in relative and ':' not in relative, 'Artifact path must be relative POSIX')
        path = PurePosixPath(relative)
        require(not path.is_absolute() and '..' not in path.parts and str(path) not in seen, 'Invalid or duplicate artifact path')
        seen.add(str(path))
        candidate = root.joinpath(*path.parts)
        require(candidate.resolve().is_relative_to(root), 'Artifact leaves bundle directory')
        for current in [candidate, *candidate.parents]:
            if current == root:
                break
            require(not current.is_symlink() and not getattr(os.path, 'isjunction', lambda _: False)(current), 'Artifact links/reparse paths are forbidden')
        require(candidate.is_file() and candidate.resolve() != manifest_path.resolve(), 'Artifact is missing or refers to its manifest')
        require(type(artifact.get('bytes')) is int and artifact['bytes'] > 0 and candidate.stat().st_size == artifact['bytes'], 'Artifact size mismatch')
        require(isinstance(artifact.get('sha256'), str) and re.fullmatch(r'[0-9a-f]{64}', artifact['sha256']), 'Invalid artifact SHA-256')
        require(digest(candidate) == artifact['sha256'], 'Artifact checksum mismatch')
    services = plan.get('gameServices', [])
    require(isinstance(services, list), 'Invalid game service plan')
    names, roles = set(), set()
    for service in services:
        require(isinstance(service, dict) and service.get('role') in {'world', 'lobby'}, 'Unknown game service role')
        name = service.get('name')
        require(isinstance(name, str) and re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9_.-]*', name) and name not in names, 'Invalid/duplicate game service name')
        names.add(name); roles.add(service['role'])
    required = {'world', 'lobby'} if set(components) & {'lobby', 'cache'} else {'world'} if 'world' in components else set()
    require(required <= roles, 'Missing affected game services in shutdown plan')
    return plan

def gate(manifest_path, shutdown_path=None, user_continued=False, now=None):
    plan = verify(manifest_path)
    require(plan.get('stagingVerified') is True, 'Transfer/staging not verified')
    if not plan.get('gameServices'):
        return plan
    require(user_continued is True, 'Await explicit user continuation after programmed shutdown')
    require(shutdown_path is not None, 'Missing fresh shutdown observation')
    evidence = load(Path(shutdown_path))
    require(evidence.get('releaseId') == plan['releaseId'] and evidence.get('target') == plan['target'], 'Shutdown belongs to another release/target')
    require(evidence.get('manifestSha256') == digest(Path(manifest_path)), 'Bundle changed after shutdown observation')
    require(isinstance(evidence.get('observedAt'), str), 'Invalid shutdown observation timestamp')
    try:
        observed = datetime.fromisoformat(evidence['observedAt'].replace('Z', '+00:00'))
        require(observed.tzinfo is not None, 'Shutdown observation must include timezone')
        age = ((now or datetime.now(timezone.utc)) - observed).total_seconds()
    except (KeyError, TypeError, ValueError):
        raise GuardError('Invalid shutdown observation timestamp') from None
    require(-30 <= age <= 300, 'Shutdown observation is stale or in the future; inspect again')
    observations = evidence.get('services')
    require(isinstance(observations, list) and all(isinstance(s, dict) and isinstance(s.get('name'), str) for s in observations), 'Invalid service observations')
    require(len(observations) == len({s['name'] for s in observations}), 'Duplicate service observations')
    by_name = {s['name']: s for s in observations}
    for service in plan['gameServices']:
        state = by_name.get(service['name'])
        require(state is not None, 'Affected game service has no observation')
        require(state.get('running') is False, 'Game service still running; never stop it automatically')
        require(type(state.get('players')) is int and state['players'] == 0, 'Player drain not verified')
        require(state.get('savesVerified') is True, 'Saves/flush not verified')
    return plan

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('action', choices=['verify', 'gate'])
    parser.add_argument('--manifest', required=True, type=Path)
    parser.add_argument('--shutdown', type=Path)
    parser.add_argument('--user-continued', action='store_true')
    args = parser.parse_args()
    try:
        plan = verify(args.manifest) if args.action == 'verify' else gate(args.manifest, args.shutdown, args.user_continued)
    except (GuardError, OSError, ValueError, TypeError) as error:
        parser.exit(2, 'BLOCKED: ' + str(error) + '\n')
    print(json.dumps({'releaseId': plan['releaseId'], 'check': args.action, 'passed': True, 'sideEffects': False}))

if __name__ == '__main__':
    main()
