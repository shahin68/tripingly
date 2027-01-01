---
name: release-checklist
description: Use before producing any TestFlight, App Store, internal testing or Google Play build of Pindover — verifies store requirements, privacy, configuration, attribution and build settings.
---

# Release checklist

Go through every item; report which pass, which fail, and what the user must do (store console tasks are theirs).

## Configuration

- [ ] Production base URL, debug menus off, and no HTTP logging (it only runs in debuggable builds; check the release build is not debuggable).
- [ ] Google Maps API keys restricted to the app (Android package + SHA-1; iOS bundle ID) and not the same as the debug keys.
- [ ] Firebase production config files (Android: `androidApp/google-services.json` is there, the build log has no "google-services.json is missing"); APNs key uploaded (user).
- [ ] Version name/code and build number bumped.
- [ ] Android: the app targets API 37 (since 2027-01-01, before Google Play asks for it in August 2027): click through the release build on an Android 17 phone or emulator too.
- [ ] Android: R8 is on for release builds only (since 2026-12-28; read `docs/knowledge/11-android-release-build.md`) and GitHub builds only debug, so make a release build and click through every screen on a phone: Google sign-in, Explore, maps, photos and camera, a push, the paywall. Release signing config (user holds the keys; replaces the debug key marked with a TODO in `androidApp/build.gradle.kts`).

