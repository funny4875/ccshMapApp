$ErrorActionPreference='Stop'
$jdk=Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'tools') -Directory -Filter 'jdk-*' | Select-Object -First 1
$sdk=Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$build=Join-Path $sdk 'build-tools\28.0.3'
$android=Join-Path $sdk 'platforms\android-28\android.jar'
$java=Join-Path $jdk.FullName 'bin\java.exe'; $javac=Join-Path $jdk.FullName 'bin\javac.exe';$keytool=Join-Path $jdk.FullName 'bin\keytool.exe'
if (-not $jdk) { throw 'Place a JDK 17 folder named jdk-* under tools.' }
if (-not $env:CAMPUSMAP_KEY_PASSWORD) { throw 'Set CAMPUSMAP_KEY_PASSWORD before building.' }
$env:JAVA_HOME=$jdk.FullName; $env:PATH=(Join-Path $jdk.FullName 'bin')+';'+$env:PATH
New-Item -ItemType Directory -Force build,build\classes,build\dex,build\gen | Out-Null
& (Join-Path $build 'aapt.exe') package -f -m -J build\gen -M AndroidManifest.xml -S res -A assets -I $android -F build\unsigned-unaligned.apk
if ($LASTEXITCODE -ne 0) { throw 'resource packaging failed' }
& $javac -encoding UTF-8 --release 8 -classpath $android -d build\classes src\tw\ccsh\campusmap\MainActivity.java build\gen\tw\ccsh\campusmap\R.java
if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed' }
$files=Get-ChildItem -LiteralPath build\classes -Filter '*.class' -Recurse | ForEach-Object FullName
& $java -cp (Join-Path $build 'lib\d8.jar') com.android.tools.r8.D8 --min-api 23 --lib $android --output build\dex $files
if ($LASTEXITCODE -ne 0) { throw 'DEX compilation failed' }
# aapt add retains the supplied directory; insert at APK root using jar instead.
& (Join-Path $jdk.FullName 'bin\jar.exe') uf build\unsigned-unaligned.apk -C build\dex classes.dex
if ($LASTEXITCODE -ne 0) { throw 'DEX insertion failed' }
& (Join-Path $build 'zipalign.exe') -f 4 build\unsigned-unaligned.apk build\aligned.apk
if ($LASTEXITCODE -ne 0) { throw 'zipalign failed' }
if (!(Test-Path 'signing-key.jks')) {
 & $keytool -genkeypair -keystore signing-key.jks -storepass:env CAMPUSMAP_KEY_PASSWORD -keypass:env CAMPUSMAP_KEY_PASSWORD -alias campusmap -dname 'CN=Campus Map Local Build' -keyalg RSA -keysize 2048 -validity 10000
 if ($LASTEXITCODE -ne 0) { throw 'key creation failed' }
}
& $java -jar (Join-Path $build 'lib\apksigner.jar') sign --ks signing-key.jks --ks-key-alias campusmap --ks-pass env:CAMPUSMAP_KEY_PASSWORD --key-pass env:CAMPUSMAP_KEY_PASSWORD --out CampusMap.apk build\aligned.apk
if ($LASTEXITCODE -ne 0) { throw 'APK signing failed' }
& $java -jar (Join-Path $build 'lib\apksigner.jar') verify --verbose CampusMap.apk
if ($LASTEXITCODE -ne 0) { throw 'signature verification failed' }


