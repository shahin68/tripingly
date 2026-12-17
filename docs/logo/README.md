# The logo

Pinigle's logo (2026-12-17): two map pins whose tips point to one spot, the back one see-through, with a thin glassy edge and a blurred mint glow behind them (the "light shift"). Shahin designed it on the "Pinigle two pins" canvas (https://claude.ai/artifact/3UQFAJW5a3685PuTGqreD4); its design code is `design-code.json`.

## One source

`logo.svg` is the only drawing of the logo. `node docs/logo/build-logo.mjs` (run from the repo root; it needs Node and Playwright with Chromium) makes every icon from it:

| Where | File it writes |
|---|---|
| Android launcher, every mask shape | `androidApp/.../drawable-v24/ic_launcher_foreground.xml` (the pins with their glassy edge) over `mipmap-*/ic_launcher_background.png` (white with the glow, a picture because vector drawables can't blur) |
| Android 13+ themed icons | `drawable/ic_launcher_monochrome.xml` (the pins; the system colours them) |
| Android before 8.0 | `mipmap-*/ic_launcher.png`, `ic_launcher_round.png` |
| Android push (status bar and notification) | `drawable/ic_notification.xml` (the pins in white; Android tints them) |
| Android launch screen | the launcher icon, nothing of its own |
| iPhone home screen | `iosApp/iosApp/AppIcon.icon` (Icon Composer file: white fill, black when dark; the glow as a picture layer `glow.png`; each pin its own Liquid Glass piece, ivy, white when dark) |
| iPhone launch screen | `Assets.xcassets/LaunchLogo.imageset` (the icon in a 160 pt circle, like Android's splash) on `LaunchBackground.colorset` |
| iPhone push | the app icon, nothing of its own |
| In the app (sign-in, the Pro row in Settings) | `core:designsystem` `TripinlyLogo` (an `ImageVector` of the pins, tinted by the theme) |

Never edit those files by hand, and never draw the logo anywhere else: change `logo.svg` (and the colours at the top of the script) and run the script again.

## The file's form

- **The 100 × 100 box is the whole icon**, as on the canvas (`MARK_SCALE = 1`). The pins stay inside Android's safe circle.
- **Mark paths:** only `<path>` elements, filled (`fill="#000"`), in order back to front. `opacity` makes a pin see-through (the back pin, 0.55). `GLASS_PIECES` in the script says which paths make each iPhone glass piece.
- **Glow paths:** `data-role="glow"` paths are the light-shift copies. They're drawn blurred (`GLOW_BLUR`) in the glow colours (`GLOW`, `GLOW_ANGLE`) behind the pins, only in full-colour icons, never in themed, tinted or push icons.
- **The glassy edge** (`EDGE`) is added by the script: a thin white line, bright top-left and fading down.
- To change the logo, change it on the canvas, take its design code and remake `logo.svg` from it (the pin shape and positions as the canvas' `pinPath` and `art()` draw them).

## Still to check

- **Icon Composer:** the script writes `AppIcon.icon` by hand in the format Icon Composer saves (Apple doesn't publish it). Open it once in Icon Composer (Xcode 26, on a Mac) to check the glass and every appearance (Default, Dark, Tinted, Clear); save it there, then copy any setting worth keeping into the script.
- **Every look before it ships:** Android in all four shapes and themed (light and dark), iPhone Default, Dark, Tinted and Clear, the push icon in the status bar, sign-in and Settings in light and dark.
