#!/bin/bash
# Builds the Stinger Cockpit APK (API 19) + NEMESIS store zip + USB installer.
# Signing material is read from the environment. Never commit a keystore.
set -euo pipefail
cd "$(dirname "$0")"

if [ -z "${STINGER_COCKPIT_KEYSTORE:-}" ] && [ -f /workspace/secrets/stinger-cockpit-launcher.env ]; then
  # Optional machine-local env file, outside this repository.
  # shellcheck disable=SC1091
  . /workspace/secrets/stinger-cockpit-launcher.env
fi

: "${STINGER_COCKPIT_KEYSTORE:?Set STINGER_COCKPIT_KEYSTORE to the release keystore path}"
: "${STINGER_COCKPIT_STOREPASS:?Set STINGER_COCKPIT_STOREPASS}"
: "${STINGER_COCKPIT_KEYPASS:?Set STINGER_COCKPIT_KEYPASS}"
STINGER_COCKPIT_KEY_ALIAS="${STINGER_COCKPIT_KEY_ALIAS:-stingercockpit}"
if [ ! -f "$STINGER_COCKPIT_KEYSTORE" ]; then
  echo "missing keystore: $STINGER_COCKPIT_KEYSTORE" >&2
  exit 1
fi

export JAVA_HOME="${JAVA_HOME:-/workspace/tools-sdk/jdk-17.0.21.1+2}"
export PATH="$JAVA_HOME/bin:$PATH"
BT="${ANDROID_BUILD_TOOLS:-/workspace/tools-sdk/android-sdk/build-tools/35.0.1}"
# Compile against API 19 so we do not accidentally use newer APIs.
AJ="${ANDROID_JAR:-/workspace/tools-sdk/android-sdk/platforms/android-19/android.jar}"
OUT="${STINGER_COCKPIT_OUT:-/workspace/stinger-cockpit-launcher-out}"
NEM="${NEMESIS_PACKAGER:-/workspace/hmg/hmg_nemesis/NEMESIS Source/tools/make_nemesis_package.py}"
VER=$(sed -n 's/.*versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml | head -1)
PKG_ID=zubie.stinger-cockpit-launcher

rm -rf build-tmp && mkdir -p build-tmp/classes build-tmp/gen "$OUT"
"$BT/aapt" package -f -M AndroidManifest.xml -S res -A assets -I "$AJ" \
  -F build-tmp/res.apk -J build-tmp/gen --custom-package com.zubie.stingerhome \
  --min-sdk-version 19 --target-sdk-version 19
javac -source 8 -target 8 -Xlint:-options -bootclasspath "$AJ" \
  -d build-tmp/classes build-tmp/gen/R.java $(find src -name '*.java')
"$BT/d8" --min-api 19 --release --lib "$AJ" --output build-tmp \
  $(find build-tmp/classes -name '*.class')
cp build-tmp/res.apk build-tmp/unsigned.apk
python3 -c "import zipfile;z=zipfile.ZipFile('build-tmp/unsigned.apk','a',zipfile.ZIP_DEFLATED);z.write('build-tmp/classes.dex','classes.dex');z.close()"
"$BT/zipalign" -f 4 build-tmp/unsigned.apk build-tmp/aligned.apk
# Gen5W KitKat needs a v1 SHA-1 signature; --min-sdk-version 16 forces SHA-1 v1.
"$BT/apksigner" sign \
  --ks "$STINGER_COCKPIT_KEYSTORE" \
  --ks-pass "pass:$STINGER_COCKPIT_STOREPASS" \
  --ks-key-alias "$STINGER_COCKPIT_KEY_ALIAS" \
  --key-pass "pass:$STINGER_COCKPIT_KEYPASS" \
  --min-sdk-version 16 \
  --v1-signing-enabled true \
  --v2-signing-enabled false \
  --out build-tmp/StingerCockpit.apk build-tmp/aligned.apk

mkdir -p pkg/files
cp build-tmp/StingerCockpit.apk "pkg/files/stinger-cockpit-launcher.apk"
cp res/drawable/ic_favicon.png pkg/favicon.png
chmod 755 pkg/scripts/*.sh pkg/bin/*.sh

python3 "$NEM" pkg -o "$OUT/${PKG_ID}-${VER}.zip"
cp build-tmp/StingerCockpit.apk "$OUT/StingerCockpit-${VER}.apk"

rm -rf build-tmp/usb && mkdir -p build-tmp/usb/packages
cp "$OUT/${PKG_ID}-${VER}.zip" build-tmp/usb/packages/
cp usb/NEMESIS.data build-tmp/usb/NEMESIS.data
rm -f "$OUT/Stinger-Cockpit-USB-${VER}.zip"
python3 -c "import shutil,sys;shutil.make_archive(sys.argv[1],'zip','build-tmp/usb')" \
  "$OUT/Stinger-Cockpit-USB-${VER}"
# Keep APK out of the source tree after packaging
rm -f pkg/files/stinger-cockpit-launcher.apk
ls -l "$OUT"
