# The logo

Today's logo is a stand-in, "A · Day line" from the logo canvas (https://claude.ai/artifact/9VMh41y3PvYGnAwNKqbSpt): a start dot, the route and the next pin. Shahin will have it redesigned later (2026-12-14). These are the ground rules for that redesign, and how to swap it in.

## One source

`logo.svg` is the only drawing of the logo. `node docs/logo/build-logo.mjs` (run from the repo root; it needs Node and Playwright with Chromium) makes every icon from it:

| Where | File it writes |
|---|---|
| Android launcher, every mask shape | `androidApp/.../drawable-v24/ic_launcher_foreground.xml` (the mark) over `drawable/ic_launcher_background.xml` (the green) |
| Android 13+ themed icons | `drawable/ic_launcher_monochrome.xml` (the mark; the system colours it) |
| Android before 8.0 | `mipmap-*/ic_launcher.png`, `ic_launcher_round.png` |
| Android push (status bar and notification) | `drawable/ic_notification.xml` (the mark in white; Android tints it) |
| Android launch screen | the launcher icon, nothing of its own |
| iPhone home screen | `iosApp/iosApp/AppIcon.icon` (Icon Composer file: the green as its fill, the mark as white glass pieces in `Assets/`, so iOS 26 adds the Liquid Glass shine on their edges, depth, and the Dark, Tinted and Clear looks; Xcode 26 makes the flat icons for older iOS from it) |
| iPhone launch screen | `Assets.xcassets/LaunchLogo.imageset` (the icon in a 160 pt circle, like Android's splash) on `LaunchBackground.colorset` (the app's background, light and dark), named in `Info.plist` `UILaunchScreen` |
| iPhone push | the app icon, nothing of its own |
| In the app (sign-in, the Tripinly Pro row in Settings) | `core:designsystem` `TripinlyLogo` (an `ImageVector`, tinted by the theme) |

Never edit those files by hand, and never draw the logo anywhere else: change `logo.svg` (and the colours at the top of the script) and run the script again.

## Rules for a new logo

- **A mark, no letters or name.** The app may be renamed, and a word is unreadable at push-icon size.
- **One colour, one shape.** Android's themed icons, iPhone's tinted and clear looks and the push icon all repaint it in a single colour, so it must still read as a white or grey silhouette. No gradients, shadows or second colours inside the mark.
- **Reads at 24 dp.** The push icon is the mark alone in white at 24 dp; details thinner than about 1 dp there (6 units in the 100 box) disappear.
- **Centred in a 100 × 100 box, inside 15..85.** At 80 % of the icon (the script's `MARK_SCALE`) that keeps it inside Android's safe circle (66 of 108 dp), so no launcher shape (circle, squircle, rounded square, teardrop) cuts it, and leaves iOS its margin.
- **Background stays separate.** The mark goes on a plain background (today the brand green with a soft gradient). iOS 26 needs the two as layers for Liquid Glass; Android needs them as foreground and background.
- **Glass pieces.** On the iPhone each piece of the mark is its own glass layer with its own shine and shadow. `GLASS_PIECES` at the top of the script says which `logo.svg` paths (by their order) make one piece, back to front; shapes that touch or overlap go in one piece (today the start dot with its line, then the pin).
- **The file's form:** only `<path>` elements, each filled (`fill="#000"`, optional `fill-rule="evenodd"`) or stroked with round caps (`fill="none" stroke="#000" stroke-width="N" stroke-linecap="round"`). No masks, circles or groups; convert those to paths first.
- **Every look checked before it ships:** Android in all four shapes and themed (light and dark), iPhone Default, Dark, Tinted and Clear, the push icon in the status bar, sign-in and Settings in light and dark.

## Still to do at the redesign

- **Check the glass in Icon Composer:** the script writes `AppIcon.icon` by hand in the format Icon Composer saves (Apple doesn't publish it). Open it once in Icon Composer (Xcode 26, on a Mac) to fine-tune the glass (shine, shadow, translucency per piece) and look at every appearance; save it there, then copy any setting worth keeping into the script.
- **Brand colours:** if the logo brings new colours, change `BACKGROUND`, `MARK`, `DARK_BACKGROUND` and `DARK_MARK` in the script and the theme's colours together.
