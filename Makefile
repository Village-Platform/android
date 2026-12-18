.PHONY: build lint ci install run apk-release bundle-release clean release-new release-check release-verify prod-check release-smoke

# Build from the command line: needs JDK 17+ and the Android SDK (ANDROID_HOME, or sdk.dir in
# local.properties). Android Studio is not required.
#
# The app reads its API base URLs from Gradle properties (AGHOUR_API_URL_DEBUG / _RELEASE), and Gradle
# configures both build types on every run, so each build needs both. A debug build gets a stand-in
# release URL (never compiled into a debug APK) and the reverse.
#   make build                                        # debug APK against staging (the default)
#   API_URL_DEBUG=http://10.0.2.2:3000/api/v1/ make run   # emulator's localhost Rails
#   API_URL_DEBUG=http://192.168.1.5:3000/api/v1/ make install
#   API_URL_RELEASE=https://.../api/v1/ make bundle-release
STAGING_URL := https://aghour-staging.dorfsys.com/api/v1/
API_URL_DEBUG ?= $(STAGING_URL)
STAND_IN_URL := $(STAGING_URL)

DEBUG_PROPS := -PAGHOUR_API_URL_DEBUG=$(API_URL_DEBUG) -PAGHOUR_API_URL_RELEASE=$(STAND_IN_URL)
# Without API_URL_RELEASE, Gradle falls back to AGHOUR_API_URL_RELEASE in ~/.gradle/gradle.properties,
# and fails if that is missing too: a release build never gets a stand-in URL.
RELEASE_PROPS := -PAGHOUR_API_URL_DEBUG=$(STAND_IN_URL) $(if $(API_URL_RELEASE),-PAGHOUR_API_URL_RELEASE=$(API_URL_RELEASE))

APP_ID_DEBUG := com.aghourservices.dev

build: # debug APK -> app/build/outputs/apk/debug/app-debug.apk
	./gradlew assembleDebug $(DEBUG_PROPS)

lint: # Android lint on the debug variant -> app/build/reports/lint-results-debug.html
	./gradlew lintDebug $(DEBUG_PROPS)

ci: # what CI runs: debug build + lint
	./gradlew assembleDebug lintDebug $(DEBUG_PROPS)

install: # build and install the debug APK on the connected phone/emulator
	./gradlew installDebug $(DEBUG_PROPS)

run: install # install, then launch the app
	adb shell monkey -p $(APP_ID_DEBUG) -c android.intent.category.LAUNCHER 1 >/dev/null

apk-release: # release APK (R8), signed with the upload key if ~/.android-keys/aghour-legacy.properties exists
	./gradlew assembleRelease $(RELEASE_PROPS)
	@echo "app/build/outputs/apk/release/"

bundle-release: # release AAB for Google Play
	./gradlew bundleRelease $(RELEASE_PROPS)
	@echo "app/build/outputs/bundle/release/app-release.aab"

# Releasing: see docs/RELEASING.md for the whole checklist.
release-new: # bump the version and make docs/release/$(VERSION)/ (make release-new VERSION=10.0.4)
	scripts/release-new.sh $(VERSION)

prod-check: # read-only: production endpoints, flags and reference data the app needs
	scripts/prod-check.sh

release-check: # key file, version, release notes, git state: run before bundle-release
	scripts/release-check.sh

release-verify: # the AAB is signed with the Play upload key: run after bundle-release
	scripts/release-check.sh --verify

release-smoke: # release (R8) build against production on the emulator (SERIAL=... for another device)
	scripts/release-smoke.sh $(SERIAL)

clean:
	./gradlew clean
