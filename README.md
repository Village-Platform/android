# Aghour Android — أجهور الكبرى

Native Android app for the village services platform. It talks to the Rails API in
`../village-platform` (`/api/v1`).

## Stack

| Part          | Choice                                                               |
| ------------- | -------------------------------------------------------------------- |
| Language / UI | Kotlin 2.4.21, Jetpack Compose (Material 3), right-to-left Arabic    |
| Build         | Android Gradle Plugin 9.4.1 (built-in Kotlin), Gradle 9.8.2, JDK 17+ |
| SDK           | minSdk 26, targetSdk 36 (Google Play requirement), compileSdk 37     |
| Networking    | Retrofit 3 + OkHttp + kotlinx.serialization                          |
| Navigation    | Navigation Compose with type-safe routes                             |
| Session       | DataStore (JWT + signed-in user)                                     |
| DI            | Manual `AppContainer` (simple; can move to Hilt later)               |

Versions live in `gradle/libs.versions.toml`.

## Run it

1. Start the backend: `cd ../village-platform && bin/rails s -b 0.0.0.0`
   (defaults to port 3000; set `PORT` to use another one)
2. Open this folder in Android Studio (File → Open) and let Gradle sync.
   If it asks to install SDK Platform 37 or build tools, accept.
3. Pick the API address in `gradle.properties`:
   - Emulator: `AGHOUR_API_URL_DEBUG=http://10.0.2.2:3000/api/v1/` (default)
   - Real phone on the same Wi-Fi: `http://<your-computer-IP>:3000/api/v1/`
     (find the IP with `hostname -I`)
4. Run the `app` configuration.

Debug builds allow plain HTTP (local Rails). Release builds are HTTPS-only.

## Structure

```
app/src/main/java/com/aghourservices/
├── AghourApp.kt / MainActivity.kt   app start, splash (kept until the welcome flag is read)
├── di/AppContainer.kt               API client, session, repositories, Explore category filter
├── data/
│   ├── remote/      AghourApi (endpoints), Dtos, ApiResult (Arabic error messages), AuthInterceptor
│   ├── session/     SessionStore (token, user, welcome flag in DataStore)
│   └── repository/  CatalogRepository (categories, firms, news), AuthRepository (login, register,
│                    me, password), OwnerRepository (plans, payment, subscriptions, my firms, notifications),
│                    AdminRepository (firm and article submissions; `changes` tells screens to reload)
└── ui/
    ├── theme/       palette from the designs (forest, mint green, cream), Noto Sans Arabic font, right-to-left
    ├── components/  SheetLayout, ScreenTitle, chips, badges, buttons, form fields, cards, skeletons, intents
    ├── navigation/  type-safe routes, bottom tabs, safe navigation helpers
    ├── welcome/     first-launch screen (splash artwork + "ابدأ الآن")
    ├── home/        greeting, search, category tiles, cover banner, featured firms, latest news
    ├── explore/     all firms: search + category chips + paging
    ├── firms/       firm details (photo header, call / location / WhatsApp, hours, about)
    ├── news/        news with kind chips (featured first item) and article page
    ├── account/     profile (subscription progress, menu), login, register
    ├── owner/       plans, payment (InstaPay / Vodafone Cash), payments history, notifications,
    │                my firms, my articles, change password
    └── admin/       submission forms: form scaffold, firm form, article form
```

Every screen = a `ViewModel` (state as `StateFlow`) + a `@Composable` that draws that state.

## Design

The UI follows the screen designs artifact "أجهور الكبرى — تصميم الشاشات" (light / dark):

- Design tokens in `ui/theme/Theme.kt` (`Aghour.colors`), one palette per theme:
  light = white page, black text, grey fields, mint green `#10B981` actions;
  dark = GitHub Dark (page `#0D1117`, cards `#161B22`, fields `#21262D`, borders `#30363D`, text `#E6EDF3` / `#9198A1`),
  GitHub green `#238636` actions (`#3FB950` green text), `#D29922` gold, `#F85149` errors — same values in the admin dashboard and the PWA.
- Theme: follows the phone's dark mode by default ("حسب الجهاز"); Light or Dark can be forced in
  a dialog from حسابي → المظهر (`ui/settings/ThemeDialog.kt`). Saved on the device in `SettingsStore` (survives logout).
- Font: Noto Sans Arabic, as on the admin dashboard; one static file per weight
  (`res/font/noto_sans_arabic_regular.ttf` … `noto_sans_arabic_black.ttf`, cut from
  the variable font, because Android rendered the variable file as Regular for every weight; SIL Open
  Font License in `licenses/`).
- Welcome screen text and "ابدأ الآن" button use Tajawal (`res/font/tajawal_*.ttf`, SIL Open Font License).
- Detail screens (firm, article) use `SheetLayout`: photo header, then a sheet with rounded top
  corners. Other screens are plain pages with `ScreenTitle` or their own header (Home, Profile, Login).
  The status-bar icon color follows the screen and the theme.
