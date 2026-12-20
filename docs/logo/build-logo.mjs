// Makes every app icon and launch screen from docs/logo (see README.md). Run from the repo root:
//   node docs/logo/build-logo.mjs
// Needs Node 18+ and Playwright with Chromium (`npm i -g playwright && npx playwright install chromium`) for the PNGs.
import { mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';

// CommonJS lookup, so a global Playwright install is found too.
const { chromium } = createRequire(import.meta.url)('playwright');

// The look around the mark. Change these with the logo; nothing else holds a logo colour.
// One look everywhere outside the app: white pins and the colour shift on black, in light and dark mode, on the
// launcher icon and the launch screen (Shahin 2026-12-20, from the Launcher icons board). Inside the app the logo
// follows the app's light and dark colours.
const BACKGROUND = '#000000'; // behind the icon and the launch screen's logo, also the background in glow-dark.svg
const MARK = '#FFFFFF'; // the pins
const LAUNCH_SIZE = 192; // dp / pt: the launch logo's box, the circle Android's splash keeps of an icon with no background

const read = (f) => readFileSync(`docs/logo/${f}`, 'utf8');
const logo = read('logo.svg');
const glowDark = read('glow-dark.svg');
// logo.svg: <path> elements only, back to front, each filled; the back pin has an opacity.
const paths = [...logo.matchAll(/<path\s([^>]*?)\/>/g)].map(([, attrs]) => {
  const a = Object.fromEntries([...attrs.matchAll(/([\w-]+)="([^"]*)"/g)].map(([, k, v]) => [k, v]));
  return { d: a.d.replace(/\s+/g, ' ').trim(), evenOdd: a['fill-rule'] === 'evenodd', alpha: a.opacity ? Number(a.opacity) : 1 };
});
if (paths.length !== 2) throw new Error('logo.svg must hold two <path> elements: the back pin, then the front pin');
const [backPin, frontPin] = paths;
const round = (n) => Math.round(n * 1000) / 1000;

// The logo in one colour, as an SVG, and the colour shift behind it with its background swapped.
const mark = (color, which = paths) => `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">${which.map((p) =>
  `<path d="${p.d}" fill="${color}"${p.evenOdd ? ' fill-rule="evenodd"' : ''}${p.alpha < 1 ? ` opacity="${p.alpha}"` : ''}/>`).join('')}</svg>`;
const glow = (svg, from, to) => svg.replaceAll(`fill="${from}"`, `fill="${to}"`);
const uri = (s) => `data:image/svg+xml;charset=utf-8,${encodeURIComponent(s)}`;

const browser = await chromium.launch();
const page = await browser.newPage();
// Box of the mark (all paths, or the front pin), in the logo's 100 box.
async function bbox(which) {
  await page.setContent(`<body style="margin:0">${mark('#000', which).replace('<svg ', '<svg id="m" width="100" height="100" ')}</body>`);
  return page.evaluate(() => { const b = document.getElementById('m').getBBox(); return [b.x, b.y, b.width, b.height]; });
}
const [mx, my, mw, mh] = await bbox(paths);
const [fx, fy, fw, fh] = await bbox([frontPin]);
// Inside Android's 66 dp safe circle at 72 of 108 dp: the mark must stay within 45.8 of the centre.
const corners = [[mx, my], [mx + mw, my], [mx, my + mh], [mx + mw, my + mh]];
if (Math.max(...corners.map(([x, y]) => Math.hypot(x - 50, y - 50))) > 50 * 66 / 72) console.warn('The mark reaches past Android\'s safe circle');

// Android vector drawables -----------------------------------------------------------------------
const androidPaths = (color, which, indent) => which.map((p) =>
  `${indent}<path\n${indent}    android:pathData="${p.d}"\n${indent}    android:fillColor="${color}"${p.alpha < 1 ? `\n${indent}    android:fillAlpha="${p.alpha}"` : ''}${p.evenOdd ? `\n${indent}    android:fillType="evenOdd"` : ''} />`).join('\n');
function vector({ size, viewport, scale, offsetX, offsetY = offsetX, color, which = paths, comment }) {
  return `<?xml version="1.0" encoding="utf-8"?>
<!-- ${comment} Made by docs/logo/build-logo.mjs from docs/logo/logo.svg: don't edit by hand. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="${size}dp"
    android:height="${size}dp"
    android:viewportWidth="${viewport}"
    android:viewportHeight="${viewport}">
    <group
        android:scaleX="${round(scale)}"
        android:scaleY="${round(scale)}"
        android:translateX="${round(offsetX)}"
        android:translateY="${round(offsetY)}">
${androidPaths(color, which, '        ')}
    </group>
</vector>
`;
}
// Adaptive icons: a 108 dp layer, 72 dp of it visible; the logo's 100 box is the visible part, as on the iPhone.
const res = 'androidApp/src/main/res';
// The same icon in light and dark mode, so no -night copies.
for (const dir of ['drawable-v24', 'drawable-night-v24', 'drawable-night-xxxhdpi', 'values-night/splash.xml', ...Object.keys({ mdpi: 0, hdpi: 0, xhdpi: 0, xxhdpi: 0, xxxhdpi: 0 }).map((d) => `mipmap-night-${d}`)]) {
  if (dir !== 'drawable-v24') rmSync(`${res}/${dir}`, { recursive: true, force: true });
}
writeFileSync(`${res}/drawable-v24/ic_launcher_foreground.xml`,
  vector({ size: 108, viewport: 108, scale: 0.72, offsetX: 18, color: MARK, comment: 'Launcher icon: the pins over the colour shift (mipmap ic_launcher_background).' }));
writeFileSync(`${res}/drawable/ic_launcher_monochrome.xml`,
  vector({ size: 108, viewport: 108, scale: 0.72, offsetX: 18, color: '#FF000000', comment: 'Themed launcher icon (Android 13+): the pins alone, the system colours them.' }));
// Status bar: the front pin alone in white (the eyes stay open), as tall as the 24 dp icon allows.
const nScale = 22 / fh;
writeFileSync(`${res}/drawable/ic_notification.xml`,
  vector({ size: 24, viewport: 24, scale: nScale, offsetX: 12 - (fx + fw / 2) * nScale, offsetY: 12 - (fy + fh / 2) * nScale, color: '#FFFFFFFF', which: [frontPin], comment: 'Push icon: the front pin in white (Android tints it).' }));
rmSync(`${res}/drawable/ic_launcher_background.xml`, { force: true });
for (const f of ['ic_launcher', 'ic_launcher_round']) {
  writeFileSync(`${res}/mipmap-anydpi-v26/${f}.xml`, `<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@mipmap/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
`);
}

// Compose: TripinlyLogo, cropped to a square around the pins so it sizes like a Material icon.
const side = Math.max(mw, mh);
const [cx, cy] = [mx + mw / 2 - side / 2, my + mh / 2 - side / 2];
// The front pin's outline alone: its first subpath (the rest are the eye holes).
const solidPins = [backPin, { ...frontPin, d: frontPin.d.slice(0, frontPin.d.search(/Z/i) + 1), evenOdd: false }].map((p) =>
  `        .addPath(addPathNodes("${p.d}"), fill = SolidColor(Color.Black)${p.alpha < 1 ? `, fillAlpha = ${p.alpha}f` : ''})`).join('\n');
const kt = paths.map((p) => `        .addPath(addPathNodes("${p.d}"), fill = SolidColor(Color.Black)${p.alpha < 1 ? `, fillAlpha = ${p.alpha}f` : ''}${p.evenOdd ? ', pathFillType = PathFillType.EvenOdd' : ''})`).join('\n');
writeFileSync('core/designsystem/src/commonMain/kotlin/com/falcon/tripingly/core/designsystem/component/TripinlyLogo.kt', `package com.falcon.tripingly.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The app's logo (the two pins, the front one with its eyes) in one colour, tinted by whoever draws it (sign-in,
 * Tripinly Pro). Made by docs/logo/build-logo.mjs from docs/logo/logo.svg, like every launcher and push icon: don't
 * edit by hand.
 */
val TripinlyLogo: ImageVector by lazy {
    ImageVector.Builder(name = "TripinlyLogo", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = ${round(side)}f, viewportHeight = ${round(side)}f)
        .addGroup(translationX = ${round(-cx)}f, translationY = ${round(-cy)}f)
${kt}
        .clearGroup()
        .build()
}

/**
 * The same two pins without the eye holes, in the logo's whole 100 box, for [LivingLogo], which draws the eyes itself.
 */
val TripinlyLogoPins: ImageVector by lazy {
    ImageVector.Builder(name = "TripinlyLogoPins", defaultWidth = 100.dp, defaultHeight = 100.dp, viewportWidth = 100f, viewportHeight = 100f)
${solidPins}
        .build()
}
`);

// PNGs ------------------------------------------------------------------------------------------------
async function png(path, size, layers, { radius = 0, background = 'transparent', box = 1 } = {}) {
  await page.setViewportSize({ width: size, height: size });
  const inner = Math.round(size * box);
  const imgs = layers.map((s) => `<img src="${uri(s)}" style="position:absolute;left:0;top:0;width:${inner}px;height:${inner}px">`).join('');
  await page.setContent(`<body style="margin:0;background:transparent"><div style="width:${size}px;height:${size}px;border-radius:${radius};background:${background};overflow:hidden;display:grid;place-items:center"><div style="position:relative;width:${inner}px;height:${inner}px">${imgs}</div></div></body>`);
  await page.waitForTimeout(50);
  await page.screenshot({ path, omitBackground: true, clip: { x: 0, y: 0, width: size, height: size } });
}
const densities = { mdpi: 1, hdpi: 1.5, xhdpi: 2, xxhdpi: 3, xxxhdpi: 4 };
for (const [d, k] of Object.entries(densities)) {
  const dir = `${res}/mipmap-${d}`;
  mkdirSync(dir, { recursive: true });
  // Adaptive icon background: the colour shift, its 100 box on the visible 72 of 108 dp.
  await png(`${dir}/ic_launcher_background.png`, 108 * k, [glowDark], { background: BACKGROUND, box: 72 / 108 });
  // Older Android launchers (before adaptive icons): the whole icon.
  await png(`${dir}/ic_launcher.png`, 48 * k, [glowDark, mark(MARK)], { radius: '18%', background: BACKGROUND });
  await png(`${dir}/ic_launcher_round.png`, 48 * k, [glowDark, mark(MARK)], { radius: '50%', background: BACKGROUND });
}

// The living logo's colour shift (LivingLogo): each blurred copy of the front pin from glow-dark.svg as a white
// picture on transparent, in the 100 box; the app tints and blends them (light and dark) and moves them on their own.
const shiftCopies = [...glowDark.matchAll(/<path d="([^"]+)" fill="#[0-9A-F]{6}" style="mix-blend-mode:screen"\/>/gi)].map(([, d]) => d);
if (shiftCopies.length !== 3) throw new Error('glow-dark.svg must hold three blurred copies');
const blur = glowDark.match(/stdDeviation="([\d.]+)"/)[1];
const drawables = 'core/designsystem/src/commonMain/composeResources/drawable';
mkdirSync(drawables, { recursive: true });
for (const [i, d] of shiftCopies.entries()) {
  await png(`${drawables}/logo_shift_${i}.png`, 320, [`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100"><defs><filter id="b" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="${blur}"/></filter></defs><path d="${d}" fill="#FFFFFF" filter="url(#b)"/></svg>`]);
}

// Launch screens: the launcher icon's logo, colour shift included, no circle and no animation, on black in light and
// dark mode (Shahin 2026-12-20). The picture's own background is black too, so its edges never show.
const launch = [glowDark, mark(MARK)];
// Android 12+ splash (Theme.Tripinly.Starting): a 288 dp icon with no background, of which the middle 192 dp circle
// shows. One xxxhdpi picture; Android scales it for smaller screens.
mkdirSync(`${res}/drawable-xxxhdpi`, { recursive: true });
await png(`${res}/drawable-xxxhdpi/splash_logo.png`, 288 * 4, launch, { background: BACKGROUND, box: LAUNCH_SIZE / 288 });
writeFileSync(`${res}/values/splash.xml`, `<?xml version="1.0" encoding="utf-8"?>
<!-- Made by docs/logo/build-logo.mjs: don't edit by hand. -->
<resources>
    <color name="splash_background">${BACKGROUND}</color>
</resources>
`);
// iPhone launch screen: the same picture on LaunchBackground, named in Info.plist UILaunchScreen. A new name whenever
// the picture changes, because iOS keeps showing a launch screen it has cached under the old name.
const assets = 'iosApp/iosApp/Assets.xcassets';
const LAUNCH_IMAGE = 'SplashBlack';
for (const old of ['SplashEyes', LAUNCH_IMAGE]) rmSync(`${assets}/${old}.imageset`, { recursive: true, force: true });
mkdirSync(`${assets}/${LAUNCH_IMAGE}.imageset`, { recursive: true });
const launchImages = [];
for (const scale of [1, 2, 3]) {
  await png(`${assets}/${LAUNCH_IMAGE}.imageset/launch-logo@${scale}x.png`, LAUNCH_SIZE * scale, launch, { background: BACKGROUND });
  launchImages.push({ filename: `launch-logo@${scale}x.png`, idiom: 'universal', scale: `${scale}x` });
}
writeFileSync(`${assets}/${LAUNCH_IMAGE}.imageset/Contents.json`, JSON.stringify({ images: launchImages, info: { author: 'xcode', version: 1 } }, null, 2) + '\n');
mkdirSync(`${assets}/LaunchBackground.colorset`, { recursive: true });
writeFileSync(`${assets}/LaunchBackground.colorset/Contents.json`, JSON.stringify({
  colors: [{ color: { 'color-space': 'srgb', components: { red: `0x${BACKGROUND.slice(1, 3)}`, green: `0x${BACKGROUND.slice(3, 5)}`, blue: `0x${BACKGROUND.slice(5, 7)}`, alpha: '1.000' } }, idiom: 'universal' }],
  info: { author: 'xcode', version: 1 },
}, null, 2) + '\n');
const plist = 'iosApp/iosApp/Info.plist';
writeFileSync(plist, readFileSync(plist, 'utf8').replace(/(<key>UIImageName<\/key>\s*<string>)[^<]*(<\/string>)/, `$1${LAUNCH_IMAGE}$2`));

// iPhone home screen: an Icon Composer file (iOS 26 Liquid Glass; Xcode 26 makes the flat icons for older iOS from
// it). Three flat layers, no glass shine or shadow, so the icon looks exactly like the Launcher icons board (glass drew
// the see-through back pin solid, Shahin 2026-12-20): the front pin, the back pin at its opacity, the colour shift
// picture at the back. Black in every look; Tinted hides the shift and lets iOS colour the pins. Format: icon.json +
// Assets/, as Icon Composer saves it.
const iconDir = 'iosApp/iosApp/AppIcon.icon';
rmSync(iconDir, { recursive: true, force: true });
mkdirSync(`${iconDir}/Assets`, { recursive: true });
await png(`${iconDir}/Assets/glow.png`, 1024, [glowDark], { background: BACKGROUND });
const solid = (p) => ({ ...p, alpha: 1 });
writeFileSync(`${iconDir}/Assets/front-pin.svg`, mark(MARK, [frontPin]).replace('<svg ', '<svg width="1024" height="1024" ') + '\n');
writeFileSync(`${iconDir}/Assets/back-pin.svg`, mark(MARK, [solid(backPin)]).replace('<svg ', '<svg width="1024" height="1024" ') + '\n');
const srgb = (hex) => `srgb:${[1, 3, 5].map((i) => round(parseInt(hex.slice(i, i + 2), 16) / 255)).join(',')},1`;
const flat = { specular: false, shadow: { kind: 'none', opacity: 0 }, translucency: { enabled: false, value: 0 } };
writeFileSync(`${iconDir}/icon.json`, JSON.stringify({
  fill: { solid: srgb(BACKGROUND) },
  groups: [ // front to back, as Icon Composer saves them (its own sample files list the top layer first)
    { name: 'pins', layers: [
      { name: 'front pin', 'image-name': 'front-pin.svg', glass: false },
      { name: 'back pin', 'image-name': 'back-pin.svg', glass: false, opacity: backPin.alpha },
    ], ...flat },
    { name: 'glow', layers: [
      { name: 'glow', 'image-name': 'glow.png', glass: false, 'hidden-specializations': [{ value: false }, { appearance: 'tinted', value: true }] },
    ], ...flat },
  ],
  'supported-platforms': { squares: 'shared' },
}, null, 2) + '\n');
await browser.close();
console.log('Made every icon and launch screen from docs/logo.');
