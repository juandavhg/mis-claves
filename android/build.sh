#!/usr/bin/env bash
# Compila MisClaves.apk sin Android Studio ni Gradle.
# Requiere: JDK 17 y build-tools/plataforma de Android en $TOOLS (ver README).
set -euo pipefail
cd "$(dirname "$0")"
TOOLS="${TOOLS:-/c/Users/juand/android-tools}"
JDK="$(ls -d "$TOOLS"/jdk/*/ | head -1)bin"
BT="$(ls -d "$TOOLS"/bt/*/ | head -1)"
AJAR="$(ls -d "$TOOLS"/pf/*/ | head -1)android.jar"
export JAVA_HOME="$(cygpath -w "${JDK%/bin}")"; export PATH="$JDK:$PATH"
VERSION_CODE="${VERSION_CODE:-1}"; VERSION_NAME="${VERSION_NAME:-1.0}"

rm -rf build && mkdir -p build/classes build/assets
cp ../index.html ../icon-192.png build/assets/

"$BT/aapt2.exe" compile --dir res -o build/res.zip
"$BT/aapt2.exe" link -o build/unsigned.apk -I "$AJAR" --manifest AndroidManifest.xml \
  -A build/assets --min-sdk-version 24 --target-sdk-version 34 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" build/res.zip

"$JDK/javac.exe" -source 11 -target 11 -nowarn -encoding UTF-8 -cp "$AJAR" -d build/classes \
  $(find src -name '*.java')
"$BT/d8.bat" --release --min-api 24 --lib "$AJAR" --output build $(find build/classes -name '*.class')

python - <<'PY'
import zipfile
with zipfile.ZipFile('build/unsigned.apk', 'a', zipfile.ZIP_DEFLATED) as z:
    z.write('build/classes.dex', 'classes.dex')
PY
"$BT/zipalign.exe" -f -p 4 build/unsigned.apk build/aligned.apk

# Firma. ¡No perder firma/misclaves.jks! Sin ella, para actualizar habría que
# desinstalar la app (y eso borra las claves guardadas en el celular).
mkdir -p firma
if [ ! -f firma/misclaves.jks ]; then
  "$JDK/keytool.exe" -genkeypair -keystore firma/misclaves.jks -alias misclaves -keyalg RSA -keysize 3072 \
    -validity 20000 -storepass android -keypass android -dname "CN=Mis Claves"
fi
"$BT/apksigner.bat" sign --ks firma/misclaves.jks --ks-pass pass:android --key-pass pass:android \
  --out ../MisClaves.apk build/aligned.apk
"$BT/apksigner.bat" verify --print-certs ../MisClaves.apk | head -3
ls -la ../MisClaves.apk
