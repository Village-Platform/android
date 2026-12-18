#!/usr/bin/env bash
# Starts a release: bumps versionName to VERSION and versionCode by one, and makes docs/release/VERSION/
# from docs/release/TEMPLATE/. Usage: scripts/release-new.sh 10.0.4   (or: make release-new VERSION=10.0.4)
set -euo pipefail
cd "$(dirname "$0")/.."
VERSION=${1:?usage: release-new.sh <versionName, e.g. 10.0.4>}
[[ $VERSION =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "VERSION must look like 10.0.4" >&2; exit 1; }
GRADLE=app/build.gradle.kts
old_code=$(sed -nE 's/^ *versionCode = ([0-9]+).*/\1/p' "$GRADLE")
old_name=$(sed -nE 's/^ *versionName = "([^"]+)".*/\1/p' "$GRADLE")
new_code=$((old_code + 1))
DIR=docs/release/$VERSION
[ -e "$DIR" ] && { echo "$DIR already exists" >&2; exit 1; }

sed -i -E "s/^( *versionCode = )[0-9]+/\1$new_code/; s/^( *versionName = )\"[^\"]+\"/\1\"$VERSION\"/" "$GRADLE"
cp -r docs/release/TEMPLATE "$DIR"
sed -i "s/VERSION/$VERSION ($new_code)/g" "$DIR/posts.md" "$DIR/test-plan.md"
mkdir -p "$DIR/screens"

echo "Version: $old_name ($old_code) -> $VERSION ($new_code)"
echo "Made $DIR/: fill whats-new-ar.txt, whats-new-en.txt (500 characters each), test-plan.md, posts.md."
echo
echo "Was $old_code really the last code uploaded to Play? If it was never uploaded, keep it instead:"
echo "Play rejects nothing for a gap, but a skipped number is confusing in the release history."
last_tag=$(git tag --list 'android-v*' --sort=-creatordate | head -1)
echo
echo "Changes since ${last_tag:-the beginning} (for the notes):"
git log -n 60 --first-parent --format='- %s' ${last_tag:+$last_tag..}HEAD
