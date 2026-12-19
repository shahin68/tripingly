// Writes the app's icons from docs/icons/kit.js (see README.md). Run from the repo root:
//   node docs/icons/build-icons.mjs
// kit.js is the approved icon kit as drawn on the "Icon kit" canvas: PARTS drawn once, ICONS made of parts.
import { readFileSync, writeFileSync } from 'node:fs';
import vm from 'node:vm';

const OUT = 'core/designsystem/src/commonMain/kotlin/com/falcon/tripingly/core/designsystem/component/TripinlyIcons.kt';

const ctx = {};
vm.createContext(ctx);
vm.runInContext(readFileSync('docs/icons/kit.js', 'utf8') + ';this.kit = { PARTS, ICONS, ON_ICONS, GAP, getPart };', ctx);
const { ICONS, ON_ICONS, GAP, getPart } = ctx.kit;

// The screens' icons, in groups. Every kit icon not named k_ must be here; k_ icons are the kinds (KindIcons).
const GROUPS = [
  ['Actions and navigation', ['Back', 'Close', 'Add', 'Check', 'CheckCircle', 'Search', 'Settings', 'MoreVert', 'MoreHoriz',
    'ChevronRight', 'ChevronDown', 'ChevronUp', 'ArrowUp', 'Swap', 'OpenInNew', 'Leave', 'Refresh', 'Filter', 'FilterOff', 'Edit',
    'Delete', 'ClearAll', 'Remove', 'Share', 'Link', 'Send', 'Grid']],
  ['Status and safety', ['Info', 'Error', 'Flag', 'Report', 'Block', 'Hidden', 'Lock', 'Public', 'Email', 'Username', 'Birthday',
    'Notifications', 'Sparkle', 'Verified', 'Star', 'Vote', 'CleanUp']],
  ['On and off: the solid one shows it is on', ['Flame', 'FlameOn', 'Heart', 'HeartOn', 'Bookmark', 'BookmarkOn', 'BookmarkRemove',
    'NearMe', 'NearMeOn', 'Layers', 'LayersOff', 'TripOn', 'ExploreOn', 'PersonOn']],
  ['People', ['Person', 'PersonAdd', 'PersonRemove', 'PersonCheck', 'Group', 'Community', 'PersonPin', 'Comment']],
  ['Trips, maps and routes', ['Trip', 'Explore', 'TravelExplore', 'Map', 'Spotlight', 'SpotlightOff', 'Place', 'PinDrop', 'MyLocation', 'FitView',
    'GpsOff', 'LocationOff', 'Directions', 'RouteStart', 'Website', 'Calendar', 'EditDates', 'Schedule']],
  ['Photos', ['Camera', 'AddAPhoto', 'AddPhoto', 'Photos']],
  ['Ways to travel', ['Walk', 'Bike', 'Car', 'Tram', 'Train', 'Subway', 'Bus', 'Boat', 'Transit']],
  ['Kinds of address in search', ['House', 'Street', 'Village', 'District', 'City']],
];
// Icons that point a way: drawn mirrored in right-to-left languages, as Material's AutoMirrored ones were.
const MIRRORED = new Set(['Back', 'ChevronRight', 'OpenInNew', 'Leave', 'Send', 'Comment', 'Walk', 'Bike']);

const named = GROUPS.flatMap(([, names]) => names);
const missing = Object.keys(ICONS).filter((n) => !n.startsWith('k_') && !named.includes(n));
const unknown = named.filter((n) => !ICONS[n]);
if (missing.length || unknown.length) throw new Error(`groups out of date: missing ${missing}, unknown ${unknown}`);

