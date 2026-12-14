$ErrorActionPreference = 'Stop'

$project = Split-Path -Parent $MyInvocation.MyCommand.Path
$sound = Join-Path $project 'sound.mp3'
$font = Join-Path $project 'fonts\PlusJakartaSans-Variable.ttf'
$script = Join-Path $project 'petittracker.py'
$dist = Join-Path $project 'dist'
$exe = Join-Path $dist 'PetitTracker.exe'

if (-not (Test-Path $script)) {
    throw "Missing source: $script"
}
if (-not (Test-Path $sound)) {
    throw "Missing sound: $sound"
}
if (-not (Test-Path $font)) {
    throw "Missing font: $font"
}

Push-Location $project
try {
    python -m PyInstaller --noconfirm --clean --onefile --windowed `
        --name PetitTracker `
        --add-data "$sound;." `
        --add-data "$font;fonts" `
        $script
    if ($LASTEXITCODE -ne 0) { throw 'PyInstaller failed' }
} finally {
    Pop-Location
}

$config = Join-Path $project 'update_config.json'
if (Test-Path $config) {
    $cfg = Get-Content -LiteralPath $config -Raw -Encoding UTF8 | ConvertFrom-Json
    if ($cfg.github_repo -and $cfg.github_repo -notmatch '^(https?://github\.com/)?[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$') {
        throw "update_config.json github_repo must be owner/repo, got '$($cfg.github_repo)'"
    }
    if ($cfg.asset_name -and $cfg.asset_name -ne 'PetitTracker.exe') {
        throw "update_config.json asset_name '$($cfg.asset_name)' does not match built exe 'PetitTracker.exe'"
    }
    Copy-Item -LiteralPath $config -Destination (Join-Path $dist 'update_config.json') -Force
}

if (-not (Test-Path $exe)) { throw "EXE not produced: $exe" }
Get-Item $exe | Select-Object FullName, Length, LastWriteTime
Get-FileHash -LiteralPath $exe -Algorithm SHA256 | Select-Object Hash
