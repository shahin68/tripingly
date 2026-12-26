---
name: localization
description: Use when adding or changing any user-facing text, supporting a new language, or formatting dates, times, distances, durations and counts in the Pindover app.
---

# Localization

- All user-facing text lives in the project's string resources (Compose Multiplatform resources `composeResources/values*/strings.xml` if that's what the repo uses; otherwise follow the existing system). No literals in UI code.
- **English is the source of every wording** (Shahin, 2026-12-26). Languages: all 24 official EU languages (bg cs da de el en es et fi fr ga hr hu it lt lv mt nl pl pt ro sk sl sv). Every new or changed key goes into **all** of them in the same change, translated with care from the English text: same meaning, same placeholders, the same simple tone, the language's own typography (French narrow no-break space before `! ? :`, German „…“, Polish „…”).
- **Run `python3 scripts/check_strings.py` before every commit that touches texts** (CI runs it too). It fails on a module missing one of the 23 `values-<code>` folders, a missing or extra key, a placeholder that differs from English, a plural form the language needs (CLDR: cs/sk/pl/lt one-few-many-other, hr/ro one-few-other, sl one-two-few-other, lv zero-one-other, ga/mt one-two-few-many-other, es/fr/it/pt one-many-other, the rest one-other), and typos: spaces at the ends, double spaces, a stray slash, a space before punctuation, `;`, a word written twice, `..`, empty texts. Then regenerate the texts catalog (backend `scripts/texts-catalog.mjs`, cookbook "Texts and languages").
- The app follows the phone's language; Settings has a language picker ("System default" first) that overrides it, and the chosen language goes to the server too (`Accept-Language`, `PATCH /me` locale, device registration) so server texts never come in another language than the app's.
- Plurals use plural resources ("1 like" / "12 likes"), with every form the language needs (Polish, Czech, Slovak, Slovenian, Lithuanian, Latvian, Romanian, Maltese, Irish have more than two).
- Write apostrophes and quotes as typographic characters (’ “ ” „), never escaped: Compose Multiplatform resources show `\'` literally as `\'` (Shahin, 2026-11-14: "Delete someone else\'s stop?"). Ellipsis is one character (…). English UI text is sentence case ("Rename trip", not "Rename Trip").
- **Simple words (Shahin, 2026-12-05):** short plain sentences anyone understands. No ";", no clauses joined by ":". Don't explain how things work: for a complex side effect only hint ("Dates will be adjusted."). No "for good" phrases ("This can’t be undone." instead). Write like a UX writer to a person, not like a machine, and keep each text true for the case it shows in. The same goes for every language.
- Server texts (error `message`, push) come localized: send `Accept-Language` with the app language on every request and in device registration.
- Place names: the API returns the localized name when available; don't translate place names yourself.
- Formatting with the user's locale: dates (`14 May` / `14. Mai` / `május 14.`), times (24h in DE/HU), distances (metric: m under 1 km, then km with one decimal), durations ("12 min", "1 h 20 min").
- Layouts must handle long German, Finnish, Greek and Hungarian words: no fixed-width buttons, allow two lines.
- Language change in the app (if supported) → re-register the device and refetch visible data.
