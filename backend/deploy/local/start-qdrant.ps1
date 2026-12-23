param(
    [string]$DataDir = "$PSScriptRoot/../../logs/qdrant",
    [string]$Executable = "$PSScriptRoot/qdrant.exe"
)
$ErrorActionPreference = 'Stop'
$ports = @(Get-NetTCPConnection -State Listen | Select-Object -ExpandProperty LocalPort)
if (6333 -in $ports -or 6334 -in $ports) {
    if (6333 -in $ports -and 6334 -in $ports) {
        $info = Invoke-RestMethod 'http://127.0.0.1:6333/' -TimeoutSec 3
        if ($info.title -like '*qdrant*') { Write-Output "Qdrant $($info.version) already running"; return }
    }
    throw 'Port 6333 or 6334 is in use. Check the existing process.'
}
if (!(Test-Path -LiteralPath $Executable -PathType Leaf)) {
    throw "Download the Windows x86_64 zip from https://github.com/qdrant/qdrant/releases and extract qdrant.exe to $Executable or pass -Executable."
}
$null = New-Item -ItemType Directory -Path $DataDir -Force
$DataDir = (Resolve-Path -LiteralPath $DataDir).Path
$previousHost = $env:QDRANT__SERVICE__HOST
try {
    $env:QDRANT__SERVICE__HOST = '127.0.0.1'
    $process = Start-Process -FilePath (Resolve-Path -LiteralPath $Executable).Path -WorkingDirectory $DataDir -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput "$DataDir/server.log" -RedirectStandardError "$DataDir/server.err"
} finally {
    $env:QDRANT__SERVICE__HOST = $previousHost
}
foreach ($attempt in 1..30) {
    Start-Sleep -Seconds 1
    if ($process.HasExited) { break }
    $ports = @(Get-NetTCPConnection -State Listen -OwningProcess $process.Id -ErrorAction SilentlyContinue | Select-Object -ExpandProperty LocalPort)
    if (6333 -in $ports -and 6334 -in $ports) {
        Write-Output "Qdrant ready on 6333/6334 (PID $($process.Id)), data in $DataDir"
        return
    }
}
throw "Qdrant not ready. Check $DataDir/server.err and server.log."
