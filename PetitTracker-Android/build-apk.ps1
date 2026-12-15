param(
    [switch]$CreateDebugKey
)

$ErrorActionPreference = 'Stop'

$project = Split-Path -Parent $MyInvocation.MyCommand.Path
$sdk = if ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } elseif ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$buildTools = Join-Path $sdk 'build-tools\37.0.0'
$platform = Join-Path $sdk 'platforms\android-37.0'
if (-not (Test-Path $buildTools)) { $buildTools = Join-Path $sdk 'build-tools\34.0.0' }
if (-not (Test-Path $platform)) { $platform = Join-Path $sdk 'platforms\android-34' }
$androidJar = Join-Path $platform 'android.jar'
$aapt2 = Join-Path $buildTools 'aapt2.exe'
$d8 = Join-Path $buildTools 'd8.bat'
$zipalign = Join-Path $buildTools 'zipalign.exe'
$apksigner = Join-Path $buildTools 'apksigner.bat'
$jar = (Get-Command jar -ErrorAction SilentlyContinue).Source
$keytool = (Get-Command keytool -ErrorAction SilentlyContinue).Source

foreach ($path in @($androidJar, $aapt2, $d8, $zipalign, $apksigner, $jar, $keytool)) {
    if (-not (Test-Path $path)) {
        throw "Missing tool: $path"
    }
}

$manifest = Join-Path $project 'app\src\main\AndroidManifest.xml'
$res = Join-Path $project 'app\src\main\res'
$assets = Join-Path $project 'app\src\main\assets'
$java = Join-Path $project 'app\src\main\java'
$build = Join-Path $project 'build\manual'
$dist = Join-Path $project 'dist'

if (Test-Path $build) {
    Remove-Item $build -Recurse -Force
}
foreach ($dir in @($build, (Join-Path $build 'gen'), (Join-Path $build 'classes'), (Join-Path $build 'dex'), $dist)) {
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
}

$resZip = Join-Path $build 'resources.zip'
$baseApk = Join-Path $build 'base.apk'
$gen = Join-Path $build 'gen'
$classes = Join-Path $build 'classes'
$dex = Join-Path $build 'dex'
$aligned = Join-Path $build 'aligned.apk'
$keystoreDir = Join-Path $project 'keystore'
New-Item -ItemType Directory -Force -Path $keystoreDir | Out-Null
$keystore = Join-Path $keystoreDir 'petittracker.jks'
$outApk = Join-Path $dist 'PetitTracker.apk'
$versionCode = 13
$versionName = '2.1.1'

& $aapt2 compile --dir $res -o $resZip
if ($LASTEXITCODE -ne 0) { throw 'aapt2 compile failed' }

$targetSdk = if ((Split-Path -Leaf $platform) -eq 'android-37.0') { '37' } else { '34' }
$linkArgs = @('-o', $baseApk, '-I', $androidJar, '--manifest', $manifest, $resZip, '--java', $gen, '--min-sdk-version', 26, '--target-sdk-version', $targetSdk, '--version-code', $versionCode, '--version-name', $versionName)
if (Test-Path $assets) {
    $linkArgs += @('-A', $assets)
}
& $aapt2 link @linkArgs
if ($LASTEXITCODE -ne 0) { throw 'aapt2 link failed' }

$rJava = Get-ChildItem (Join-Path $gen 'com\belka\petitplanettracker') -Filter R.java -Recurse | Select-Object -First 1
if (-not $rJava) { throw 'R.java not generated' }
$sources = Get-ChildItem $java -Recurse -Filter *.java | ForEach-Object { $_.FullName }

& javac -encoding UTF-8 -source 11 -target 11 -classpath $androidJar -d $classes $sources $rJava.FullName
if ($LASTEXITCODE -ne 0) { throw 'javac failed' }

$classFiles = Get-ChildItem $classes -Recurse -Filter *.class | ForEach-Object { $_.FullName }
& $d8 --lib $androidJar --min-api 26 --output $dex $classFiles
if ($LASTEXITCODE -ne 0) { throw 'd8 failed' }
if (-not (Test-Path (Join-Path $dex 'classes.dex'))) { throw 'classes.dex not produced' }

& $jar uf $baseApk -C $dex classes.dex
if ($LASTEXITCODE -ne 0) { throw 'jar update failed' }

& $zipalign -f 4 $baseApk $aligned
if ($LASTEXITCODE -ne 0) { throw 'zipalign failed' }

if (-not (Test-Path $keystore)) {
    if (-not $CreateDebugKey) {
        throw "Missing signing keystore: $keystore. Restore the private keystore, or run with -CreateDebugKey to make a new install-only key. A new key cannot update over an APK signed with the old key."
    }
    & $keytool -genkeypair -keystore $keystore -alias androiddebugkey -storepass android -keypass android -dname "CN=Android Debug,O=Android,C=US" -keyalg RSA -keysize 2048 -validity 10000
    if ($LASTEXITCODE -ne 0) { throw 'keytool failed' }
}

& $apksigner sign --ks $keystore --ks-pass pass:android --key-pass pass:android --out $outApk $aligned
if ($LASTEXITCODE -ne 0) { throw 'apksigner sign failed' }

& $apksigner verify $outApk
if ($LASTEXITCODE -ne 0) { throw 'apksigner verify failed' }

Write-Host "APK: $outApk"
