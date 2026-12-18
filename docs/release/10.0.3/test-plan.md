# 10.0.3 (57) test record

Fill in a result for every row: ✅ passed, ❌ failed (with what happened), ➖ not applicable.
Staging: `make install` (debug, staging). Production: `make release-smoke` (release build, guest, read-only).
Test accounts: register two on staging (one owner, one viewer); keep their passwords out of git.

| Area | Scenario | Who | Result |
|---|---|---|---|
| First run | Fresh install → welcome → «يلا نبدأ» → Home | guest | ✅ |
| First run | Deny location → header says «أجهور الكبرى», nothing breaks | guest | ✅ |
| Home | Food card, categories row, add-business card, market row, news, emergency tiles | guest | ✅ |
| Home | Tap an emergency tile → dialer opens with the number (no call) | guest | ✅ |
| Auth | «+» as guest → sign-in → after sign-in it continues to the form | guest | ✅ |
| Auth | Sign out → Home greets «أهلاً بيك» (not the last user's name) | owner | ❌ → fixed in #101 |
| Business | Add: name, category, phone, WhatsApp, address, hours, current location, save | owner | ✅ |
| Business | Hours: change a time, «نفس مواعيد السبت لكل الأيام», open/closed line is right for now | owner | ✅ (copy-to-all not tried) |
| Business | Map picker: drag, «مكاني الحالي», every map style incl. satellite | owner | ✅ |
| Business | Pending page shows «تحت المراجعة»; edit and save keep location and hours | owner | ✅ |
| Business | Viewer can't open, find or delete the owner's pending business | viewer | ✅ (404 on view, delete; absent from search) |
| Market | Sell: photo from gallery, title, category, condition, price, submit | owner | ✅ |
| Market | «إعلاناتي» shows it pending; edit / delete from its menu | owner | ✅ (edit/delete not tried) |
| Market | Browse, search, category chips, listing details, contact buttons | viewer | ❌ production has no listing categories |
| News | Post with a link and a phone number → both tappable | owner | ✅ |
| News | Pending post hidden from others | viewer | ✅ |
| News | Reactions (long-press «عجبني»), comment, comment count | viewer | ✅ |
| Explore | Filter by category, count plural («٨ منشآت»), favorite toggle | viewer | ❌ → fixed in #101 (plural) |
| Emergency | Search by name and number, tap to dial, long-press to copy | guest | ✅ (copy not tried) |
| Food | Restaurant list, menu, open/closed; cart only if `food_ordering` is on | guest | ✅ (cart on staging; ordering off in production) |
| Account | Edit profile, appearance (light / dark / system), favorites, notifications | owner | ✅ appearance (profile edit not tried) |
| Account | Support screen and contact rows (only when set in `app_config`) | guest | ✅ production |
| Language | Repeat Explore count and comments with the phone in English | viewer | ❌ → fixed in #101 (Arabic plural rules) |
| Release build | `make release-smoke`: all main screens, no FATAL EXCEPTION for com.aghourservices | guest | ✅ (done by hand before the script existed) |


## Findings

| # | What | Severity | Fixed in |
|---|---|---|---|| 1 | Home kept the last user's first name after sign-out | privacy, minor | #101 |
| 2 | Signed-out account text still mentioned plans (removed in #76) | copy | #101 |
| 3 | Explore count not a plural; plurals used the phone's language | copy | #101 |
| 4 | Production has zero listing categories: nobody can post in the market | blocker for the market | dashboard / data migration (open) |
| 5 | Location permission asked on first open with no explanation | UX | open |
| 6 | Empty market says "no results for this search" with nothing searched | copy | open |
| 7 | Production has no listed push topics (the «الأخبار» topic only comes from the seeds): nobody can subscribe to news | feature gap | dashboard / data migration (open) |
