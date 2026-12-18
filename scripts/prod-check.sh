#!/usr/bin/env bash
# Read-only check of the production API before a release: endpoints the app calls, the feature flags,
# and reference data that only the seeds create (production never runs db/seeds.rb).
# Usage: scripts/prod-check.sh [api base url]   (default production; pass staging to compare)
set -uo pipefail
B=${1:-https://aghour.dorfsys.com/api/v1}
B=${B%/}
fail=0
echo "API: $B"
token=$(curl -s -X POST "$B/auth/guest" | python3 -c "import sys,json;print(json.load(sys.stdin)['data']['token'])" 2>/dev/null)
[ -n "$token" ] || { echo "  FAIL  could not get a guest token"; exit 1; }
get() { curl -s -H "Authorization: Bearer $token" "$B/$1"; }

echo "Endpoints:"
for e in app_config home home_banners firm_ads emergency_numbers categories "firms?per_page=1" \
         listing_categories listings "articles?per_page=1" topics; do
  code=$(curl -s -o /dev/null -w '%{http_code}' -H "Authorization: Bearer $token" "$B/$e")
  [ "$code" = 200 ] && echo "  ok    $e" || { echo "  FAIL  $e -> $code"; fail=1; }
done

echo "Reference data (must not be empty):"
for e in categories listing_categories topics; do
  n=$(get "$e" | python3 -c "import sys,json;d=json.load(sys.stdin)['data'];print(len(d))" 2>/dev/null || echo "?")
  if [ "$n" = "0" ] || [ "$n" = "?" ]; then echo "  FAIL  $e: $n"; fail=1; else echo "  ok    $e: $n"; fi
done
n=$(get emergency_numbers | python3 -c "
import sys,json;d=json.load(sys.stdin)['data']
print(sum(len(v) if isinstance(v,list) else 1 for v in (d.values() if isinstance(d,dict) else d)))" 2>/dev/null || echo "?")
[ "$n" = "0" ] || [ "$n" = "?" ] && { echo "  FAIL  emergency_numbers: $n"; fail=1; } || echo "  ok    emergency_numbers: $n"

echo "Feature flags and settings (app_config): check the notes and posts promise only what is on:"
get app_config | python3 -c "
import sys,json;d=json.load(sys.stdin)['data']
for k,v in d.get('features',{}).items(): print(f'  flag  {k}: {\"on\" if v else \"OFF\"}')
print('  info  min_version_code:', d.get('android',{}).get('min_version_code'))
print('  info  dorfsys_api_url:', d.get('dorfsys_api_url'))
print('  info  support set:', bool((d.get('support') or {}).get('instapay') or (d.get('support') or {}).get('vodafone_cash')))
print('  info  contact set:', bool((d.get('contact') or {}).get('whatsapp') or (d.get('contact') or {}).get('facebook_url')))"
exit $fail
