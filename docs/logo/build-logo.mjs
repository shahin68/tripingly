// Makes every app icon and launch screen from docs/logo (see README.md). Run from the repo root:
//   node docs/logo/build-logo.mjs
// Needs Node 18+ and Playwright with Chromium (`npm i -g playwright && npx playwright install chromium`) for the PNGs.
import { mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';

// CommonJS lookup, so a global Playwright install is found too.
const { chromium } = createRequire(import.meta.url)('playwright');

// The look around the mark. Change these with the logo; nothing else holds a logo colour.
const BACKGROUND = '#000000'; // behind the dark icon, also the background in glow-dark.svg
const MARK = '#FFFFFF'; // the pins on the dark icon and the dark launch screen
const LIGHT_BACKGROUND = '#FFFFFF'; // behind the light icon (the default), also the background in glow-light.svg
const LIGHT_MARK = '#24332C'; // the pins on the light icon and the light launch screen (green graphite, Shahin 2026-12-20)
const LAUNCH_BACKGROUND = '#F1F2F0'; // the app's background (BackgroundLight), behind the launch screens' logo
const DARK_LAUNCH_BACKGROUND = '#121413'; // BackgroundDark
const LAUNCH_SIZE = 192; // dp / pt: the launch logo's box, the circle Android's splash keeps of an icon with no background

const read = (f) => readFileSync(`docs/logo/${f}`, 'utf8');
const logo = read('logo.svg');
const glowDark = read('glow-dark.svg');
const glowLight = read('glow-light.svg');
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
// Light by default, dark when the phone is in dark mode (-night). Launchers only pick up a switch when they reload icons.
mkdirSync(`${res}/drawable-night-v24`, { recursive: true });
for (const [dir, color] of [['drawable-v24', LIGHT_MARK], ['drawable-night-v24', MARK]]) {
  writeFileSync(`${res}/${dir}/ic_launcher_foreground.xml`,
    vector({ size: 108, viewport: 108, scale: 0.72, offsetX: 18, color, comment: 'Launcher icon: the pins over the colour shift (mipmap ic_launcher_background).' }));
}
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
for (const [night, glowSvg, bg, color] of [['', glowLight, LIGHT_BACKGROUND, LIGHT_MARK], ['-night', glowDark, BACKGROUND, MARK]]) {
  for (const [d, k] of Object.entries(densities)) {
    const dir = `${res}/mipmap${night}-${d}`;
    mkdirSync(dir, { recursive: true });
    // Adaptive icon background: the colour shift, its 100 box on the visible 72 of 108 dp.
    await png(`${dir}/ic_launcher_background.png`, 108 * k, [glowSvg], { background: bg, box: 72 / 108 });
    // Older Android launchers (before adaptive icons): the whole icon, light only. A -night copy would beat
    // mipmap-anydpi-v26 (night ranks above version), so dark phones got this flat picture in a white circle.
    if (night) continue;
    await png(`${dir}/ic_launcher.png`, 48 * k, [glowSvg, mark(color)], { radius: '18%', background: bg });
    await png(`${dir}/ic_launcher_round.png`, 48 * k, [glowSvg, mark(color)], { radius: '50%', background: bg });
  }
}

// Launch screens: the logo with its colour shift, no circle and no animation, on the app's background colour. The
// picture's own background is that colour too, so its edges never show (Shahin, 2026-12-19).
const launchLight = [glow(glowLight, LIGHT_BACKGROUND, LAUNCH_BACKGROUND), mark(LIGHT_MARK)];
const launchDark = [glow(glowDark, BACKGROUND, DARK_LAUNCH_BACKGROUND), mark(MARK)];
// Android 12+ splash (Theme.Tripinly.Starting): a 288 dp icon with no background, of which the middle 192 dp circle
// shows. One xxxhdpi picture each; Android scales it for smaller screens.
for (const [dir, layers, bg] of [['drawable-xxxhdpi', launchLight, LAUNCH_BACKGROUND], ['drawable-night-xxxhdpi', launchDark, DARK_LAUNCH_BACKGROUND]]) {
  mkdirSync(`${res}/${dir}`, { recursive: true });
  await png(`${res}/${dir}/splash_logo.png`, 288 * 4, layers, { background: bg, box: LAUNCH_SIZE / 288 });
}
for (const [dir, color] of [['values', LAUNCH_BACKGROUND], ['values-night', DARK_LAUNCH_BACKGROUND]]) {
  mkdirSync(`${res}/${dir}`, { recursive: true });
  writeFileSync(`${res}/${dir}/splash.xml`, `<?xml version="1.0" encoding="utf-8"?>
<!-- Made by docs/logo/build-logo.mjs: don't edit by hand. -->
<resources>
    <color name="splash_background">${color}</color>
</resources>
`);
}
// iPhone launch screen: the same picture, light and dark, on LaunchBackground, named in Info.plist UILaunchScreen.
const assets = 'iosApp/iosApp/Assets.xcassets';
rmSync(`${assets}/SplashEyes.imageset`, { recursive: true, force: true });
mkdirSync(`${assets}/SplashEyes.imageset`, { recursive: true });
const launchImages = [];
for (const [name, layers, bg, dark] of [['launch-logo', launchLight, LAUNCH_BACKGROUND, false], ['launch-logo-dark', launchDark, DARK_LAUNCH_BACKGROUND, true]]) {
  for (const scale of [1, 2, 3]) {
    await png(`${assets}/SplashEyes.imageset/${name}@${scale}x.png`, LAUNCH_SIZE * scale, layers, { background: bg });
    launchImages.push({
      ...(dark ? { appearances: [{ appearance: 'luminosity', value: 'dark' }] } : {}),
      filename: `${name}@${scale}x.png`, idiom: 'universal', scale: `${scale}x`,
    });
  }
}
writeFileSync(`${assets}/SplashEyes.imageset/Contents.json`, JSON.stringify({ images: launchImages, info: { author: 'xcode', version: 1 } }, null, 2) + '\n');
mkdirSync(`${assets}/LaunchBackground.colorset`, { recursive: true });
const colorEntry = (hex, dark) => ({
  ...(dark ? { appearances: [{ appearance: 'luminosity', value: 'dark' }] } : {}),
  color: { 'color-space': 'srgb', components: { red: `0x${hex.slice(1, 3)}`, green: `0x${hex.slice(3, 5)}`, blue: `0x${hex.slice(5, 7)}`, alpha: '1.000' } },
  idiom: 'universal',
});
writeFileSync(`${assets}/LaunchBackground.colorset/Contents.json`, JSON.stringify({
  colors: [colorEntry(LAUNCH_BACKGROUND, false), colorEntry(DARK_LAUNCH_BACKGROUND, true)],
  info: { author: 'xcode', version: 1 },
}, null, 2) + '\n');

// iPhone home screen: an Icon Composer file (iOS 26 Liquid Glass; Xcode 26 makes the flat icons for older iOS from
// it). The colour shift as a flat picture at the back (no glass), the pins in front as one solid glass piece, so iOS
// adds the shine on their edges and the Dark, Tinted and Clear looks itself. One piece, because overlapping glass
// pieces showed their edges through each other (Shahin on his iPhone, 2026-12-17). Format: icon.json + Assets/, as
// Icon Composer saves it.
const iconDir = 'iosApp/iosApp/AppIcon.icon';
rmSync(iconDir, { recursive: true, force: true });
mkdirSync(`${iconDir}/Assets`, { recursive: true });
// Light by default (white, green graphite pins), dark in iOS dark mode (black, white pins): iOS switches by itself.
await png(`${iconDir}/Assets/glow.png`, 1024, [glowDark], { background: BACKGROUND });
await png(`${iconDir}/Assets/glow-light.png`, 1024, [glowLight], { background: LIGHT_BACKGROUND });
writeFileSync(`${iconDir}/Assets/pins.svg`, mark(MARK).replace('<svg ', '<svg width="1024" height="1024" ') + '\n');
const srgb = (hex) => `srgb:${[1, 3, 5].map((i) => round(parseInt(hex.slice(i, i + 2), 16) / 255)).join(',')},1`;
writeFileSync(`${iconDir}/icon.json`, JSON.stringify({
  'fill-specializations': [{ value: { solid: srgb(LIGHT_BACKGROUND) } }, { appearance: 'dark', value: { solid: srgb(BACKGROUND) } }],
  groups: [ // front to back, as Icon Composer saves them (its own sample files list the top layer first)
    {
      name: 'pins',
      layers: [{ name: 'pins', 'image-name': 'pins.svg', 'fill-specializations': [{ value: { solid: srgb(LIGHT_MARK) } }, { appearance: 'dark', value: { solid: srgb(MARK) } }] }],
      specular: true, shadow: { kind: 'neutral', opacity: 0.5 }, translucency: { enabled: false, value: 0 },
    },
    {
      name: 'glow',
      layers: [ // one shown per look
        // Tinted (coloured home screen): no shift at all, iOS colours the pins alone.
        { name: 'glow light', 'image-name': 'glow-light.png', 'hidden-specializations': [{ value: false }, { appearance: 'dark', value: true }, { appearance: 'tinted', value: true }] },
        { name: 'glow dark', 'image-name': 'glow.png', 'hidden-specializations': [{ value: true }, { appearance: 'dark', value: false }, { appearance: 'tinted', value: true }] },
      ],
      specular: false, shadow: { kind: 'none', opacity: 0 }, translucency: { enabled: false, value: 0 },
    },
  ],
  'supported-platforms': { squares: 'shared' },
}, null, 2) + '\n');
await browser.close();
console.log('Made every icon and launch screen from docs/logo.');