- Logos and icons are generated from the high-resolution original `../village-platform/public/brand/logo.png`
  (1254 px): faint edge noise removed, the symbol separated from the name, and the green parts recolored
  to cream for dark backgrounds — `logo_cream` / `logo_green` (640 px), `mark_cream` / `mark_green` (512 px).
- App icon: adaptive icon with the green symbol (`mark_green`) on white (`ic_launcher_foreground`, inside the 66dp safe
  zone), a white `ic_launcher_monochrome` layer for Android 13+ themed icons, and a 512 px
  `app/src/main/ic_launcher-playstore.png` for the Play Store listing.
- Category icons are images from the API: `icon_url` on categories and on each firm's `category`
  (uploaded in the admin dashboard, default artwork for the seed categories). The app resolves the
  relative URL against `API_BASE_URL` and loads it with Coil (memory + disk cache; the server marks
  each image version cacheable for a year). No image, or while it loads → the app logo.
  Categories are cached in memory by `CatalogRepository`.
- Splash: the system splash shows the logo mark on the page colour (white / `#0D1117`), then
  `LaunchScreen` keeps the mark in place and fades in the name + "تطبيق القرية" (~1.2 s), then
  Welcome (first launch) or Home. Assets `splash_mark` / `splash_name` in `drawable-nodpi` (light)
  and `drawable-night-nodpi` (dark), cut from the 2000 px logo. On Android 12+ the app's theme choice
  is passed to the system (`UiModeManager.setApplicationNightMode`) so the system splash matches it.
- The welcome artwork and the home cover banner are made from the originals in `../village-platform/public/brand`.

## Navigation

- Bottom tabs: الرئيسية، استكشف، (+)، السوق، الأخبار, always the same five. Each tab keeps its state; Back from a tab returns to Home.
- توصيل أكل (while the dashboard turns it on) opens from the card under Home's search, which also shows the order on its way or the cart, and from a tile after «الكل» in Explore.
- If food ordering is turned off while a food screen is open, the app returns to Home.
- Welcome is shown once on first launch, on top of the app (not in the back stack).
- Login/Register return to the screen that asked for them (e.g. Plans → Login → back to Plans).
- `nav.go()` / `nav.back()` ignore taps while a screen is still animating, so double taps cannot
  open a screen twice and fast Back presses cannot leave an empty page.
- Choosing a category on Home opens the Explore tab with that category selected.
- Motion: tabs cross-fade; pushed screens slide a short distance from the reading side (right-to-left
  aware) with a fade, and slide back on Back (320 ms, ease-out). Welcome cross-fades into the app.
- Predictive back is enabled (`android:enableOnBackInvokedCallback`), so the back gesture previews
  the previous screen on Android 14+.

## Screens

| Screen                                              | What it does                                                                                                                                                                                                                                                                                                                    |
| --------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Welcome                                             | First launch: start, or go straight to login                                                                                                                                                                                                                                                                                    |
| Login / Register                                    | Phone + password; checks the phone (11 digits, 01…), password length and match                                                                                                                                                                                                                                                  |
| Home                                                | Greeting, notifications bell with unread count, search, categories, cover banner (→ plans), featured firms, latest news, pull-to-refresh                                                                                                                                                                                        |
| Explore                                             | Search while typing + category chips, results count, paging                                                                                                                                                                                                                                                                     |
| Firm                                                | Photo header, share, call / location / WhatsApp tiles, hours, phone, address, about                                                                                                                                                                                                                                             |
| News                                                | Kind chips (all, news, announcements, articles), featured first item, paging                                                                                                                                                                                                                                                    |
| Plans                                               | Plans from the API, middle one highlighted; guests are asked to log in first                                                                                                                                                                                                                                                    |
| Pay                                                 | InstaPay / Vodafone Cash account with copy button, transfer reference → sends the request                                                                                                                                                                                                                                       |
| Profile                                             | Subscription progress (days left) or "subscribe now", menu, logout with confirmation                                                                                                                                                                                                                                            |
| Notifications                                       | All / unread chips, unread rows tinted gold, mark one or all as read                                                                                                                                                                                                                                                            |
| Food Delivery (توصيل أكل)                           | Shown when `app_config` sends `dorfsys_api_url` and `food_browsing` or `food_ordering` is on. With `food_browsing` alone it is read-only: restaurants and menus, no cart, a note that ordering is coming; `food_ordering` adds everything below. Restaurant list (open first, pull-to-refresh, offline copy), menu with category chips (read-only while the restaurant is closed), item sheet with sizes and extras (required / up to N, live price), cart with quantities, fees and an estimated total. Checkout is for signed-in users (a guest signs in and comes back to the same cart): name and phone from the account, the address (the last one is filled in), an optional pin (my location, or a tap on the map), notes. The order goes to DorfSys with a short-lived DorfSys token from our backend (memory only) and one `Idempotency-Key` per checkout, written to disk before sending, so retries and double taps never order twice. Items DorfSys refuses are marked in the cart. After placing, the order screen shows the live status: a timeline of the steps reached, the items and totals, a call button, and cancel while the order is still pending (the restaurant may confirm first: then the app says so). It polls every 20 s only while visible and stops at a final status; a `food_order` push refreshes it at once and opens it from a notification. "طلباتي" (in the settings sheet of حسابي, signed in, `food_ordering` on) lists all orders, newest first, with cursor paging. DorfSys sends no delivery address on these routes, so none is shown |
| Appearance (dialog from حسابي)                      | Light / dark / follow the phone                                                                                                                                                                                                                                                                                                 |
| Payments / My firms / My articles / Change password | From the profile menu. My firms and My articles list the user's own submissions in every state (pending, rejected, draft, scheduled, published) with a status badge                                                                                                                                                             |
| Firm form                                           | Any signed-in user: create from the + button or the profile, edit from their own firm's page (which also has delete with confirmation). New and edited firms go to review                                                                                                                                                       |
| Article form                                        | Any signed-in user: create from the + button, the profile or My articles; edit from their own article's page (which also has delete with confirmation). Title, kind and text only: users never set a status (the server's review decides when it goes live). New articles, and edits of approved or rejected ones, go to review |

