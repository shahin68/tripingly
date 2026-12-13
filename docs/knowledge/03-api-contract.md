# Tripinly — API Contract (client copy)

This is a copy of the backend's API spec (`docs/knowledge/04-api-spec.md` in `shahin68/tripinly-backend`). **The source of truth is the backend's OpenAPI document at `/v1/openapi.json`** (staging: `https://api-staging-4ade.up.railway.app/v1/openapi.json`). If this file and the OpenAPI document disagree, the OpenAPI document wins; fix this file.

The same agent builds both sides. When the client needs a new endpoint or field, change the backend first (its own PR and its spec), then update this file, and list the change in the stage report.

REST over HTTPS, JSON, base path `/v1`.

## Conventions

- **Auth:** `Authorization: Bearer <accessToken>` on everything except `/auth/*`, `/legal/*`, `/health` and public share previews.
- **Language:** `Accept-Language` header selects the locale for error messages and any server-rendered text; falls back to the user's `locale`, then `en`.
- **Naming:** JSON fields in `camelCase`; paths in `kebab-case`, plural nouns.
- **IDs:** UUID strings. **Timestamps:** ISO 8601 UTC. **Dates:** `YYYY-MM-DD`. **Coordinates:** `{ "lat": 48.2, "lng": 16.37 }`.
- **Pagination:** cursor based. Request `?cursor=&limit=` (default 20, max 50). Response `{ "items": [...], "nextCursor": "..." | null }`.
- **Errors:**
  ```json
  { "error": { "code": "TRIP_NOT_FOUND", "message": "localized text", "details": {} } }
  ```
  `code` is stable and documented; clients switch on `code`, never on `message`. Validation errors use `VALIDATION_FAILED` with per-field `details`.
