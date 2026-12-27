# Pindover Client — Open Questions

Ask the user before building anything that depends on these. When answered, move the answer into the right knowledge file, add it to `08-decision-log.md`, and delete it here.

## Blocking

1. **App-link domain:** production runs at `https://api.pindover.com/v1` (release builds use it); invite and share links still use `pindover://app` until App Links / Universal Links are set up on pindover.com. *Blocks:* App Links / Universal Links.
2. **Keys and accounts:** Google Maps API keys (Android + iOS, restricted to the app IDs), Firebase project and config files, Google OAuth client IDs, Apple Developer account (Sign in with Apple, push). None exist yet; ask for each one in the stage that needs it. Never commit secrets that aren't meant to be in the app.
3. **iOS map SDK:** the iOS map is MapKit today while the decision is Google Maps on both platforms. Adding the Google Maps iOS SDK (SPM) needs an iOS Maps key. *Blocks:* the map stage on iOS.

## Has a working default

4. **Paywall prices:** set by Shahin in RevenueCat and the stores; the app shows the store's prices. Placement is decided (2026-10-20: Route taps and Settings).
