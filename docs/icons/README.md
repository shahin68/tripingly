# Icons

Every icon in the app is our own drawing, made from `kit.js` (the icon kit, approved by Shahin one icon at a time on the "Icon kit" canvas, 2026-12-15).

## The look (style 3, Regular line)

- One 24 grid, one line with round ends and round corners.
- The line is **1.5 dp at every size**: a 14 dp icon in a chip and a 24 dp icon in the tab bar have the same line. The basics (Back, Close, Add, Remove, Check, chevrons, ArrowUp) use a thicker line (their part's `w`).
- **Off** is lines only. **On** is solid, with the lines inside cut out (only `FlameOn`, `HeartOn`, `BookmarkOn`, `NearMeOn`).
- Parts that sit side by side keep a clear gap (2.2 or more on the grid). A layer with `knock` cuts a gap around itself into the parts under it.
- Nothing is cut with round dot ends. Text lines, slots and doors are flat or rounded shapes.

## How it is built

`kit.js` holds:

- `PARTS`: each part drawn once (`body` closed shapes, `out` lines, `inl` lines inside, `holes`, `dots`, `fills`, `cuts`, `cutFills`, `offPaths`, `w`). A part looks the same in every icon that has it.
- `ICONS`: each icon as layers `[part, x, y, scale, knock]`. Names without `k_` are the screens' icons (`PindoverIcons`); `k_` names are the kinds of places (`KindIcons`, used by `appIcon(id)`).

Run from the repo root:

```
node docs/icons/build-icons.mjs
```

It writes `core/designsystem/.../component/PindoverIcons.kt`. `LineIcon.kt` beside it draws them (a `Painter`), the same way the canvas does. Never edit `PindoverIcons.kt` by hand.

## Changing or adding an icon

1. Draw it in the kit (canvas first, Shahin approves).
2. Copy the approved `kit.js` here.
3. A new screen icon: add its name to a group in `build-icons.mjs` (`GROUPS`). A new kind: add its ID to `AppIcons.kt`.
4. Run the script and commit both files.
