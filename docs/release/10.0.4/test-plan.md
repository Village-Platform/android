# 10.0.4 (59) test record

Fill in a result for every row: ✅ passed, ❌ failed (with what happened), ➖ not applicable.
Staging: `make install` (debug, staging). Production: `make release-smoke` (release build, guest, read-only).
Test accounts: register two on staging (one owner, one viewer); keep their passwords out of git.

| Area | Scenario | Who | Result |
|---|---|---|---|
| First run | Fresh install → welcome → «يلا نبدأ» → Home | guest | |
| First run | Deny location → header says «أجهور الكبرى», nothing breaks | guest | |
| Home | Food card, categories row, add-business card, market row, news, emergency tiles | guest | |
| Home | Tap an emergency tile → dialer opens with the number (no call) | guest | |
| Auth | «+» as guest → sign-in → after sign-in it continues to the form | guest | |
| Auth | Sign out → Home greets «أهلاً بيك» (not the last user's name) | owner | |
| Business | Add: name, category, phone, WhatsApp, address, hours, current location, save | owner | |
| Business | Hours: change a time, «نفس مواعيد السبت لكل الأيام», open/closed line is right for now | owner | |
| Business | Map picker: drag, «مكاني الحالي», every map style incl. satellite | owner | |
| Business | Pending page shows «تحت المراجعة»; edit and save keep location and hours | owner | |
| Business | Viewer can't open, find or delete the owner's pending business | viewer | |
| Market | Sell: photo from gallery, title, category, condition, price, submit | owner | |
| Market | «إعلاناتي» shows it pending; edit / delete from its menu | owner | |
| Market | Browse, search, category chips, listing details, contact buttons | viewer | |
| News | Post with a link and a phone number → both tappable | owner | |
| News | Pending post hidden from others | viewer | |
| News | Reactions (long-press «عجبني»), comment, comment count | viewer | |
| Explore | Filter by category, count plural («٨ منشآت»), favorite toggle | viewer | |
| Emergency | Search by name and number, tap to dial, long-press to copy | guest | |
| Food | Restaurant list, menu, open/closed; cart only if `food_ordering` is on | guest | |
| Account | Edit profile, appearance (light / dark / system), favorites, notifications | owner | |
| Account | Support screen and contact rows (only when set in `app_config`) | guest | |
| Language | Repeat Explore count and comments with the phone in English | viewer | |
| Release build | `make release-smoke`: all main screens, no FATAL EXCEPTION for com.aghourservices | guest | |
| New in this release | (add a row for every change in the release) | | |

## Findings

| # | What | Severity | Fixed in |
|---|---|---|---|
