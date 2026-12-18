# Releasing the Android app

Every release follows this file from top to bottom. The scripts do the checks that are easy to forget; this file
says what the scripts can't.

```bash
make release-new VERSION=10.0.4              # 1. bump versionCode + versionName, make docs/release/10.0.4/
make prod-check                              # 2. production API, flags and reference data
make release-check                           # 3. key file, signature, version, notes length, git state
make bundle-release API_URL_RELEASE=https://aghour.dorfsys.com/api/v1/
make release-verify                          # 4. the AAB is signed with the Play upload key
```

## Where everything lives

| What | Where | Notes |
|---|---|---|
| Upload keystore | `~/.android-keys/aghour-upload-2026.jks`, alias `upload` | Never in git (`*.jks` is ignored). Back it up off this laptop. |
| Keystore passwords | `~/.android-keys/aghour-legacy.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) | Mode 600. Keep the password in a password manager too: losing it cost a two-day upload key reset in Dec 2026. |
| Upload certificate (public) | `docs/play/upload_certificate_2026-12-18.pem` | SHA-1 `EB:C2:23:AB:12:3F:17:54:D0:A0:9B:87:B4:4F:98:84:06:95:3C:7D`, SHA-256 `74:FC:3D:1E:3C:78:4A:55:95:C9:C6:69:41:7A:56:79:8C:EF:56:80:2D:EF:63:93:47:CF:1F:22:40:56:1C:E8`. `docs/play/upload_certificate_95-76.pem` is the old, retired key. |
| App signing key | Held by Google (Play App Signing) | We never have it. That's why a lost upload key is recoverable. |
| Firebase config | `app/src/release/google-services.json` (aghour-app), `app/src/debug/google-services.json` (aghour-dev) | Release and debug report to different projects on purpose. |
| Release API URL | `https://aghour.dorfsys.com/api/v1/` | Passed as `API_URL_RELEASE`, or `AGHOUR_API_URL_RELEASE` in `gradle.properties`. Must end with `/api/v1/`. |
| Staging API URL | `https://aghour-staging.dorfsys.com/api/v1/` | Default for `make build`. Staging admin password: see `backend/deploy/k8s-staging/RUNBOOK.md`. |
| Play Console | https://play.google.com/console/u/0/developers/6797827820350594000/app/4976175075407951546/app-dashboard | Signed in as the Aghour Team developer account. |
| Release folder | `docs/release/<version>/` | Notes, test record, screenshots, posts. Made by `make release-new`. |

**If the upload key is lost or its password forgotten:** Play Console → App integrity → App signing → Upload key →
Request reset → "I forgot the password to my keystore". Make a new key with
`keytool -genkeypair -keystore ~/.android-keys/aghour-upload-<year>.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000`,
export it with `keytool -export -rfc -keystore … -alias upload -file …pem`, upload the .pem. Google takes about two
days. Then update the table above and `UPLOAD_CERT_SHA1` in `scripts/release-check.sh`.

## 1. Prepare

- [ ] Everything for this release is merged to `main`, and CI is green on `main`.
- [ ] `make release-new VERSION=x.y.z`: versionCode goes up by exactly 1 from the last one **uploaded to Play**
      (not the last one in git: 10.0.3 was bumped in git but never uploaded). Check Play Console → Releases if unsure.
- [ ] List what changed since the last Play release: `git log --first-parent --format='- %s' <last-release-tag>..HEAD`.
      Releases are tagged `android-v<version>` (step 5), so the last tag is the last Play release.
- [ ] `make prod-check`. Production must already serve what the new app reads:
  - every endpoint and new field the app uses (the backend deploys first; old app versions must keep working);
  - **reference data**: categories, listing categories, emergency numbers, topics. Production never runs
    `db/seeds.rb`, so data that only the seeds create is missing there (in Dec 2026 the market shipped with zero
    listing categories). Add it in the dashboard, or ship it in a data migration;
  - feature flags in `app_config` are what you intend. Notes and posts must not promise a feature whose flag is off.

## 2. Test

Write the results into `docs/release/<version>/test-plan.md` (the template lists the scenarios).

- [ ] `make ci` on the release commit.
- [ ] Debug build against staging (`make install`), with two test accounts (one that owns things, one that doesn't)
      and a guest: run every scenario in the test plan, plus anything new in this release.
- [ ] Phone language **English** as well as Arabic: plurals and dates depend on it.
- [ ] Release build (R8) against production, as a guest, read-only: `make release-smoke` builds it, signs it with the
      debug key, and installs it on the emulator. Open Home, Explore, a business, Market, News, Food, Emergency,
      Support and a map; then `adb logcat -d | grep "FATAL EXCEPTION"` must find nothing **for `com.aghourservices`**.
      A debug-signed release build can't be updated from Play: uninstall it from your phone afterwards.

## 3. Build

- [ ] `make release-check` passes (it refuses placeholders in the key file, a dirty tree, a branch other than
      `main`, a versionCode already tagged, and release notes over 500 characters).
- [ ] `make bundle-release API_URL_RELEASE=https://aghour.dorfsys.com/api/v1/`
- [ ] `make release-verify`: the AAB's certificate must be the upload certificate above. If it isn't, Play will
      reject the upload.

## 4. Upload (Play Console)

- [ ] Production → Create new release → upload `app/build/outputs/bundle/release/app-release.aab`.
- [ ] Release name: `<versionName> (<versionCode>)`.
- [ ] Release notes: paste `whats-new-ar.txt` into `<ar>` and `whats-new-en.txt` into `<en-US>`.
- [ ] Rollout: start at 20% if the release is large, then raise it after a day of clean Android vitals.
- [ ] Review → Send for review. Approval usually takes from a few hours to a day.

## 5. After

- [ ] Tag the release: `git tag android-v<version> && git push origin android-v<version>`.
- [ ] Uninstall any debug-signed release build from test phones.
- [ ] Watch Play Console → Android vitals → Crashes and ANRs, and Firebase Crashlytics (aghour-app), for 48 hours.
- [ ] Publish the posts in `docs/release/<version>/posts.md`, one a day. Regenerate the cards with
      `python3 docs/release/<version>/make_tutorial_images.py` (the PNGs are not committed).
- [ ] Bump `min_version_code` in `app_config` only if old versions are now broken. It forces an update on everyone.
