# Pre-release polish: links, sharing, post saves, support, rating

Approved 2026-12-17. Built on local `main` (after #72).

## Why

Before the next release: make the app's text usable (tap a number to call, a link to open it),
bring people back to the app through what they share, and turn users who like the app into
supporters more often, without nagging.

## Decisions

1. **Tappable text.** Post bodies, comments, firm descriptions and listing descriptions turn web
   links (`http(s)://…`, `www.…`) into browser links and Egyptian mobile numbers (`01[0125]` + 8
   digits, `+20` / `0020` / `20` prefixes, Western or Arabic-Indic digits, spaces or dashes inside)
   into dialer links. One shared helper; titles and single-line labels stay plain.
2. **Sharing.** One builder per kind, all ending with «من تطبيق أجهور الكبرى» and the Play link:
   - post: title (if any), then the body cut to ~300 characters at a word boundary with «…»;
   - firm: name, category, address, phone, Google Maps link when it has a location;
   - listing: title and price (as today).
   No per-item links: the app has no deep links.
3. **No saving posts.** Remove the save control from post cards and the post screen and the
   «أخبار» tab of the favorites screen. Firm and listing favorites stay. Backend endpoints stay.
4. **Support, more visible.** Every entry point stays hidden while the dashboard has no support
   account (`app_config.support.available`).
   - Profile: a support card under the profile buttons (signed in) or the sign-in buttons
     (guests). The menu row stays (in the settings sheet for signed-in users).
   - Home: a small «ادعمنا» card; closing it hides it for 30 days.
   - After a good moment (a firm, post or listing saved, the moments RatePrompter already
     counts): a gentle bottom sheet, at most once every 60 days, after the 3rd app start, and
     never in a session where the rating prompt was shown.
5. **Rating link.** One constant, `https://play.google.com/store/apps/details?id=com.aghourservices`
   (and `market://details?id=com.aghourservices`), used for rating, forced update and sharing,
   so debug builds (`.dev`) open the real page too.

## Approaches considered

- Linkify: Android `Linkify` on a `TextView` vs a Compose `AnnotatedString` with `LinkAnnotation`.
  Picked Compose: the screens are Compose, `LinkAnnotation` handles taps and accessibility, and
  the phone pattern needs Arabic-Indic digits that Linkify's phone matcher handles poorly.
- Support prompt: a fixed Home banner only, vs a timed sheet only, vs both with caps. Picked the
  capped mix above (user approved).

## Left to the builder

Exact copy for the new strings, card styling (follow existing `Brand.kt` / `Social.kt`
components), and analytics events for the new entry points (follow `SupportOpened` /
`SupportAction`).
