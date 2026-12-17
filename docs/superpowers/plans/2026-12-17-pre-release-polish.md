# Pre-release polish Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Tappable links and phone numbers, signed share texts, no saving of posts, support offered in three places, one Play Store link.

**Architecture:** Pure Kotlin functions (link finder, share-text builders, support-prompt rule) carry the logic and are unit-tested with JUnit 4; thin Compose wrappers and call-site edits use them. `SupportPrompter` mirrors `RatePrompter` (DataStore counters + an in-memory per-run flag).

**Tech Stack:** Kotlin, Jetpack Compose (`LinkAnnotation.Clickable`), DataStore Preferences, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-17-pre-release-polish-design.md`

## Global Constraints

- Play links: `https://play.google.com/store/apps/details?id=com.aghourservices` and `market://details?id=com.aghourservices`.
- Share signature line: «من تطبيق أجهور الكبرى», then the Play link.
- Support entry points only while `app_config.support.available == true`.
- Home card hidden for 30 days after closing; prompt sheet at most every 60 days, from the 3rd app start, never in a run where the rating prompt launched.
- Arabic copy in `strings.xml`; colours from `Aghour.colors`; RTL.
- Verify with `./gradlew assembleDebug testDebugUnitTest lintDebug`.

## Review Focus

- A phone number inside a URL (`…?phone=01012345678`) is one URL link, not a URL plus a phone.
- A URL followed by Arabic or Latin punctuation (`www.x.com،` / `(https://x.com)`) does not swallow it.
- Arabic-Indic digits (`٠١٠١٢٣٤٥٦٧٨`) dial as Western digits.
- Long digit runs (IDs, prices like `12345678901234`) are not phones.
- A post with a body shorter than the cut is shared whole, without «…».

---

### Task 1: Link finder + `LinkifiedText`

**Files:** Create `app/src/main/java/com/aghourservices/ui/components/LinkifiedText.kt`; Test `app/src/test/java/com/aghourservices/ui/components/TextLinksTest.kt`. Modify text sites: `ui/components/Social.kt` (`ExpandableText`), `ui/news/NewsScreens.kt` (article body), `ui/news/Comments.kt` (comment body), `ui/firms/FirmDetailScreen.kt` (description), `ui/market/ListingDetailScreen.kt` (description).

**Interfaces — Produces:**
- `data class TextLink(val start: Int, val end: Int, val target: String)` — `target` is `https://…` or `tel:…`; `end` exclusive.
- `fun findTextLinks(text: String): List<TextLink>` — sorted, non-overlapping; URLs win over phones.
- `@Composable fun LinkifiedText(text: String, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current, color: Color = Color.Unspecified, maxLines: Int = Int.MAX_VALUE, overflow: TextOverflow = TextOverflow.Clip, onTextLayout: (TextLayoutResult) -> Unit = {})` — links in `c.brand`, underlined; taps go through `openLink` / `openDialer`.

- [ ] Tests: `https://a.com/x` → target `https://a.com/x`; `www.a.com` → `https://www.a.com`; trailing `.`, `،`, `)` excluded; `01012345678` → `tel:01012345678`; `+20 101 234 5678` → `tel:+201012345678`; `٠١٢٢٣٤٥٦٧٨٩` → `tel:01223456789`; `https://a.com/?p=01012345678` → one link; `12345678901234` and `0133222979` → none.
- [ ] Implement, run `./gradlew testDebugUnitTest --tests '*TextLinksTest'` → PASS; swap the five `Text` sites.

### Task 2: Share texts + Play link

**Files:** Create `ui/components/ShareTexts.kt`; Test `app/src/test/java/com/aghourservices/ui/components/ShareTextsTest.kt`. Modify `ui/components/Intents.kt` (constants, `openPlayStore`), `ui/news/NewsScreens.kt`, `ui/firms/FirmDetailScreen.kt`, `ui/market/ListingDetailScreen.kt`, `res/values/strings.xml` (`share_signature`, `listing_share_text`).