const num = (v) => {
  const s = String(+(+v).toFixed(4));
  return (s.includes('.') || s.includes('e') ? s : s + '.0') + 'f';
};
const str = (s) => {
  if (/["\\$]/.test(s)) throw new Error('path needs escaping: ' + s);
  // long decimals from the kit's arithmetic, cut to 3 places
  return `"${s.replace(/\s+/g, ' ').trim().replace(/\d+\.\d{4,}/g, (n) => String(+(+n).toFixed(3)))}"`;
};
const list = (a, f) => (a && a.length ? `listOf(${a.map(f).join(', ')})` : null);
const circle = ([x, y, r]) => `LineCircle(${num(x)}, ${num(y)}, ${num(r)})`;

// One Kotlin value per part as used ("calendar:bare" is the calendar without its marks).
const partName = (p) => p.replace(/:(\w)/, (_, c) => c.toUpperCase());
const used = [...new Set(Object.values(ICONS).flatMap((ls) => ls.map((l) => l.p)))].sort();
const partVals = used.map((p) => {
  const part = getPart(p);
  const args = [
    ['body', list(part.body, str)], ['offPaths', list(part.offPaths, str)], ['out', list(part.out, str)],
    ['inl', list(part.inl, str)], ['holes', list(part.holes, circle)], ['dots', list(part.dots, circle)],
    ['fills', list(part.fills, str)], ['cuts', list(part.cuts, str)], ['cutFills', list(part.cutFills, str)],
    ['weight', part.w && part.w !== 1 ? num(part.w) : null],
  ].filter(([, v]) => v !== null).map(([k, v]) => `${k} = ${v}`);
  return `    val ${partName(p)} = LinePart(${args.join(', ')})`;
});

const isPlain = (l) => !l.x && !l.y && l.k === 1 && !l.knock;
const layer = (l) => {
  const knock = l.knock === true ? num(GAP) : typeof l.knock === 'number' ? num(l.knock) : null;
  const args = [`Parts.${partName(l.p)}`];
  if (!isPlain(l)) args.push(num(l.x), num(l.y), num(l.k));
  if (knock !== null) args.push(`knock = ${knock}`);
  return `LineLayer(${args.join(', ')})`;
};
const key = (ls) => JSON.stringify(ls);
const icon = (n) => {
  const ls = ICONS[n];
  const opts = [];
  if (ON_ICONS[n]) opts.push('isOn = true');
  if (MIRRORED.has(n)) opts.push('isMirrored = true');
  // Plain parts on top of each other: lineIcon(parts); moved, scaled or knocking layers: LineIcon(layers)
  return ls.every(isPlain)
    ? `lineIcon(${[...ls.map((l) => `Parts.${partName(l.p)}`), ...opts].join(', ')})`
    : `LineIcon(${[`listOf(${ls.map(layer).join(', ')})`, ...opts].join(', ')})`;
};

// Kinds drawn the same as a screen icon are that icon (one look, one resource): appIcon() names it directly.
const screenByLayers = new Map(named.filter((n) => !ON_ICONS[n]).map((n) => [key(ICONS[n]), n]));
const kinds = Object.keys(ICONS).filter((n) => n.startsWith('k_') && !screenByLayers.has(key(ICONS[n])));
const kindName = (n) => n.slice(2).split('_').map((w) => w[0].toUpperCase() + w.slice(1)).join('');
const kindsSame = Object.keys(ICONS).filter((n) => n.startsWith('k_') && screenByLayers.has(key(ICONS[n])))
  .map((n) => `${n} = ${screenByLayers.get(key(ICONS[n]))}`);

const kt = `// Generated by docs/icons/build-icons.mjs from docs/icons/kit.js. Don't edit by hand: change the kit and run it again.
package com.falcon.tripingly.core.designsystem.component

import androidx.compose.ui.graphics.painter.Painter

/**
 * The app's one set of icons, our own drawings (Shahin, 2026-12-15: the icon kit, style 3 Regular line): every icon on
 * a screen comes from here, one entry for each look, so the same picture is never two resources. Each is drawn from
 * shared parts, so a part (the camera, the pin) looks the same in every icon that has it. Lines are one weight, 1.5 dp
 * at every size ([LineIcon]); an icon is solid only to say that something is on (a flame given, a trip saved). The
 * kinds of places, which the server names by ID, are in [KindIcons] behind [appIcon]. A new icon is drawn in the kit
 * first, then this file is made again.
 */
object TripinlyIcons {
${GROUPS.map(([title, names]) => `    // ${title}\n${names.map((n) => `    val ${n}: Painter = ${icon(n)}`).join('\n')}`).join('\n\n')}
}

/** Kinds of places drawn only for them; a kind drawn like a screen icon uses that icon (${kindsSame.join(', ')}). */
internal object KindIcons {
${kinds.map((n) => `    val ${kindName(n)}: Painter = ${icon(n)}`).join('\n')}
}

/** Every part of the kit, drawn once. */
private object Parts {
${partVals.join('\n')}
}

/** Every part, for the tests. */
internal val LineParts: List<LinePart>
    get() = listOf(
${used.map((p) => `        Parts.${partName(p)},`).join('\n')}
    )
`;
writeFileSync(OUT, kt);
console.log(`${named.length} icons, ${kinds.length} kinds, ${used.length} parts -> ${OUT}`);
