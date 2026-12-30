#!/bin/bash
# Publishes the committed version as a GitHub release: bash wydaj.sh [--prerelease]
# The notes, which the app shows before updating, are the "- " lines from the commits since the last release.
set -euo pipefail
cd "$(dirname "$0")"
fail(){ echo "STOP: $1" >&2; exit 1; }
AAPT=/opt/homebrew/share/android-commandlinetools/build-tools/34.0.0/aapt2
field(){ sed -n "s/.*[ :]$1=[\"']\([^\"']*\)[\"'].*/\1/p" | head -1; }
NAME=$(field versionName <AndroidManifest.xml); CODE=$(field versionCode <AndroidManifest.xml)
APK=$("$AAPT" dump badging Ogladajka.apk | head -1)
[ "$(field versionName <<<"$APK") $(field versionCode <<<"$APK")" = "$NAME $CODE" ] || fail "Ogladajka.apk ma inną wersję niż manifest, uruchom build.sh"
"$AAPT" dump badging Ogladajka.apk | grep -q application-debuggable && fail "to wersja testowa"
[ -z "$(git status --porcelain)" ] || fail "są niezapisane zmiany"
git fetch -q --tags origin
[ "$(git rev-parse HEAD)" = "$(git rev-parse origin/main)" ] || fail "najpierw wyślij commit na main"
LAST=$(git tag -l 'v*' | sort -V | tail -1)
[ "$(printf '%s\n' "$LAST" "v$NAME" | sort -V | tail -1)" = "v$NAME" ] && [ "$LAST" != "v$NAME" ] || fail "wersja $NAME nie jest nowsza niż $LAST"
OLD=$(git show "$LAST:AndroidManifest.xml" | field versionCode)
[ "$CODE" -gt "$OLD" ] || fail "versionCode $CODE musi być większy niż $OLD"
NOTES=$(git log --reverse --format=%b "$LAST..HEAD" | grep "^- ") || fail "żaden commit od $LAST nie ma linii \"- co się zmieniło\""
node test-player.js; node test-list.js; bash test-trailer.sh
gh release create "v$NAME" Ogladajka.apk --target "$(git rev-parse HEAD)" --title "Oglądajka $NAME" --notes "$NOTES" ${1:-}
