# Pindover — Real Time, Push and Deep Links (client view)

## Real time (Socket.IO)

- Namespace `/v1/realtime` on the API host. Send the access token in the handshake `auth.token`.
- Transport: **websocket only** (no long-polling).
- On connect you're in your personal room automatically. To get live updates for a trip, emit `trip.subscribe { tripId }` when a trip screen opens and `trip.unsubscribe { tripId }` when it closes. An `error { code }` means you may not view it.
- **Open views (2026-11-07):** a subscribed trip counts as open, and the comments sheet sends `comments.watch { markerId }` when it opens and `comments.unwatch { markerId }` when it closes (`RealtimeClient.watchComments`, counted like trips and sent again after every reconnect). While a user has a stop's comments open on any device the server sends them no pushes about those comments, and while a trip is open no pushes about collaborators' changes to it; the in-app notification and the red dot still come. Signed-out devices get no pushes at all.
- **The one place open on screen is live (Shahin, 2026-12-13: "Just make the spot I open live"):** `SocialRepository.placeChanges(placeId)` sends `place.subscribe { placeId }` while collected and `place.unsubscribe` when stopped (`RealtimeClient.watchPlace`, counted like trips, sent again after every reconnect). It gives `place.changed { placeId, change }` (`flames`, `comments`, `photos` or `spot`), leaving out my own changes, and `All` on every reconnect. Collected only while shown: the open place card and its details (`MapSelection`), the spot map's spot (`SpotMapViewModel`), its comments sheet (spot `commentChanges` = `CommentChange.Reload`, the first page and the open threads load again), and its photos (the card's `MapCardPhotos`, the place Photos sheet while its state is collected). Each reloads what it shows over REST. Spotlight's map of pins is never live. In the background the connection is down; it catches up when the app comes back.
- Every event: `{ event, tripId, actorId, at, data }`. `data` uses the same shapes as the REST API.
- **Events are hints, not the source of truth.** Apply them to local state when you can; after any reconnect, refetch the open trip via REST.
- Dedupe by entity ID (your own actions are echoed back).
- Token expiry: the server disconnects with `TOKEN_EXPIRED` → refresh the token, reconnect, resubscribe.

### Trip room events

