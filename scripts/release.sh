#!/usr/bin/env bash
#
# Make a signed Foxikku release.
#
# Usage: scripts/release.sh 0.5.0
#
# The script checks the tree, the CI, the key and the signer, builds the five
# release APKs locally, and only then makes and pushes the tag. CI builds the
# same commit again and publishes the release.
#
# Env:
#   ANDROID_HOME    Android SDK path. Default: $HOME/tools/android-sdk
#   JAVA_HOME       JDK 17 path. Default: $HOME/tools/jdk17/jdk-17.0.21.1+2
#   REPO            GitHub repo. Default: FellInLoveWithMyBed/Foxikku

set -euo pipefail

VERSION="${1:-}"
EXPECTED_CERT_SHA256="f3b89a754815c4b590352426faeec88eb5242dfff429c257f4e23e12c58bb8ed"
REPO="${REPO:-FellInLoveWithMyBed/Foxikku}"
ANDROID_HOME="${ANDROID_HOME:-$HOME/tools/android-sdk}"
JAVA_HOME="${JAVA_HOME:-$HOME/tools/jdk17/jdk-17.0.21.1+2}"
export ANDROID_HOME JAVA_HOME

die() { echo "error: $*" >&2; exit 1; }

[ -n "$VERSION" ] || die "give a version, for example: scripts/release.sh 0.5.0"
VERSION="${VERSION#v}"
[[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || die "the version must look like 0.5.0"
TAG="v$VERSION"

cd "$(git rev-parse --show-toplevel)"

echo "== checks"
git rev-parse -q --verify "refs/tags/$TAG" > /dev/null && die "tag $TAG already exists"
command -v gh > /dev/null || die "gh is not installed"
gh auth status -h github.com > /dev/null 2>&1 || die "gh is not logged in"

[ -f keystore/keystore.properties ] || die "keystore/keystore.properties is missing. Copy it from the backup."
grep -q "^storeFile=" keystore/keystore.properties || die "keystore/keystore.properties has no storeFile"

if [ -n "$(git status --porcelain --untracked-files=no)" ]; then
    echo
    git status --short --untracked-files=no
    die "the tree has uncommitted changes. Commit or stash them first."
fi

git fetch --quiet origin
BRANCH=$(git rev-parse --abbrev-ref HEAD)
HEAD_SHA=$(git rev-parse HEAD)
echo "branch: $BRANCH"
echo "commit: $HEAD_SHA"

# The commit must have a green CI run, else the tag builds code nobody checked.
CI_STATE=$(gh run list -R "$REPO" --commit "$HEAD_SHA" --workflow CI --limit 1 \
    --json status,conclusion -q '.[0] | "\(.status) \(.conclusion)"' 2>/dev/null || true)
if [ "$CI_STATE" != "completed success" ]; then
    die "CI for $HEAD_SHA is '$CI_STATE', not 'completed success'. Wait for it or push first."
fi
echo "CI for this commit: green"

echo
echo "== build"
export FOXIKKU_VERSION="$VERSION"
./gradlew :app:assembleRelease -Penable-updater -Prequire-signing

echo
echo "== check the signer"
SDK="${ANDROID_HOME}"
BUILD_TOOLS=$(find "$SDK/build-tools" -maxdepth 1 -mindepth 1 -type d | sort -r | head -n 1)
ZIPALIGN="$BUILD_TOOLS/zipalign"
# Linux and macOS ship the apksigner script. Windows ships only the jar.
if [ -f "$BUILD_TOOLS/apksigner" ]; then
    APKSIGNER=("$BUILD_TOOLS/apksigner")
elif [ -f "$BUILD_TOOLS/lib/apksigner.jar" ]; then
    APKSIGNER=("$JAVA_HOME/bin/java" -jar "$BUILD_TOOLS/lib/apksigner.jar")
else
    die "apksigner not found under $SDK/build-tools"
fi
[ -x "$ZIPALIGN" ] || die "zipalign not found under $SDK/build-tools"

OUT="app/build/outputs/apk/release"
count=0
for apk in "$OUT"/app-*-release.apk; do
    [ -f "$apk" ] || continue
    count=$((count + 1))
    out=$("${APKSIGNER[@]}" verify --print-certs "$apk" 2>&1) || die "$apk does not verify"
    cert=$(printf '%s\n' "$out" | sed -n 's/.*certificate SHA-256 digest: *//p' | head -n 1)
    [ "$cert" = "$EXPECTED_CERT_SHA256" ] || die "$apk is signed with the wrong key: ${cert:-none}"
    "$ZIPALIGN" -c -P 16 4 "$apk" > /dev/null
    echo "$(basename "$apk"): signed with the release key, aligned"
done
[ "$count" -eq 5 ] || die "expected 5 release APKs, found $count"

VERSION_IN_APK=$("$BUILD_TOOLS/aapt2" dump badging "$OUT/app-arm64-v8a-release.apk" 2>/dev/null |
    awk -F'versionName=' '/package: / { print $2 }' | awk -F"'" '{ print $1 }' | head -n 1)
echo "versionName in the APK: $VERSION_IN_APK"
[ "$VERSION_IN_APK" = "$VERSION" ] || die "the APK says $VERSION_IN_APK, not $VERSION"

echo
echo "Tag $TAG at $HEAD_SHA and push it? CI then builds and publishes the release."
read -r -p "Type yes to continue: " answer
[ "$answer" = "yes" ] || die "stopped, nothing was pushed"

git tag -a "$TAG" -m "Foxikku $VERSION"
git push origin "$TAG"
echo
echo "Pushed $TAG. Watch it with: gh run watch -R $REPO"
