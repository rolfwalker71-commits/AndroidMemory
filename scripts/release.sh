#!/bin/sh
# Builds the signed APK, commits APK + icon.png to main, tags the version and publishes a GitHub release
# with the APK (AndroidMemory-<Version>-<Build>.apk) and icon.png. The in-app updater picks the APK up.
#   sh scripts/release.sh 2026120102 "Was ist neu"
set -e
cd "$(dirname "$0")/.."
CODE="$1"; NOTES="${2:-}"
[ -n "$CODE" ] || { echo "Aufruf: sh scripts/release.sh <versionCode yyyymmddNN> [\"Notizen\"]"; exit 1; }
REPO=rolfwalker71-commits/AndroidMemory

sh scripts/build-apk.sh "$CODE"
NAME=$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)
TAG="v$NAME-$CODE"
ASSET="$(mktemp -d)/AndroidMemory-$NAME-$CODE.apk"
cp Memory.apk "$ASSET"

git add -A
# COMMIT_TRAILER: optional last paragraph of the release commit (e.g. a co-author line)
git diff --cached --quiet || git commit -m "Release $NAME ($CODE)" ${COMMIT_TRAILER:+-m "$COMMIT_TRAILER"}
git tag -a "$TAG" -m "Memory $NAME ($CODE)"
git push origin HEAD "$TAG"

[ -n "$NOTES" ] || NOTES="Memory $NAME, Build $CODE. Installation: APK herunterladen und öffnen. Bestehende Installationen aktualisieren sich über Einstellungen → App-Update."
gh release create "$TAG" "$ASSET" icon.png -R "$REPO" --target main --title "Memory $NAME ($CODE)" --notes "$NOTES"
echo "Release $TAG veröffentlicht."
