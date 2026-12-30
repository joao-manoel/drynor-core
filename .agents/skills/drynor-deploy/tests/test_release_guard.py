import copy
from datetime import datetime, timedelta, timezone
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

spec = importlib.util.spec_from_file_location('release_guard', Path(__file__).resolve().parents[1] / 'scripts/release_guard.py')
guard = importlib.util.module_from_spec(spec)
spec.loader.exec_module(guard)

class ReleaseGuardTests(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory(prefix='drynor-deploy-guard-')
        self.addCleanup(self.directory.cleanup)
        self.root = Path(self.directory.name)
        self.file = self.root / 'images.tar'
        self.file.write_bytes(b'isolated fixture; no real images or accounts')
        self.manifest = self.root / 'manifest.json'
        self.evidence = self.root / 'shutdown.json'
        self.now = datetime.now(timezone.utc)
        self.plan = {'schemaVersion': 1, 'releaseId': 'world-test', 'target': 'fixture-only', 'components': ['world'], 'sources': [{'name': 'world', 'commit': 'a' * 40, 'buildInputsClean': True, 'remoteRefVerified': True}], 'build': {'location': 'pc', 'testsPassed': True, 'platform': 'linux/amd64', 'targetPlatform': 'linux/amd64', 'linuxSmokePassed': True}, 'artifacts': [{'path': 'images.tar', 'bytes': self.file.stat().st_size, 'sha256': guard.digest(self.file)}], 'stagingVerified': True, 'gameServices': [{'name': 'fixture-world', 'role': 'world'}]}
        self.save_plan()
        self.observed = {'releaseId': self.plan['releaseId'], 'target': self.plan['target'], 'manifestSha256': guard.digest(self.manifest), 'observedAt': self.now.isoformat(), 'services': [{'name': 'fixture-world', 'running': False, 'players': 0, 'savesVerified': True}]}
        self.save_evidence()

    def save_plan(self):
        self.manifest.write_text(json.dumps(self.plan), encoding='utf-8')

    def save_evidence(self):
        self.evidence.write_text(json.dumps(self.observed), encoding='utf-8')

    def activate_check(self, continued=True):
        return guard.gate(self.manifest, self.evidence, continued, self.now)

    def test_stopped_saved_game_can_pass_after_user_continuation(self):
        self.assertEqual(self.activate_check()['releaseId'], 'world-test')

    def test_online_game_is_blocked_even_after_confirmation(self):
        self.observed['services'][0]['running'] = True; self.save_evidence()
        with self.assertRaisesRegex(guard.GuardError, 'still running'):
            self.activate_check()

    def test_zero_players_does_not_replace_user_continuation(self):
        with self.assertRaisesRegex(guard.GuardError, 'Await explicit'):
            self.activate_check(False)

    def test_saves_must_be_verified(self):
        self.observed['services'][0]['savesVerified'] = False; self.save_evidence()
        with self.assertRaisesRegex(guard.GuardError, 'Saves/flush'):
            self.activate_check()

    def test_stale_observation_is_blocked(self):
        self.observed['observedAt'] = (self.now - timedelta(minutes=6)).isoformat(); self.save_evidence()
        with self.assertRaisesRegex(guard.GuardError, 'stale'):
            self.activate_check()

    def test_changed_bundle_invalidates_shutdown_binding(self):
        self.plan['releaseId'] = 'world-test-two'; self.save_plan()
        with self.assertRaises(guard.GuardError):
            self.activate_check()

    def test_changed_payload_is_blocked(self):
        data = self.file.read_bytes(); self.file.write_bytes(b'x' * len(data))
        with self.assertRaisesRegex(guard.GuardError, 'checksum'):
            guard.verify(self.manifest)

    def test_path_traversal_is_blocked(self):
        self.plan['artifacts'][0]['path'] = '../outside'; self.save_plan()
        with self.assertRaisesRegex(guard.GuardError, 'artifact path'):
            guard.verify(self.manifest)

    def test_lobby_cannot_omit_world_shutdown(self):
        self.plan['components'] = ['lobby']; self.plan['gameServices'] = [{'name': 'fixture-lobby', 'role': 'lobby'}]; self.save_plan()
        with self.assertRaisesRegex(guard.GuardError, 'Missing affected'):
            guard.verify(self.manifest)

    def test_api_does_not_require_game_shutdown(self):
        self.plan['components'] = ['api', 'email-worker']; self.plan['gameServices'] = []; self.save_plan()
        self.assertEqual(guard.gate(self.manifest)['components'], ['api', 'email-worker'])

    def test_remote_build_is_blocked_for_server_bundle(self):
        self.plan['build']['location'] = 'vps'; self.save_plan()
        with self.assertRaisesRegex(guard.GuardError, 'must be local'):
            guard.verify(self.manifest)

    def test_platform_mismatch_is_blocked(self):
        self.plan['build']['platform'] = 'windows/amd64'; self.save_plan()
        with self.assertRaisesRegex(guard.GuardError, 'platform differ'):
            guard.verify(self.manifest)

    def test_missing_linux_smoke_is_blocked(self):
        self.plan['build']['linuxSmokePassed'] = False; self.save_plan()
        with self.assertRaisesRegex(guard.GuardError, 'Linux runtime'):
            guard.verify(self.manifest)

    def test_unverified_transfer_is_blocked(self):
        self.plan['stagingVerified'] = False; self.save_plan()
        with self.assertRaisesRegex(guard.GuardError, 'staging not verified'):
            self.activate_check()

    def test_vercel_uses_its_git_flow_not_this_pc_bundle(self):
        self.plan['components'] = ['site']; self.save_plan()
        with self.assertRaisesRegex(guard.GuardError, 'Vercel frontends'):
            guard.verify(self.manifest)

    def test_duplicate_observation_cannot_hide_running_instance(self):
        self.observed['services'].append(copy.deepcopy(self.observed['services'][0])); self.save_evidence()
        with self.assertRaisesRegex(guard.GuardError, 'Duplicate service'):
            self.activate_check()

    def test_windows_separator_is_blocked(self):
        self.plan['artifacts'][0]['path'] = 'nested' + chr(92) + 'images.tar'; self.save_plan()
        with self.assertRaisesRegex(guard.GuardError, 'relative POSIX'):
            guard.verify(self.manifest)

    def test_malformed_observation_time_is_blocked(self):
        self.observed['observedAt'] = 12; self.save_evidence()
        with self.assertRaisesRegex(guard.GuardError, 'timestamp'):
            self.activate_check()

    def test_schema_boolean_does_not_pass_as_version_one(self):
        self.plan['schemaVersion'] = True; self.save_plan()
        with self.assertRaisesRegex(guard.GuardError, 'Unsupported manifest'):
            guard.verify(self.manifest)

if __name__ == '__main__':
    unittest.main()
