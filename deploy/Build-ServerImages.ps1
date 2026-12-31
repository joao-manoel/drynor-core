#Requires -Version 7.4
[CmdletBinding()]
param(
    [switch]$Build,
    [switch]$Check,
    [string]$Release = ('pc-' + (Get-Date -Format 'yyyyMMdd-HHmmss')),
    [string]$JreImage = 'eclipse-temurin:26-jre',
    [ValidateSet('world','lobby')][string[]]$Targets = @('world','lobby')
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$Targets = @($Targets | Select-Object -Unique)
if ($Build -and $Check) { throw 'Choose Build or Check.' }
if ($Release -notmatch '^[a-z0-9][a-z0-9._-]{0,79}$') { throw 'Invalid release name.' }
$core = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$workspace = Split-Path $core -Parent
$world = Join-Path $workspace 'drynor-world-server'
$lobby = Join-Path $workspace 'drynor-lobby-server'
$cache = Join-Path $workspace 'cache-unpacked'
function Checked([string]$Program, [string[]]$Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Program failed ($LASTEXITCODE)." }
}
function Read-Git([string]$Directory, [string[]]$Arguments) {
    $value = & git -C $Directory @Arguments
    if ($LASTEXITCODE -ne 0) { throw 'Git verification failed.' }
    return ($value | Out-String).Trim()
}
Get-Command git, docker | Out-Null
$engine = (& docker info --format '{{json .}}' | ConvertFrom-Json)
if ($LASTEXITCODE -ne 0 -or $engine.OSType -ne 'linux' -or $engine.Architecture -notin @('x86_64','amd64')) {
    throw 'Docker Desktop must use the Linux amd64 engine.'
}
$jdk = $null
$candidates = @($env:JAVA_HOME)
if (Test-Path "$env:USERPROFILE/.jdks") { $candidates += @(Get-ChildItem "$env:USERPROFILE/.jdks" -Directory -Depth 1 | ForEach-Object FullName) }
foreach ($candidate in $candidates) {
    if ($candidate -and (Test-Path "$candidate/release") -and (Get-Content "$candidate/release" -Raw) -match '(?m)^JAVA_VERSION="26(?:\.|\")') {
        $jdk = $candidate; break
    }
}
if (!$jdk) { throw 'Configure a JDK 26 installation before building.' }
$inputs = @(
    @{ directory=$core; paths=@('modern-core/src','legacy-compat/src','cs2/src','buildSrc/src','build.gradle.kts','settings.gradle.kts','gradle.properties','gradle','deploy/Build-ServerImages.ps1','deploy/Dockerfile.prebuilt.world','deploy/Dockerfile.prebuilt.lobby','deploy/CacheScriptPatch.kt','deploy/CacheArchivePatch.kt') },
    @{ directory=$world; paths=@('src','plugins','build.gradle.kts','settings.gradle.kts','gradle.properties','gradle') },
    @{ directory=$lobby; paths=@('src','build.gradle.kts','settings.gradle.kts','gradle.properties','gradle') },
    @{ directory=$cache; paths=@('gamevals') }
)
$dirty = @()
foreach ($inputRepo in $inputs) {
    $changes = Read-Git $inputRepo.directory (@('status','--porcelain','--untracked-files=all','--') + $inputRepo.paths)
    # Runtime-local data files are not packaged: gameplay comes from git archive below.
    if ($inputRepo.directory -eq $world) {
        $changes = ($changes -split "`n" | Where-Object { $_ -and $_ -notmatch '^.. data/' }) -join "`n"
    }
    if ($inputRepo.directory -eq $lobby -and 'lobby' -notin $Targets) { continue }
    if ($changes) { $dirty += @{ repository=(Split-Path $inputRepo.directory -Leaf); changes=$changes } }
}
$commits = @{core=(Read-Git $core @('rev-parse','HEAD'));world=(Read-Git $world @('rev-parse','HEAD'));lobby=(Read-Git $lobby @('rev-parse','HEAD'));cache=(Read-Git $cache @('rev-parse','HEAD'))}
Write-Host "JDK 26: $jdk"
Write-Host "Docker Linux amd64: $([math]::Round($engine.MemTotal / 1GB, 2)) GiB; compilation uses native Windows Gradle."
foreach ($entry in $dirty) { Write-Warning "Pending inputs in $($entry.repository):`n$($entry.changes)" }
if (!$Build) {
    Write-Host 'Prerequisites checked. No build, containers, upload or deployment performed.'
    return
}
if ($dirty.Count) { throw 'Review/commit intended runtime inputs before building a revision-labelled release. Local changes were preserved.' }
$releaseDirectory = Join-Path $core "build/deploy/$Release"
if (Test-Path $releaseDirectory) { throw 'This release directory already exists; choose another release name.' }
New-Item -ItemType Directory -Path $releaseDirectory | Out-Null
$lock = [IO.File]::Open((Join-Path $core 'build/server-image-build.lock'),'OpenOrCreate','ReadWrite','None')
$oldJava = $env:JAVA_HOME
$oldMongo = $env:TEST_MONGO_URI
$fixture = 'drynor-prebuilt-tests-' + [Guid]::NewGuid().ToString('N').Substring(0,12)
$fixtureStarted = $false
try {
    $env:JAVA_HOME = $jdk
    Checked docker @('run','-d','--name',$fixture,'--label',"drynor.release=$Release",'--memory','384m','--publish','127.0.0.1::27017','mongo:8.0')
    $fixtureStarted = $true
    for ($attempt=0; $attempt -lt 60; $attempt++) {
        & docker exec $fixture mongosh --quiet --eval 'db.adminCommand({ping:1}).ok' 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) { break }
        Start-Sleep -Seconds 1
    }
    if ($LASTEXITCODE -ne 0) { throw 'Temporary test MongoDB did not become ready.' }
    $binding = (& docker port $fixture '27017/tcp' | Out-String).Trim()
    if ($binding -notmatch '^127\.0\.0\.1:(\d+)$') { throw 'Unexpected test Mongo binding.' }
    $env:TEST_MONGO_URI = "mongodb://127.0.0.1:$($Matches[1])"
    foreach ($job in @(@{service='lobby';path=$lobby;tasks=@('test','installDist')},@{service='world';path=$world;tasks=@('test','shadowJar')})) {
        if ($job.service -notin $Targets) { continue }
        Push-Location $job.path
        try { Checked '.\gradlew.bat' ($job.tasks + @('--no-daemon','--no-parallel','--max-workers=1','-Pkotlin.compiler.execution.strategy=in-process','-Dorg.gradle.jvmargs=-Xmx5g -XX:MaxMetaspaceSize=1g')) } finally { Pop-Location }
    }
    $worldPayload = Join-Path $releaseDirectory 'world'
    $lobbyPayload = Join-Path $releaseDirectory 'lobby'
    New-Item -ItemType Directory -Path $worldPayload,$lobbyPayload | Out-Null
    $jars = @(Get-ChildItem (Join-Path $world 'build/libs') -Filter '*-all.jar')
    if ($jars.Count -ne 1) { throw 'Expected one current world shadow JAR; inspect build/libs.' }
    Copy-Item -LiteralPath $jars[0].FullName -Destination (Join-Path $worldPayload 'world-server.jar')
    if ('lobby' -in $Targets) { Copy-Item -LiteralPath (Join-Path $lobby 'build/install/drynor-lobby-server') -Destination (Join-Path $lobbyPayload 'lobby') -Recurse }
    $rawTar = Join-Path $releaseDirectory 'gameplay-committed.tar'
    $paths = @('data/books','data/areas','data/bank','data/chambers','data/ge','data/items','data/map','data/music','data/npcs','data/partyroom','data/teleports','data/home-merchant','data/ironman-shop','plugins')
    Checked git (@('-C',$world,'archive','--format=tar',"--output=$rawTar",'HEAD','--') + $paths)
    $reader = [System.Formats.Tar.TarReader]::new([IO.File]::OpenRead($rawTar))
    $writer = [System.Formats.Tar.TarWriter]::new([IO.File]::Create((Join-Path $worldPayload 'gameplay.tar')))
    try {
        while ($null -ne ($entry = $reader.GetNextEntry())) {
            if (($entry.Name -split '/')[-1] -in @('addedSpawns.json','.gitignore')) { continue }
            $writer.WriteEntry($entry)
        }
    } finally { $writer.Dispose(); $reader.Dispose() }
    if ('world' -in $Targets) {
        $helperClasses = Join-Path $releaseDirectory 'cache-helper-classes'
        New-Item -ItemType Directory -Path $helperClasses | Out-Null
        $compilerArgs = Join-Path $releaseDirectory 'cache-helper-compiler.args'
        @('-no-stdlib','-no-reflect','-jvm-target','26','-classpath',('"' + $jars[0].FullName.Replace('\','/') + '"'),'-d',$helperClasses.Replace('\','/'),(Join-Path $PSScriptRoot 'CacheScriptPatch.kt').Replace('\','/'),(Join-Path $PSScriptRoot 'CacheArchivePatch.kt').Replace('\','/')) | Set-Content -LiteralPath $compilerArgs -Encoding utf8NoBOM
        Checked (Join-Path $jdk 'bin/java.exe') @('-cp',$jars[0].FullName,'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler',"@$compilerArgs")
        Checked (Join-Path $jdk 'bin/jar.exe') @('cf',(Join-Path $worldPayload 'cache-patch.jar'),'-C',$helperClasses,'.')
    }
    $images = @()
    foreach ($service in $Targets) {
        $tag = "drynor-${service}:$Release"
        $payload = if ($service -eq 'world') { $worldPayload } else { $lobbyPayload }
        Checked docker @('build','--platform','linux/amd64','--build-arg',"JRE_IMAGE=$JreImage",'--build-arg',"SOURCE_COMMIT=$($commits[$service])",'--build-arg',"CORE_COMMIT=$($commits.core)",'-f',(Join-Path $PSScriptRoot "Dockerfile.prebuilt.$service"),'-t',$tag,$payload)
        $image = (& docker image inspect $tag | ConvertFrom-Json)[0]
        if ($image.Os -ne 'linux' -or $image.Architecture -ne 'amd64' -or $image.Config.Labels.'org.opencontainers.image.revision' -ne $commits[$service]) { throw 'Image metadata mismatch.' }
        $images += @{service=$service;tag=$tag;id=$image.Id;sourceCommit=$commits[$service];coreCommit=$commits.core}
    }
    $archive = Join-Path $releaseDirectory 'images.tar'
    Checked docker (@('save','--output',$archive) + @($images | ForEach-Object { $_.tag }))
    $manifest = @{release=$Release;createdAt=[DateTime]::UtcNow.ToString('o');platform='linux/amd64';images=$images;cacheSourceCommit=$commits.cache;archive='images.tar';sha256=(Get-FileHash $archive -Algorithm SHA256).Hash.ToLowerInvariant();automatedTestsPassed=$true;linuxServerSmokeRequired=$true;deployed=$false}
    $manifest | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath (Join-Path $releaseDirectory 'manifest.json') -Encoding utf8NoBOM
    Write-Host "Images and tests ready: $releaseDirectory"
    Write-Host 'No server was contacted. Upload/load while production stays online; activate only after migration/cache review and Linux smoke.'
} finally {
    if ($fixtureStarted) {
        $label = (& docker inspect $fixture --format '{{ index .Config.Labels "drynor.release" }}' 2>$null | Out-String).Trim()
        if ($label -eq $Release) { & docker rm -f -v $fixture | Out-Null }
    }
    $env:JAVA_HOME = $oldJava
    $env:TEST_MONGO_URI = $oldMongo
    $lock.Dispose()
}
