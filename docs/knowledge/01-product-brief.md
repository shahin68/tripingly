# Tripinly — Product Brief

(Shared with the backend agent. You work on the **client**.)

Tripinly is a social travel-planning app. People plan trips day by day as markers on a map, attach photos and comments to places, travel together with friends, and discover popular places through what other travellers liked.

- **Clients:** Kotlin Multiplatform apps for iOS and Android, already partly built (Google Maps, Home with My Trips, Social, trip creation). The client draws the map with the **Google Maps SDK** (Google POI icons hidden); **all places, search results and routes come from the backend**, which uses OpenStreetMap data, Photon and openrouteservice. See `05-maps-places-routing.md`.
- **Scale:** small project to start. Design for correctness and simplicity; avoid premature distribution.
- **Region:** EU first. GDPR applies. Content is localized.
- **Design reference:** the "Wayspot App v3" prototype. It shows the screens but is **not** authoritative where this brief differs (copying trips, multiple photos per marker).

## Screens and what the backend must support

| Screen | Backend needs |
|---|---|
| Sign-in | Google / Apple sign-in, token issuing |
| Onboarding | Profile (name, username, birth date), age check (16+), consent capture |
| Your trips | Trips the user owns or collaborates on, including copies they made |
| Trip map | Days, markers (optional time, order), cover photo inside markers, popular spots near the trip, privacy toggle, collaborators, add day, add marker, best route |
| Marker sheet | Photo gallery (scrollable, one cover), likes on marker and photos, comments with likes, share, delete |
| Explore | One list of public trips and spots from others, ranked by popularity, with Kind (All · Worldwide with people too, Trips, Spots), Where and Time filters; like; Save (to My Trips, read-only) |
| Search (was Nearby) | Popular places around the user's current location, from Tripinly's own data ranked by likes |
| Popular spot sheet | Place details, like, add to a trip/day |
| New trip | Name, length/dates, public/private, invite friends |
| Travel together | Owners add their friends (people who follow each other) or share an invite link; anyone else can ask to join |
| Profile / Me | Stats, default privacy for new trips, notifications, activity, delete account |
| Delete account | Explain what is deleted and what survives (copies others made), confirm |

## Core features

1. **Sign up** with Google or Apple. Create a simple profile: display name, unique **username handle** (Instagram-style, searchable), birth date. Users must be **16 or older**.
2. **Consent** to data processing before using the app; consents are versioned.
3. **Trips** with a title, dates, days, and visibility (public by default unless the user's default is private).
4. **Markers** per day: a place on the map with a name, optional time and position in the day's order.
5. **Photos** on markers: several per marker; the user picks **one cover** shown as the thumbnail inside the map pin. Markers without photos show as plain numbered pins. Viewers scroll through all photos.
6. **Comments** on markers.
7. **Likes** on trips, markers, photos and comments.
8. **Public discovery:** public trips appear in Explore; public markers feed place popularity.
9. **Popular spots** on the trip map: unselected markers for the most-liked places in the visible area that aren't already in the trip.
10. **Search (was Nearby):** popular places around the user, based on Tripinly data and likes, topped up with OSM attractions where Tripinly data is thin.
10a. **Map browsing:** as the user pans/zooms, places in view appear: Tripinly places (liked by users) prominently, plus cafés, restaurants, attractions etc. from OpenStreetMap as smaller dots when zoomed in, so the map is never empty.
10b. **Routes and places along the way:** a route between two points or through a day's markers is drawn on the map, with attractions, cafés and restaurants along the way suggested.
10c. **Search:** a search box finds places (ours + OSM POIs) and addresses/cities.
11. **Collaboration:** owners add people to a trip; collaborators can edit markers and photos.
12. **Finding people and following:** by **username search** and **invite links**. People follow each other; two people who follow each other are **friends**, offered first when adding trip members. Profiles show follower and following counts and the person's public trips.
13. **Save and Join (no copies, decided 2026-10-16):** someone else's public trip can be **saved**: it shows in My Trips marked "by @owner", read-only, always the owner's live trip. Or the person **asks to join**: the owner accepts (they become an editor of the same trip and keep access if it turns private) or declines (they can't ask again). A trip has one owner forever; if the owner deletes it, it's gone for savers and joiners too. A single stop or popular spot can still be added to one of my trips.
14. **Best order:** reorders a day's markers by real travel times, free for everyone. **Routes** along streets (day route, A→B, places along the way) are paid (Tripinly Pro).
15. **Sharing:** links to a trip or marker.
16. **Reporting and blocking** of content and users, with admin review (required by App Store and Google Play for user-generated content).
17. **Account deletion** and **data export** (GDPR).

## Real time

Uploads, comments, likes and trip edits by collaborators appear live for everyone viewing the trip.

## Notifications

- **Push (FCM):** comments on your markers, being added to a trip, collaborator changes to your trips, grouped likes (never one push per like).
- **Email:** account matters only — data export ready, account deletion confirmation.

## Out of scope for now

Bookings, flights, hotels, Google Places / any Google data on the backend, public transit routing, direct messages, a web app.
