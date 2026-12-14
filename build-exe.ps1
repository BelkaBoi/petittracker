$ErrorActionPreference = 'Stop'

$project = Split-Path -Parent $MyInvocation.MyCommand.Path
$sound = Join-Path $project 'sound.mp3'
$script = Join-Path $project 'petittracker.py'
$dist = Join-Path $project 'dist'
$exe = Join-Path $dist 'PetitTracker.exe'

if (-not (Test-Path $script)) {
    throw "Missing source: $script"
}
if (-not (Test-Path $sound)) {
    throw "Missing sound: $sound"
}

Push-Location $project
try {
    python -m PyInstaller --noconfirm --clean --onefile --windowed `
        --name PetitTracker `
        --add-data "$sound;." `
        $script
    if ($LASTEXITCODE -ne 0) { throw 'PyInstaller failed' }
} finally {
    Pop-Location
}

$config = Join-Path $project 'update_config.json'
if (Test-Path $config) {
    Copy-Item -LiteralPath $config -Destination (Join-Path $dist 'update_config.json') -Force
}

if (-not (Test-Path $exe)) { throw "EXE not produced: $exe" }
Get-Item $exe | Select-Object FullName, Length, LastWriteTime
