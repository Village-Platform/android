# CLAUDE.md

@RTK.md
@MENTOR.md

Native Android client (Kotlin + Compose) for the أجهور الكبرى village services platform.
`README.md` documents the stack, screen-by-screen behaviour and design decisions — read it for
*what* the app does. This file is the *how to work in it* companion.

## Build & verify

```bash
make build        # debug APK — main check after any change
make lint         # Android lint
make ci           # build + lint, exactly what GitHub Actions runs (.github/workflows/ci.yml)
make install      # push to a connected device/emulator (`make run` also launches it)
make bundle-release API_URL_RELEASE=https://…/api/v1/   # AAB for Play
```

Releasing to Play follows `docs/RELEASING.md` (checklist, key locations, `make release-new / prod-check /
release-check / release-verify / release-smoke`).

The Makefile passes the `AGHOUR_API_URL_*` Gradle properties (both are required on every build,
since Gradle configures both build types); override the debug one with `API_URL_DEBUG=…`.
No Android Studio needed.

There are no unit or instrumentation tests yet (`app/src/test` / `app/src/androidTest` do not
exist), so `make ci` is the only automated signal — always run it before reporting done.

Requires JDK 17+ and Android SDK 37 (`ANDROID_HOME`, or `sdk.dir` in `local.properties`, not in git).

## Backend

The Rails API lives at `/home/mego/Workspace/village-platform` (`app/controllers/api/v1/`).
The README's `../aghour_services` path is stale. When an endpoint's shape is unclear, read the
controller there rather than guessing.

`BuildConfig.API_BASE_URL` comes from `gradle.properties` (`AGHOUR_API_URL_DEBUG` /
`AGHOUR_API_URL_RELEASE`) and **must end with `/api/v1/`**. Debug builds allow cleartext HTTP
(`app/src/debug/AndroidManifest.xml`); release builds are HTTPS-only.

## Build config

- AGP 9 ships built-in Kotlin support — do **not** add `org.jetbrains.kotlin.android`.
- All dependency versions go in `gradle/libs.versions.toml`; `settings.gradle.kts` sets
  `FAIL_ON_PROJECT_REPOS`, so repositories cannot be declared per-module.
- `minSdk 26`, `targetSdk 36`, `compileSdk 37`, Java 17.

## Architecture

Manual DI: `AppContainer` is built once in `AghourApp` and handed to Compose through
`LocalAppContainer`. Screens read it with `appContainer()`. No Hilt.

One screen = one `XxxUiState` data class + `XxxViewModel` exposing `StateFlow<XxxUiState>` + a
`@Composable` that renders that state. ViewModels are created inline from the container:

```kotlin
val container = appContainer()
val vm: HomeViewModel = viewModel { HomeViewModel(container.catalog) }
val state by vm.state.collectAsStateWithLifecycle()
```

State is mutated only via `_state.update { it.copy(...) }`.

### Networking

