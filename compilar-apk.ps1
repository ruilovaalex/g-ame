# Arma y firma la APK usando solo el SDK de Android (sin Gradle).
$ErrorActionPreference = 'Stop'
$base = "$env:LOCALAPPDATA\Android"
$env:JAVA_HOME = "$base\jdk-17"
$bt = "$base\Sdk\build-tools\35.0.0"
$jar = "$base\Sdk\platforms\android-35\android.jar"
$out = Join-Path $PSScriptRoot 'build'
$final = Join-Path $PSScriptRoot 'entrega\ControlMovil.apk'

function Step($exe) { & $exe @args; if ($LASTEXITCODE -ne 0) { throw "Fallo: $exe" } }

if (Test-Path $out) { Remove-Item -Recurse -Force $out }
New-Item -ItemType Directory -Force "$out\classes", "$out\dex", (Split-Path $final) | Out-Null

Step "$bt\aapt2.exe" compile --dir "$PSScriptRoot\app\res" -o "$out\res.zip"
Step "$bt\aapt2.exe" link -o "$out\base.apk" -I $jar --manifest "$PSScriptRoot\app\AndroidManifest.xml" `
    --min-sdk-version 24 --target-sdk-version 34 "$out\res.zip"
$sources = (Get-ChildItem "$PSScriptRoot\app\src" -Recurse -Filter *.java).FullName
Step "$env:JAVA_HOME\bin\javac.exe" -encoding UTF-8 -source 8 -target 8 '-Xlint:-options' -classpath $jar -d "$out\classes" @sources
$classes = (Get-ChildItem "$out\classes" -Recurse -Filter *.class).FullName
Step "$bt\d8.bat" --lib $jar --min-api 24 --output "$out\dex" @classes
Step "$env:JAVA_HOME\bin\jar.exe" uf "$out\base.apk" -C "$out\dex" classes.dex
Step "$bt\zipalign.exe" -f -p 4 "$out\base.apk" "$out\aligned.apk"

# Clave de firma de pruebas estándar de Android; se conserva para poder actualizar la app.
$key = "$env:USERPROFILE\.android\debug.keystore"
if (-not (Test-Path $key)) {
    New-Item -ItemType Directory -Force (Split-Path $key) | Out-Null
    Step "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -keystore $key -storepass android -keypass android `
        -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
}
Step "$bt\apksigner.bat" sign --ks $key --ks-pass pass:android --key-pass pass:android --out $final "$out\aligned.apk"
Step "$bt\apksigner.bat" verify $final
Remove-Item "$final.idsig" -ErrorAction SilentlyContinue
"APK lista: $((Get-Item $final).Length) bytes"
