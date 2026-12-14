// Makes every app icon from docs/logo/logo.svg (see README.md). Run from the repo root:
//   node docs/logo/build-logo.mjs
// Needs Node 18+ and Playwright with Chromium (`npm i -g playwright && npx playwright install chromium`) for the PNGs.
import { readFileSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';

// CommonJS lookup, so a global Playwright install is found too.
const { chromium } = createRequire(import.meta.url)('playwright');

// The look around the mark. Change these with the logo; nothing else holds a logo colour.
const BACKGROUND = ['#3C7A52', '#2E5E3E', '#244B31']; // top-left to bottom-right, the brand green (IvyLight) in the middle
const BACKGROUND_ANGLE = 160; // degrees, as in CSS: 180 runs straight down
const MARK = '#FFFFFF'; // the mark on the green background
const DARK_BACKGROUND = ['#202422', '#0B0D0C']; // iPhone dark icon
const DARK_MARK = '#86C79A'; // IvyDark
const MARK_SCALE = 0.8; // the mark's 100 box is this share of the icon's visible width (launchers, iPhone)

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

// PNGs: older Android launchers (before adaptive icons) and the iPhone app icon -------------------
const inner = paths.map((p) => p.stroke
  ? `<path d="${p.d}" fill="none" stroke="currentColor" stroke-width="${p.stroke}" stroke-linecap="round" stroke-linejoin="round"/>`
  : `<path d="${p.d}" fill="currentColor"${p.evenOdd ? ' fill-rule="evenodd"' : ''}/>`).join('');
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
// iPhone: square and opaque (iOS rounds the corners). Default, Dark and Tinted (grey; iOS adds the colour).
const ios = 'iosApp/iosApp/Assets.xcassets/AppIcon.appiconset';
await png(`${ios}/app-icon-1024.png`, 1024, icon({ size: 1024, radius: 0, background: gradient(BACKGROUND), color: MARK }), false);
await png(`${ios}/app-icon-1024-dark.png`, 1024, icon({ size: 1024, radius: 0, background: gradient(DARK_BACKGROUND), color: DARK_MARK }), false);
await png(`${ios}/app-icon-1024-tinted.png`, 1024, icon({ size: 1024, radius: 0, background: '#000', color: '#FFFFFF' }), false);
await browser.close();
console.log('Made every icon from docs/logo/logo.svg.');
