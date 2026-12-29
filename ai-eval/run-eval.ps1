param(
    [ValidateSet('Offline','Online','Auto')][string]$Mode = 'Offline',
    [string]$Maven = $(if ($env:OS -eq 'Windows_NT') { 'mvn.cmd' } else { 'mvn' }),
    [switch]$ResolveDependencies
)
$ErrorActionPreference = 'Stop'
if ($Mode -eq 'Auto') {
    $Mode = if ($env:DASHSCOPE_API_KEY) { 'Online' } else { 'Offline' }
}
if ($Mode -eq 'Online' -and !$env:DASHSCOPE_API_KEY) { throw 'Online requires DASHSCOPE_API_KEY' }
$backend = foreach ($name in 'backend','meng-renthouse-java-master') {
    $candidate = Join-Path $PSScriptRoot "../$name"
    if (Test-Path -LiteralPath "$candidate/meng-ai/meng-ai-service/pom.xml" -PathType Leaf) {
        (Resolve-Path -LiteralPath $candidate).Path
        break
    }
}
if (!$backend) { throw 'Cannot find meng-ai in ../backend or ../meng-renthouse-java-master.' }
if ($Maven -eq 'mvn.cmd' -and !(Get-Command $Maven -ErrorAction SilentlyContinue) -and $env:JAVA_HOME) {
    $root = Split-Path -Parent $env:JAVA_HOME
    $bundled = Get-Item "$root/IntelliJ*/plugins/maven/lib/maven3/bin/mvn.cmd" -ErrorAction SilentlyContinue |
        Select-Object -First 1
    if ($bundled) { $Maven = $bundled.FullName }
}
if (!(Get-Command $Maven -ErrorAction SilentlyContinue)) { throw 'Add Maven to PATH or specify -Maven.' }
Write-Host "Backend: $(Split-Path -Leaf $backend), mode: $Mode"
$modeName = $Mode.ToLowerInvariant()
$flags = @('-B','-ntp','-pl','meng-ai/meng-ai-service','-am','test','-Dtest=Phase5EvalTest',
    '-Dsurefire.failIfNoSpecifiedTests=false',"-Deval.root=$PSScriptRoot","-Deval.mode=$modeName")
if (!$ResolveDependencies) { $flags += '-o' }
$oldOpts = $env:MAVEN_OPTS
Push-Location -LiteralPath $backend
try {
    $env:MAVEN_OPTS = "$oldOpts -Dfile.encoding=UTF-8"
    $raw = "meng-ai/meng-ai-service/target/eval-$modeName.json"
    if (Test-Path -LiteralPath $raw) { Remove-Item -LiteralPath $raw }
    & $Maven @flags
    if ($LASTEXITCODE -ne 0 -or !(Test-Path -LiteralPath $raw)) { throw 'JUnit evaluation failed' }
    node "$PSScriptRoot/report.mjs" $raw
    if ($LASTEXITCODE -ne 0) { throw 'Report failed' }
} finally {
    $env:MAVEN_OPTS = $oldOpts
    Pop-Location
}
