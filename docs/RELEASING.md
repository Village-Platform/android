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
| Upload keystore | `~/.android-keys/aghour-legacy.jks`, alias `aghour_key` | Never in git (`*.jks` is ignored). Kept off this laptop too (see "Backing up the key" below). |
| Keystore passwords | `~/.android-keys/aghour-legacy.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) | Mode 600. Keep the password in a password manager too. |
| Upload certificate (public) | `docs/play/upload_certificate_9c-88.pem` | SHA-1 `9C:88:91:4F:1D:A9:D1:70:2A:6B:A4:E4:1D:43:D7:61:38:FF:53:32`, SHA-256 `C3:0A:5D:3B:0B:3E:9F:C3:24:1F:24:E9:FA:09:84:38:D8:DF:D8:ED:38:F5:F3:FC:55:5E:B3:0D:51:89:24:45`. Must match Play Console → App integrity → App signing → Upload key. `docs/play/upload_certificate_95-76.pem` is an old, retired key. |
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

**Before requesting a reset, check you really lost the key.** In Dec 2026 a reset (to `EB:C2:23…`) was requested
from another computer, its keystore never reached this laptop, and the request had to be cancelled. Cancelling a
pending reset puts the previous upload key back in force at once, with no wait. Make and keep the new key on the
same machine you build releases on, and back it up before you upload its `.pem`.

**Backing up the key.** Keep a copy of `aghour-legacy.jks`, `aghour-legacy.properties` and the `.pem` together,
off this laptop (encrypted USB stick or a password manager's file attachments), never in email, chat or a shared
drive: anyone with the keystore and its password can sign uploads. To restore on a new machine, put both files in
`~/.android-keys/` with mode 600, fix `storeFile` to the new home path, and run `make release-check`: it opens the
key and compares it with the certificate above.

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