| Event | Client action |
|---|---|
| `trip.updated` | Update title/dates/visibility |
| `trip.deleted` | Close the trip screen, remove from lists, show a message |
| `day.created` / `day.deleted` | Update days |
| `marker.created` / `marker.updated` / `marker.deleted` | Update markers; refetch the day route if shown |
| `markers.reordered` | Apply order; refetch the day route if shown |
| `photo.processing` / `photo.ready` / `photo.failed` / `photo.deleted` | Update gallery; show a placeholder while processing. For my photo on a place they come to my user room without a `tripId` (`RealtimeEvent.ToMe`) |
| `marker.cover_changed` | Update the pin thumbnail |
| `comment.hidden` | A stop's comment hidden after reports or back (2026-12-18): saves the stop's `commentCount`, the open comments load again (`CommentChange.Reload(markerId)`), the writer's too |
| `comment.created` / `comment.deleted` | Update the thread and count. `comment.deleted` carries `deletion` (`deleted` \| `removed`: the comment becomes a grey line in place, replies stay; null: gone for good with its replies) and `commentCount` (the stop's count now, saved as is; 2026-12-01) |
| `like.count_changed` | Update the count (keep your own `likedByMe`) |
| `place.hot_changed` | `placeId`, `hotCount`: update every cached stop at that place (keep your own `hotByMe`; skip your own echoes) |
| `member.added` / `member.removed` | Update members; if *you* were removed, close the trip |

### Personal room events

| Event | Client action |
|---|---|
| `notification.created` | Update the badge and Activity list |
| `trips.changed` | Refresh My Trips |
| `follows.changed` | `{ followerId, followeeId, following }`, to both people (backend#34): an open profile it concerns reloads its header (counts, "Follows you", Follow button), skipping my own tap on that profile; open Friends/Following/Followers lists reload |
| `pro.changed` | `{ entitlements, proExpiresAt }`, to me on every device (backend#96): sent once on every (re)connect and whenever a purchase, renewal, cancellation, refund or expiry changes Pro. `DefaultProRepository` puts it on the account (`SessionRepository.updatePro`), so `ProRepository.isPro` follows everywhere; nothing is asked |
| `me.changed` | `{}`, to me on every device (backend#98): my account changed (profile, username, birth date, consents, onboarding finished, avatar adopted or removed), maybe on another device. `AccountSync` asks `GET /me` once, as on every (re)connect, and the saved account and session follow; new terms open the re-consent sheet over the app |
| `account.suspended` | Sign out with a message |

### In the app

- `RealtimeClient` (`core:network`) is our own Socket.IO client over Ktor WebSockets (Engine.IO 4, Socket.IO 5). It connects while the user is signed in and the app is in the foreground (`MainNavigation`), reconnects after 1 s doubling up to 5 s (±50 %), and treats a silence longer than the server's ping interval plus timeout as a dead connection.
- `TOKEN_EXPIRED` (at the handshake or as `error` before the server disconnects) refreshes through the same refresher as the REST client, so the refresh token is never sent twice, then reconnects at once. `ACCOUNT_SUSPENDED` (refusal or `account.suspended`) signs out. Other refusals stop until the app comes back to the foreground.
- A trip is subscribed while `TripRepository.observeTrip` is collected (counted, so two screens on one trip share it), and every subscription is sent again after a reconnect.
- `RealtimeSync` (`core:data`) applies events to the Room cache, never the screens: others' `marker.*` and `markers.reordered` are saved from the payload (a `marker.*` without a cover keeps the image on the device, since the place's image depends on the viewer; a new stop without one loads itself) (if the trip has unsent changes of its own, the trip reloads once they're sent instead); `trip.updated`, `day.*` and `member.*` reload the trip, at most twice per burst; `trip.deleted` drops it; `trips.changed` reloads My Trips; photo events update open galleries, and a ready or deleted photo reloads its stop for the cover and count. Events this user caused are skipped where the app applied the change itself.
- After every reconnect but the first since launch or sign-in: My Trips, the watched trips and galleries with processing photos are reloaded.
- `comment.*` from others change a stop's comment count in Room, and `place.hot_changed` the hot count of every cached stop at that place (the server sends it to each trip with a stop there) (`RealtimeSync`), keeping my own `hotByMe`; an open comments sheet adds and drops comments and updates comment likes live (`SocialRepository.commentChanges`, `likeCounts`). Trip like counts (`likeCounts`) and my own trip likes from any screen (`SocialRepository.myLikes`) update every Explore and profile card showing the trip. Others' `photo` like counts update every open gallery showing the photo (`PhotoRepository`), keeping my own heart. My own comment, like and hot echoes are skipped (the server's answer already counted them; a late echo could be older).
- Not used yet: `notification.created` (stage 9 push).

### What is live, and what isn't (2026-10-18)

- **Live (socket, as it happens):** an open trip's stops, days, members, trip details, trip deletion; photos ready/failed/deleted and covers; comments; My Trips list changes; follows; my own place photos finishing.
- **Live too (2026-11-01):** like and flame counts in an open trip (stops' places, comments, trip photos), every change at once. **Near live:** in-app notifications and their pushes come at once (the same one again within a few seconds is dropped); map places in view refresh every `placesRefreshSeconds` (default 300 s).
- **Not live (loaded when the screen opens, pulled to refresh, or scrolled):** Explore, Search, profiles and Friends lists, search, place details and place pins, likes on place photos and Wikimedia images (no trip room), trip likes on Explore cards. Wikimedia images sync once a day.

## Push (Firebase Cloud Messaging)

**Push rule (Shahin, 2026-11-01, replaces the 2026-10-18 cost rule):** every notification pushes at once, one per like or change; the same one again from the same person within `NOTIFICATION_REPEAT_COOLDOWN_SECONDS` (backend worker, default 5) is dropped, so like, unlike, like pushes once. Unlikes, own likes and single flames never push (a spot's creator gets one push per hot milestone). Live like counts I caused are ignored by the app (my tap already shows them).


- Android: FCM directly. iOS: Firebase Messaging with APNs (APNs key uploaded to Firebase by the user).
- Register the device after sign-in and whenever its Firebase installation ID changes: `PUT /me/devices/{installationId}` with platform, app language and `isInstallationId: true` (push tokens are deprecated by Firebase). On sign-out: `DELETE /me/devices/{installationId}` then `POST /auth/logout`.
- Ask for notification permission as Home first opens (after sign-in and onboarding), before the user taps anything; once per visit to Home, rotation included (Shahin, 2026-10-11).
- Push arrives already localized from the server. Data payload: `{ type, notificationId, deepLink }`.
- Tapping a push opens the `deepLink`. Mark it read via `POST /notifications/read`.
- `join_requested` (someone asks to join the owner's trip) links to `pindover://trips/{id}/members`: the map opens with the members sheet open, with Accept and Decline.
- What pushes (Shahin, 2026-11-01; texts and the full table in the backend's `05-realtime-and-notifications.md`): likes on my trip, photo or comment ("Anna liked your photo"), saves of my trip, follows and new friends, join requests and accepted requests, being added to a trip, comments, collaborators' changes, and a spot I made getting hot (only its creator, at 5, 25, 100, 500, 1000 and 5000 flames). A single flame never pushes. Each Settings switch turns off its whole group; flames and saves are under Likes, follows under New followers.
- **Comment pushes (2026-11-07):** a main comment pushes everyone on the trip and the stop's earlier commenters; a reply only its thread (the main comment's author and its repliers); a mention only the person mentioned (`comment_reply`, `comment_mention`, both under the Comments switch). Everyone on the trip still gets the red dot.
- **Notification center (2026-11-07):** `feature:notifications` (`NotificationCenterRoute`), its own screen (`Route.Notifications`, back to where it opened), opened with the bell at the end of my profile card (`ProfileRoute(onOpenNotifications = …)`) and by `pindover://notifications`. Every notification shows there, newest first, with the actor's avatar, or for a group up to three overlapping (`AvatarStack`), `timeAgo` dates and a dot while unread; a tap opens its `deepLink` like a tapped push (`DeepLinks.open`, which marks it read). `notification.created` (`RealtimeEvent.NotificationCreated`) puts the entry on top live, replacing the one with the same id: the server groups at write time and a group keeps growing until it is tapped (read). A row pulled to the start past 40 % of its width (or flung) and let go is deleted (Compose's `SwipeToDismissBox` with `onDismiss`, so never while the finger is down; `DELETE /notifications/{id}`; red only while pulled; also a screen-reader action). No block or remove follower in the center: that lives on profiles (Shahin 2026-11-08: the standard swipe API, no custom swipe layout, no ⋮ menu); the top bar's Clear all empties it (`DELETE /notifications`, asks first). Neither touches what the entry is about. `NotificationCenterRepository.hasUnseen` (from `unseenCount` at start and after every reconnect, true on each arrival, and the count each `notifications.changed` carries) draws a red dot on the Profile tab and the bell; the screen being open sends `POST /notifications/seen`. `pindover://me/followers` opens my Followers in the Profile tab.
- **Seen in one place, seen everywhere (2026-11-07, backend#73):** whenever notifications are read (a tap in the center, a stop or its comments opened on the map, a push), removed, cleared or seen, the server sends `notifications.changed` (`RealtimeEvent.NotificationsChanged`: `change`, `ids`, `tripIds`, `unseenCount`) to all my devices. The center marks or drops those rows (`NotificationCenterRepository.changes`), the bell follows `unseenCount` (it stays lit while other unseen ones wait), and an open trip map whose id is in `tripIds` reloads its stop and day-tab marks from `GET /trips/{id}/new-activity` (`NewActivityRepository.marksChanged`, `MapNewActivity`). A push about a stop's comments opens them, so it leaves no mark.
- **New-activity marks:** pins of stops with notifications I haven't seen carry a red dot (`MapColors.NewActivity`, 16 dp in a white ring; `TripMarkerIcon(isNew)`, iOS `drawTripPin`/`drawCoverPin`), and their day tab a 10 dp red dot on the tab's top end corner. They load with `GET /trips/{id}/new-activity` when the map opens, come live with `notification.created` events that carry a `markerId` (`RealtimeEvent.NewActivity`), and clear per kind (`NewsKind`, `StopNews`, `NewActivityRepository`, `MapNewActivity`; Shahin 2026-11-13): news about the stop's comments when its comments open (`POST /notifications/read { markerId, kind: "comments" }`) and about its photos (added or liked) when its photos open (`kind: "photos"`), each with a `NewIndicator` on its button on the card and the details (`JoinedButton(isNew)`, `StopCardState.news`) until then; the rest when the stop card opens (`kind: "other"`). Flames (`hot`) mark the pin and day tab like any news (Shahin, 2026-11-13, later) but no button, and leave the pin once the flame shows in the expanded card or the details, which reads them (`StopCard.HotSeen`, `kind: "hot"`; the slim card keeps the mark). No automatic flame pop: the burst plays only on my own tap (Shahin, 2026-11-13). The pin's mark goes once every kind is seen (the client reads all four lists of `new-activity`, so `markerIds` without flames isn't used for pins); news arriving while its view is open is read at once. The stop a push opened the map on is marked even though opening the push read that notification.

### In the app

- Android: Firebase starts by itself from `androidApp/google-services.json`, which stays out of the repo. Without it there's no push.
- iOS starts it from `local.properties`: `firebase.projectId`, `firebase.senderId`, `firebase.ios.appId` and `firebase.ios.apiKey` (`GOOGLE_APP_ID` and `API_KEY` from `GoogleService-Info.plist`, which stays out of the repo too). It also needs a paid Apple Developer account, the APNs key uploaded to Firebase and the Push Notifications capability on the app; without them the app runs, only without push.
- `PushRegistration` registers the device when the signed-in app starts and when Firebase gives a new installation ID, but asks the server only when the account, ID or language changed since the last registration. What the device was registered with before (an older build's push token too) is removed after the new registration, else every push would come twice. Firebase gives the ID only through its callback (`onRegistered`, iOS `didReceiveRegistration`), switched on by a flag in the manifest (`firebase_messaging_installation_id_enabled`) and `Info.plist` (`FirebaseMessagingInstallationIdEnabled`). Sign-out unregisters before `POST /auth/logout`.
- The permission (Android 13+, and iOS) is asked as Home opens. Pushes that arrive while the app is open are shown too: on Android by the app, in the push's channel and tag like the system does for the others; on iOS as a banner.
- **Channels and grouping (Shahin, 2026-11-19).** Android has one channel per Settings switch (`NotificationType.channelId`: `comments`, `likes`, `trip_changes`, `added_to_trips`, `join_requests`, `followers`, named like the switches) under one channel group "Activity" (`AndroidNotificationChannels`); the first builds' `updates` channel is deleted and the manifest default is `trip_changes`. The backend names each push's channel (`android.notification.channelId`, iOS `thread-id`) and a tag (`tag`, `apns-collapse-id`), so the phone stacks pushes per kind and a newer push of a grouped row replaces the older one; the app adds no summary of its own (the system bundles). Apps can't turn a channel on, so the two switches stay apart: the app's switch decides whether the server pushes, the phone's channel whether it shows. When a channel (or the whole app) is off in the phone, its row in Settings shows off with "Off in phone settings, tap to change" and a tap opens that channel's page (`SystemNotificationChannels`, read again on every resume). iOS has no channels: it asks with `providesAppNotificationSettings`, so its notification page for Pindover links to the app's Settings (`openSettingsFor` → `pindover://settings`).
- A tap opens the `deepLink` (see Deep links; `pindover://notifications` just opens the app until there's an Activity screen) and marks the notification read. The same trip already on top opens again on what the push is about.

## Deep links

| Link | Opens |
|---|---|
| `pindover://trips/{id}` | Trip screen |
| `pindover://trips/{id}/members` | Trip screen with the Members sheet open (join requests) |
| `pindover://markers/{id}` | Trip screen on the stop's day, the camera on the stop (zoom 16), its card closed so its "new" mark shows; a stop that is gone opens the trip as usual |
| `pindover://markers/{id}/comments` | The same, with the stop's comments sheet open (comments, replies, mentions, comment likes; 2026-11-07) |
| `pindover://me/followers` | Several new followers: from the center, my Followers segment; a push just opens the app for now (2026-11-07) |
| `pindover://me/star` | My trusted star was earned or is back (also a pause on the account itself): the star screen (`Route.TrustStar`, Shahin 2026-12-13) |
| `pindover://users/{username}` | That person's profile (follows, new friends) |
| `pindover://places/{id}` | The spot map of that spot (flame milestones on a spot I made; 2026-11-23) |
| `pindover://settings` | Settings (iOS's "Pindover notification settings" link; 2026-11-19) |
| `https://<APP_LINK_BASE_URL>/invite/{token}` | Invite preview → accept (sign in first if needed) |
| `https://<APP_LINK_BASE_URL>/trips/{id}` and `/markers/{id}` | Shared links (same as above) |

Use Android App Links and iOS Universal Links for the https links (the domain config files are set up on the backend side; ask the user for the domain).
