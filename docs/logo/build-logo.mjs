// Makes every app icon from docs/logo/logo.svg (see README.md). Run from the repo root:
//   node docs/logo/build-logo.mjs
// Needs Node 18+ and Playwright with Chromium (`npm i -g playwright && npx playwright install chromium`) for the PNGs.
import { mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';

// CommonJS lookup, so a global Playwright install is found too.
const { chromium } = createRequire(import.meta.url)('playwright');

// The look around the mark. Change these with the logo; nothing else holds a logo colour.
const BACKGROUND = '#FFFFFF'; // behind the mark (launchers, iPhone light)
const MARK = '#1F5A37'; // the pins on the light background (ivy)
const DARK_BACKGROUND = '#000000'; // iPhone dark icon
const DARK_MARK = '#FFFFFF'; // the pins on the dark icon
const GLOW = ['#1F5A37', '#3C7A52', '#7CC795', '#B8F0CC', '#E6FFF0']; // the light shift behind the pins ("Mint glow")
const GLOW_ANGLE = 45; // degrees the glow colours run along (the canvas' "Colour angle")
const GLOW_BLUR = 3; // blur of the glow, in the logo's 100 box
const EDGE = { width: 0.7, opacity: 0.66 }; // the thin glassy edge on the pins: bright top-left, fading down
const LAUNCH_BACKGROUND = '#F1F2F0'; // the app's background (BackgroundLight), behind the iPhone launch screen's icon
const DARK_LAUNCH_BACKGROUND = '#121413'; // BackgroundDark
const MARK_SCALE = 1; // logo.svg's 100 box is the whole icon (as drawn on the canvas), so it is used at full size
// iPhone Liquid Glass: which mark paths (by order) make one glass piece, back to front.
const GLASS_PIECES = [['back-pin', [0]], ['front-pin', [1]]];

const svg = readFileSync('docs/logo/logo.svg', 'utf8');
const all = [...svg.matchAll(/<path\s([^>]*?)\/>/g)].map(([, attrs]) => {
  const a = Object.fromEntries([...attrs.matchAll(/([\w-]+)="([^"]*)"/g)].map(([, k, v]) => [k, v]));
  return {
    d: a.d.replace(/\s+/g, ' ').trim(),
    stroke: a.stroke ? Number(a['stroke-width']) : null,
    evenOdd: a['fill-rule'] === 'evenodd',
    opacity: a.opacity ? Number(a.opacity) : 1,
    glow: a['data-role'] === 'glow',
  };
});
const paths = all.filter((p) => !p.glow); // the mark
const glows = all.filter((p) => p.glow); // the light-shift copies
if (!paths.length) throw new Error('logo.svg has no mark paths');
const round = (n) => Math.round(n * 1000) / 1000;

// Android vector drawables -----------------------------------------------------------------------
const androidPaths = (color, indent) =>
  paths.map((p) => {
    const alpha = p.opacity < 1 ? `\n${indent}    android:${p.stroke ? 'strokeAlpha' : 'fillAlpha'}="${p.opacity}"` : '';
    return p.stroke
      ? `${indent}<path\n${indent}    android:pathData="${p.d}"\n${indent}    android:strokeColor="${color}"\n${indent}    android:strokeWidth="${p.stroke}"\n${indent}    android:strokeLineCap="round"\n${indent}    android:strokeLineJoin="round"${alpha} />`
      : `${indent}<path\n${indent}    android:pathData="${p.d}"\n${indent}    android:fillColor="${color}"${p.evenOdd ? `\n${indent}    android:fillType="evenOdd"` : ''}${alpha} />`;
  }).join('\n');

// The glassy edge: a thin white line on each pin, a gradient from its top-left (bright) to its bottom (faint).
const bbox = (d) => {
  const n = d.match(/-?\d*\.?\d+/g).map(Number);
  const xs = n.filter((_, i) => i % 2 === 0), ys = n.filter((_, i) => i % 2 === 1);
  return [Math.min(...xs), Math.min(...ys), Math.max(...xs), Math.max(...ys)];
};
const EDGE_STOPS = [[0, 1], [0.35, 0.25], [0.6, 0.06], [1, 0.6]];
const hexAlpha = (a) => Math.round(a * EDGE.opacity * 255).toString(16).padStart(2, '0').toUpperCase();
const androidEdges = (indent) => paths.map((p) => {
  const [x0, y0, x1, y1] = bbox(p.d);
  return `${indent}<path
${indent}    android:pathData="${p.d}"
${indent}    android:strokeWidth="${EDGE.width}"
${indent}    android:strokeLineJoin="round">
${indent}    <aapt:attr name="android:strokeColor">
${indent}        <gradient android:type="linear" android:startX="${round(x0 + (x1 - x0) * 0.1)}" android:startY="${round(y0)}" android:endX="${round(x0 + (x1 - x0) * 0.85)}" android:endY="${round(y1)}">
${EDGE_STOPS.map(([o, a]) => `${indent}            <item android:offset="${o}" android:color="#${hexAlpha(a)}FFFFFF" />`).join('\n')}
${indent}        </gradient>
${indent}    </aapt:attr>
${indent}</path>`;
}).join('\n');

function vector({ size, viewport, scale, offset, color, comment, edges = false }) {
  return `<?xml version="1.0" encoding="utf-8"?>
<!-- ${comment} Made by docs/logo/build-logo.mjs from docs/logo/logo.svg: don't edit by hand. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"${edges ? '\n    xmlns:aapt="http://schemas.android.com/aapt"' : ''}
    android:width="${size}dp"
    android:height="${size}dp"
    android:viewportWidth="${viewport}"
    android:viewportHeight="${viewport}">
    <group
        android:scaleX="${scale}"
        android:scaleY="${scale}"
        android:translateX="${offset}"
        android:translateY="${offset}">
${androidPaths(color, '        ')}${edges ? `\n${androidEdges('        ')}` : ''}
    </group>
</vector>
`;
}

// Adaptive icons: a 108 dp layer, 72 dp of it visible. The logo's 100 box fills the visible 72 dp, as on the canvas.
const fgScale = (72 * MARK_SCALE) / 100;
const fgOffset = (108 - 100 * fgScale) / 2;
writeFileSync('androidApp/src/main/res/drawable-v24/ic_launcher_foreground.xml',
  vector({ size: 108, viewport: 108, scale: round(fgScale), offset: round(fgOffset), color: MARK, edges: true, comment: 'Launcher icon: the two pins over ic_launcher_background (white with the glow).' }));
writeFileSync('androidApp/src/main/res/drawable/ic_launcher_monochrome.xml',
  vector({ size: 108, viewport: 108, scale: round(fgScale), offset: round(fgOffset), color: '#FF000000', comment: 'Themed launcher icon (Android 13+): the pins alone, the system colours them.' }));
// Status bar: the pins alone in white, as large as the 24 dp icon allows.
const [mx0, my0, mx1, my1] = paths.map((p) => bbox(p.d)).reduce((a, b) => [Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.max(a[2], b[2]), Math.max(a[3], b[3])]);
const nScale = 22 / Math.max(mx1 - mx0, my1 - my0);
writeFileSync('androidApp/src/main/res/drawable/ic_notification.xml',
  vector({ size: 24, viewport: 24, scale: round(nScale), offset: 0, color: '#FFFFFFFF', comment: 'Push icon: the pins in white (Android tints them).' })
    .replace(/android:translateX="0"\n(\s+)android:translateY="0"/, `android:translateX="${round(12 - ((mx0 + mx1) / 2) * nScale)}"\n$1android:translateY="${round(12 - ((my0 + my1) / 2) * nScale)}"`));
// The background layer is a picture (the glow is blurred, which vector drawables can't do): mipmap-*/ic_launcher_background.png.
rmSync('androidApp/src/main/res/drawable/ic_launcher_background.xml', { force: true });

// Compose: PinigleLogo, cropped to the mark's box so it sizes like a Material icon. One colour, tinted by the caller.
const kt = paths.map((p) => p.stroke
  ? `        .addPath(addPathNodes("${p.d}"), stroke = SolidColor(Color.Black), strokeLineWidth = ${p.stroke}f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round${p.opacity < 1 ? `, strokeAlpha = ${p.opacity}f` : ''})`
  : `        .addPath(addPathNodes("${p.d}"), fill = SolidColor(Color.Black)${p.evenOdd ? ', pathFillType = PathFillType.EvenOdd' : ''}${p.opacity < 1 ? `, fillAlpha = ${p.opacity}f` : ''})`).join('\n');
const side = Math.ceil(Math.max(mx1 - mx0, my1 - my0)) + 2;
const cx = (mx0 + mx1) / 2, cy = (my0 + my1) / 2;
writeFileSync('core/designsystem/src/commonMain/kotlin/com/falcon/tripingly/core/designsystem/component/TripinlyLogo.kt', `package com.falcon.tripingly.core.designsystem.component

${['Color', ...(paths.some((p) => p.evenOdd) ? ['PathFillType'] : []), 'SolidColor', ...(paths.some((p) => p.stroke) ? ['StrokeCap', 'StrokeJoin'] : [])].map((n) => `import androidx.compose.ui.graphics.${n}`).join('\n')}
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The app's logo (the two pins) in one colour, tinted by whoever draws it (sign-in, Pro). Made by
 * docs/logo/build-logo.mjs from docs/logo/logo.svg, like every launcher and push icon: don't edit by hand.
 */
val TripinlyLogo: ImageVector by lazy {
    ImageVector.Builder(name = "TripinlyLogo", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = ${side}f, viewportHeight = ${side}f)
        .addGroup(translationX = ${round(side / 2 - cx)}f, translationY = ${round(side / 2 - cy)}f)
${kt}
        .clearGroup()
        .build()
}
`);

// Full-colour pictures (old Android launchers, Android background layer, iPhone launch screen, iPhone glow) -------------
const innerPaths = paths.map((p) => p.stroke
  ? `<path d="${p.d}" fill="none" stroke="currentColor" stroke-width="${p.stroke}" stroke-linecap="round" stroke-linejoin="round" opacity="${p.opacity}"/>`
  : `<path d="${p.d}" fill="currentColor"${p.evenOdd ? ' fill-rule="evenodd"' : ''} opacity="${p.opacity}"/>`);
const g = (GLOW_ANGLE * Math.PI) / 180;
const glowDefs = `<linearGradient id="glow" gradientUnits="userSpaceOnUse" x1="${round(50 - 50 * Math.sin(g))}" y1="${round(50 + 50 * Math.cos(g))}" x2="${round(50 + 50 * Math.sin(g))}" y2="${round(50 - 50 * Math.cos(g))}">` +
  GLOW.map((c, i) => `<stop offset="${round(i / (GLOW.length - 1))}" stop-color="${c}"/>`).join('') + '</linearGradient>' +
  `<filter id="blur" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="${GLOW_BLUR}"/></filter>` +
  `<linearGradient id="edge" x1="0.1" y1="0" x2="0.85" y2="1">${EDGE_STOPS.map(([o, a]) => `<stop offset="${o}" stop-color="#fff" stop-opacity="${round(a * EDGE.opacity)}"/>`).join('')}</linearGradient>`;
const glowSvg = `<g filter="url(#blur)">${glows.map((p) => `<path d="${p.d}" fill="url(#glow)" opacity="${p.opacity}"/>`).join('')}</g>`;
const edgeSvg = paths.map((p) => `<path d="${p.d}" fill="none" stroke="url(#edge)" stroke-width="${EDGE.width}" stroke-linejoin="round"/>`).join('');
// layers: which parts to draw. scale: the 100 box's share of the picture.
const picture = ({ background, mark, layers = ['glow', 'mark'], scale = MARK_SCALE }) => {
  const o = (100 - 100 / scale) / 2;
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="${round(o)} ${round(o)} ${round(100 / scale)} ${round(100 / scale)}" width="100%" height="100%" style="color:${mark};display:block"><defs>${glowDefs}</defs>` +
    (background ? `<rect x="-100" y="-100" width="300" height="300" fill="${background}"/>` : '') +
    (layers.includes('glow') ? glowSvg : '') + (layers.includes('mark') ? innerPaths.join('') + edgeSvg : '') + '</svg>';
};
const icon = ({ size, radius, ...look }) =>
  `<div style="width:${size}px;height:${size}px;border-radius:${radius};overflow:hidden">${picture(look)}</div>`;

const browser = await chromium.launch();
const page = await browser.newPage();
async function png(path, size, html) {
  await page.setViewportSize({ width: size, height: size });
  await page.setContent(`<body style="margin:0;background:transparent">${html}</body>`);
  await page.screenshot({ path, omitBackground: true, clip: { x: 0, y: 0, width: size, height: size } });
}
const densities = { mdpi: 1, hdpi: 1.5, xhdpi: 2, xxhdpi: 3, xxxhdpi: 4 };
for (const [d, k] of Object.entries(densities)) {
  const size = 48 * k;
  await png(`androidApp/src/main/res/mipmap-${d}/ic_launcher.png`, size, icon({ size, radius: '18%', background: BACKGROUND, mark: MARK }));
  await png(`androidApp/src/main/res/mipmap-${d}/ic_launcher_round.png`, size, icon({ size, radius: '50%', background: BACKGROUND, mark: MARK }));
  // Adaptive background layer: 108 dp, of which the middle 72 dp show; the glow sits where the 100 box puts it.
  await png(`androidApp/src/main/res/mipmap-${d}/ic_launcher_background.png`, 108 * k,
    icon({ size: 108 * k, radius: '0', background: BACKGROUND, mark: MARK, layers: ['glow'], scale: 72 / 108 }));
}
// iPhone launch screen, like Android's splash (Theme.Tripinly.Starting): the icon in a 160 pt circle in the middle
// of the app's background colour, shown until the app draws its first frame.
const launch = 'iosApp/iosApp/Assets.xcassets';
mkdirSync(`${launch}/LaunchLogo.imageset`, { recursive: true });
for (const scale of [1, 2, 3]) {
  await png(`${launch}/LaunchLogo.imageset/launch-logo@${scale}x.png`, 160 * scale, icon({ size: 160 * scale, radius: '50%', background: BACKGROUND, mark: MARK }));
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

// iPhone: an Icon Composer file (iOS 26 Liquid Glass; Xcode 26 makes the flat icons for older iOS from it). The
// background is a fill, the glow a picture, the pins glass pieces on top, so iOS adds the shine on their edges, the
// depth and the Dark, Tinted and Clear looks itself. Format: icon.json + Assets/, as Icon Composer saves it.
const iconDir = 'iosApp/iosApp/AppIcon.icon';
rmSync(iconDir, { recursive: true, force: true });
mkdirSync(`${iconDir}/Assets`, { recursive: true });
await png(`${iconDir}/Assets/glow.png`, 1024, picture({ mark: MARK, layers: ['glow'] }));
await browser.close();
const srgb = (hex) => `srgb:${[1, 3, 5].map((i) => round(parseInt(hex.slice(i, i + 2), 16) / 255)).join(',')},1`;
const usedPaths = GLASS_PIECES.flatMap(([, indexes]) => indexes).sort();
if (usedPaths.join() !== paths.map((_, i) => i).join()) throw new Error('GLASS_PIECES must use every mark path once');
const offset = (1024 * (1 - MARK_SCALE)) / 2;
for (const [name, indexes] of GLASS_PIECES) {
  const piece = indexes.map((i) => innerPaths[i].replace(/ opacity="[^"]*"/, '')).join('').replaceAll('currentColor', '#FFFFFF');
  writeFileSync(`${iconDir}/Assets/${name}.svg`, `<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" viewBox="0 0 1024 1024">` +
    `<g transform="translate(${round(offset)} ${round(offset)}) scale(${round(1024 * MARK_SCALE / 100)})">${piece}</g></svg>\n`);
}
writeFileSync(`${iconDir}/icon.json`, JSON.stringify({
  fill: { solid: srgb(BACKGROUND) },
  'fill-specializations': [{ appearance: 'dark', value: { solid: srgb(DARK_BACKGROUND) } }],
  groups: [
    // Back to front: the glow (a picture, no glass), then each pin as its own glass piece.
    { name: 'glow', layers: [{ name: 'glow', 'image-name': 'glow.png' }], specular: false, translucency: { enabled: false, value: 0 } },
    ...GLASS_PIECES.map(([name, indexes]) => ({
      name,
      layers: [{
        name, 'image-name': `${name}.svg`,
        fill: { solid: srgb(MARK) },
        'fill-specializations': [{ appearance: 'dark', value: { solid: srgb(DARK_MARK) } }],
        opacity: paths[indexes[0]].opacity,
      }],
      specular: true,
      shadow: { kind: 'neutral', opacity: 0.5 },
      translucency: { enabled: true, value: 0.2 },
      // Tinted and Clear paint the mark grey, so it needs to be clearer for the shine to show (Shahin, 2026-12-14).
      'translucency-specializations': [{ appearance: 'tinted', value: { enabled: true, value: 0.8 } }],
    })),
  ],
  'supported-platforms': { squares: 'shared' },
}, null, 2) + '\n');
console.log('Made every icon from docs/logo/logo.svg.');