Every repository call wraps Retrofit in `safeApiCall(json) { ... }` and returns `ApiResult<T>`
(`Success` / `Failure(message, code, httpStatus)`). Never let a raw Retrofit call or an exception
escape a repository. `ApiResult.Failure.message` is already a user-ready Arabic sentence (from the
server's `{ error: { message, details } }` envelope, or a local fallback) — show it as-is.

DTOs live in `data/remote/Dtos.kt`: `@Serializable`, `@SerialName` for snake_case fields, wrapped
in the `ListResponse<T>` / `ItemResponse<T>` / `DataList<T>` envelopes. `Json` is configured with
`ignoreUnknownKeys`, so new server fields never break the client.

`AuthInterceptor` attaches the bearer token and `Accept-Language: ar`, and clears the session on
401. Token + user + welcome flag persist in DataStore via `SessionStore`.

**DorfSys (Food Delivery, `data/food/`)** is a second server with its own OkHttp/Retrofit client in
`FoodRepository`: no `AuthInterceptor`, never send the Aghour token there. Its base URL comes from
`app_config.dorfsys_api_url` and can change at runtime. The client keeps an HTTP disk cache, so
`ETag`/`If-None-Match` and an offline copy (`only-if-cached`) come from OkHttp, not app code.
`CartStore` keeps the cart in DataStore: one restaurant at a time, at most 30 items (DorfSys's limit).

### Feature flags

`data/config/FeatureFlags.kt` reads `GET app_config` (flags toggled in the admin dashboard at
`/admin/feature_flags`) on every `MainActivity.onStart`, at most every 5 minutes, and keeps the last
answer in DataStore. Features **fail closed**: a fresh install with no network, or a flag the server
does not send, means off. `plansEnabled` is `null` while loading — hide entry points, but only close
an open screen on `false`. The flag is read once in `AppNavigation`, which passes `null` callbacks
(`onPlans`, `onPayments`, `onAddFirm`) to screens; screens never read flags themselves.
Food Delivery is not a tab: it is the card at the top of Home (with a strip for the order on its
way or the cart) and a tile after «الكل» in Explore, so the bottom bar never changes shape. Both
need `dorfsys_api_url` and `food_browsing` or `food_ordering` (`AppConfigDto.foodTabOn`); turning
it off while a food screen is open sends the user Home. `AnalyticsEvent.FoodOpened` records which
entry point was used.
Ordering (cart, checkout, my orders) needs `food_ordering` (`foodOrderingOn`): without it the food
screens get a `null` `onCart` and are read-only, and an open ordering screen goes back to the tab.
Old app versions read `food_ordering` alone as "tab and ordering", so it must keep meaning "may order".

## Navigation

Routes are `@Serializable` objects/classes declared at the top of `ui/navigation/AppNavigation.kt`.
Use the helpers defined there — never raw `navigate()` / `popBackStack()`:

- `nav.go(Route)` — push, ignored while a transition is running
- `nav.back()` — pop, never empties the stack
- `nav.navigateToTab(Route)` — bottom-tab semantics (single copy, state saved/restored)

They all gate on the current entry being `RESUMED`, which is what stops double taps from pushing a
screen twice. Adding a screen means: route declaration + `composable<Route>` entry + screen file +
ViewModel.

## UI conventions

- **RTL always.** `AghourTheme` forces `LayoutDirection.Rtl` regardless of phone language. Use
  `start`/`end` (never `left`/`right`) and `Icons.AutoMirrored.*` for directional icons.
- **Arabic text goes in `res/values/strings.xml`** and is read with `stringResource`. The only
  literals in Kotlin are the formatting/mapping helpers in `ui/components/Common.kt`
  (relative time, category / notification icons, status labels) and the fallbacks in `ApiResult.kt`.
- **Colors** come from the design tokens (shared with the admin dashboard and the PWA):
  `val c = Aghour.colors`, then `c.page`, `c.surface`, `c.surface2`, `c.ink`, `c.muted`, `c.line`,
  `c.primary`/`c.onPrimary`/`c.brand`, `c.gold`/`c.onGold`/`c.goldInk`/`c.highlight`, `c.ok`, `c.bad`
  (`ui/theme/Theme.kt`). Green (`primary`, `brand` for text/icons) = action and selection; gold =
  "waiting for you" (unread, pending review, scheduled); `bad` = errors only; `ok` = success. Light and dark palettes exist; the user picks Light / Dark / System in
  the appearance dialog in حسابي (`ThemeDialog`, saved by `SettingsStore`). Never hard-code a colour for page content. The fixed `Forest`, `LogoGold`,
  `Cream` vals (and `LightPalette.primary` for a button over a photo) are only for the welcome
  artwork and text drawn over photos.
- **Icons** are Material icons (`Icons.Outlined.*`, `material-icons-extended`), tinted with a token —
  never emoji. Notification icons map server keys in `Common.kt` (`notificationIcon`).
- **Category icons are images from the API** (`icon_url`, relative to the API host → resolve with
  `categoryIconUrl()` / `firmIconUrl()`), drawn by `IconTile(url)` with Coil; no image = the app logo.
- **Logos:** use `BrandMark` / `BrandLogo` — they switch between the green and cream artwork by theme.
- **Page shell:** `SheetLayout` for photo-header screens (firm, article), `ScreenTitle` for plain
  screens. Both set the status-bar icon colour via `StatusBarIcons`; screens without either
  (Home, Profile, Login) call `StatusBarIcons()` themselves.
- Reuse `ui/components/` before writing new widgets: `GoldButton`, `GhostButton`, `SurfaceCard`,
  `Badge`, `Segmented`, `SectionHeader`, `FilterChipsRow`, `SearchPill`, `FormField`, `ErrorBanner`,
  `MessageBox`, `SkeletonRows`, `FirmRow`, `NewsRow`, `IconTile`, `CheckLine`, `Chevron`, and the `Context.openDialer/openWhatsApp/
  openMap/shareText/copyToClipboard` intent helpers.
- **Maps:** open a location in the phone's maps app only with
  `context.openMap(lat, lng, label, MapMode.Place | Directions)`; map URIs are built in one place
  (`mapIntentSpec` / `mapShareUrl` in `Intents.kt`), never in a screen. In-app maps are MapLibre
  (`OsmMap.kt`): `MapPreview` for a still map, `MapPickerDialog` (drag the map or the pin) whenever the
  user chooses a location — `LocationPicker` in the firm form, the delivery pin at checkout. Looks come
  from `MapStyle` (`MapStyles.kt`): Streets / Light / Dark, all OpenStreetMap from OpenFreeMap (no key,
  labels rewritten to Arabic, server set by `AGHOUR_MAP_STYLES_URL`), and Satellite: Esri World
  Imagery's public tiles (no key) under the Streets style's Arabic labels. No ArcGIS styles service
  or other keyed map service. The user's pick (`MapStyleButton`) is saved in `SettingsStore` and
  shared by every map. Keep the style's attribution visible (`MapStyle.attribution`).
- Lists that page follow the Explore pattern: `canLoadMore` on the state, `loadMore()` on the VM,
  triggered from the scroll position.

## Don't touch

`app/build/`, `build/`, `.gradle/`, `local.properties` — all generated or machine-local.