**Interfaces — Produces:**
- In `Intents.kt`: `const val PLAY_STORE_URL`, `const val PLAY_STORE_MARKET_URI` (values above); `openPlayStore()` uses them.
- `fun articleShareText(title: String, body: String, signature: String, maxBody: Int = 300): String`
- `fun firmShareText(name: String, category: String?, address: String?, phone: String?, latitude: Double?, longitude: Double?, signature: String): String` — maps line `https://maps.google.com/?q=<lat>,<lng>`.
- `fun withSignature(text: String, signature: String): String` — `text.trimEnd() + "\n\n" + signature`.
- `share_signature` = `من تطبيق أجهور الكبرى\n%1$s` (formatted with `PLAY_STORE_URL`).

- [ ] Tests: short body kept whole, no «…»; 400-char body cut ≤ 300 at a space + «…»; titled post = title, blank line, body; firm lines skip null/blank; every result ends with the signature.
- [ ] Implement, run tests → PASS; wire the five share sites.

### Task 3: Remove saving posts

**Files:** Modify `ui/components/Social.kt` (`PostCard`, `PostActionBar` lose `isFavorite`/`onFavorite`), `ui/news/NewsScreens.kt`, `ui/market/FavoritesScreen.kt` (drop `FavoritesTab.Articles`, `SavedArticles`), `data/repository/EngagementRepository.kt` (drop `FavoriteKind.Article`, `favoriteArticles`; `withEngagement` stops touching `isFavorite`), `data/remote/AghourApi.kt` (drop article favorite calls), `res/values/strings.xml` (drop unused strings).

- [ ] `assembleDebug` passes; `grep -rn "FavoriteKind.Article\|favoriteArticles" app/src` → nothing.

### Task 4: Support entry points

**Files:** Create `data/support/SupportPrompter.kt`, `ui/support/SupportCard.kt` (card + `SupportPromptSheet`); Test `app/src/test/java/com/aghourservices/data/support/SupportPromptRuleTest.kt`. Modify `di/AppContainer.kt`, `MainActivity.kt`, `ui/home/HomeScreen.kt`, `ui/account/AccountScreen.kt`, `ui/navigation/AppNavigation.kt`, `data/analytics/AnalyticsEvent.kt` (+ `docs/analytics.md`), `res/values/strings.xml`.

**Interfaces — Produces:**
- `fun supportSheetDue(sessions: Int, lastShownMs: Long?, nowMs: Long, ratingShownThisRun: Boolean): Boolean` — `sessions >= 3 && !ratingShownThisRun && (lastShownMs == null || nowMs - lastShownMs >= 60 days)`.
- `class SupportPrompter(context, scope)`: `homeCardVisible: StateFlow<Boolean>`, `hideHomeCard()`, `recordSession()`, `recordPositive()`, `sheetDue: StateFlow<Boolean>`, `markSheetShown()`, `noteRatingShown()`.
- `AnalyticsEvent.SupportPrompt(placement: String, action: String)` — placement `home` / `profile` / `sheet`, action `shown` / `open` / `close`.
- `@Composable fun SupportCard(onOpen: () -> Unit, modifier: Modifier = Modifier, onClose: (() -> Unit)? = null)`; `@Composable fun SupportPromptSheet(onOpen: () -> Unit, onDismiss: () -> Unit)`.

- [ ] Tests for `supportSheetDue`: 2 sessions → false; 3 sessions, never shown → true; shown 59 days ago → false; 60 days → true; rating shown this run → false.
- [ ] Implement; Home card before the emergency numbers; card on the signed-in profile under the buttons and on the guest profile under sign-in; sheet in `AppNavigation`; `AppContainer` feeds `recordPositive()` from `admin.changes` / `marketplace.changes`; `MainActivity.onStart` calls `recordSession()`, rating `onLaunched` calls `noteRatingShown()`.

### Task 5: Verify

- [ ] `./gradlew assembleDebug testDebugUnitTest lintDebug` → BUILD SUCCESSFUL, no new lint errors.
