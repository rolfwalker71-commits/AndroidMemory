#!/bin/sh
# Builds the signed release APK as Memory.apk in the repository root (plus icon.png).
#   sh scripts/build-apk.sh              → uses versionCode from app/build.gradle.kts
#   sh scripts/build-apk.sh 2026120102   → sets versionCode first
set -e
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-$(/usr/libexec/java_home -v 21)}"

if [ -n "$1" ]; then
  sed -i '' "s/versionCode = [0-9]*/versionCode = $1/" app/build.gradle.kts
fi
[ -f keystore.properties ] || { echo "keystore.properties fehlt (Signierschlüssel)"; exit 1; }

./gradlew --console=plain -q testDebugUnitTest assembleRelease

cp app/build/outputs/apk/release/app-release.apk Memory.apk
"${ANDROID_HOME:-$HOME/Library/Android/sdk}"/build-tools/36.1.0/apksigner verify Memory.apk
# App icon (from the generated artwork) for the repohub landing page
sips -s format png -z 512 512 art/icon-1024.png --out icon.png >/dev/null
NAME=$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)
CODE=$(sed -n 's/.*versionCode = \([0-9]*\).*/\1/p' app/build.gradle.kts)
echo "APK: Memory.apk $NAME ($CODE), $(du -h Memory.apk | cut -f1)"
