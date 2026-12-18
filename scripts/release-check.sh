#!/usr/bin/env bash
# Checks that are easy to forget before a release build. Usage:
#   scripts/release-check.sh            before `make bundle-release`
#   scripts/release-check.sh --verify   after it: the AAB is signed with the Play upload key
set -uo pipefail
cd "$(dirname "$0")/.."
# The Play upload key's certificate (docs/play/upload_certificate_2026-12-18.pem). Change it after an upload key reset.
UPLOAD_CERT_SHA1="EB:C2:23:AB:12:3F:17:54:D0:A0:9B:87:B4:4F:98:84:06:95:3C:7D"
KEY_PROPS=${AGHOUR_UPLOAD_KEY_PROPERTIES:-$HOME/.android-keys/aghour-legacy.properties}
AAB=app/build/outputs/bundle/release/app-release.aab
fail=0
ok()  { echo "  ok    $*"; }
bad() { echo "  FAIL  $*"; fail=1; }
warn(){ echo "  warn  $*"; }

if [ "${1:-}" = "--verify" ]; then
  echo "Release bundle:"
  [ -f "$AAB" ] || { bad "$AAB is missing: run make bundle-release first"; exit 1; }
  sha1=$(keytool -printcert -jarfile "$AAB" 2>/dev/null | sed -nE 's/^\s*SHA1: //p' | head -1)
  if [ "$sha1" = "$UPLOAD_CERT_SHA1" ]; then ok "signed with the Play upload key ($sha1)"
  elif [ -z "$sha1" ]; then bad "the AAB is not signed (the key file is missing or empty)"
  else bad "signed with $sha1, not the Play upload key $UPLOAD_CERT_SHA1: Play will reject it"; fi
  code=$(sed -nE 's/^ *versionCode = ([0-9]+).*/\1/p' app/build.gradle.kts)
  name=$(sed -nE 's/^ *versionName = "([^"]+)".*/\1/p' app/build.gradle.kts)
  echo "  info  upload $AAB as \"$name ($code)\" ($(du -h "$AAB" | cut -f1))"
  exit $fail
fi

echo "Signing:"
if [ ! -f "$KEY_PROPS" ]; then bad "$KEY_PROPS is missing: the release would be unsigned"
else
  grep -q "YOUR_" "$KEY_PROPS" && bad "$KEY_PROPS still has YOUR_… placeholders"
  for k in storeFile storePassword keyAlias keyPassword; do
    grep -qE "^$k=.+" "$KEY_PROPS" || bad "$KEY_PROPS has no $k"
  done
  store=$(sed -nE 's/^storeFile=(.*)/\1/p' "$KEY_PROPS")
  [ -n "$store" ] && { [ -f "$store" ] && ok "keystore $store" || bad "keystore $store does not exist"; }
  # Open the key with the file's own password (passed through the environment, never printed or put on a
  # command line) and compare its certificate with the Play upload certificate: a wrong keystore, alias or
  # password fails here, not after a two-minute build.
  alias_=$(sed -nE 's/^keyAlias=(.*)/\1/p' "$KEY_PROPS")
  if [ -f "$store" ] && [ -n "$alias_" ]; then
    key_sha1=$(KS_PASS=$(sed -nE 's/^storePassword=(.*)/\1/p' "$KEY_PROPS") \
      keytool -list -v -keystore "$store" -alias "$alias_" -storepass:env KS_PASS 2>&1 | sed -nE 's/^\s*SHA1: //p' | head -1)
    if [ -z "$key_sha1" ]; then bad "can't open key '$alias_' in $store: wrong storePassword or keyAlias"
    elif [ "$key_sha1" = "$UPLOAD_CERT_SHA1" ]; then ok "key '$alias_' is the Play upload key ($key_sha1)"
    else bad "key '$alias_' is $key_sha1, not the Play upload key $UPLOAD_CERT_SHA1 (old keystore?)"; fi
  fi
  [ "$(stat -c %a "$KEY_PROPS")" = "600" ] || warn "$KEY_PROPS is readable by others: chmod 600 it"
fi

echo "Version:"
code=$(sed -nE 's/^ *versionCode = ([0-9]+).*/\1/p' app/build.gradle.kts)
name=$(sed -nE 's/^ *versionName = "([^"]+)".*/\1/p' app/build.gradle.kts)
ok "$name ($code)"
git rev-parse -q --verify "refs/tags/android-v$name" >/dev/null && bad "tag android-v$name exists: this version was already released"
dir=docs/release/$name
if [ -d "$dir" ]; then
  for lang in ar en; do
    f=$dir/whats-new-$lang.txt
    n=$(python3 -c "import sys;print(len(open(sys.argv[1],encoding='utf-8').read().strip()))" "$f" 2>/dev/null || echo 0)
    if [ "$n" -eq 0 ]; then bad "$f is empty"
    elif [ "$n" -gt 500 ]; then bad "$f has $n characters (Play allows 500)"
    else ok "$f ($n/500 characters)"; fi
  done
  grep -qE '\| *\|$' "$dir/test-plan.md" && warn "$dir/test-plan.md has scenarios without a result"
else bad "$dir/ is missing: run make release-new VERSION=$name"; fi

echo "Git:"
branch=$(git branch --show-current)
[ "$branch" = "main" ] && ok "on main" || bad "on $branch, not main"
dirty=$(git status --porcelain --untracked-files=no -- . ':!gradle.properties')
[ -z "$dirty" ] && ok "no uncommitted changes" || bad "uncommitted changes: $(echo "$dirty" | wc -l) file(s)"
git fetch -q origin main 2>/dev/null && [ "$(git rev-parse HEAD)" = "$(git rev-parse origin/main)" ] \
  && ok "up to date with origin/main" || warn "HEAD is not origin/main (pull, or push first)"

echo
[ $fail -eq 0 ] && echo "Ready: make bundle-release API_URL_RELEASE=https://aghour.dorfsys.com/api/v1/ && make release-verify" \
                || echo "Fix the FAIL lines first."
exit $fail
