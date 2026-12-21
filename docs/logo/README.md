# The logo

The logo is a white map pin with two eyes, a see-through pin behind it, and a TV-style colour shift around them (Shahin, 2026-12-19/20). It was designed on the Logo board canvas (https://claude.ai/artifact/AFT6xhgadUvcxxL82RQSmh), where the eyes can also move (the "Living icon" board).

## Three sources

| File | What it is |
|---|---|
| `logo.svg` | The mark: the back pin (see-through, cut where the front pin covers it) and the front pin with its two eyes as holes. |
| `glow-dark.svg` | The colour shift on black: three blurred copies of the front pin (red, green, blue, blended as light), the front pin covered in black so the eyes show black. |

`node docs/logo/build-logo.mjs` (run from the repo root; it needs Node and Playwright with Chromium) makes everything from them:

| Where | File it writes |
|---|---|
| Android launcher, every mask shape | `drawable-v24/ic_launcher_foreground.xml` (the white pins) over `mipmap-*/ic_launcher_background.png` (black with the shift, a picture because vector drawables can't blur) |
| Android 13+ themed icons | `drawable/ic_launcher_monochrome.xml` (the pins; the system colours them) |
| Android before 8.0 | `mipmap-*/ic_launcher.png`, `ic_launcher_round.png` |
| Android push | `drawable/ic_notification.xml` (the front pin in white) |
| Android splash | `drawable-xxxhdpi/splash_logo.png` on `values/splash.xml` `splash_background` (black in light and dark mode), used by `Theme.Pindover.Starting` |
| iPhone home screen | `iosApp/iosApp/AppIcon.icon` (Icon Composer file: black fill in every look, the shift as a flat picture at the back, then the back pin at its opacity and the front pin, all flat with no glass shine or shadow; Tinted hides the shift) |
| iPhone launch screen | `Assets.xcassets/SplashBlack.imageset` (renamed whenever the picture changes, so iPhones drop their cached old splash) on `LaunchBackground.colorset` (black), named in `Info.plist` `UILaunchScreen` |
| In the app (sign-in, the Pro row in Settings) | `core:designsystem` `PindoverLogo` (an `ImageVector`, tinted by the theme) |

Never edit those files by hand: change the sources (and the colours at the top of the script) and run the script again. The splash pictures have the window colour as their own background, so their edges never show; the splash has no animation.

## Rules for a new logo

- **A mark, no letters or name.** The app may be renamed, and a word is unreadable at push-icon size.
- **One colour, one shape** (the colour shift lives only in the glow files, never in the mark). Android's themed icons, iPhone's tinted and clear looks and the push icon all repaint it in a single colour, so it must still read as a white or grey silhouette. No gradients, shadows or second colours inside the mark.
- **Reads at 24 dp.** The push icon is the mark alone in white at 24 dp; details thinner than about 1 dp there (6 units in the 100 box) disappear.
- **Centred in a 100 × 100 box, within 45 of the centre.** The 100 box is the whole visible icon, so that keeps it inside Android's safe circle (66 of 72 visible dp), so no launcher shape (circle, squircle, rounded square, teardrop) cuts it; the script warns otherwise.
- **Background stays separate.** The mark goes on its background (today black with the colour shift). iOS 26 needs the two as layers for Liquid Glass; Android needs them as foreground and background.
- **No glass.** On the iPhone the layers are flat: glass drew the see-through back pin solid, and overlapping glass pieces show their edges through each other (Shahin, 2026-12-17 and 2026-12-20).
- **One look outside the app.** Launcher icon and launch screen are black with white pins in light and dark mode (Shahin, 2026-12-20). Inside the app the logo follows the app's light and dark colours.
- **The file's form:** two `<path>` elements, back pin then front pin, each filled (`fill="#000"`, optional `fill-rule="evenodd"`, optional `opacity`). No masks, circles or groups; convert those to paths first.
- **Every look checked before it ships:** Android in all four shapes and themed (light and dark), iPhone Default, Dark, Tinted and Clear, the push icon in the status bar, sign-in and Settings in light and dark.

## Still to check

- **Check the glass in Icon Composer:** the script writes `AppIcon.icon` by hand in the format Icon Composer saves (Apple doesn't publish it). Open it once in Icon Composer (Xcode 26, on a Mac) to fine-tune the glass (shine, shadow) and the layer order and look at every appearance; save it there, then copy any setting worth keeping into the script.
- **Brand colours:** if the logo brings new colours, change `BACKGROUND` and `MARK` in the script and the theme's colours together.