- [ ] **Evaluate our own Photon and openrouteservice** (Shahin, 2026-12-27): try both self-hosted for Europe, measure RAM, disk, build time and monthly cost, compare with public Photon and the HeiGIT Standard plan (2000 routes a day, shared by staging and production), and bring the numbers to Shahin. Switching is only `PHOTON_BASE_URL` / `ORS_BASE_URL` on the api.
- [ ] **Re-check every paid service, storage and RAM cost** (Shahin, 2026-11-15) with the review doc (https://claude.ai/artifact/MEB4CZ7y68DDbkWENJnUuC): Railway usage per service and Hobby vs Pro, Postgres volume (5 GB on Hobby) and table sizes, Cloudflare R2 storage and operations vs the free tier, MOTIS transit, self-hosted Photon, FCM, Resend, RevenueCat, openrouteservice, Google Maps billing account. Replace the doc's estimates with measured numbers and bring the totals to Shahin.

## Production starts fresh, staging is reset (Shahin, 2026-11-29)

Everything set up so far is staging. Production gets its own database, Redis and R2 bucket and starts empty; nothing people made on staging moves over. Steps and commands in the cookbook ("Production starts empty", section 15).

- [ ] Production Postgres, Redis, R2 bucket and api/worker services, every variable set again (walk Shahin through each key).
- [ ] Migrations run on the empty database (the api's pre-deploy).
- [ ] OSM import for every region on the production worker, with QRank.
- [ ] Wikimedia Commons place-image sync on the production worker (`PLACE_IMAGES_SYNC_ENABLED`).
- [ ] Brand logos downloaded and uploaded again (or the `brands` rows and their R2 files copied).
- [ ] Transit builds for every transit area.
- [ ] Every legal document published again as versioned `legal_documents` rows, at their production URLs.
- [ ] No tester seeds, no dev sign-in, `DEV_ACCOUNTS_PRO` off.
- [ ] Spot limits back from testing values (Shahin set `APP_SPOT_MAP_FIRST_SPOT_WAIT_DAYS=0` on staging api for testing, 2026-11-30, "we will reset this after release"; staging back to 7 too after its reset): production api has `APP_SPOT_MAP_FIRST_SPOT_WAIT_DAYS` 7 and `APP_SPOT_MAP_CAP` 20 (or the variables deleted for the defaults). Also `APP_SPOT_PUSH_COOLDOWN_DAYS` back to 14 on the production worker (Shahin set 1 on staging for testing, 2026-11-30).
- [ ] **Reset staging** after production is up: wipe the user data (accounts, trips and stops, photos, comments, likes and flames, follows, notifications, reports) with its R2 files, and keep the shared data (OSM places, Commons images, brands, transit, legal documents), so staging stays as close to production as possible. A staging-only script, built then, that runs the full account deletion for every account (so nothing is left behind); the tester seeds afterwards.

## Invite links and app links (Shahin, 2026-11-17: built here, once the domain and store accounts exist)

Today `APP_LINK_BASE_URL` (api) is still its default `pindover://app`, so invite links only open for people who already have the app, and chat apps often don't make them tappable. Before release:

- [ ] **Domain** for app links (e.g. `pindover.com`) pointed at the api; `APP_LINK_BASE_URL=https://<domain>` on Railway api (staging and production).
- [ ] **Android App Links**: release signing SHA-256 in `/.well-known/assetlinks.json`, `autoVerify` intent filter for `https://<domain>/invite/…`; verified on a device.
- [ ] **iOS Universal Links**: Apple team ID + bundle ID in `/.well-known/apple-app-site-association`, Associated Domains entitlement `applinks:<domain>`; verified on a device.
- [ ] **Invite landing page** served by the api at `https://<domain>/invite/{token}` for people without the app: trip name, owner and dates from the invite preview, App Store and Google Play buttons, localized; expired or revoked links say so; no private data beyond what the preview shows.
- [ ] **The invite survives the install**: Android passes the token through the Play install referrer and opens the invite on first start; iOS asks after onboarding to tap the link again (or a short code). No paid deep-link service (Branch, AppsFlyer); Firebase Dynamic Links is gone.
- [ ] **Promo for invited people** (optional, Shahin decides): Pro for some days through RevenueCat promotional access on joining by invite, or none. Store offer codes only if he wants them.
- [ ] End to end on both platforms: share a link, open it with the app installed, without the app (page, store, install, join), expired, revoked, already a member, blocked owner.

## Store requirements

- [ ] **Sign in with Apple** available on iOS (required because Google sign-in is offered).
- [ ] **Account deletion** reachable in Settings, works end to end.
- [ ] **Report and block** on users, trips, markers, photos and comments.
- [ ] Terms and privacy policy links in onboarding and Settings.
- [ ] Permission texts (iOS `Info.plist`): location when in use, photo library (only if not using the picker), notifications. Explain why in plain language, localized.
- [ ] App Store privacy "nutrition label" and Google Play "Data safety" answers match what the app does (the user fills them in; give them the list: name, username, birth date, photos, user content, coarse/precise location used for features and not stored, device token, crash data if any).
- [ ] iOS privacy manifest (`iosApp/iosApp/PrivacyInfo.xcprivacy`) lists the same data as the privacy policy and the App Store answers. After the first TestFlight upload, read Apple's email: a missing reason (ITMS-91053) names the function to add. Google Maps' own manifest: check it in Xcode's privacy report (Archive, Generate Privacy Report).
- [ ] Purchases: restore purchases, subscription terms, links to manage subscriptions (all on the paywall).
- [ ] RevenueCat: real Play Store and App Store apps and products (`monthly`, `yearly`, `lifetime`) attached to `pindover_pro` and the default offering; production `revenuecat.androidKey` / `revenuecat.iosKey` (not the Test Store key) in the release build; webhook pointed at production with `REVENUECAT_WEBHOOK_AUTH`; `DEV_ACCOUNTS_PRO` off.

- [ ] Google Play from April 2027: screenshots for foldables (one 1:1 and one 4:3 unfolded, one 10:16 folded, next to two phone ones) and the adaptive quality level for large screens. Check Google's current list, it may have changed.

## Legal and attribution

- [ ] The documentation, legal pages and decision audit stage is done (build order stage 13): handbook written, decision logs complete, Terms, Privacy Policy, Community Guidelines, Imprint and subscription terms published as versioned legal documents and **reviewed by Shahin's lawyer**.

- [ ] "© OpenStreetMap contributors" on map screens with our places/routes, and in Settings → About/Legal; "© openrouteservice.org" with routes.
- [ ] Google Maps logo and legal notices visible (not covered by sheets).
- [ ] Open-source licenses screen.

## Privacy and security

- [ ] No tokens, emails, birth dates, coordinates or signed URLs in logs or crash reports.
- [ ] Tokens only in secure storage; sign-out and deletion wipe local data.
- [ ] Photos have EXIF/GPS removed before upload.
- [ ] Location requested only in context; app works without it.

## Quality

- [ ] Both platforms: sign-in, onboarding, create trip, add marker by search / long press / from map place, upload photos, set cover, route with places along the way, like, comment, save a public trip and ask to join it (owner accepts), invite link, push tap, block, report, delete account.
- [ ] German and Hungarian UI checked for truncation.
- [ ] Tests pass.

## Project cookbook (Shahin, 2026-11-20)

- [ ] One ops cookbook for the whole project (backend and app), written from the runbooks (start with the backend's `docs/deploy/railway-staging.md` section 10): every switch and variable per service with default and range, how to run and schedule each job (OSM import, place photos, brand logos, transit builds, tester seeds, key rotation), where to read logs and what each line means, progress and health checks (SQL, endpoints), troubleshooting tables, and the app side (local setup, debug/release builds, signing, store uploads, Firebase, RevenueCat). A copy goes in the project files; every later change keeps it current.
