$ErrorActionPreference = 'Stop'

$projectDir = Join-Path (Split-Path -Parent $PSScriptRoot) 'maps-watch-bridge'
$sdk = if ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } elseif ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$androidJar = "$sdk\platforms\android-36\android.jar"
$buildTools = "$sdk\build-tools\36.0.0"
$aapt2 = "$buildTools\aapt2.exe"
$d8 = "$buildTools\d8.bat"
$zipalign = "$buildTools\zipalign.exe"
$apksigner = "$buildTools\apksigner.bat"

$jdkBin = $null
if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\javac.exe'))) {
    $jdkBin = Join-Path $env:JAVA_HOME 'bin'
} else {
    $javacCmd = Get-Command javac -ErrorAction SilentlyContinue
    if ($javacCmd) {
        $jdkBin = Split-Path -Parent $javacCmd.Source
    }
}
if (-not $jdkBin) {
    throw 'Could not locate JDK bin directory. Set JAVA_HOME or add javac to PATH.'
}
$javac = "$jdkBin\javac.exe"
$jar = "$jdkBin\jar.exe"
$keytool = "$jdkBin\keytool.exe"

foreach ($req in @($androidJar, $aapt2, $d8, $zipalign, $apksigner, $javac, $jar, $keytool)) {
    if (-not (Test-Path $req)) {
        throw "Missing required build tool/file: $req"
    }
}

$buildDir = Join-Path $projectDir 'build'
$genDir = Join-Path $buildDir 'gen'
$classesDir = Join-Path $buildDir 'classes'
$dexDir = Join-Path $buildDir 'dex'
$keystore = Join-Path $projectDir 'debug.keystore'

if (Test-Path $buildDir) {
    Remove-Item -Recurse -Force $buildDir
}
New-Item -ItemType Directory -Path $genDir, $classesDir, $dexDir -Force | Out-Null

$resZip = Join-Path $buildDir 'res.zip'
$unalignedApk = Join-Path $buildDir 'unaligned.apk'
$alignedApk = Join-Path $buildDir 'aligned.apk'
$finalApk = Join-Path $buildDir 'maps-watch-bridge-debug.apk'
$classesJar = Join-Path $buildDir 'classes.jar'

Write-Output '1. Compiling resources with aapt2...'
& $aapt2 compile --dir (Join-Path $projectDir 'res') -o $resZip
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed ($LASTEXITCODE)" }

Write-Output '2. Linking APK and generating R.java...'
& $aapt2 link -I $androidJar --manifest (Join-Path $projectDir 'AndroidManifest.xml') -R $resZip --java $genDir -o $unalignedApk
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed ($LASTEXITCODE)" }

Write-Output '3. Compiling Java sources...'
$javaFiles = @(
    Get-ChildItem -Recurse -Path (Join-Path $projectDir 'src'), $genDir -Filter '*.java' |
    Select-Object -ExpandProperty FullName
)
& $javac -encoding UTF-8 --release 11 -Xlint:deprecation -classpath $androidJar -d $classesDir @javaFiles
if ($LASTEXITCODE -ne 0) { throw "javac failed ($LASTEXITCODE)" }

Write-Output '4. Converting bytecode to DEX with d8...'
& $jar cf $classesJar -C $classesDir .
if ($LASTEXITCODE -ne 0) { throw "jar failed ($LASTEXITCODE)" }
& $d8 --min-api 26 --lib $androidJar --output $dexDir $classesJar
if ($LASTEXITCODE -ne 0) { throw "d8 failed ($LASTEXITCODE)" }

Write-Output '5. Packaging classes.dex into unaligned APK...'
$dexFile = Join-Path $dexDir 'classes.dex'
python -c "import zipfile, sys; z = zipfile.ZipFile(sys.argv[1], 'a', zipfile.ZIP_DEFLATED); z.write(sys.argv[2], 'classes.dex'); z.close()" $unalignedApk $dexFile
if ($LASTEXITCODE -ne 0) { throw "python zipfile packaging failed ($LASTEXITCODE)" }

Write-Output '6. Aligning APK...'
& $zipalign -p -f 4 $unalignedApk $alignedApk
if ($LASTEXITCODE -ne 0) { throw "zipalign failed ($LASTEXITCODE)" }

if (-not (Test-Path $keystore)) {
    Write-Output '7. Generating local debug keystore...'
    & $keytool -genkeypair -v -keystore $keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=MapsWatchBridge,O=LocalDiagnostic,C=US"
    if ($LASTEXITCODE -ne 0) { throw "keytool failed ($LASTEXITCODE)" }
}

Write-Output '8. Signing APK...'
& $apksigner sign --ks $keystore --ks-pass pass:android --key-pass pass:android --out $finalApk $alignedApk
if ($LASTEXITCODE -ne 0) { throw "apksigner sign failed ($LASTEXITCODE)" }

Write-Output '9. Verifying signed APK...'
& $apksigner verify --verbose $finalApk
if ($LASTEXITCODE -ne 0) { throw "apksigner verify failed ($LASTEXITCODE)" }

$info = Get-Item $finalApk
Write-Output "BUILD_SUCCESS: $($info.FullName) ($($info.Length) bytes)"
