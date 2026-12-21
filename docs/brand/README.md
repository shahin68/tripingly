# Pindover brand

Open `index.html` in any browser. Nothing else is needed: no build, no server, no internet.

- `icon/`: the final app icon (dark and light), its layers and the splash, as SVG and 1024 px PNG, plus `design-settings.json` (the eye and colour shift settings it was made with).
- `living-icon/living-icon.html`: the animated icon. Buttons for looks, blinks and reactions, a show that plays by itself, idle mode and follow-my-finger. All its code is inside this one file.
- `living-icon/layers/`: the living icon's layers (three colour shifts, the pins, the eyes) in one 380 × 380 box, ready to stack in Figma or another tool. The shift layers use the screen blend mode on black.

To use them in Figma, drag the SVG files onto a Figma canvas. They come in as editable vectors.

The app's own icon and splash files are made from `docs/logo/` with `build-logo.mjs`, not from this folder.
