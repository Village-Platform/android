# Emergency screen redesign

Approved 2026-12-18. Android only; no data or API change.

## Why

In an emergency, calling must be the easiest thing on the screen. The screen also used its own
filter grid instead of the app's chips, and had no search over its ~20 numbers.

## Decisions

- Header: `ScreenTitle` keeps «دليل الطوارئ والخدمات», adds the subtitle «اضغط على أي رقم وهيتصل على طول».
- Urgent tiles: the numbers marked "show on Home" as large tiles (icon, label, number) on a soft
  red wash; a tap opens the dialer. Hidden while searching.
- Pinned bar: the app's `SearchField` (names and numbers, Arabic spelling and Arabic digits
  folded) and the app's `FilterChipsRow`, pinned under the title while the list scrolls.
- Rows: a whole row dials; a 48dp round green call button at the end; long press copies the
  number («اتنسخ»); the alternative number keeps its own small call action. Icons on a soft circle,
  red for the critical section, green otherwise. Section titles in the standard header style, the
  critical one in red.
- No match: «مفيش نتايج».
- Unchanged: the data layers (bundled, saved, server) and opening a section from Home.

## Approaches considered

- Search on the server vs in the app: the whole directory is already on the phone (and must work
  offline), so the app filters it.
