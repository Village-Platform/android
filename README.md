# Aghour Android — أجهور الكبرى

Native Android app for the village services platform. It talks to the Rails API (`/api/v1`) in the
[backend repo](https://github.com/m7madmagdy/village-platform), cloned as `../backend` next to this
one. That repo's README has the endpoint table, roles and error codes; the push contract is its
`docs/push-notifications.md`. The [PWA](https://github.com/Village-Platform/pwa) is the iPhone / web
version of this app on the same API.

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
| Images        | Coil 3 (category icons, firm and article photos)                     |
| Firebase      | Cloud Messaging (push), Analytics, Crashlytics                       |

Versions live in `gradle/libs.versions.toml`.

## Run it

1. Start the backend (see its README for the first-time setup):

   ```bash
   cd ../backend
   docker compose up -d db          # PostgreSQL on host port 5434
   bin/rails db:prepare db:seed     # super admin, categories, plans, demo places
   bin/rails s -b 0.0.0.0           # port 3000
   ```

2. Open this folder in Android Studio (File → Open) and let Gradle sync.
   If it asks to install SDK Platform 37 or build tools, accept.
3. Set the API address in `local.properties` (git-ignored; must end with `/api/v1/`):
   - `DEV_API_URL`, used by debug builds:
     - Emulator: `http://10.0.2.2:3000/api/v1/` (`10.0.2.2` is your computer's localhost)
     - Real phone on the same Wi-Fi: `http://<your-computer-IP>:3000/api/v1/`
       (find the IP with `hostname -I`)
   - `API_URL`, used by release builds: the production HTTPS address.
4. Run the `app` configuration.

Debug builds allow plain HTTP (local Rails), install as `com.aghourservices.dev` and use the
`aghour-dev` Firebase project (`app/src/debug/google-services.json`). Release builds are HTTPS-only,
shrunk with R8 and use `aghour-app` (`app/src/release/google-services.json`).

Signed-out users browse with a guest token (`POST auth/guest`). `AuthInterceptor` sends the user's
or the guest token on every call, with `X-Installation-Id` for the guest notification inbox, and a
401 clears the stored session.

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
- Logos and icons are generated from the high-resolution original `../backend/public/brand/logo.png`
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
- The welcome artwork and the home cover banner are made from the originals in `../backend/public/brand`.

## Navigation

- Bottom tabs: الرئيسية، استكشف، الأخبار، حسابي. Each tab keeps its state; Back from a tab returns to Home.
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
| Appearance (dialog from حسابي)                      | Light / dark / follow the phone                                                                                                                                                                                                                                                                                                 |
| Edit profile / Delete account                       | Name, email, phone and profile picture (`PATCH me`, `PUT me/avatar`); delete the account with the password (`DELETE me`)                                                                                                                                                                                                         |
| Payments / My firms / My articles / Change password | From the profile menu. My firms and My articles list the user's own submissions in every state (pending, rejected, draft, scheduled, published) with a status badge                                                                                                                                                             |
| Firm form                                           | Any signed-in user: create from the + button or the profile, edit from their own firm's page (which also has delete with confirmation), up to 5 photos. The server decides whether it goes live or to review (subscribed owners publish directly)                                                                                         |
| Article form                                        | Any signed-in user: create from the + button, the profile or My articles; edit from their own article's page (which also has delete with confirmation). Title, kind, text and up to 5 photos: users never set a status (the server decides from the author whether it goes live or to review) |

The app is for end users only, whatever the account's role: it shows no role badge and no
moderation. Approving / suspending firms, reviewing articles, and managing categories and plans
happen in the admin dashboard. Users still get the review-result notifications (firm / article
approved or rejected). Edit / delete show only on the user's own firms and articles (`ContentAccess`);
while one is not public its page shows where it stands: waiting for review, or rejected with the
reviewer's reason. The server's policies still accept or refuse every request.

## Next steps

1. Attach the payment screenshot when requesting a subscription (the API already accepts
   `subscription[payment_screenshot]`).
2. Notification preferences: the API (`GET topics`, `PUT/DELETE devices/:id/topics/:key`) and the
   client calls exist; the Settings screen does not yet.
3. Send `X-App-Version` and `X-App-Platform: android` on every call, as the PWA does, so the
   server's per-version metrics include Android.
4. Ratings and reviews (shown in the designs; needs a backend model first).
5. Home banners and featured firms from the API once the backend exposes them (the models exist).
