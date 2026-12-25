# Pindover — Rules the Client Must Reflect

The backend enforces these rules. The client must show them correctly and never work around them.

## Sign-in and onboarding

- Sign-in with **Google** (Android and iOS) and **Apple** (iOS; Apple on Android is an open question). No email/password.
- After first sign-in, `onboardingRequired: true` → onboarding flow: display name, **username** (live availability check), **birth date**, then **consents** (Terms + Privacy, current versions from `/legal/documents`).
- **Minimum age 16.** Validate locally for a quick message, but the server decides (`AGE_REQUIREMENT_NOT_MET`). On rejection show a neutral message and sign the user out; keep nothing locally.
- Any API call returning `ONBOARDING_INCOMPLETE` or `CONSENT_REQUIRED` sends the user back to the relevant onboarding/consent screen.

## Usernames

3–30 characters, lowercase `a–z`, `0–9`, `.` and `_`; no leading/trailing `.`, no `..`. Lowercase input automatically. Unique (server returns `USERNAME_TAKEN`).

## Trips

- Owner, editors (collaborators), title, dates, ordered days, visibility `public`/`private`. New trips always start private; going public is a choice per trip (Shahin, 2026-12-25: the Settings default is gone).
- Every place that picks public or private says what it means, in full (New trip sheet); "Make public" asks first with the same words. Public shows the trip, with where and when, to anyone, also before it ends; private shows it only to its members, never to friends or followers.
- Adding photos to a public trip says what public means too (Shahin, 2026-12-03): a public trip's photos sheet tells whoever can add photos that anyone can see them ("This trip is public. Anyone can see its photos.", 2026-12-13). No note beside Ask to join (removed, Shahin 2026-12-06). These notes never use ":" (Shahin). Members are told by the server when their trip goes public (`trip_made_public`, push and center); the app just shows its text.
- An optional destination (e.g. "Paris"), picked from our place search when creating the trip; never required. The map opens there while the trip has no stops, and never jumps to the device location then.
- **Owner only:** rename, change dates, change visibility, delete trip, add/remove members, create/revoke invite links.
- **Owner and editors:** add/edit/delete/reorder markers and days, add photos to the trip album.
- **Photos belong to the people who added them** (Shahin, 2026-12-13): only the uploader deletes a photo (or reports and account deletion). The trip owner can only Remove someone else's photo from a stop, which keeps it in that person's profile Photos. No one picks a cover: the server picks it.
- **Everyone else** sees public trips read-only and can like, comment, save and ask to join.
- Hide controls the user can't use; still handle `FORBIDDEN`/`NOT_FOUND` gracefully (roles can change live).
- Private trips return `NOT_FOUND` to non-members; show "This trip isn't available".

## Markers and photos

- A marker belongs to a day, has a name, location, optional time, order.
- Several photos per marker: the stop's trip album, and below it the place's public album when the place has one. One **cover** (picked by the server) shown inside the map pin; gallery is swipeable. Markers without photos are plain numbered pins.
- Limits: 30 photos per marker, 15 MB, JPEG/PNG/HEIC/WebP (server errors `PHOTO_LIMIT_REACHED`, `UPLOAD_TOO_LARGE`, `UNSUPPORTED_MEDIA_TYPE`).

## Saving and joining (no copies)

- Only other people's public trips. There are no trip copies: a trip has one owner forever.
- **Save** (Explore and profile cards, the trip map's menu): the trip shows in My Trips marked "Saved · by @owner", read-only, always the live original. "Remove from my trips" (Home menu, card, map menu) unsaves it. If the owner deletes the trip or makes it private, it drops out of My Trips on the next refresh.
- **Ask to join** (the map's menu): the owner accepts (I become an editor, like an invite) or declines; a declined request can't be sent again (`409 JOIN_REQUEST_DECLINED`), so the menu offers nothing more. A pending request can be withdrawn.
- The owner sees "N people want to join" on the trip map and the requests at the top of the members sheet, with Accept and Decline. Deleting a trip that has editors warns that it's gone for them too.
- A single stop or popular spot can still be added to one of my trips (`POST /markers/{id}/copy`, no UI yet).

## Social

- Hearts on trips, photos, Commons images and comments; flames on places (spots and OSM places; a stop's flame is its place's). Optimistic UI, idempotent.
- **Own things** (Shahin, 2026-11-30): my own photos and comments can take my heart; my own trip shows no heart on its map and a count only on its cards (cards show a count for any trip I'm in; an editor may heart a joined trip on its map); my own spot's flame is grey or a plain count (`canMarkHot: false`). The server doesn't refuse these, by Shahin's choice.
- Comments on markers only, flat list, 1–1000 characters. Author and trip owner can delete.
- Find people by **username search** and **invite links**. No follow system.
- **Report** (user, trip, marker, photo, comment) and **block** must be reachable from every place user content appears. After blocking, remove that user's content from the screen immediately.

## Places, map and routes

- The map shows Pindover places (liked by users) prominently and OpenStreetMap places as smaller dots when zoomed in. See `05-maps-places-routing.md`.
- **Routes** (route lines along streets, A→B, places along the way) are Pindover Pro (`routes` entitlement). **Best order** by real travel times with "N min shorter" is free for everyone. The map shows one line style: the app's straight direction lines with arrows, or a real route.

## Server-controlled settings

- Behaviour tuning values (cache and refresh times, limits) come from the server (`GET /app-config`), never hardcoded, so they can change without a release. Feature flags come the same way after v1 (Shahin, 2026-10-10).

## Privacy

- Location permission only for the Search tab's spots around me, "center on me" and routes from current location. Ask in context, work without it.
- Send the user's location only in Search tab, place search and route requests. Never store location history.
- Account deletion (Settings): explain what's deleted (everything they made; people who joined their trips lose them too), and if the server returns `REAUTH_REQUIRED` ask "Confirm it's you": the Google (or Apple, iOS) sheet, whose token goes only to `POST /me/deletion`, never to a sign-in, so the session is never switched and another account changes nothing. Then sign out with "Your account is being deleted" and wipe all local data (tokens, caches, databases, images).
- Data export: Settings → My data asks for a copy and shows Download while it's ready (`GET /me/export`); the server also emails the link once email is set up.
- Settings (gear on my own profile) hold the default visibility for new trips, per-type push switches, the crash reports switch, my data, legal documents and credits, sign-out and account deletion. Every setting lives on the server except crash reports, which the Crashlytics SDK keeps on the device (it must apply before the app can reach the server).

## Notifications

Push for: comments on your markers, being added to a trip, collaborator changes (batched), likes (grouped). Everything else is in-app only.
