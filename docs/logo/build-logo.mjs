// Makes every app icon from docs/logo/logo.svg (see README.md). Run from the repo root:
//   node docs/logo/build-logo.mjs
// Needs Node 18+ and Playwright with Chromium (`npm i -g playwright && npx playwright install chromium`) for the PNGs.
import { mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';

// CommonJS lookup, so a global Playwright install is found too.
const { chromium } = createRequire(import.meta.url)('playwright');

// The look around the mark. Change these with the logo; nothing else holds a logo colour.
const BACKGROUND = ['#3C7A52', '#2E5E3E', '#244B31']; // top-left to bottom-right, the brand green (IvyLight) in the middle
const BACKGROUND_ANGLE = 160; // degrees, as in CSS: 180 runs straight down
const MARK = '#FFFFFF'; // the mark on the green background
const DARK_BACKGROUND = ['#202422', '#0B0D0C']; // iPhone dark icon
const DARK_MARK = '#86C79A'; // IvyDark
const LAUNCH_BACKGROUND = '#F1F2F0'; // the app's background (BackgroundLight), behind the iPhone launch screen's icon
const DARK_LAUNCH_BACKGROUND = '#121413'; // BackgroundDark
const MARK_SCALE = 0.8; // the mark's 100 box is this share of the icon's visible width (launchers, iPhone)
// iPhone Liquid Glass: which logo.svg paths (by order) make one glass piece, back to front. Each piece gets its own
// shine on its edges and its own shadow, so shapes that touch (the start dot and its line) go in one piece.
const GLASS_PIECES = [['route', [0, 1]], ['pin', [2]]];

const svg = readFileSync('docs/logo/logo.svg', 'utf8');
const paths = [...svg.matchAll(/<path\s([^>]*?)\/>/g)].map(([, attrs]) => {
  const a = Object.fromEntries([...attrs.matchAll(/([\w-]+)="([^"]*)"/g)].map(([, k, v]) => [k, v]));
  return {
    d: a.d.replace(/\s+/g, ' ').trim(),
    stroke: a.stroke ? Number(a['stroke-width']) : null,
    evenOdd: a['fill-rule'] === 'evenodd',
  };
});
if (!paths.length) throw new Error('logo.svg has no <path> elements');

// Android vector drawables -----------------------------------------------------------------------
const androidPaths = (color, indent) =>
  paths.map((p) => p.stroke
    ? `${indent}<path\n${indent}    android:pathData="${p.d}"\n${indent}    android:strokeColor="${color}"\n${indent}    android:strokeWidth="${p.stroke}"\n${indent}    android:strokeLineCap="round"\n${indent}    android:strokeLineJoin="round" />`
    : `${indent}<path\n${indent}    android:pathData="${p.d}"\n${indent}    android:fillColor="${color}"${p.evenOdd ? `\n${indent}    android:fillType="evenOdd"` : ''} />`).join('\n');

function vector({ size, viewport, scale, offset, color, comment }) {
  return `<?xml version="1.0" encoding="utf-8"?>
<!-- ${comment} Made by docs/logo/build-logo.mjs from docs/logo/logo.svg: don't edit by hand. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="${size}dp"
    android:height="${size}dp"
    android:viewportWidth="${viewport}"
    android:viewportHeight="${viewport}">
    <group
        android:scaleX="${scale}"
        android:scaleY="${scale}"
        android:translateX="${offset}"
        android:translateY="${offset}">
${androidPaths(color, '        ')}
    </group>
</vector>
`;
}

// Adaptive icons: a 108 dp layer, 72 dp of it visible, the mark well inside the 66 dp safe circle.
const fgScale = (72 * MARK_SCALE) / 100;
const fgOffset = (108 - 100 * fgScale) / 2;
const round = (n) => Math.round(n * 1000) / 1000;
writeFileSync('androidApp/src/main/res/drawable-v24/ic_launcher_foreground.xml',
  vector({ size: 108, viewport: 108, scale: round(fgScale), offset: round(fgOffset), color: MARK, comment: 'Launcher icon: the logo mark over ic_launcher_background.' }));
writeFileSync('androidApp/src/main/res/drawable/ic_launcher_monochrome.xml',
  vector({ size: 108, viewport: 108, scale: round(fgScale), offset: round(fgOffset), color: '#FF000000', comment: 'Themed launcher icon (Android 13+): the mark alone, the system colours it.' }));
// Status bar: the mark alone in white, as large as the 24 dp icon allows (its 70-wide content fills 22 dp).
const nScale = 22 / 70;
writeFileSync('androidApp/src/main/res/drawable/ic_notification.xml',
  vector({ size: 24, viewport: 24, scale: round(nScale), offset: round(12 - 50 * nScale), color: '#FFFFFFFF', comment: 'Push icon: the logo mark in white (Android tints it).' }));

const rad = ((BACKGROUND_ANGLE - 90) * Math.PI) / 180; // CSS angle to a direction on screen
const [dx, dy] = [Math.cos(rad), Math.sin(rad)];
const half = 54 * (Math.abs(dx) + Math.abs(dy));
writeFileSync('androidApp/src/main/res/drawable/ic_launcher_background.xml', `<?xml version="1.0" encoding="utf-8"?>
<!-- Launcher icon background: the brand green. Made by docs/logo/build-logo.mjs: don't edit by hand. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="${round(54 - dx * half)}"
                android:startY="${round(54 - dy * half)}"
                android:endX="${round(54 + dx * half)}"
                android:endY="${round(54 + dy * half)}">
${BACKGROUND.map((c, i) => `                <item android:offset="${round(i / (BACKGROUND.length - 1))}" android:color="#FF${c.slice(1)}" />`).join('\n')}
            </gradient>
        </aapt:attr>
    </path>
</vector>
`);

// Compose: TripinlyLogo, cropped to the mark's box (12..88) so it sizes like a Material icon.
const kt = paths.map((p) => p.stroke
  ? `        .addPath(addPathNodes("${p.d}"), stroke = SolidColor(Color.Black), strokeLineWidth = ${p.stroke}f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)`
  : `        .addPath(addPathNodes("${p.d}"), fill = SolidColor(Color.Black)${p.evenOdd ? ', pathFillType = PathFillType.EvenOdd' : ''})`).join('\n');
writeFileSync('core/designsystem/src/commonMain/kotlin/com/falcon/tripingly/core/designsystem/component/TripinlyLogo.kt', `package com.falcon.tripingly.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The app's logo mark in one colour, tinted by whoever draws it (sign-in, Tripinly Pro). Made by
 * docs/logo/build-logo.mjs from docs/logo/logo.svg, like every launcher and push icon: don't edit by hand.
 */
val TripinlyLogo: ImageVector by lazy {
    ImageVector.Builder(name = "TripinlyLogo", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 76f, viewportHeight = 76f)
        .addGroup(translationX = -12f, translationY = -12f)
${kt}
        .clearGroup()
        .build()
}
`);

// PNGs: older Android launchers (before adaptive icons) ----------------------------------------------
const innerPaths = paths.map((p) => p.stroke
  ? `<path d="${p.d}" fill="none" stroke="currentColor" stroke-width="${p.stroke}" stroke-linecap="round" stroke-linejoin="round"/>`
  : `<path d="${p.d}" fill="currentColor"${p.evenOdd ? ' fill-rule="evenodd"' : ''}/>`);
const inner = innerPaths.join('');
const gradient = (colors) => `linear-gradient(${BACKGROUND_ANGLE}deg,${colors.map((c, i) => `${c} ${Math.round((i / (colors.length - 1)) * 100)}%`).join(',')})`;
const icon = ({ size, radius, background, color }) =>
  `<div style="width:${size}px;height:${size}px;border-radius:${radius};background:${background};color:${color};display:grid;place-items:center;overflow:hidden">` +
  `<svg viewBox="0 0 100 100" style="width:${MARK_SCALE * 100}%;height:${MARK_SCALE * 100}%">${inner}</svg></div>`;

const browser = await chromium.launch();
const page = await browser.newPage();
async function png(path, size, html, transparent = true) {
  await page.setViewportSize({ width: size, height: size });
  await page.setContent(`<body style="margin:0;background:${transparent ? 'transparent' : '#000'}">${html}</body>`);
  await page.screenshot({ path, omitBackground: transparent, clip: { x: 0, y: 0, width: size, height: size } });
}
const densities = { mdpi: 48, hdpi: 72, xhdpi: 96, xxhdpi: 144, xxxhdpi: 192 };
for (const [d, size] of Object.entries(densities)) {
  await png(`androidApp/src/main/res/mipmap-${d}/ic_launcher.png`, size, icon({ size, radius: '18%', background: gradient(BACKGROUND), color: MARK }));
  await png(`androidApp/src/main/res/mipmap-${d}/ic_launcher_round.png`, size, icon({ size, radius: '50%', background: gradient(BACKGROUND), color: MARK }));
}
// iPhone launch screen, like Android's splash (Theme.Tripinly.Starting): the icon in a 160 pt circle in the middle
// of the app's background colour, shown until the app draws its first frame.
const launch = 'iosApp/iosApp/Assets.xcassets';
mkdirSync(`${launch}/LaunchLogo.imageset`, { recursive: true });
for (const scale of [1, 2, 3]) {
  await png(`${launch}/LaunchLogo.imageset/launch-logo@${scale}x.png`, 160 * scale, icon({ size: 160 * scale, radius: '50%', background: gradient(BACKGROUND), color: MARK }));
}
writeFileSync(`${launch}/LaunchLogo.imageset/Contents.json`, JSON.stringify({
  images: [1, 2, 3].map((scale) => ({ filename: `launch-logo@${scale}x.png`, idiom: 'universal', scale: `${scale}x` })),
  info: { author: 'xcode', version: 1 },
}, null, 2) + '\n');
mkdirSync(`${launch}/LaunchBackground.colorset`, { recursive: true });
const colorEntry = (hex, dark) => ({
  color: { 'color-space': 'srgb', components: { red: `0x${hex.slice(1, 3)}`, green: `0x${hex.slice(3, 5)}`, blue: `0x${hex.slice(5, 7)}`, alpha: '1.000' } },
  idiom: 'universal',
  ...(dark ? { appearances: [{ appearance: 'luminosity', value: 'dark' }] } : {}),
});
writeFileSync(`${launch}/LaunchBackground.colorset/Contents.json`, JSON.stringify({
  colors: [colorEntry(LAUNCH_BACKGROUND, false), colorEntry(DARK_LAUNCH_BACKGROUND, true)],
  info: { author: 'xcode', version: 1 },
}, null, 2) + '\n');
await browser.close();

// iPhone: an Icon Composer file (iOS 26 Liquid Glass; Xcode 26 makes the flat icons for older iOS from it). The
// background is a fill, the mark white glass pieces on top, so iOS adds the shine on their edges, the depth and the
// Dark, Tinted and Clear looks itself. Format: icon.json + Assets/, as Icon Composer saves it.
const iconDir = 'iosApp/iosApp/AppIcon.icon';
rmSync(iconDir, { recursive: true, force: true });
mkdirSync(`${iconDir}/Assets`, { recursive: true });
const srgb = (hex) => `srgb:${[1, 3, 5].map((i) => round(parseInt(hex.slice(i, i + 2), 16) / 255)).join(',')},1`;
const usedPaths = GLASS_PIECES.flatMap(([, indexes]) => indexes).sort();
if (usedPaths.join() !== paths.map((_, i) => i).join()) throw new Error('GLASS_PIECES must use every logo.svg path once');
const offset = (1024 * (1 - MARK_SCALE)) / 2;
for (const [name, indexes] of GLASS_PIECES) {
  const piece = indexes.map((i) => innerPaths[i]).join('').replaceAll('currentColor', '#FFFFFF');
  writeFileSync(`${iconDir}/Assets/${name}.svg`, `<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" viewBox="0 0 1024 1024">` +
    `<g transform="translate(${round(offset)} ${round(offset)}) scale(${round(1024 * MARK_SCALE / 100)})">${piece}</g></svg>\n`);
}
writeFileSync(`${iconDir}/icon.json`, JSON.stringify({
  fill: { 'automatic-gradient': srgb(BACKGROUND[1]) },
  'fill-specializations': [{ appearance: 'dark', value: { 'automatic-gradient': srgb(DARK_BACKGROUND[0]) } }],
  groups: GLASS_PIECES.map(([name]) => ({ // back to front
    name,
    layers: [{
      name, 'image-name': `${name}.svg`,
      'fill-specializations': [{ appearance: 'dark', value: { solid: srgb(DARK_MARK) } }],
    }],
    specular: true,
    shadow: { kind: 'neutral', opacity: 0.5 },
    translucency: { enabled: true, value: 0.5 }, // see-through, so the pieces read as glass and not as white paint
    // Tinted and Clear paint the mark grey, so it needs to be clearer still for the shine to show (Shahin, 2026-12-14).
    'translucency-specializations': [{ appearance: 'tinted', value: { enabled: true, value: 0.8 } }],
  })),
  'supported-platforms': { squares: 'shared' },
}, null, 2) + '\n');
console.log('Made every icon from docs/logo/logo.svg.');