- **Status codes:** 200/201/204 success, 400 validation, 401 unauthenticated, 403 forbidden, 404 not found (also used for private resources the caller can't see — never reveal existence), 409 conflict (e.g. username taken), 422 domain rule violated, 429 rate limited.
- **Idempotency:** likes and unlikes are idempotent. `POST` creating content will accept an optional `Idempotency-Key` header (in the spec, not implemented on the backend yet).
- **Rate limits:** per user and per IP on auth, search, comment and upload endpoints.

## Endpoints

### Auth
| Method | Path | Notes |
|---|---|---|
| POST | `/auth/google` | Body: Google ID token. Returns tokens + `onboardingRequired` |
| POST | `/auth/apple` | Body: Apple identity token + authorization code (for revocation later) + optional `givenName`/`familyName` (Apple sends the name only on first sign-in) |
| POST | `/auth/refresh` | Rotates refresh token; reuse of an old token revokes the whole family |
| POST | `/auth/logout` | Revokes current refresh token and removes the device |

### Legal and consent
| Method | Path | Notes |
|---|---|---|
| GET | `/legal/documents` | Current versions and URLs per locale |
| GET | `/me/consents` | |
| POST | `/me/consents` | Grant or withdraw, with document version |

### Me
| Method | Path | Notes |
|---|---|---|
| GET | `/me` | Profile, settings, onboarding state, entitlements; `trusted` (my star) and `tripMaxDays` (most days in a trip I own, higher with Pro; the date picker's limit, app-config's `tripMaxDays` before sign-in) (Two worlds phase 4, 2026-12-13) |
| PATCH | `/me` | Display name, username (onboarding), birth date (onboarding only), locale, `defaultTripVisibility` |
| GET | `/me/stats` | Trips, markers, photos counts |
| GET | `/me/friends?cursor=&limit=` | The user's friends as user summaries, cursor paginated `{ items, nextCursor }`. The New trip sheet shows the first page (limit 50) as a row of avatars to add as members. Backend: tripinly-backend#32 (generated `UserPageDto`) |
| GET | `/me/following?cursor=&limit=`, `/me/followers?cursor=&limit=` | Same shape; my profile's Following and Followers lists (pages of 50) |
| GET | `/me/star` | The trusted star screen (Shahin 2026-12-13): `{ state: shown\|paused\|none, title, body, perks: [{ icon, text }], footer, button }`, every word from the server in my language, so the list changes without an app update. `icon` is a plain string (star, vote, photo, spot, trip, comment, flame, check); one the app doesn't know draws as check (`StarPerkIcon.Check`) |
| GET | `/me/trips` | Owned, collaborating and saved (`role` `viewer`, `savedByMe` true), cursor paginated; each item has `role`, `saveCount`, `savedByMe`, `coverPhotoId` and `coverThumbUrl` (first cover photo in the trip, or null; cache the image by `coverPhotoId`, backend#57), `dayCount`, `markerCount`, `editorCount` (people it's shared with, owner not counted; backend#30), `createdAt` (cards show "3 days ago"; backend#48) |
| PUT | `/me/devices/{fcmToken}` | Register/refresh push device. Body: `platform` (`android`\|`ios`), `locale` |
| DELETE | `/me/devices/{fcmToken}` | |
| POST | `/me/avatar/upload-url` | My profile photo (optional, also during onboarding): same body and upload flow as stop photos, then `POST /photos/{id}/complete`. The app then reads `GET /me` (at once, then 1, 1, 2 and 3 s apart) until `avatarPhotoId` is the new photo. The pen on my Profile tab avatar and the onboarding profile step |
| DELETE | `/me/avatar` | Back to the letter avatar (204) |
| POST | `/me/export` | Starts the GDPR export (202 **DataExport**); one at a time, one per 24 h (429 `RATE_LIMITED`) |
| GET | `/me/export` | Latest **DataExport** (404 when none): `status` (`pending`\|`ready`\|`failed`\|`expired`), `expiresAt`, `downloadUrl` (signed, only while ready; never log it). Settings shows Download from it, so the copy doesn't depend on email |
| DELETE | `/me` | Starts account deletion (returns 202; requires a sign-in within the last 10 minutes, else `REAUTH_REQUIRED`) |
| POST | `/me/deletion` | Deletion after `REAUTH_REQUIRED`: `{ provider: google\|apple, token }` with a fresh Google ID token or Apple identity token → 202. 403 `REAUTH_FAILED` when the token is invalid or another account's; nothing is deleted (backend#53). Dev accounts can't confirm this way: delete within 10 minutes of a dev sign-in |

### Users
| Method | Path | Notes |
|---|---|---|
| GET | `/users/check-username?username=` | Availability during onboarding |
| GET | `/users/search?q=` | Prefix search on username and display name; `q` 2–50 characters, up to 20 results `{ items: [UserSummary] }` |
| GET | `/users/search?q=&lat=&lng=&cursor=&limit=` (the Search tab, 2026-11-23, backend#101) | The same endpoint for the Search tab's people (`UserRepository.findPeople`; since 2026-11-24 the app only asks with a search query, no people around by default): `q` optional (without it, everyone), ranked friends, then follows either way, then (with `lat`/`lng`, sent for that request only) people with public trips within 5 km, then the most followed. `{ items: [UserSummary + isFriend + isFollowing + followsMe], total (up to 999, shown "999+"), nextCursor }`; `followsMe` (backend#104, 2026-11-24) lets the app switch Friend and Follows you at once on a Follow tap (`Person.isFriend` = following and followed; a server without it falls back to `isFriend`). Members sheets keep using `search(q)` |
| GET | `/users/{username}?cursor=&limit=` | Profile: `user`, `followerCount`, `followingCount`, `isFollowing`, `followsMe`, `isFriend`, `publicTripCount`, `trips[]` (trip summaries with `likeCount`, `likedByMe`, `saveCount`, `savedByMe`), `nextCursor`. The app asks without `@`, pages of 20; `404 NOT_FOUND` for unknown or blocked either way. On my own profile `trips` has my private trips too (`publicTripCount` stays public); the Profile tab reloads it when My Trips changes (backend#67) |
| PUT | `/users/{id}/follow` | Follow (idempotent); the profile's Follow button, shown at once |
| DELETE | `/users/{id}/follow` | Unfollow |
| POST | `/users/{id}/block` | From a profile's menu, after a confirmation; the profile then closes |
| DELETE | `/users/{id}/block` | Settings' Blocked people sheet (Unblock), the person leaves the list at once |
| GET | `/me/blocks?cursor=&limit=` | Settings › Privacy › Blocked people: user summaries, pages of 50 `{ items, nextCursor }` |

### Trips
| Method | Path | Notes |
|---|---|---|
| POST | `/trips` | Title, dates, visibility, optional `destination` `{ name, location }`, optional initial `memberUsernames` (≤ 20, joined as editors; the app sends only friends; unknown → `400 VALIDATION_FAILED` with `fields["memberUsernames.<i>"] = ["notFound"]`, blocked → `["blocked"]`) |
| GET | `/trips/{id}` | Trip with days, markers (cover thumbnail URLs), members, save and join state, and the trip card's `coverPhotoId`/`coverThumbUrl` (the first picked stop cover, else the trip's first photo; same as the list) |
| PATCH | `/trips/{id}` | Owner: title, dates, visibility, `destination` (null removes it). Since 2026-12-03 (backend#129) the server requires trip dates: `POST /trips` without them and a PATCH with `startDate: null` answer `400 VALIDATION_FAILED` (the app always sends both) |
| DELETE | `/trips/{id}` | Owner |
| PUT | `/trips/{id}/save` | Save someone else's public trip to My Trips (read-only, the live original). Idempotent, 204 |
| DELETE | `/trips/{id}/save` | Remove it from My Trips. 204 |
| POST | `/trips/{id}/join-request` | Ask the owner to join as an editor; returns the request (repeating a pending one returns it). `409 JOIN_REQUEST_DECLINED` once declined |
| DELETE | `/trips/{id}/join-request` | Withdraw my pending request. 204 |
| GET | `/trips/{id}/join-requests?cursor=&limit=` | Owner: pending requests `{ id, tripId, user, status, createdAt }`, newest first. The members sheet asks only when `pendingJoinRequestCount > 0` |
| POST | `/join-requests/{id}/accept` | Owner: the person becomes an editor (member limit applies, `LIMIT_REACHED`); returns the member |
| POST | `/join-requests/{id}/decline` | Owner: 204; they can't ask again |
| GET | `/explore?kind=&period=&lat=&lng=&country=&area=&areaLat=&areaLng=&bbox=&border=&q=&cursor=` | **One Explore (2026-12-03, backend#129)**: `{ items: [{ type, trip?, spot? }], nextCursor, attribution }`, public trips and spots in the server's order, pages of 30 (the app sends no `limit`). `type` `trip` carries a PublicTrip, `spot` a Nearby item with `city` and `distanceMeters` (null without `lat`/`lng`); any other `type` is skipped by the app (a plain string in its spec copy). `kind` `all` (default, mixed: at least `APP_EXPLORE_MIN_PER_KIND` of each per page while both have them), `trips` or `spots`. `period` (app-config `explorePeriods` key) is sent only with `kind=trips`: `all` (default), `year`/`month`/`week` (trips that ENDED in that window), `upcoming` (soonest start first, then likes). Where: nothing (worldwide), `lat`+`lng` (Near me, 50 km; the point is sent for that request only) or a picked place, matched by the country, region and city each stop and spot saved, never a box (2026-12-06, backend#134, Shahin: no country mixups): a country sends `country` (its result's `countryCode`), a region or city adds `area=region|city` with `areaLat`/`areaLng` (its result's location; the server names it), a district or other smaller area sends `country` + `bbox=minLng,minLat,maxLng,maxLat` (its `bounds`). A place saved in the recents before 2026-12-06 has no country and sends its `bbox` alone (`DefaultSocialRepository.explore`). Every picked way or relation also sends `border=<osmType>/<osmId>` (its result's `osm`, e.g. `relation/1244004` for Budapest; backend#136): where the server has that border (the countries it imports) it decides alone, at any level, typed search too, so plain OSM places in a picked Budapest are found; elsewhere the rest decides. Recents keep it (an 11th part); older recents send none. `q` (2–100 characters, the top bar's search, 300 ms after typing pauses) goes with the same filters and ranks best name match first (exact, starts with, contains), then likes or flames; people stay `GET /users/search`. The ranking is frozen at the first page (`nextCursor` carries it), so pages never repeat or skip; the app also drops ids it already shows. Ongoing trips (start−1 day to end+1 day) never show. The filters are the app's alone: they start as Worldwide, All and the default period on every app start and change only on a tap |

### Days
| Method | Path | Notes |
|---|---|---|
| POST | `/trips/{id}/days` | Append a day |
| DELETE | `/days/{id}` | Deletes its markers. Owner, or an editor whose stops are all of that day's; `?confirm` as for `DELETE /markers/{id}` (backend#42) |
| DELETE | `/days/{id}/markers` | Clears the day: deletes all its markers in one request → 204 (backend#17). Same rules and `?confirm` as deleting the day |
| PUT | `/days/{id}/marker-order` | Body: ordered marker IDs |
| POST | `/days/{id}/optimize` | Best order, free for everyone, by real travel times (`straight_line` with `degraded` when they're unavailable). Returns proposed order + `mode` + optional `savedMinutes`; `?apply=true` persists |

### Members and invites
| Method | Path | Notes |
|---|---|---|
| POST | `/trips/{id}/members/batch` | Owner adds several people at once (`{ usernames }`, all or nothing; refused ones as `fields.usernames.<i>` = `notFound`/`blocked`). The Members sheet uses it for the friends picked in its avatar row. |
| POST | `/trips/{id}/members` | Owner adds one editor by username (`{ username }`, idempotent; unknown → `404 NOT_FOUND`, blocked → `USER_BLOCKED`). Only the Members sheet's "Add by username" field uses it; the New trip sheet adds only friends (Shahin, 2026-10-31). Backend: tripinly-backend#33 |
| DELETE | `/trips/{id}/members/{userId}` | Owner removes, or editor removes self (leave) |
| POST | `/trips/{id}/invites` | Owner creates invite link → `{ url, expiresAt }` |
| DELETE | `/trips/{id}/invites/{inviteId}` | Revoke |
| GET | `/invites/{token}` | Preview (trip title, owner) |
| POST | `/invites/{token}/accept` | Join as editor |

### Markers
| Method | Path | Notes |
|---|---|---|
| POST | `/days/{id}/markers` | Either `placeId`, or `name` + `location` (+ optional `osmType`/`osmId` from a Photon result, or `category` for a new spot from a long press, `other` = Spot when left out), or `location` alone for a tap on the map: the server names the stop (our place within 25 m, else the address, else the coordinates) and the app takes that name from the answer (backend#28). Optional `time`. Optional `id`: a UUID the app chose so the marker shows before the server answers; `409 ID_CONFLICT` if that ID is taken (the app treats it as "already saved"). Google IDs not accepted |
| GET | `/markers/{id}` | Marker with photos, like state, comment count |
| PATCH | `/markers/{id}` | Name, time, location, move to another day of the same trip |
| DELETE | `/markers/{id}` | The stop's creator (`createdBy`) or the trip owner, else `403`. Its photos are not deleted, they stay with their uploaders (2026-12-13). A stop with other people's photos, comments or comment likes answers `409 STOP_HAS_OTHERS_CONTENT` (`details`: counts; photos still count, Shahin 2026-12-13); the app shows the server's message and sends `?confirm=true` once the user agrees (backend#42) |
| DELETE | `/markers/{id}/mine` | Anyone who can see the trip: deletes my photos and comments on the stop and my likes on its photos and comments → 204 (a like on its place stays: it belongs to the place). Editors used it on stops they can't delete (backend#42); the app no longer calls it since the pin cards lost their ⋮ (2026-11-12) |
| POST | `/markers/{id}/copy` | Body: target `dayId` in one of my trips |

### Photos
| Method | Path | Notes |
|---|---|---|
| POST | `/markers/{id}/photos/upload-url` | Body: mime type, size. Returns photo ID + pre-signed PUT URL + `uploadHeaders` (a string map the PUT must send; typed as a map since backend#29). The PUT goes to storage without our `Authorization` header |
| POST | `/photos/{id}/complete` | Client confirms upload → processing job |
| GET | `/markers/{id}/photos` | Two lists that never mix (Two worlds, 2026-12-13, backend#147): `trip` (the stop's trip album: members' uploads still processing or failed first, then the trip owner's photos, then everyone else's, each most liked, then first uploaded) and `public` (its place's public album, read only here: people's photos most liked, then first uploaded, then Commons), plus `hasPublicAlbum` (false for a trip spot: no public album strip). The app keeps them as one list; each photo's `markerId` or `placeId` says its album |
| DELETE | `/markers/{id}/photos/{photoId}` | The trip owner takes someone else's photo off the stop: it isn't deleted, it stays in its uploader's profile Photos, shown nowhere (Two worlds, 2026-12-13). `PUT /markers/{id}/cover` is gone: the server keeps each stop's cover (owner's photo, then members', then the public album, then Commons) |
| DELETE | `/photos/{id}` | Only its uploader, anywhere (Two worlds, 2026-12-13); 403 for anyone else. Leaving a trip, being removed, deleting a stop, day, trip or spot never deletes photos |
| GET | `/me/photos` | My photos, newest first, cursor paginated (`items`, `nextCursor`): each with `shownIn` (`kind` stop with `tripId`, `dayId`, `markerId`, `placeId`, `name`; `kind` place with `placeId`, `name`; or null: shown nowhere) |
| GET | `/users/{username}/photos` | Someone's photos in public albums, newest first, same page shape; 404 for an unknown or blocked person |
| POST | `/places/{id}/photos/upload-url` | Anyone adds a photo to a visible place (not an address from search). Same answer as for a stop; `422 DAILY_PHOTO_LIMIT_REACHED` (`details.max`) past the server's daily limit. Processing ends with `photo.ready`/`photo.failed` in my user room, without a `tripId` (backend#42) |
| GET | `/places/{id}/photos` | The place's public album: photos added to the place (never trip photos), most liked, then first uploaded (my own processing or failed ones too), then its Wikimedia Commons images (`source: commons`, with `credit`), most liked first. Empty for a trip spot and a hidden spot. Photos of people I blocked, or who blocked me, don't show (backend#147) |

### Comments and likes
| Method | Path | Notes |
|---|---|---|
| GET | `/markers/{id}/comments` | Paginated main comments (no replies): most liked first, then newest; the stop's comments sheet loads pages of 50. Each has `parentId` (null), `replyCount`, `deletion` (`deleted` \| `removed` \| null: a grey line with null `author`, since 2026-12-01) and `mentions` (`{ userId, username }` of the trip people, or on a public trip the writer's friends, its body @mentions) |
| POST | `/markers/{id}/comments` | `{ body, parentId? }` (≤ 1000), with an `Idempotency-Key`. `parentId` makes it a reply; a reply to a reply goes under the same main comment. `@username` of the trip's owner or members, and on a public trip of my friends (2026-12-01, backend#122), not me, not blocked, become `mentions`; anything else stays text. The sheet adds the answer and the cached stop counts it |
| GET | `/comments/{id}/replies` | Paginated replies of a main comment, oldest first (2026-11-07) |
| DELETE | `/comments/{id}` | Author or trip owner; already deleted → 404. It stays as a grey line with its replies (2026-12-01, backend#123): `deletion` `deleted` (mine) or `removed` (the owner's), no `author`, empty `body`, no likes or mentions; it takes no likes or reports, and its thread stays open for replies. The cached stop's count drops by one |
| PUT | `/likes/{targetType}/{targetId}` | `trip`, `photo`, `comment`, `place_image` (a Commons image in a place's gallery, backend#47) (`marker` and `place` answer `400`); answers `{ liked, likeCount }`. The app shows a like at once and puts it back on a refusal, in the screen's state |
| PUT / DELETE | `/places/{id}/hot` | Marks a place hot (a flame, never a heart): a stop's flame marks its place, one mark per person per place (backend#59). Answers `{ placeId, hot, hotCount }`. The app shows it at once on every cached stop at that place in Room and puts it back on a refusal (`SocialRepository.setHot`). A custom spot only in private trips can't be marked (`404`) |
| DELETE | `/likes/{targetType}/{targetId}` | |

### Discovery
| Method | Path | Notes |
|---|---|---|
| GET | `/places/in-view?bbox=minLng,minLat,maxLng,maxLat&zoom=&categories=&limit=&map=` | Places for the visible map area: Tripinly places first, OSM places when zoomed in, clusters when zoomed out. `map=trip` (default) lists OSM places and hot spots only, `map=spotlight` every listed spot, new and approved ones too (two worlds, 2026-12-13, backend#147) |
| GET | `/places/tiles?tiles=level/x/y,…&zoom=&categories=&limit=&q=&map=` | `map` as in-view: trip maps send none (OSM places and hot spots), Spotlight sends `map=spotlight` (every listed spot), and the app keeps the two apart in its cache (`PlaceSquare.isSpotlight`). The same places for up to 16 fixed map squares (side `360 / 2^level` degrees) in one request: `{ tiles: [{ tile, places[], clusters[] }], attribution }`. The app loads places this way (backend #26). Every place carries `prominence` (0–100, how well known; backend#36), and well-known places come first in each square so they stay as the map zooms in With `q` (2–100 chars, the map searched by name): only places whose name matches as in search, at any zoom, no clusters, hot first; `categories` ignored. |
| GET | `/places/search?q=&lat=&lng=&scope=&map=` | `{ items, city, attribution }`. `map=spotlight` from Spotlight finds every listed spot; trip maps send none and find only OSM places and hot spots (2026-12-13). Our places + Photon addresses/cities in one ranked order, at most 10 (2026-11-20: a result matches only when its name or a word in it starts with `q`; with `lat/lng` places and addresses come from the map centre's city only, and `city` `{ west, south, east, north }` is its box, null when unknown; 2026-11-19: name start, then how well known and hot, then nearness; addresses first only with a house number), each with `prominence` (0 for Photon); `address` tells same-named results apart (ours: OSM street, number and city, or null). `scope=destination` (the Create Trip destination): only countries, regions, cities and districts, cities first. Each item has `bounds` `{ west, south, east, north }` (2026-12-03, backend#129) for an area (null otherwise) and `countryCode` (2026-12-06, backend#134; ISO, null for our places): Explore's Where sheet lists only results with a country or a box (so countries without a box can be picked too) and keeps both in the recents |
| GET | `/places/nearby?lat=&lng=&cursor=&limit=` | **Gone for the app (2026-12-03)**: answers `410 APP_UPDATE_REQUIRED`; Explore's Near me replaced it |
| GET | `/places/spots?q=&lat=&lng=&cursor=&limit=` | **Gone for the app (2026-12-03)**: answers `410 APP_UPDATE_REQUIRED`; the spots are in `GET /explore` (`kind=spots`) |
| GET | `/places/around?lat=&lng=&radiusMeters=&categories=&excludePlaceId=&limit=` | **Around** a pin (Tripinly Pro, 403 `PREMIUM_REQUIRED` otherwise; backend#83, `excludePlaceId` backend#84): places within `radiusMeters` (50–5000, default 500) of the point as Nearby items with `distanceMeters`, at most `APP_AROUND_MAX_PINS` (server, default 150) spread over the whole ring (each cell a quarter of the radius wide gives its best first; backend 2026-11-18), listed hot first, Tripinly spots before OSM, then nearest; the app sends no `limit`; `categoryCounts: [{category, count}]` counts every kind in the circle whatever `categories` picks (for the chips); `excludePlaceId` (the pin's own place: the open place, or the stop's place) is neither listed nor counted; point not stored |
| GET | `/places/popular?bbox=…&excludeTripId=` | Tripinly places only in the visible area, excluding places already in the trip |
| GET | `/places/{id}` | Place with popularity and its `images[]` (trip photos, then Wikimedia Commons images with their credit) |
| POST | `/places/{id}/add-to-trip` | Body: `dayId` → new marker (not used by the app: it sends `POST /days/{id}/markers` with `id` + `placeId` so the stop shows at once) |

### Custom spots (backend#105)
The app's side of the spot rules (backend `02-domain-rules.md`, "Custom spots on the map"). `SpotRepository` (`core:data`) carries these calls; my spot changes (moves on the map, flames, photos, new stops, edits; 2026-11-30) arrive as the realtime `spot.changed` (`SpotRepository.changes`; my Profile Spots list reloads quietly once a burst settles, someone else's reloads each time their profile shows again; which also fires after my own appeal, since the server sends no event for one); `place.state_changed` refreshes the trips that show the spot.

| Method | Path | Notes |
|---|---|---|
| POST | `/days/{id}/markers` | A new spot made on a trip map sends `description` (≤ `spotDescriptionMaxChars`) and is a trip spot, always private (Two worlds, 2026-12-13): the app no longer sends `putOnMap` or `newSpotConfirmed` (the server ignores them) and has no Public row, no share banner and no What goes public |
| POST | `/places/similar` | The check before a new spot (✓, Public on or off): `{ name, location, excludePlaceId? }` → `{ matches, attribution }`, at most 5 within `APP_SPOT_NEARBY_CHECK_METERS`: my own spots first in any state and with any name (`isMine`, "You already have this spot"), then OSM places and spots on the map with a similar name. Each match is a place with `description`, `isSpot` (false: an OSM place, "Map place", OpenStreetMap credited), `addedBy` ("Spot by", for a spot on the map), up to 3 `photoThumbUrls` and `tripCount`. The point is used for the query only |
| POST | `/spots` | Spotlight's long press (Two worlds, 2026-12-13): `{ name, category, location, description?, confirmed? }` → 201 with the place detail, a spot on Spotlight in no trip (`SpotRepository.create`, `MapNewSpot`). 409 `SIMILAR_SPOTS_FOUND` opens the similar spots sheet (Mine is new sends `confirmed`, a match opens that spot), 403 `SPOT_MAP_LIMIT` / 429 `SPOT_MAP_COOLDOWN` show their notes; a refusal keeps the card with what was typed. Its photo goes to the spot's public album once the server has it |
| POST | `/places/{id}/publish` | Put on Spotlight (Two worlds, 2026-12-13): my trip spot (`mySpot.canPublish`) goes on Spotlight after the Put on Spotlight dialog, `{ confirmed? }` → the place detail, new with fresh days. 409 `SIMILAR_SPOTS_FOUND` opens the similar spots sheet (Keep mine sends `confirmed`), 409 `SPOT_CANT_RETURN` for my spot out of Spotlight (the row isn't there for it, so only a race) |
| PATCH | `/places/{id}` | Edit my spot: `name`, `category`, `description`, `confirmed`; 409 `SPOT_NOT_EDITABLE` (`details.field`). `public` is gone (Two worlds, 2026-12-13: the server answers 400; Edit spot has no Public row). On Spotlight a new name or kind clears its approval and votes, so Save asks first ("Save changes?", `MapDialog.SaveSpotChanges`); a new description saves at once |
| DELETE | `/places/{id}` | Delete spot, only while nobody else added to it (`mySpot.canDelete`; Two worlds, 2026-12-13: a comment, a vote, a public album photo, or flames once it was hot; else 409 `SPOT_HAS_CONTRIBUTIONS`). The dialog names my trips that lose their stop on it from `mySpot.tripTitle` and `myTripCount`. My spot goes for everyone in any state (hidden too), 204; my stops on it go, other people's stay on a private copy with no maker. Then `spot.changed` (backend#106) |
| POST | `/places/{id}/leave` | Leave this spot (Two worlds, 2026-12-13): in place of Delete once others added to it (`mySpot.canLeave`), after the Leave dialog → 204; my name, my public album photos and my comments on it go, and it stays on Spotlight as a community spot. 409 `SPOT_NO_CONTRIBUTIONS` while nobody else added to it |
| POST | `/places/{id}/vote` | "Is this spot real?" (Two worlds, 2026-12-13): `{ real }` → the place detail. The question shows in the details and on the spot map while `realQuestion` is set (a spot on Spotlight not yet approved, not mine, my account at least `APP_MIN_ACCOUNT_DAYS` old); my answer shows at once and only an error puts the question back (403 `VOTE_ACCOUNT_TOO_NEW`, 409 `SPOT_VOTE_CLOSED`) |
| GET/POST | `/places/{id}/comments` | A place's own comments: every OpenStreetMap place (Shahin, 2026-12-13, backend#148) and every custom spot on Spotlight (Two worlds, 2026-12-13), the same sheet as a stop's (`CommentTarget.Spot`, `StopCommentsRoute`): main comments most liked first, replies through `/comments/{id}/replies`; `@username` of my friends become `mentions`. 404 for a trip spot or a spot off Spotlight, so the comments buttons (on the card's photo next to the flame, and in the details sheet) show only while `hasSpotComments` (an OSM place or a custom spot on Spotlight). A push about them (`tripinly://places/{id}/comments`) opens the spot map with the sheet |
| GET | `/places/{id}/trips?cursor=&limit=&tripId=` | "In N trips" (spot map) / "In N other trips" (trip map, `tripId` = the trip on screen, left out): my trips (owned or joined, private too) and others' public trips, no blocks, most liked first (2026-12-08, backend#143) (`SpotTripsViewModel`, a sheet over the map) |
| GET | `/me/spots`, `/users/{username}/spots` | The profile's Spots segment, one list in the server's order, no sections and no note (Two worlds, 2026-12-13): mine every spot on Spotlight or out of it (trip spots stay in their trips, `/me/spots` drops private ones), with `mySpot`; theirs only spots on Spotlight. Each row says its state: Hot spot, Approved, New on Spotlight (days left for mine), Out of Spotlight, Hidden. Every row has `madeAt`, `tripTitle`, `moreTrips` and `isHot` |
| GET | `/me/spots/in-view?bbox=` | "My spots" on the trip map's filter (2026-12-04): every spot of mine in `bbox` (`minLng,minLat,maxLng,maxLat`), private too, most flames first, at most `mapMaxPins`, not cached by the server → `{ places }` (`SpotRepository.myPinsIn`). "My spots" is a filter like a kind (2026-12-05): picked, only these show (plus other days' stops that are mine); the app keeps the answers in memory for the session (`cachedMyPinsIn`, shown first, a view answered within `placesRefresh` not asked again, a changed spot dropped, cleared at sign-out); only I see them |
| POST | `/appeals`, `/auth/appeal`, `/auth/appeal/delete-account` | Appeal a hidden spot, photo, trip or stop (`targetType` `place`, `photo`, `trip`, `marker`); a suspended account's appeal and deletion with its `appealToken` (403 `ACCOUNT_SUSPENDED` at sign-in carries it). A suspended account that deletes itself can't sign up again with the same Google or Apple account for `SUSPENDED_SIGN_IN_HOLD_DAYS` (403 `SUSPENDED_ACCOUNT_DELETED`, the server's message) |

`GET /places/{id}` adds `isNew` (new on the map: the flame badge on its pin), `description`, `isMine` and `mySpot` (my own spot, made on the map; a place from a search address is never a spot, so it has no `mySpot`, no `spotMadeById` and isn't in Spots, 2026-12-07: state, days left, what I can do, `tripTitle` and `myTripCount`: my trips with a stop of mine on it, for Delete spot's dialog, 2026-12-04); markers add `spotOnMap` and `spotHidden`, and (2026-12-05, for truthful delete dialogs) `spotMadeById` (who made the stop's custom spot) and `spotPhotoCount` (the spot's own photos, which stay when a stop goes), and `spotPrivate` (2026-12-13, only to the maker: a trip spot never put on Spotlight, which goes with its last stop and the deleter's photos of it; optional in the app's copy of the spec); trip summaries add `hasMySpots` (a stop at a spot I made that is in my Spots, not a trip spot: Delete trip says those spots stay); app-config adds `spotPromotedDays` (the Spots note's number); `GET /me` adds `spotShareWaitDays` and `welcomeBack`; app-config adds `spotDescriptionMaxChars`, `appealMaxChars`, `reportNoteMaxChars` and the report reasons' `targets` (the report sheet lists only the reasons for its target, `ReportSheet(target)`).

Two worlds, phase 3 (2026-12-13, backend#147): `mySpot.state` adds `approved` (replaces `public`: the details say "Approved") and `out` (out of Spotlight for good, `outReason` `faded` or `votes`, no Put on Spotlight); `mySpot.canDelete` and `canLeave` pick Delete spot or Leave this spot; `GET /places/{id}` adds `realQuestion` (`{ canVote, myVote }`), `commentCount` and `canAddPhotos` (false: the public album has no Add). Comments carry `placeId` (a spot's comment) beside `markerId`.

Spot cards as the canvas (2026-12-13, backend#148): `GET /places/{id}` adds `hot`, true for a custom spot on Spotlight that is hot now, so its card says "Hot spot" for everyone (the client copy of the spec keeps it optional).

A spot whose maker deleted it (2026-11-30, backend#108): other people's stops move to one copy with no maker; `GET /places/{id}` says `spotDeleted: true` (optional in the app's copy of the spec, read as false when missing), the details show the deleted line and no Report spot, and since `mySpot` is null there is no Edit spot or Public. How the app uses them (phases 2 and 3): a spot notice's picture is `spot.coverThumbUrl` (2026-11-30); Retry (`POST /places/{id}/retrial`, `mySpot.canRetrial`, notification `spot.canRetrial`, 409 `RETRIAL_USED`) is gone since 2026-12-04 (backend#130): a spot is on the map for its first `APP_SPOT_TRIAL_DAYS` whatever its flames, as new; after them it is hot or `public` (`mySpot.state`; was `off` with `offReason`, both gone 2026-12-04): still on the map, ranked by its flames, "Public · On the map, spots with more flames show first"; the notice `spot_days_over` replaced `spot_left_map`; `mySpot.state hidden` with `hiddenReason` (a report reason key, named from app-config `reportReasons`) and `appealStatus` shows "Hidden after reports for “…”" with Appeal (none), a greyed Appealed (`open`) or nothing (`upheld`); `spotHidden` on a marker is the small mark after my stop's name. `POST /appeals` comes from the appeal screen (`Route.Appeal`); 409 `ALREADY_APPEALED` counts as sent, and the server sends no event for an appeal, so the app reloads the spot itself. At sign-in, 403 `ACCOUNT_SUSPENDED` with `details.appealToken` opens the suspended screen (`appealStatus` none\|open\|upheld, `about`, `username`); without a token (a refresh) it says the account is suspended. `/auth/appeal` and `/auth/appeal/delete-account` answer 401 `APPEAL_TOKEN_INVALID` after the hour: back to sign-in. `welcomeBack` shows "Welcome back" once (the saved account drops it).

### Routing
| Method | Path | Notes |
|---|---|---|
| GET | `/routes?from=lat,lng&to=lat,lng&mode=walking\|cycling\|driving\|transit&categories=&excludeTripId=&fromPlaceId=&toPlaceId=&departAt=&arriveBy=` | Route line + places along the way, leaving out the trip's places and the places at the ends by id (`fromPlaceId`, `toPlaceId`: only for a place end, not where I am, an address or a stop; backend#75, 2026-11-13) |
| GET | `/days/{id}/route?mode=&categories=&departAt=` | Route through the day's markers in order + places along the way; both routes return `alongTheWayCounts: [{category, count}]` (every kind along the line, most first, required; backend#83) and `categories` limits `alongTheWay` to those kinds |
| | *Public transport* (`mode=transit`, backend#80, 2026-11-15) | `departAt` or (A→B only) `arriveBy`, ISO 8601, default now; the app sends the open trip day (when ahead) at the clock's time now, or the time picked with "Leave at". `route.departure/arrival/transfers/typicalTimes`; per leg `departure`, `arrival`, `transfers` and `steps[]`: walks and rides (`kind` walk\|ride, `vehicle` tram\|subway\|bus\|train\|ferry\|cable_car\|other or null on foot, `line { name, color, textColor }` as #RRGGBB or null, `headsign`, `from`/`to { name (null at the route's own ends), lat, lng, time }`, `stops`, `distanceMeters`, `durationSeconds`, `polyline`). 422 `TRANSIT_NO_COVERAGE` (ends not in one covered city) and `TRANSIT_NO_CONNECTION` (none at that time) show as notes in the route card, never a banner. The day route's legs each leave when the one before arrives |

Response shapes and behaviour: see `05-maps-places-routing.md`.

### Sharing
| Method | Path | Notes |
|---|---|---|
| GET | `/share/trips/{id}` | Share URL + preview data (respects visibility) |
| GET | `/share/markers/{id}` | |

### Notifications
| Method | Path | Notes |
|---|---|---|
| GET | `/notifications` | The notification center, paginated, newest first → `{ items, nextCursor, unreadCount, unseenCount }`. The app reads each entry's server-rendered `title`, `body`, `deepLink`, `actor`, `actors` (up to 3 people of a group, latest first; backend#72), `read`, `createdAt` and ignores `type`, so new kinds never break it (`NotificationCenterPageDto`, hand-written). `trustStar` (`earned`\|`paused`\|`back` on my own trust star notice, else null; 2026-12-13) puts a star circle in place of the row's face: gold for earned and back, quiet for paused. Grouped entries (comments per stop, replies, changes per stop, likes and flames per item, saves, follows) come back on top with the same id until read. `unseenCount` (unread entries newer than the last open of the center) > 0 lights the red dots on the Profile tab and the bell (2026-11-07) |
| POST | `/notifications/seen` | The center is on screen: everything in it counts as seen → 204 (2026-11-07) |
| DELETE | `/notifications/{id}` | Swiped away in the center: only the entry goes, never what it is about (the comment, the like); someone else's or an unknown id is a 204 too (backend#73) |
| DELETE | `/notifications` | "Clear all" in the center → 204 (backend#73) |
| POST | `/notifications/read` | Body: IDs, `markerId` (everything about one stop: clears its "new" mark; with `kind` `comments` only the news about its comments, `other` the rest) or `all` |
| GET | `/trips/{id}/new-activity` | `{ markerIds, commentMarkerIds, photoMarkerIds, hotMarkerIds, otherMarkerIds }`: the trip's stops with unread notifications for me other than flames, drawn as "new" marks, and the stops per kind of news (`newsKind` on each notification: `comments`, `photos`, `hot`, `other`; backend#76, 2026-11-13). `POST /notifications/read { markerId, kind }` takes the same kinds |
| GET/PATCH | `/me/notification-settings` | Per-type push on/off: `commentOnMarker`, `addedToTrip`, `tripChangedByCollaborator`, `likesGrouped` (likes, saves and hot-spot milestones), `joinRequested`, `newFollowers` (follows and new friends); PATCH sends only the one that changed |

### Moderation
| Method | Path | Notes |
|---|---|---|
| POST | `/reports` | Target type (`user`, `trip`, `marker`, `photo`, `comment`, `place_image`, `place` for a custom spot), ID, reason (incl. `copyright`), details |
| GET | `/admin/reports` | Admin only, filter by status |
| PATCH | `/admin/reports/{id}` | Dismiss, hide content, suspend user |

### Ops
| Method | Path | Notes |
|---|---|---|
| GET | `/app-config` | Settings that tune the app, no auth, read once per launch: `{ placesRefreshSeconds, photoMaxEdgePx, photoJpegQuality, photoParallelUploads, pinLargeMinProminence, pinMediumMinProminence, mapMaxPins, photoPinMinProminence, mapMaxPhotoPins, pinDotBelowZoom, pinGrowAllFromZoom, osmPinsEnabled, transitAreas, placeKinds, explorePeriods, reportReasons }` (how old a kept map square may get before it's reloaded in the background, default 300; the long edge a photo is shrunk to before upload, default 2560; its JPEG quality, default 85; uploads at a time, default 2; backend#29; the prominence from which a place pin is drawn large, default 95, or medium, default 60; most place pins on the map at once, default 150; backend#36; a pin shows its place's photo from prominence 90 or 3 likes, at most 100 photo pins at once (default raised 2026-10-18); backend#45). `transitAreas` (`[{ id, name, south, west, north, east }]`, backend#80): the cities with public transport routes; empty while the server has them switched off, so the tram is dimmed everywhere. `osmPinsEnabled` (backend#97, `OSM_PINS_ENABLED`, default true): off, the server leaves OpenStreetMap places out of map squares, search (no addresses), along the way, Around, Nearby and Popular, so the app hides the OSM credit on the map (until a route shows), under the search results and in Nearby. Values change on the server's env vars without an app update; feature flags come here after v1 (backend #27). **Lists (backend#100, 2026-11-23):** `placeKinds [{ key, label, icon, forSpots, forFilters }]` (every place kind in display order; `forSpots` on the new spot card, `forFilters` as filter chips), `explorePeriods [{ key, label, icon, isDefault }]` (week, month default, year, all; Near me is the app's toggle on top), `reportReasons [{ key, label }]`, labels in the `Accept-Language` language. `icon` is an ID in the app's icon table (`core:designsystem` `AppIcons.kt`, never reused, unknown = Spot 1). The app saves the config per language and reads it again when the language changed (`AppConfigRepository.refreshIfLanguageChanged`, from `App`). Place and stop `category` and report `reason` are plain strings in the spec: a key the app doesn't know shows as Spot, never fails decoding (`spotTrialDays` went with the Retry dialog, 2026-12-04). |
| GET | `/health` | Liveness (no auth) |
| GET | `/health/ready` | DB + Redis reachable |
| GET | `/.well-known/assetlinks.json`, `/.well-known/apple-app-site-association` | Android App Links / iOS Universal Links for invite and share URLs (served on the app-link domain) |

## Key response shapes

Field names the client relies on (full schemas in OpenAPI):

- **Trip** (`GET /trips/{id}`): `id`, `title`, `startDate`, `endDate`, `destination` (`{ name, location }` or null), `visibility`, `owner` (user summary), `myRole` (`owner`\|`editor`\|`viewer`), `members[]`, `likeCount`, `likedByMe`, `saveCount`, `savedByMe`, `myJoinRequest` (`pending`\|`declined`\|null), `pendingJoinRequestCount` (owner only, else 0), `days[]` → `{ id, position, date, markers[] }`.
- **Marker**: `id`, `dayId`, `placeId`, `name`, `category` (its place's kind, so the stop's card and the public transport steps show its icon at once; backend#82, 2026-11-16. The app's copy of the spec keeps it optional so a server without it still parses; kept in Room as `MarkerEntity.category`), `location`, `time` (`HH:mm` or null), `position`, `coverPhotoId` (the image the pin shows, cache key: the picked cover, else the place's image, a photo or Commons image id; in live `marker.*` events only a picked cover, so the app keeps the image it has), `coverThumbUrl`, `photoCount`, `hotCount`, `hotByMe` (the stop's place: the same on every stop at it), `showsHot` (the flame shows with its count, 0 too: false only for a custom spot that is hidden or only in private trips) and `canMarkHot` (`showsHot` and not my own spot: the flame is a button; my own spot's shows greyed or as a plain count; Shahin 2026-11-30), `commentCount`, `createdBy` (user summary or null).
- **Photo**: `id`, `markerId`, `status` (`processing`\|`ready`\|`failed`), `thumbUrl`, `displayUrl` (signed, expire after ~1 h), `width`, `height`, `thumbCrop` (where the square thumb was cut along the long side, 0 left or top, 0.5 middle, 1 right or bottom; null = middle; the viewer lines the photo up with its tile by it; 2026-12-07), `position`, `likeCount`, `likedByMe`, `uploader`, `source` (`user`, or `commons` for a place's Commons image), `credit` (Commons only; shown in the viewer with `CommonsCredit`).
- **User summary** (the one person shape everywhere; the app's `UserSummary`): `id`, `username`, `displayName`, `avatarPhotoId` and `avatarThumbUrl` (the profile photo, 256 px square, cached by its id; both null shows the first-letter avatar), `trusted` (the trust star, Two worlds phase 4, 2026-12-13; `PersonDto` too). `GET /me` carries the same two fields
- **Place detail** (`GET /places/{id}`, 2026-11-23, backend#101) also has `address` (OSM street and city, or null) and `tripCount` (the same trips as `/places/{id}/trips`; a trip map sends `?tripId=` so its own trip is left out and its rows say "In N other trips", the spot map sends none and says "In N trips"; `inMyTrips` removed 2026-12-08, backend#143); the app builds the spot map's own pin from the detail (`PlaceDetails.pin`) and its flame from `hotByMe`.
- Places and search results carry `hotCount` and (in-view, nearby, detail) `hotByMe` instead of likes, and `showsHot`/`canMarkHot` as markers do (backend#111, 2026-11-30); `isTripinly` means a hot spot (backend#59).
- Place items (in-view, tiles, nearby, Around, along the way, Spots) carry `isMine` (backend#142, 2026-12-08): a custom spot I made, only for me. The app's spec copy keeps it optional; `MapPlace.isMine` drew my own look (story log #298) until 2026-12-09 (#324): pins no longer use it, the field stays.
- **Place** (in-view/search/along-the-way): see `05-maps-places-routing.md`. Every Place shape (tiles, nearby, detail) has `coverImageId`, `coverSource` (`trip`\|`commons`\|null) and `coverThumbUrl`; `coverPhotoId` is set only for a Tripinly photo (`coverSource: trip`, a place photo or a public trip photo). The cover is the most liked photo that 3 people other than its uploader liked, else a Commons image (backend#45); it's also the pin's photo. Cache a cover by `coverImageId`.
- **Brand** (backend#89, 2026-11-20): every Place shape (tiles, search, nearby, around, along-the-way, detail) may carry `brand` `{ id, name, logoUrl }` (null without a brand). `logoUrl` is a path on the API (`/v1/brands/{id}/logo/{hash}`, public, an immutable 96 px WebP), null when the brand has no logo or logos don't show; the app makes it a full URL (`ApiConfig.urlOf`). People can't tie their own spots to a brand (2026-11-23): the app no longer calls `GET /brands` or sends `brandId` (the server ignores it).
- **Place detail** (`GET /places/{id}`): adds `tags` (`openingHours`, `website`, …) and `images[]` → `{ id, source (trip|commons), thumbUrl, displayUrl, width, height, thumbCrop, credit, uploader }`. The first image is the cover. `credit` is null for trip photos; for Commons it's `{ author, title, license, licenseUrl, sourceUrl }` and must show under the image (`CommonsCredit`). `uploader` (a user summary or null) is who uploaded a trip photo, shown as "Photo by @name" after the OSM credit; null for Commons and across a block (backend#77). `photoThumbUrls` is deprecated (backend#38). `addedBy` (a user summary or null) credits a custom spot's creator as "Added by @name" on the place card; the server sets it only while one of the creator's public trips has the spot and never across a block, and it's null for OSM places (backend#58).
- **Me**: profile fields, `onboarding` state, `defaultTripVisibility`, `locale`, `entitlements[]` (e.g. `routes`: route lines, A→B and places along the way; 403 `PREMIUM_REQUIRED` without it). `proExpiresAt` (date-time or null, backend#96): when those entitlements end; null for lifetime, a grant without an end, or no Pro. The app turns Pro off by itself at that time (`ProRepository.isPro`). A purchase reaches the server through RevenueCat's webhook (`POST /billing/revenuecat/webhook`, backend#54; the app never calls it); right after buying or restoring, the app calls `POST /me/pro/sync` once (backend#96: the server reads RevenueCat now and answers `{ entitlements, proExpiresAt }`, 503 `SERVICE_UNAVAILABLE` when it can't; 10 a minute), never polls. Every later change arrives as `pro.changed` (see `04-realtime-and-push.md`). Any `403 PREMIUM_REQUIRED` ends Pro in the app at once without another call (`SessionEvents.proEnded`); the paywall opens only when that refusal answered a tap on a Pro feature, otherwise its message shows as the red banner (2026-11-21).

## Stable error codes (starter set)

`UNAUTHENTICATED`, `TOKEN_EXPIRED`, `REFRESH_TOKEN_REUSED`, `ONBOARDING_INCOMPLETE`, `CONSENT_REQUIRED`, `AGE_REQUIREMENT_NOT_MET`, `USERNAME_TAKEN`, `USERNAME_INVALID`, `VALIDATION_FAILED`, `ID_CONFLICT`, `NOT_FOUND`, `FORBIDDEN`, `TRIP_NOT_COPYABLE` (marker copy), `JOIN_REQUEST_DECLINED`, `USER_BLOCKED`, `INVITE_EXPIRED`, `PHOTO_LIMIT_REACHED`, `UPLOAD_TOO_LARGE`, `UNSUPPORTED_MEDIA_TYPE`, `PREMIUM_REQUIRED`, `RATE_LIMITED`, `ACCOUNT_SUSPENDED`, `REAUTH_REQUIRED`, `REAUTH_FAILED`, `ROUTING_UNAVAILABLE`, `BBOX_TOO_LARGE`, `APP_UPDATE_REQUIRED` (410, 2026-12-03: the endpoint is gone for this build; the HTTP client sets `SessionEvents.updateRequired` and the app shows its update screen with a store button, none on iOS until the App Store page exists).

Add new codes here when you introduce them.

**Hidden after reports, for the owner only (2026-12-13, backend#150 and #151).** Photos (trip album, public album, `GET /me/photos`), trips (`GET /trips/{id}`, my trips, my profile's trips) and markers carry `hidden: { reason, appealStatus }` (`HiddenInfoDto`) only for their owner (a marker for whoever added it), null otherwise; the app reads it as it comes (`HiddenInfo`) and never works it out itself: a crossed-out eye on the item, Appeal (none), a greyed or checked Appealed (`open`), nothing (`upheld`). Appeals use `POST /appeals` with `targetType` `photo`, `trip` or `marker`; 409 `ALREADY_APPEALED` counts as sent. The notification center's `content_hidden` rows carry `hiddenItem` (`photo`, `trip`, `stop`; null on every other row): the row shows a crossed-out eye instead of a face. Their links: a photo `tripinly://me/photos/{id}` (opens my Photos on that photo), a trip `tripinly://trips/{id}`, a stop `tripinly://markers/{id}`. A paused trust star notice links to the reported item the same way.