The app is for end users only, whatever the account's role: it shows no role badge and no
moderation. Approving / suspending firms, reviewing articles, and managing categories and plans
happen in the admin dashboard. Users still get the review-result notifications (firm / article
approved or rejected). Edit / delete show only on the user's own firms and articles (`ContentAccess`);
while one is not public its page shows where it stands: waiting for review, or rejected with the
reviewer's reason. The server's policies still accept or refuse every request.

## Maps

In-app maps are OpenStreetMap data drawn by [MapLibre Native](https://github.com/maplibre/maplibre-native)
(`org.maplibre.gl:android-sdk`) from [OpenFreeMap](https://openfreemap.org) vector tiles. No API key
is needed.

- **Where:** `MapPreview` (a still map on firm pages) and `MapPickerDialog` (choose a point by dragging
  the map or the pin, or tapping; it shows the coordinates). The picker is used by `LocationPicker` in
  the firm form and by the delivery pin at checkout. Directions open in the phone's maps app
  (`context.openMap`), so the app does no routing or geocoding of its own.
- **Looks:** شوارع (Streets), فاتح (Light) and ليلي (Night) are OpenFreeMap's `liberty`, `positron` and
  `dark` styles. `MapStyleLoader` relabels names in Arabic and caches the style in memory and on disk.
  MapLibre caches the tiles, so a map seen once still opens offline. The user's pick is saved and
  shared by every map (the layers button on the map picker and on the firm page's map).
  قمر صناعي (Satellite) is Esri World Imagery's public tile service (no key) with only the labels of
  `liberty` on top, so names stay Arabic (`withSatelliteImagery`); offline with nothing cached it is the
  imagery alone. Its credit line adds Esri, Maxar and Earthstar Geographics. Esri's terms expect
  an ArcGIS account for production use of these tiles: check them before a large rollout.
- **Server:** set `AGHOUR_MAP_STYLES_URL` in `gradle.properties` to a folder of OpenFreeMap-compatible
  styles (for example a self-hosted OpenFreeMap) to move off the public server. Default:
  `https://tiles.openfreemap.org/styles`.
- **Home place:** the line under the name on Home is the town the phone is in (`rememberHomePlace`:
  last known or one network fix, named by the platform `Geocoder` in Arabic), «أجهور الكبرى» until
  then. Home asks for location once per install; afterwards only a tap on the place asks.
- **Location:** for maps, `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` are requested only when the user
  taps "my location" (`rememberCurrentLocation`, platform `LocationManager`). If the user refuses, a
  toast explains why, and the map still pans and zooms and the pin can be set by hand.
- **Attribution:** OpenStreetMap data is ODbL. Keep "© OpenStreetMap contributors" visible on every
  map: MapLibre's "i" button on live maps and `MapAttribution` on still ones.
- **Limits:** OpenFreeMap's public server is free and has no rate limit, but it has no SLA either.
  If it is down, maps fall back to the cached style and tiles, and new areas stay blank. Don't
  point the app at `tile.openstreetmap.org` raster tiles, or at public Nominatim or OSRM: their usage
  policies forbid app-scale traffic. Host them yourself if the app ever needs them.

## Next steps

1. Owners: add / edit their firm from the app, attach the payment screenshot.
2. Push notifications with FCM (the in-app notifications screen already works).
3. Real photos for firms, categories and news (after the backend adds image uploads).
4. Ratings and reviews (shown in the designs; needs a backend model first).
5. Enable R8 for release, app signing.
6. Notification preferences (the designs' Settings toggles) — needs a server-side preferences endpoint first.
