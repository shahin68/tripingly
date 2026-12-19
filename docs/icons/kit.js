// Tripinly icon kit, style 3 Regular line (Shahin 2026-12-14 22:55).
// One 24 grid, one 1.75 line with round ends. On = the body fills in solid, inside lines cut out.
// A PART is drawn once: body = closed outlines (fill when on), out = open lines, inl = lines inside the body
// (cut out when on), holes = circles inside (cut out when on), dots = small solid dots.
// An ICON is a list of layers [part, x, y, scale, knock]. knock = the layer cuts a gap into the layers under it.
const W = 1.75, GAP = 1.5;
const rr = (x, y, w, h, r) => `M${x + r} ${y}h${w - 2 * r}a${r} ${r} 0 0 1 ${r} ${r}v${h - 2 * r}a${r} ${r} 0 0 1-${r} ${r}h-${w - 2 * r}a${r} ${r} 0 0 1-${r}-${r}v-${h - 2 * r}a${r} ${r} 0 0 1 ${r}-${r}z`;
const ci = (cx, cy, r) => `M${cx - r} ${cy}a${r} ${r} 0 1 0 ${2 * r} 0a${r} ${r} 0 1 0-${2 * r} 0z`;
const f1 = (n) => +n.toFixed(2);
function starPath(cx, cy, R, r) {
  let d = '';
  for (let i = 0; i < 10; i++) {
    const a = -Math.PI / 2 + i * Math.PI / 5, rad = i % 2 ? r : R;
    d += (i ? 'L' : 'M') + f1(cx + rad * Math.cos(a)) + ' ' + f1(cy + rad * Math.sin(a));
  }
  return d + 'z';
}
function gearPath(cx, cy, R, r, n) {
  let d = '';
  const step = 2 * Math.PI / n, tw = step * 0.22;
  for (let i = 0; i < n; i++) {
    const a = i * step - Math.PI / 2;
    const pts = [[r, a - step / 2 + tw * .9], [R, a - tw], [R, a + tw], [r, a + step / 2 - tw * .9]];
    pts.forEach(([rad, an], j) => { d += (i || j ? 'L' : 'M') + f1(cx + rad * Math.cos(an)) + ' ' + f1(cy + rad * Math.sin(an)); });
  }
  return d + 'z';
}
const P = (o) => Object.assign({ body: [], out: [], inl: [], holes: [], dots: [], fills: [], cuts: [] }, o); // offPaths: drawn instead of body when off; fills: solid shapes inside (cut when on); cuts: lines cut only when on (not drawn when off), may run past the edge for clean openings; cutFills: areas cut only when on; w: stroke weight factor for this part

// ---------- THE PARTS (drawn once) ----------
const PARTS = {
  pin: P({ body: ['M19 10c0 4.6-4.6 9.3-6.3 10.8a1.05 1.05 0 0 1-1.4 0C9.6 19.3 5 14.6 5 10a7 7 0 0 1 14 0z'], holes: [[12, 10, 2.5]] }),
  person: P({ body: [ci(12, 7.4, 3.7), rr(4.8, 14, 14.4, 6.5, 3.25)] }), // option G Pill body, picked 2026-12-14
  // 02:15 own part for Spot by (PersonPin), shown as S1 until picked
  // S1 picked 2026-12-15: pin with a small solid person inside
  spotBy: P({"body": ["M19 10c0 4.6-4.6 9.3-6.3 10.8a1.05 1.05 0 0 1-1.4 0C9.6 19.3 5 14.6 5 10a7 7 0 0 1 14 0z"], "fills": ["M10.3 7.9a1.7 1.7 0 1 0 3.4 0a1.7 1.7 0 1 0 -3.4 0z", "M10.85 10.9h2.3a1.55 1.55 0 0 1 1.55 1.55v0a1.55 1.55 0 0 1 -1.55 1.55h-2.3a1.55 1.55 0 0 1 -1.55 -1.55v-0a1.55 1.55 0 0 1 1.55 -1.55z"]}),
  camera: P({ body: ['M3.5 9.6A2.6 2.6 0 0 1 6.1 7h2.1l1.2-1.8a1.6 1.6 0 0 1 1.3-.7h2.6a1.6 1.6 0 0 1 1.3.7L15.8 7h2.1a2.6 2.6 0 0 1 2.6 2.6v7.8a2.6 2.6 0 0 1-2.6 2.6H6.1a2.6 2.6 0 0 1-2.6-2.6z'], inl: [ci(12, 13.3, 3.5)], dots: [[17.2, 10.1, .9]] }),
  photo: P({ body: [rr(3.5, 5, 17, 14, 2.5)], inl: ['M4.4 15.5l3.7-3.6 3.7 3.5 2.6-2.5 5.2 3.4'], holes: [[15.6, 9.4, 1.5]] }),
  heart: P({ body: ['M10.96 19.05L10.77 18.87C6.39 14.9 3.5 12.28 3.5 9.07C3.5 6.45 5.56 4.4 8.18 4.4C9.28 4.4 10.34 4.78 11.2 5.42Q12 6.17 12.8 5.42C13.66 4.78 14.72 4.4 15.82 4.4C18.44 4.4 20.5 6.45 20.5 9.07C20.5 12.28 17.61 14.9 13.23 18.88L13.04 19.06Q12 19.99 10.96 19.05z'] }),
  // flame: H4 Material, turned the other way (Shahin 12-15)
  flame: P({"body": ["M8.4 7l.4.5C9.86 8.82 12 8.07 12 6.37V3.4S19.2 7 19.2 13.3c0 3.98-3.22 7.2-7.2 7.2s-7.2-3.22-7.2-7.2c0-2.66 1.45-5.06 3.6-6.3z"], "out": [], "inl": ["M12 11.49l-1.53 1.5c-0.4 0.4 -0.63 0.93 -0.63 1.49C9.84 15.65 10.81 16.6 12 16.6s2.16 -0.95 2.16 -2.12c0 -0.56 -0.22 -1.09 -0.63 -1.49Z"], "holes": [], "dots": [], "fills": [], "cuts": []}),
  bell: P({ body: ['M6 16.8V11a6 6 0 0 1 12 0v5.8l1.3 1.4H4.7z'], out: ['M10 20.6a2.2 2.2 0 0 0 4 0', 'M3.5 7.5c.5-1.6 1.4-3 2.7-4', 'M20.5 7.5c-.5-1.6-1.4-3-2.7-4'] }),
  bookmark: P({ body: ['M5.5 6.9Q5.5 3.5 8.9 3.5L15.1 3.5Q18.5 3.5 18.5 6.9L18.5 18.3Q18.5 20.5 16.64 19.33L13.69 17.47Q12 16.4 10.31 17.47L7.36 19.33Q5.5 20.5 5.5 18.3z'] }),
  browser: P({"body": ["M5.7 4.5h12.6a3.2 3.2 0 0 1 3.2 3.2v8.6a3.2 3.2 0 0 1 -3.2 3.2h-12.6a3.2 3.2 0 0 1 -3.2 -3.2v-8.6a3.2 3.2 0 0 1 3.2 -3.2z"], "inl": ["M3.4 9.6h17.2", "M13.4 12.9h5.2", "M13.4 16.2h3.6"], "fills": ["M6.4 12.1h3.4a1 1 0 0 1 1 1v2.9a1 1 0 0 1 -1 1h-3.4a1 1 0 0 1 -1 -1v-2.9a1 1 0 0 1 1 -1z"], "dots": [[6, 7.05, 0.85], [8.8, 7.05, 0.85], [11.6, 7.05, 0.85]]}), // Website's own icon: Z1 web page picked 2026-12-15
  calendar: P({ body: ['M8 5H16A4 4 0 0 1 20 9V16.5A4 4 0 0 1 16 20.5H8A4 4 0 0 1 4 16.5V9A4 4 0 0 1 8 5Z'], out: ['M8.5 3.2v3.4', 'M15.5 3.2v3.4'], inl: ['M4.9 10h14.2'], dots: [[8, 13.8, 1], [12, 13.8, 1], [16, 13.8, 1], [8, 17.2, 1], [12, 17.2, 1]] }), // C2 picked 2026-12-15: square soft body, the shape for every square icon
  // M2 picked 2026-12-15: like the Material globe, softer land (fills)
  globe: P({ body: [ci(12, 12, 8.5)], fills: ['M4.58 10.3L8.68 14.41C8.97 14.7 9.13 15.09 9.13 15.5V15.81C9.13 16.86 9.99 17.71 11.03 17.71V19.55A7.62 7.62 0 0 1 4.58 10.3Z', 'M17.61 17.14C17.36 16.37 16.66 15.81 15.8 15.81H15.6C15.19 15.81 14.85 15.47 14.85 15.06V13.4C14.85 12.63 14.22 12 13.45 12H9.08C8.58 12 8.18 11.6 8.18 11.1C8.18 10.55 8.63 10.1 9.18 10.1H10.09C10.57 10.1 10.94 9.67 10.94 9.14V8.14C10.94 7.64 11.34 7.24 11.84 7.24H12.94C13.99 7.24 14.85 6.38 14.85 5.33V4.94A7.62 7.62 0 0 1 17.61 17.14Z'] }),
  // F1 picked 2026-12-15: round body, shackle meets the ring, keyhole in the middle
  lock: P({ body: ['M6 14.5a6 6 0 1 0 12 0a6 6 0 1 0 -12 0z'], out: ['M9 9.3V7a3 3 0 0 1 6 0v2.3'], inl: ['M12 13.6v1.8'] }),
  // 2026-12-15 Shahin: eye of F, Hidden = closed eye of G (no slash)
  eye: P({ body: ['M3.4 13.9a1.8 1.8 0 0 1 0-1.8C5.5 8.9 8.6 6.8 12 6.8s6.5 2.1 8.6 5.3a1.8 1.8 0 0 1 0 1.8c-2.1 3.2-5.2 5.3-8.6 5.3s-6.5-2.1-8.6-5.3z'], out: ['M12 2.6v1.6', 'M6.9 3.6l.8 1.4', 'M17.1 3.6l-.8 1.4'], holes: [[12, 13, 2.8]] }),
  eyeClosed: P({ body: [], out: ['M3.5 10.5c2.2 3 5 4.5 8.5 4.5s6.3-1.5 8.5-4.5', 'M6.3 13.5l-1.5 2.1', 'M12 15v2.6', 'M17.7 13.5l1.5 2.1', 'M9 14.6l-.8 2.4', 'M15 14.6l.8 2.4'] }),
  // W4 picked 2026-12-15: rolling luggage, short handle, wheel legs, calendar size
  backpack: P({ body: ['M10 6h4a5 5 0 0 1 5 5v7a2.5 2.5 0 0 1-2.5 2.5h-9A2.5 2.5 0 0 1 5 18v-7a5 5 0 0 1 5-5z'], out: ['M9.6 6V4.8a2.4 2.4 0 0 1 4.8 0V6'], inl: ['M9.4 13.6h5.2a1 1 0 0 1 1 1v2.2a1 1 0 0 1-1 1H9.4a1 1 0 0 1-1-1v-2.2a1 1 0 0 1 1-1z'] }),
  // T3 picked 2026-12-15: treasure map, calendar shape, winding path to the X
  map: P({"body": ["M8 5h8a4 4 0 0 1 4 4v7.5a4 4 0 0 1-4 4H8a4 4 0 0 1-4-4V9a4 4 0 0 1 4-4z"], "inl": ["M14.2 8.3l2.6 2.6", "M16.8 8.3l-2.6 2.6"], "dots": [[7.4, 16.7, 0.75], [9.6, 16.6, 0.75], [11.5, 15.6, 0.75], [12.0, 13.5, 0.75], [13.2, 11.7, 0.75]]}),
  // G1 hot air balloon picked 2026-12-15, seat widened to 5.6 (key stays 'compass')
  // G1 picked 2026-12-15: hot air balloon from round 2
  compass: P({"body": ["M12 2.65a7.34 7.34 0 0 1 7.34 7.34c0 3.28 -2.6 5.76 -4.86 7.34h-4.97C7.25 15.76 4.66 13.27 4.66 9.99A7.34 7.34 0 0 1 12 2.65Z"], "inl": ["M12 3.67c-1.81 1.92 -2.71 4.07 -2.71 6.55 0 2.37 0.9 4.41 1.81 6.1", "M12 3.67c1.81 1.92 2.71 4.07 2.71 6.55 0 2.37 -0.9 4.41 -1.81 6.1"], "out": ["M9.6 20.6h4.8"]}), // N2 picked 2026-12-15: biggest balloon (G1 x1.13), dash seat
  // C picked 2026-12-15: round bubble with three dots
  bubble: P({ body: ['M7.85 19.19A8.3 8.3 0 1 0 4.81 16.15L3.9 20.1z'], dots: [[8.4, 12, 1], [12, 12, 1], [15.6, 12, 1]] }),
  // B picked 2026-12-15: shorter handle, shine cut out when on
  magnifier: P({ body: [ci(11.2, 11.2, 7)], out: ['M16.15 16.15l3.45 3.45'], inl: ['M7.2 11.2a4 4 0 0 1 4-4'] }),
  // R2 picked 2026-12-15: rounder tips (r1.5, inner 0.6)
  star: P({ body: ['M11.38 5.06Q12 3.7 12.62 5.06L14.28 8.68Q14.53 9.22 15.12 9.29L19.07 9.75Q20.56 9.92 19.46 10.93L16.53 13.62Q16.09 14.03 16.21 14.62L16.99 18.51Q17.29 19.98 15.98 19.24L12.52 17.29Q12 17 11.48 17.29L8.02 19.24Q6.71 19.98 7.01 18.51L7.79 14.62Q7.91 14.03 7.47 13.62L4.54 10.93Q3.44 9.92 4.93 9.75L8.88 9.29Q9.47 9.22 9.72 8.68Z'] }),
  // P1 picked 2026-12-15: rounded-tip sparkle + two small pluses
  sparkle: P({ body: ['M9.28 7.92Q9.5 6.8 9.72 7.92L9.77 8.09L9.92 8.6L10.1 9.08L10.3 9.54L10.53 9.97L10.78 10.38L11.05 10.76L11.35 11.11L11.67 11.45L12.02 11.75L12.39 12.03L12.79 12.29L13.21 12.52L13.66 12.73L14.14 12.92L14.64 13.08L14.98 13.18Q16.1 13.4 14.98 13.62L14.81 13.67L14.3 13.82L13.82 14L13.36 14.2L12.93 14.43L12.52 14.68L12.14 14.95L11.79 15.25L11.45 15.57L11.15 15.92L10.87 16.29L10.61 16.69L10.38 17.11L10.17 17.56L9.98 18.04L9.82 18.54L9.72 18.88Q9.5 20 9.28 18.88L9.23 18.71L9.08 18.2L8.9 17.72L8.7 17.26L8.47 16.83L8.22 16.42L7.95 16.04L7.65 15.69L7.33 15.35L6.98 15.05L6.61 14.77L6.21 14.51L5.79 14.28L5.34 14.07L4.86 13.88L4.36 13.72L4.02 13.62Q2.9 13.4 4.02 13.18L4.19 13.13L4.7 12.98L5.18 12.8L5.64 12.6L6.07 12.37L6.48 12.12L6.86 11.85L7.21 11.55L7.55 11.23L7.85 10.88L8.13 10.51L8.39 10.11L8.62 9.69L8.83 9.24L9.02 8.76L9.18 8.26L9.28 7.92Z'], out: ['M18 3.4v5.2', 'M15.4 6h5.2', 'M18.4 16.6v3.2', 'M16.8 18.2h3.2'] }),
  // E6 picked 2026-12-15: C1 chimney, round door, short line window above
  house: P({"body": ["M4.5 12.2Q4.5 10.8 5.55 9.88L10.65 5.39Q12 4.2 13.35 5.39L15.4 7.19V5.1Q15.4 4.4 16.1 4.4H16.9Q17.6 4.4 17.6 5.1V9.13L18.45 9.88Q19.5 10.8 19.5 12.2L19.5 17.8Q19.5 20.4 16.9 20.4L7.1 20.4Q4.5 20.4 4.5 17.8Z"], "inl": ["M10.8 11.4h2.4"], "fills": ["M10.30 20.4V16.70a1.70 1.70 0 0 1 3.40 0V20.4Z"], "cutFills": ["M10.30 19.4h3.40v2.6h-3.40Z"]}), // H2 picked 2026-12-15: Village-style solid arched door 3.4x5.4, cut through the ground when filled
  // B picked 2026-12-15: today's arrow, soft corners
  arrowNav: P({ body: ['M19.41 5.12Q19.8 4.2 18.88 4.59L5.32 10.31Q4.4 10.7 5.35 11.01L10.62 12.74Q11.1 12.9 11.26 13.38L12.99 18.65Q13.3 19.6 13.69 18.68Z'] }),
  // P4 picked 2026-12-15: pin standing on the sheets
  layers: P({"body": ["M16.2 6.4c0 2.76 -2.76 5.58 -3.78 6.48a0.63 0.63 0 0 1 -0.84 0C10.56 11.98 7.8 9.16 7.8 6.4a4.2 4.2 0 0 1 8.4 0z"], "holes": [[12, 6.4, 1.3]], "out": ["M17.14 11.28L17.64 11.54L18.13 11.80L18.63 12.05L19.13 12.31L19.62 12.58L19.94 13.02L19.94 13.58L19.62 14.02L19.13 14.29L18.63 14.55L18.13 14.80L17.63 15.06L17.14 15.32L16.64 15.57L16.14 15.83L15.64 16.09L15.14 16.34L14.64 16.60L14.15 16.86L13.65 17.11L13.15 17.37L12.64 17.61L12.09 17.71L11.54 17.66L11.02 17.46L10.52 17.20L10.02 16.94L9.52 16.69L9.02 16.43L8.52 16.17L8.03 15.92L7.53 15.66L7.03 15.40L6.53 15.15L6.03 14.89L5.53 14.63L5.04 14.38L4.54 14.12L4.13 13.75L4.02 13.21L4.24 12.70L4.70 12.39L5.20 12.14L5.70 11.88L6.20 11.62L6.70 11.37L6.86 11.28", "M4 17.8l7.1 3.6a2 2 0 0 0 1.8 0L20 17.8"]}),
  // F1 picked 2026-12-15: round 3 set 1: flag on a pole with a foot
  flag: P({"body": ["M6 4.4h11l-2.6 4.1 2.6 4.1H6"], "out": ["M6 21V3.8", "M3.5 21h5"]}),
  clock: P({ body: [ci(12, 12, 8.5)], inl: ['M12 7.6V12l3 2'] }),
  // C picked 2026-12-15: badge with a wavy edge + check
  shield: P({ body: ['M20.9 12L20.77 12.58L20.43 13.11L19.94 13.58L19.44 13.99L19.01 14.38L18.74 14.79L18.64 15.28L18.67 15.85L18.73 16.5L18.74 17.17L18.61 17.8L18.29 18.29L17.8 18.61L17.17 18.74L16.5 18.73L15.85 18.67L15.28 18.64L14.79 18.74L14.38 19.01L13.99 19.44L13.58 19.94L13.11 20.43L12.58 20.77L12 20.9L11.42 20.77L10.89 20.43L10.42 19.94L10.01 19.44L9.62 19.01L9.21 18.74L8.72 18.64L8.15 18.67L7.5 18.73L6.83 18.74L6.2 18.61L5.71 18.29L5.39 17.8L5.26 17.17L5.27 16.5L5.33 15.85L5.36 15.28L5.26 14.79L4.99 14.38L4.56 13.99L4.06 13.58L3.57 13.11L3.23 12.58L3.1 12L3.23 11.42L3.57 10.89L4.06 10.42L4.56 10.01L4.99 9.62L5.26 9.21L5.36 8.72L5.33 8.15L5.27 7.5L5.26 6.83L5.39 6.2L5.71 5.71L6.2 5.39L6.83 5.26L7.5 5.27L8.15 5.33L8.72 5.36L9.21 5.26L9.62 4.99L10.01 4.56L10.42 4.06L10.89 3.57L11.42 3.23L12 3.1L12.58 3.23L13.11 3.57L13.58 4.06L13.99 4.56L14.38 4.99L14.79 5.26L15.28 5.36L15.85 5.33L16.5 5.27L17.17 5.26L17.8 5.39L18.29 5.71L18.61 6.2L18.74 6.83L18.73 7.5L18.67 8.15L18.64 8.72L18.74 9.21L19.01 9.62L19.44 10.01L19.94 10.42L20.43 10.89L20.77 11.42Z'], inl: ['M8.8 12.2l2.2 2.2 4.2-4.4'] }),
  // C picked 2026-12-15: 6 soft teeth
  gear: P({ body: ['M9.42 5.69Q9.85 5.44 9.87 4.94L9.92 3.94Q9.94 3.24 10.64 3.24L13.36 3.24Q14.06 3.24 14.08 3.94L14.13 4.94Q14.15 5.44 14.58 5.69L16.17 6.61Q16.61 6.86 17.05 6.63L17.94 6.16Q18.56 5.84 18.91 6.45L20.27 8.79Q20.62 9.4 20.02 9.77L19.17 10.31Q18.75 10.58 18.75 11.08L18.75 12.92Q18.75 13.42 19.17 13.69L20.02 14.23Q20.62 14.6 20.27 15.21L18.91 17.55Q18.56 18.16 17.94 17.84L17.05 17.37Q16.61 17.14 16.17 17.39L14.58 18.31Q14.15 18.56 14.13 19.06L14.08 20.06Q14.06 20.76 13.36 20.76L10.64 20.76Q9.94 20.76 9.92 20.06L9.87 19.06Q9.85 18.56 9.42 18.31L7.83 17.39Q7.39 17.14 6.95 17.37L6.06 17.84Q5.44 18.16 5.09 17.55L3.73 15.21Q3.38 14.6 3.98 14.23L4.83 13.69Q5.25 13.42 5.25 12.92L5.25 11.08Q5.25 10.58 4.83 10.31L3.98 9.77Q3.38 9.4 3.73 8.79L5.09 6.45Q5.44 5.84 6.06 6.16L6.95 6.63Q7.39 6.86 7.83 6.61Z'], holes: [[12, 12, 2.8]] }),
  pencil: P({ body: ['M15.6 4.6a2 2 0 0 1 2.8 0l1 1a2 2 0 0 1 0 2.8L9 18.8l-4.5.7.7-4.5z'], inl: ['M13.6 6.6l3.8 3.8'] }),
  // N3 picked 2026-12-15: bin with an arched handle
  trash: P({"body": ["M6.24 8.9Q6.2 8.4 6.7 8.4L17.3 8.4Q17.8 8.4 17.76 8.9L16.98 18.41Q16.8 20.6 14.6 20.6L9.4 20.6Q7.2 20.6 7.02 18.41Z"], "out": ["M4.4 6.2h15.2", "M9.2 6.2a2.8 2.8 0 0 1 5.6 0"], "inl": ["M10.2 11.8v5.4", "M13.8 11.8v5.4"]}),
  envelope: P({ body: [rr(3.5, 5.5, 17, 13, 2.2)], inl: ['M4.3 7.3 12 12.8l7.7-5.5'] }),
  // T1 picked 2026-12-15: tail a bit shorter
  at: P({"out": ["M15.4 12a3.4 3.4 0 1 1-6.8 0 3.4 3.4 0 0 1 6.8 0zm0 0v1.2a2.4 2.4 0 0 0 4.8 0V12a8.2 8.2 0 1 0 -6.08 7.92"]}),
  // K1 picked 2026-12-15: three candles
  cake: P({"body": ["M7 12h10a2.5 2.5 0 0 1 2.5 2.5v3.5a2.5 2.5 0 0 1 -2.5 2.5h-10a2.5 2.5 0 0 1 -2.5 -2.5v-3.5a2.5 2.5 0 0 1 2.5 -2.5z"], "inl": ["M5.4 15.6c1 .9 2.2.9 3.3 0s2.2-.9 3.3 0 2.2.9 3.3 0 2.2-.9 3.3 0"], "out": ["M8 12V9.6", "M12 12V9.6", "M16 12V9.6", "M8 6.6h0", "M12 6.6h0", "M16 6.6h0"]}),
  // V2 picked 2026-12-15: soft corners, one clean fold cut through the notch
  plane: P({"body": ["M4.29 5.25Q4 4.4 4.82 4.77L19.69 11.58Q20.6 12 19.69 12.42L4.82 19.23Q4 19.6 4.29 18.75L6.6 12Q6.6 12 6.6 12Z"], "offPaths": ["M4.29 5.25Q4 4.4 4.82 4.77L19.69 11.58Q20.6 12 19.69 12.42L4.82 19.23Q4 19.6 4.29 18.75L6.6 12Q6.6 12 6.6 12Z", "M6.6 12H13"], "cuts": ["M3 12H13"]}),
  // S2 picked 2026-12-15: smaller arrow head higher, more room to the box
  share: P({"out": ["M12 3.4V14", "M8.8 6.6 12 3.4l3.2 3.2", "M7.4 10.4H7a2 2 0 0 0-2 2V18.5a2 2 0 0 0 2 2H17a2 2 0 0 0 2-2V12.4a2 2 0 0 0-2-2H16.6"]}),
  door: P({ out: ['M10 4.5H6.5A1.5 1.5 0 0 0 5 6v12a1.5 1.5 0 0 0 1.5 1.5H10', 'M10.5 12h9.3', 'M16.4 8.6 19.8 12l-3.4 3.4'] }),
  link: P({ out: ['M10.3 13.7a3.6 3.6 0 0 0 5.1 0l3-3a3.6 3.6 0 0 0-5.1-5.1l-1 1', 'M13.7 10.3a3.6 3.6 0 0 0-5.1 0l-3 3a3.6 3.6 0 0 0 5.1 5.1l1-1'] }),
  swap: P({ out: ['M7.5 19.5V4.5', 'M4 8l3.5-3.5L11 8', 'M16.5 4.5v15', 'M13 16l3.5 3.5L20 16'] }),
  // R5 picked 2026-12-15: solid triangle head, a tad wider
  refresh: P({"out": ["M19.4 13.2A7.5 7.5 0 1 1 15.75 5.5"], "body": ["M17.83 6.7L14.08 7.2L16.38 3.21Z"]}),
  // M3 picked 2026-12-15: pin with ripples under it
  spotlight: P({"body": ["M16.9 9c0 3.22 -3.22 6.51 -4.41 7.56a0.73 0.73 0 0 1 -0.98 0C10.32 15.51 7.1 12.22 7.1 9a4.9 4.9 0 0 1 9.8 0z"], "holes": [[12, 9, 1.75]], "out": ["M7.2 16.6c-1.4.5-2.2 1.1-2.2 1.8 0 1.6 3.1 2.8 7 2.8s7-1.2 7-2.8c0-.7-.8-1.3-2.2-1.8"]}),
  // 02:12 own part for Around (TravelExplore), shown as A2 until picked
  // A1 picked 2026-12-15: Pick A1 (round 3 set 2)
  around: P({"body":["M10.4 12a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0z"],"out":["M18.78 7.75A8 8 0 0 1 8.75 19.31","M6.06 17.36A8 8 0 0 1 4.69 15.26","M4 12.01A8 8 0 0 1 4.39 9.53","M6.05 6.65A8 8 0 0 1 8 5.07","M14.05 9.95L16.38 7.62","M15.86 6.34a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z"]}),
  // H1 picked 2026-12-15: three sliders lying, like Material tune
  funnel: P({"out": ["M4 6.5h4.6", "M12.4 6.5H20", "M4 12h10.6", "M18.4 12H20", "M4 17.5h2.6", "M10.4 17.5H20"], "body": ["M8.6 6.5a1.9 1.9 0 1 0 3.8 0a1.9 1.9 0 1 0 -3.8 0z", "M14.6 12a1.9 1.9 0 1 0 3.8 0a1.9 1.9 0 1 0 -3.8 0z", "M6.6 17.5a1.9 1.9 0 1 0 3.8 0a1.9 1.9 0 1 0 -3.8 0z"]}),
  // Q4 picked 2026-12-15: wider handle, narrower brush, clean slots
  broom: P({"body": ["M10.1 10.5V5.4a1.9 1.9 0 0 1 3.8 0V10.5H15.2a4 4 0 0 1 4 4V20.5H4.8V14.5a4 4 0 0 1 4 -4Z"], "offPaths": ["M10.1 10.5V5.4a1.9 1.9 0 0 1 3.8 0V10.5H15.2a4 4 0 0 1 4 4V20.5H4.8V14.5a4 4 0 0 1 4 -4Z", "M8.6 20.5v-3.4", "M12 20.5v-3.4", "M15.4 20.5v-3.4"], "cuts": ["M8.6 22.6v-5.5", "M12 22.6v-5.5", "M15.4 22.6v-5.5"]}),
  // G5 picked 2026-12-15: three tiles and a circle, wider gaps
  tiles: P({"body": ["M6 4h2.5a2 2 0 0 1 2 2v2.5a2 2 0 0 1-2 2h-2.5a2 2 0 0 1-2-2v-2.5a2 2 0 0 1 2-2z", "M15.5 4h2.5a2 2 0 0 1 2 2v2.5a2 2 0 0 1-2 2h-2.5a2 2 0 0 1-2-2v-2.5a2 2 0 0 1 2-2z", "M6 13.5h2.5a2 2 0 0 1 2 2v2.5a2 2 0 0 1-2 2h-2.5a2 2 0 0 1-2-2v-2.5a2 2 0 0 1 2-2z", "M13.5 16.75a3.25 3.25 0 1 0 6.5 0a3.25 3.25 0 1 0-6.5 0z"]}),
  // Z6 picked 2026-12-15: A, paper wider, smallest tick
  ballot: P({"body": ["M6.5 11h11a2.5 2.5 0 0 1 2.5 2.5v4.5a2.5 2.5 0 0 1-2.5 2.5h-11A2.5 2.5 0 0 1 4 18v-4.5A2.5 2.5 0 0 1 6.5 11z"], "out": ["M8 11V5a1 1 0 0 1 1-1h6a1 1 0 0 1 1 1V11", "M11.12 7.47l0.65 0.65 1.1-1.23"], "inl": ["M8.5 14.5h7"]}),
  // R1 picked 2026-12-15: circle with a dot (round 4 B)
  ring: P({"body": ["M4.5 12a7.5 7.5 0 1 0 15 0a7.5 7.5 0 1 0 -15 0z"], "dots": [[12, 12, 2.6]]}),
  // J3 picked 2026-12-15: dot over ripples, Spotlight language
  target: P({"body": ["M7.8 8.6a4.2 4.2 0 1 0 8.4 0a4.2 4.2 0 1 0 -8.4 0z"], "dots": [[12, 8.6, 1.7]], "out": ["M8.3 16.6c-2.8.4-4.6 1.2-4.6 2.1 0 1.4 3.7 2.5 8.3 2.5s8.3-1.1 8.3-2.5c0-.9-1.8-1.7-4.6-2.1", "M12 13.6v3.4"]}),
  diamond: P({ body: ['M10.7 3.4a1.8 1.8 0 0 1 2.6 0l7.3 7.3a1.8 1.8 0 0 1 0 2.6l-7.3 7.3a1.8 1.8 0 0 1-2.6 0l-7.3-7.3a1.8 1.8 0 0 1 0-2.6z'], inl: ['M9.4 14.6v-2.2a1.3 1.3 0 0 1 1.3-1.3h4.5', 'M13.3 9.1l2 2-2 2'] }),
  // K2 picked 2026-12-15: winding dotted way
  corners: P({"out": ["M4 8.5V6a2 2 0 0 1 2-2h2.5", "M15.5 4H18a2 2 0 0 1 2 2v2.5", "M20 15.5V18a2 2 0 0 1-2 2h-2.5", "M8.5 20H6a2 2 0 0 1-2-2v-2.5", "M7.5 15.4a0.9 0.9 0 1 0 1.8 0a0.9 0.9 0 1 0 -1.8 0z", "M8.4 15.4h0", "M14.7 8.6a0.9 0.9 0 1 0 1.8 0a0.9 0.9 0 1 0 -1.8 0z", "M15.6 8.6h0", "M11.24 13.83h0", "M12 12h0", "M12.76 10.17h0"]}),
  circle: P({ body: [ci(12, 12, 8.5)] }),
  // C3 picked 2026-12-15: speed lines beside the Delete bin (ClearAll = trash layer + these)
  lines: P({"out": ["M3.03 10.31H6.63", "M4.03 14.1H6.63", "M5.03 17.89H6.63"]}),
  boxArrow: P({ out: ["M19.5 15v3a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6.5a2 2 0 0 1 2-2h3", "M14.5 4H20v5.5", "M20 4l-7.5 7.5"] }), // O2 picked 2026-12-15: square opens wider, shorter arrow
  // vehicles share one cabin
  // Z3 picked 2026-12-15: bigger rectangle, rounder top
  cabin: P({"body": ["M9.7 5.8H14.3A4.2 4.2 0 0 1 18.5 10V15.6A3 3 0 0 1 15.5 18.6H8.5A3 3 0 0 1 5.5 15.6V10A4.2 4.2 0 0 1 9.7 5.8Z"], "inl": ["M10 9H14A1.5 1.5 0 0 1 15.5 10.5V10.9A1.1 1.1 0 0 1 14.4 12H9.6A1.1 1.1 0 0 1 8.5 10.9V10.5A1.5 1.5 0 0 1 10 9Z"], "dots": [[9.4, 15.5, 1], [14.6, 15.5, 1]]}),
  // 02:35 Bus gets its own part (Shahin: more like a bus), shown as B1 while picking
  // D3 picked 2026-12-15: front with sign box (lowered) and mirrors
  bus: P({"body": ["M8 3.5h8a3 3 0 0 1 3 3v9a3 3 0 0 1 -3 3h-8a3 3 0 0 1 -3 -3v-9a3 3 0 0 1 3 -3z"], "inl": ["M9.2 6.6h5.6a0.8 0.8 0 0 1 0.8 0.8v0a0.8 0.8 0 0 1 -0.8 0.8h-5.6a0.8 0.8 0 0 1 -0.8 -0.8v-0a0.8 0.8 0 0 1 0.8 -0.8z", "M5.9 11.8h12.2"], "dots": [[8.6, 15, 1], [15.4, 15, 1]], "out": ["M8 18.5v2", "M16 18.5v2", "M5 8H4a1 1 0 0 0-1 1v2.5", "M19 8h1a1 1 0 0 1 1 1v2.5"]}),
  car: P({ body: ['M4 13.2a2 2 0 0 1 1.3-1.9l1.4-4.1A2.5 2.5 0 0 1 9 5.5h6a2.5 2.5 0 0 1 2.3 1.7l1.4 4.1a2 2 0 0 1 1.3 1.9V17a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 17z'], out: ['M7 18.6v1.9', 'M17 18.6v1.9'], inl: ['M6.6 11.3h10.8'], dots: [[7.7, 14.9, 1], [16.3, 14.9, 1]] }),
  // N1 picked 2026-12-15: M4 with a seat post, longer seat
  bike: P({"out": ["M2.4 16a3.6 3.6 0 1 0 7.2 0a3.6 3.6 0 1 0 -7.2 0z", "M14.4 16a3.6 3.6 0 1 0 7.2 0a3.6 3.6 0 1 0 -7.2 0z", "M6 16 9.6 9.6h5.6L18 16", "M9.6 9.6 9.1 7.6", "M7.6 7.6h3.2", "M15.2 9.6l-.7-2.4h1.8"]}),
  // H4 picked 2026-12-15: ferry on a wave
  hull: P({"body": ["M3 12.4h18l-1.8 4.6a2.4 2.4 0 0 1 -2.2 1.4H7a2.4 2.4 0 0 1 -2.2 -1.4Z", "M8.5 6.9h7a2 2 0 0 1 2 2V12.4h-11v-3.5a2 2 0 0 1 2 -2Z"], "dots": [[9.6, 9.7, 0.9], [12, 9.7, 0.9], [14.4, 9.7, 0.9]], "out": ["M12 6.9V4", "M3 21.6c1.5-.8 3-.8 4.5 0s3 .8 4.5 0 3-.8 4.5 0 3 .8 4.5 0"]}),
  // X5 picked 2026-12-15: Material-like walker in our line
  walker: P({"out": ["M11.7 4.2a1.9 1.9 0 1 0 3.8 0a1.9 1.9 0 1 0 -3.8 0z", "M12.4 8 10.6 14.6 8.2 20.8", "M10.6 14.6l2.6 2.4v3.8", "M12.4 8 7.4 10v3", "M12.4 8l2 3.2c.8 1.2 2.2 1.8 3.8 1.8"]}),
  // buildings
  // T3 picked 2026-12-15: road seen from above
  road: P({"out": ["M7 3.5v17", "M17 3.5v17", "M12 4.6v2.4", "M12 10.8v2.4", "M12 17v2.4"]}),
  // V3 picked 2026-12-15: our house and a tree
  hut: P({"body": ["M2.8 14.99Q2.8 14.06 3.49 13.46L6.86 10.49Q7.75 9.71 8.64 10.49L12.01 13.46Q12.7 14.06 12.7 14.99L12.7 18.68Q12.7 20.4 10.98 20.4L4.52 20.4Q2.8 20.4 2.8 18.68Z", "M15.2 11.8a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0z"], "fills": ["M6.30 20.4V17.05a1.45 1.45 0 0 1 2.90 0V20.4Z"], "cutFills": ["M6.30 19.4h2.90v2.6h-2.90Z"], "out": ["M18 14.6v5.9"]}), // T5 picked 2026-12-15: solid arched door, cut through the ground when filled (cutFills)
  // D4 picked 2026-12-15: three blocks in steps
  blocks: P({"body": ["M5 10h3.5V7.5A1.5 1.5 0 0 1 10 6h4a1.5 1.5 0 0 1 1.5 1.5V12H19a1.5 1.5 0 0 1 1.5 1.5v5.5a1.5 1.5 0 0 1-1.5 1.5H5A1.5 1.5 0 0 1 3.5 19v-7.5A1.5 1.5 0 0 1 5 10Z"], "dots": [[6, 13.6, 0.8], [11, 9.4, 0.8], [13, 9.4, 0.8], [11, 13, 0.8], [13, 13, 0.8], [17.8, 15.6, 0.8]]}),
  // C1 picked 2026-12-15: skyline in one shape with a spire
  towers: P({"body": ["M3.5 20.5V12a1.5 1.5 0 0 1 1.5-1.5h3.5V7a1 1 0 0 1 .5-.9l2.5-1.5V3.5h1v1.1l2.5 1.5a1 1 0 0 1 .5.9v6h3.5a1.5 1.5 0 0 1 1.5 1.5v6Z"], "dots": [[6, 14, 0.8], [11, 9, 0.8], [13, 9, 0.8], [11, 12.6, 0.8], [13, 12.6, 0.8], [18, 15.8, 0.8]]}),
  columns: P({ body: ['M12 3.6l8.5 4.7H3.5z'], out: ['M4 20.5h16', 'M6 11v6.8', 'M10 11v6.8', 'M14 11v6.8', 'M18 11v6.8'] }),
  // office: R2 Office chair with arms (R2 Office chair with arms)
  office: P({"body": ["M10.2 2.6h3.6a2.6 2.6 0 0 1 2.6 2.6v3.6a2.6 2.6 0 0 1-2.6 2.6h-3.6a2.6 2.6 0 0 1-2.6-2.6v-3.6a2.6 2.6 0 0 1 2.6-2.6z", "M7.8 13.6h8.4a1.4 1.4 0 0 1 1.4 1.4v0a1.4 1.4 0 0 1-1.4 1.4h-8.4a1.4 1.4 0 0 1-1.4-1.4v-0a1.4 1.4 0 0 1 1.4-1.4z"], "out": ["M4.2 10.2v4.6", "M19.8 10.2v4.6", "M12 16.4v2.4", "M7.4 21.2 12 18.8l4.6 2.4"], "inl": [], "holes": [], "dots": [], "fills": [], "cuts": []}),
  // castle: D1 A, clean door same size (Castle)
  castle: P({"body":["M4 20.5V5.5h1.8v2h2v-2h1.8V10.5h4.8V5.5h1.8v2h2v-2h1.8V20.5Z"],"fills":["M9.6 20.4V17a2.4 2.4 0 0 1 4.8 0V20.4Z"],"cutFills":["M9.6 19.4h4.8v2.6h-4.8Z"]}),
  // obelisk: K3 gate (Shahin pick 2026-12-15 11:35)
  obelisk: P({"body": [], "out": ["M4 5.2c2.6.9 5.3 1.3 8 1.3s5.4-.4 8-1.3", "M5.6 10h12.8", "M7.6 6.6v13.8", "M16.4 6.6v13.8", "M12 6.6V10"], "inl": [], "holes": [], "dots": [], "fills": [], "cuts": []}),
  // wheel: R5 R3 cleaned: open hub (Shahin pick 2026-12-15 11:44)
  wheel: P({"body": [], "out": ["M5.2 9.6a6.8 6.8 0 1 0 13.6 0a6.8 6.8 0 1 0-13.6 0z", "M10.1 9.6a1.9 1.9 0 1 0 3.8 0a1.9 1.9 0 1 0-3.8 0z", "M12.0 6.75L12.0 2.8", "M14.47 8.18L17.89 6.2", "M14.47 11.02L17.89 13.0", "M9.53 11.02L6.11 13.0", "M9.53 8.17L6.11 6.2", "M8.6 20.4L10.9 12.4", "M15.4 20.4L13.1 12.4", "M7 20.4h10"], "inl": [], "holes": [], "dots": [[12, 2.8, 1.5], [17.89, 6.2, 1.5], [17.89, 13, 1.5], [6.11, 13, 1.5], [6.11, 6.2, 1.5]], "fills": [], "cuts": []}),
  // binoculars: V1 coin viewer (Shahin pick 2026-12-15 11:31)
  binoculars: P({"body": ["M8.2 5.2h7.6a2.6 2.6 0 0 1 2.6 2.6v2.4a2.6 2.6 0 0 1-2.6 2.6H8.2a2.6 2.6 0 0 1-2.6-2.6V7.8a2.6 2.6 0 0 1 2.6-2.6z"], "out": ["M12 12.8v7.6", "M8.4 20.4h7.2", "M18.4 8.6h1.6"], "inl": ["M9.6 8.8h0", "M14.4 8.8h0"], "holes": [], "dots": [], "fills": [], "cuts": []}),
  // paw: P4 tilted (Shahin pick 2026-12-15 11:31)
  // paw: U1 Chunky round toes (Shahin pick 2026-12-15 11:38)
  paw: P({"body": ["M12 12.4c3.2 0 6.2 3.2 6.2 5.8 0 1.6-1.3 2.6-3 2.6-1.1 0-2-.6-3.2-.6s-2.1.6-3.2.6c-1.7 0-3-1-3-2.6 0-2.6 3-5.8 6.2-5.8z", "M1.9 10.4a2.1 2.1 0 1 0 4.2 0a2.1 2.1 0 1 0-4.2 0z", "M6.5 5.6a2.1 2.1 0 1 0 4.2 0a2.1 2.1 0 1 0-4.2 0z", "M13.3 5.6a2.1 2.1 0 1 0 4.2 0a2.1 2.1 0 1 0-4.2 0z", "M17.9 10.4a2.1 2.1 0 1 0 4.2 0a2.1 2.1 0 1 0-4.2 0z"], "out": [], "inl": [], "holes": [], "dots": [], "fills": [], "cuts": []}),
  // tree: A Now (Tree)
  tree: P({"body": ["M12 3.5a5.5 5.5 0 0 1 5.3 7 4 4 0 0 1-2.3 7H9a4 4 0 0 1-2.3-7A5.5 5.5 0 0 1 12 3.5z"], "out": ["M12 17.5v3.3"], "inl": ["M12 17.4v-5", "M12 14.3l2-2"], "holes": [], "dots": [], "fills": [], "cuts": []}),
  // mountain: M3 Wider, round peaks (Shahin pick 2026-12-15 11:37)
  mountain: P({"body": ["M2.4 19.6 8.4 9.4a.9.9 0 0 1 1.5 0L13 14.4l2-2.8a.9.9 0 0 1 1.5 0L21.6 19.6Z", "M16.7 5.8a1.9 1.9 0 1 0 3.8 0a1.9 1.9 0 1 0-3.8 0z"], "out": [], "inl": [], "holes": [], "dots": [], "fills": [], "cuts": []}),
  // umbrella: B2 Sun and waves (Shahin pick 2026-12-15 11:38)
  umbrella: P({"body": ["M7.8 8.4a4.2 4.2 0 1 0 8.4 0a4.2 4.2 0 1 0-8.4 0z"], "out": ["M3.4 16c1.1-.9 2.2-.9 3.3 0s2.2.9 3.3 0 2.2-.9 3.3 0 2.2.9 3.3 0 2.2-.9 3.3 0", "M3.4 19.8c1.1-.9 2.2-.9 3.3 0s2.2.9 3.3 0 2.2-.9 3.3 0 2.2.9 3.3 0 2.2-.9 3.3 0"], "inl": [], "holes": [], "dots": [], "fills": [], "cuts": []}),
  // ticket: F8 F3 tilted, closer in height (Entertainment)
  ticket: P({"body": ["M1.38 4.9L10.24 3.34L11.04 7.87A4.5 4.5 0 0 1 2.18 9.43Z", "M13.76 7.74L22.62 9.3L21.82 13.83A4.5 4.5 0 0 1 12.96 12.27Z"], "out": [], "inl": ["M5.15 9.72C6.27 10.44 7.54 10.21 8.34 9.16", "M15.48 14.54C16.6 13.82 17.87 14.05 18.67 15.1"], "holes": [], "dots": [], "fills": ["M3.51 7.39a1.05 1.05 0 1 0 2.1 0a1.05 1.05 0 1 0-2.1 0z", "M7.05 6.76a1.05 1.05 0 1 0 2.1 0a1.05 1.05 0 1 0-2.1 0z", "M14.85 11.16a1.05 1.05 0 1 0 2.1 0a1.05 1.05 0 1 0-2.1 0z", "M18.39 11.79a1.05 1.05 0 1 0 2.1 0a1.05 1.05 0 1 0-2.1 0z"], "cuts": []}),
  // clapper: L1 Movie camera, solid reels (Cinema)
  clapper: P({"body": ["M5.2 10.6h8a2 2 0 0 1 2 2v4.6a2 2 0 0 1-2 2h-8a2 2 0 0 1-2-2v-4.6a2 2 0 0 1 2-2z", "M17.4 12.8l3.4-2v8.2l-3.4-2z", "M3.6 6.2a2.3 2.3 0 1 0 4.6 0a2.3 2.3 0 1 0-4.6 0z", "M10.2 6.2a2.3 2.3 0 1 0 4.6 0a2.3 2.3 0 1 0-4.6 0z"], "out": [], "inl": [], "holes": [], "dots": [], "fills": [], "cuts": []}),
  // ball: S2 Basketball, tidy (Shahin pick 2026-12-15 11:39)
  ball: P({"body": ["M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0-17 0z"], "out": [], "inl": ["M4.4 12h15.2", "M12 4.4v15.2", "M6.8 6.6a8 8 0 0 1 0 10.8", "M17.2 6.6a8 8 0 0 0 0 10.8"], "holes": [], "dots": [], "fills": [], "cuts": []}),
  // lotus: L2 Three stacked stones (Spa)
  lotus: P({"body": ["M12 15A7 3 0 1 0 12 21A7 3 0 1 0 12 15Z", "M12 8.4A4.8 2.2 0 1 0 12 12.8A4.8 2.2 0 1 0 12 8.4Z", "M12 3A3 1.6 0 1 0 12 6.2A3 1.6 0 1 0 12 3Z"], "out": [], "inl": [], "holes": [], "dots": [], "fills": [], "cuts": []}),
  // balloon: K11 K3, balloon further away (Kids)
  balloon: P({"body": ["M5 9.6a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0-5.2 0z", "M6.2 14.4h2.8a3 3 0 0 1 3 3v0a3 3 0 0 1-3 3h-2.8a3 3 0 0 1-3-3v-0a3 3 0 0 1 3-3z", "M18 2.2a3 3 0 0 1 3 3.2c-.1 2.2-1.6 4-3 4s-2.9-1.8-3-4a3 3 0 0 1 3-3.2z"], "out": ["M18 9.4v2.4c0 1.2-.7 2-1.8 2.6"], "inl": [], "holes": [], "dots": [], "fills": [], "cuts": []}),
  // book: N1 Closed book, pages at the bottom (Closed book, pages at the bottom)
  book: P({"body": ["M8.2 3H17.4A1.6 1.6 0 0 1 19 4.6V15.4H8.2A2.6 2.6 0 0 0 5.6 18V5.6A2.6 2.6 0 0 1 8.2 3Z"], "out": ["M19 15.4V19.4A1.6 1.6 0 0 1 17.4 21H8.2a2.6 2.6 0 0 1-2.6-2.6"], "inl": [], "holes": [], "dots": [], "fills": [], "cuts": []}),
  // bag: A Now (bag), flat cut (Shopping)
  bag: P({"body": ["M5.2 8h13.6l-.9 11a1.6 1.6 0 0 1-1.6 1.5H7.7A1.6 1.6 0 0 1 6.1 19z"], "out": ["M9 8V7a3 3 0 0 1 6 0v1"], "inl": [], "holes": [], "dots": [], "fills": [], "cuts": [], "cutFills": ["M15.875 10.8A3.875 3.875 0 0 1 8.125 10.8L9.875 10.8A2.125 2.125 0 0 0 14.125 10.8Z"], "offPaths": ["M5.2 8h13.6l-.9 11a1.6 1.6 0 0 1-1.6 1.5H7.7A1.6 1.6 0 0 1 6.1 19z", "M9 10.8a3 3 0 0 0 6 0"]}),
  // stall: A Now (Market)
  stall: P({"body": ["M3.5 8.6 5 4.5h14l1.5 4.1a2.1 2.1 0 0 1-4.2.4 2.1 2.1 0 0 1-4.3 0 2.1 2.1 0 0 1-4.3 0 2.1 2.1 0 0 1-4.2-.4z"], "out": ["M5 12.2v8.3h14v-8.3", "M10 20.4v-4.4h4v4.4"], "inl": [], "holes": [], "dots": [], "fills": [], "cuts": []}),
  // basket: G2 A, tall handle (Groceries)
  basket: P({"body": ["M3.8 10h16.4l-1.6 8.8a2 2 0 0 1-2 1.7H7.4a2 2 0 0 1-2-1.7z"], "out": ["M8 10V8a4 4 0 0 1 8 0v2"], "inl": [], "holes": [], "dots": [], "fills": [], "cuts": [], "cutFills": ["M9.2 12.8h0.6a0.5 0.5 0 0 1 0.5 0.5v3.8a0.5 0.5 0 0 1-0.5 0.5h-0.6a0.5 0.5 0 0 1-0.5-0.5v-3.8a0.5 0.5 0 0 1 0.5-0.5z", "M14.2 12.8h0.6a0.5 0.5 0 0 1 0.5 0.5v3.8a0.5 0.5 0 0 1-0.5 0.5h-0.6a0.5 0.5 0 0 1-0.5-0.5v-3.8a0.5 0.5 0 0 1 0.5-0.5z"], "offPaths": ["M3.8 10h16.4l-1.6 8.8a2 2 0 0 1-2 1.7H7.4a2 2 0 0 1-2-1.7z", "M9.5 13.6v3.2", "M14.5 13.6v3.2"]}),
  // bed: A Now (Stay)
  bed: P({"body": ["M3.5 17V13.2h15a2 2 0 0 1 2 2V17z", "M7.5 9.3h1.5999999999999996a1.5 1.5 0 0 1 1.5 1.5v0.8999999999999999a1.5 1.5 0 0 1-1.5 1.5h-1.5999999999999996a1.5 1.5 0 0 1-1.5-1.5v-0.8999999999999999a1.5 1.5 0 0 1 1.5-1.5z"], "out": ["M3.5 6v14.5", "M20.5 17v3.5", "M3.5 17h17"], "inl": [], "holes": [], "dots": [], "fills": [], "cuts": []}),
  // tent: R3 Round tips, with poles (Camping)
  tent: P({"body": ["M11.18 6.97Q12 5.6 12.82 6.97L19.74 18.5Q20.4 19.6 19.12 19.6L4.88 19.6Q3.6 19.6 4.26 18.5Z"], "out": ["M10.6 3.2 12 5.6l1.4-2.4"], "inl": [], "holes": [], "dots": [], "fills": ["M11.51 13.5Q12 12.4 12.49 13.5L15.2 19.6L8.8 19.6Z"], "cuts": [], "cutFills": ["M11.51 13.5Q12 12.4 12.49 13.5L16.18 21.8L7.82 21.8Z"]}),
  // key: Q3 A, two teeth joined at the end (Rental)
  // key: L5 First tooth 3.4, end 2.6 (First tooth 3.4, end 2.6)
  key: P({"body": ["M3.3 12a4.1 4.1 0 1 0 8.2 0a4.1 4.1 0 1 0-8.2 0z"], "out": ["M11.5 12H20.4V14.6", "M16.6 12v3.4"], "inl": [], "holes": [[7.4, 12, 1.4]], "dots": [], "fills": [], "cuts": []}),
  // pump: F6 F1 without the ground line (Fuel)
  pump: P({"body": ["M6.5 4h5.5a2 2 0 0 1 2 2v12.5a2 2 0 0 1-2 2h-5.5a2 2 0 0 1-2-2v-12.5a2 2 0 0 1 2-2z"], "out": ["M14 9.5h1.6a1.6 1.6 0 0 1 1.6 1.6v5.4a1.4 1.4 0 0 0 2.8 0V8.2l-2.4-2.6"], "inl": [], "holes": [], "dots": [], "fills": ["M8 6.6h2.5a1 1 0 0 1 1 1v1.8a1 1 0 0 1-1 1h-2.5a1 1 0 0 1-1-1v-1.8a1 1 0 0 1 1-1z"], "cuts": []}),
  // sign: S1 P3 with a rounded P (Parking)
  sign: P({"body": ["M8.8 2.8h6.4a3.4 3.4 0 0 1 3.4 3.4v5.6a3.4 3.4 0 0 1-3.4 3.4h-6.4a3.4 3.4 0 0 1-3.4-3.4v-5.6a3.4 3.4 0 0 1 3.4-3.4z"], "out": ["M12 15.2v5.8", "M8.6 21h6.8"], "inl": [], "holes": [], "dots": [], "fills": ["M10.08 5.4H12.89A2.5 2.5 0 0 1 12.89 10.39H11.02V12.03A0.86 0.86 0 0 1 9.3 12.03V6.18A0.78 0.78 0 0 1 10.08 5.4ZM11.41 6.96A.5 .5 0 0 0 11.02 7.35V8.44A0.39 0.39 0 0 0 11.41 8.83H12.89A0.94 0.94 0 0 0 12.89 6.96Z"], "cuts": []}),
  // note: M6 Banknote, euro (Banknote, euro)
  note: P({"body": ["M4.8 6h14.4a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-14.4a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2z"], "out": [], "inl": [], "holes": [], "dots": [], "fills": ["M15.38 14.25A3.5 3.5 0 1 1 15.38 9.75L14.16 10.78A1.9 1.9 0 1 0 14.16 13.22Z", "M9.1 10.6h3.4a0.3 0.3 0 0 1 0.3 0.3v0.5a0.3 0.3 0 0 1-0.3 0.3h-3.4a0.3 0.3 0 0 1-0.3-0.3v-0.5a0.3 0.3 0 0 1 0.3-0.3z", "M9.1 12.3h3.4a0.3 0.3 0 0 1 0.3 0.3v0.5a0.3 0.3 0 0 1-0.3 0.3h-3.4a0.3 0.3 0 0 1-0.3-0.3v-0.5a0.3 0.3 0 0 1 0.3-0.3z"], "cuts": []}),
  // cross: H5 First aid bag (Health)
  cross: P({"body": ["M6.4 7.6h11.2a3 3 0 0 1 3 3v6.6a3 3 0 0 1-3 3h-11.2a3 3 0 0 1-3-3v-6.6a3 3 0 0 1 3-3z"], "out": ["M9 7.6V6a1.4 1.4 0 0 1 1.4-1.4h3.2A1.4 1.4 0 0 1 15 6v1.6"], "inl": [], "holes": [], "dots": [], "fills": ["M10.8 12.3V10.8A0.5 0.5 0 0 1 11.3 10.3H12.7A0.5 0.5 0 0 1 13.2 10.8V12.3A0.4 0.4 0 0 0 13.6 12.7H15.1A0.5 0.5 0 0 1 15.6 13.2V14.6A0.5 0.5 0 0 1 15.1 15.1H13.6A0.4 0.4 0 0 0 13.2 15.5V17A0.5 0.5 0 0 1 12.7 17.5H11.3A0.5 0.5 0 0 1 10.8 17V15.5A0.4 0.4 0 0 0 10.4 15.1H8.9A0.5 0.5 0 0 1 8.4 14.6V13.2A0.5 0.5 0 0 1 8.9 12.7H10.4A0.4 0.4 0 0 0 10.8 12.3Z"], "cuts": []}),
  // pill: C5 Cross, slightly rounded (Cross, slightly rounded)
  pill: P({"body": ["M9.2 8.8V4.7A0.7 0.7 0 0 1 9.9 4H14.1A0.7 0.7 0 0 1 14.8 4.7V8.8A0.4 0.4 0 0 0 15.2 9.2H19.3A0.7 0.7 0 0 1 20 9.9V14.1A0.7 0.7 0 0 1 19.3 14.8H15.2A0.4 0.4 0 0 0 14.8 15.2V19.3A0.7 0.7 0 0 1 14.1 20H9.9A0.7 0.7 0 0 1 9.2 19.3V15.2A0.4 0.4 0 0 0 8.8 14.8H4.7A0.7 0.7 0 0 1 4 14.1V9.9A0.7 0.7 0 0 1 4.7 9.2H8.8A0.4 0.4 0 0 0 9.2 8.8Z"], "out": [], "inl": [], "holes": [], "dots": [], "fills": [], "cuts": []}),
  // wc: M2 Material wc, a bit apart (Material wc, a bit apart)
  wc: P({"body": ["M5.2 3.9a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0-3.6 0z", "M3.7 9.8Q3.7 8.2 5.3 8.2L8.7 8.2Q10.3 8.2 10.3 9.8L10.3 13.8Q10.3 14.4 9.7 14.4L9 14.4Q8.7 14.4 8.7 14.7L8.7 20Q8.7 20.8 7.9 20.8L6.1 20.8Q5.3 20.8 5.3 20L5.3 14.7Q5.3 14.4 5 14.4L4.3 14.4Q3.7 14.4 3.7 13.8Z", "M15.2 3.9a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0-3.6 0z", "M15.67 9.32Q16.1 8.2 16.92 8.2L17.08 8.2Q17.9 8.2 18.33 9.32L20.61 15.25Q20.9 16 20.1 16L18.7 16Q18.4 16 18.4 16.3L18.4 20Q18.4 20.8 17.6 20.8L16.4 20.8Q15.6 20.8 15.6 20L15.6 16.3Q15.6 16 15.3 16L13.9 16Q13.1 16 13.39 15.25Z"], "out": [], "inl": [], "holes": [], "dots": [], "fills": [], "cuts": []}),
  cap: P({ body: ['M12 5l9.5 4.5L12 14 2.5 9.5z'], out: ['M6.5 11.6v4.3c1.4 1.5 3.3 2.3 5.5 2.3s4.1-.8 5.5-2.3v-4.3', 'M21.5 9.5v5'] }),
  cup: P({ body: ['M4.5 9h11.5v5.5a5 5 0 0 1-5 5H9.5a5 5 0 0 1-5-5z'], out: ['M16 10.5h1.5a2.5 2.5 0 0 1 0 5H16', 'M8.5 3.5c-.7.8-.7 1.7 0 2.5', 'M12 3.5c-.7.8-.7 1.7 0 2.5'] }),
  // N4 picked 2026-12-15: fork and spoon
  cutlery: P({"body": ["M17 3.5c1.6 0 2.6 1.8 2.6 3.8S18.6 11 17 11s-2.6-1.8-2.6-3.7S15.4 3.5 17 3.5z"], "out": ["M5.6 3.5v5a2.4 2.4 0 0 0 4.8 0v-5", "M8 3.5v5", "M8 10.9v9.6", "M17 11v9.5"]}),
  // cocktail: K3 coupe glass picked 12-15 11:15
  cocktail: P({"body": ["M4 6.6h16a8 6 0 0 1-16 0z"], "out": ["M12 12.6v7.8", "M8.2 20.4h7.6"]}),
  // loaf: P1 puffy croissant, five rolls, picked 12-15 11:15
  loaf: P({"body": ["M3 16.6A3.19 3.19 0 0 1 4.38 11.06A3.43 3.43 0 0 1 8.84 6.86A3.54 3.54 0 0 1 15.16 6.86A3.43 3.43 0 0 1 19.62 11.06A3.19 3.19 0 0 1 21 16.6a1.5 1.5 0 0 1 -3 0A6 3.8 0 0 0 6 16.6a1.5 1.5 0 0 1 -3 0z"], "inl": ["M5.28 11.72L7.11 13.05", "M9.18 7.91L10.45 11.82", "M14.82 7.91L13.55 11.82", "M18.72 11.72L16.89 13.05"]}),
  // burger: H1 picked 12-15 11:11 (F2 bun, lettuce wave, round bottom bun)
  burger: P({"body": ["M4 10.6a8 6.4 0 0 1 16 0z", "M6 17.2h12a1.6 1.6 0 0 1 1.6 1.6v0a1.6 1.6 0 0 1-1.6 1.6h-12a1.6 1.6 0 0 1-1.6-1.6v-0a1.6 1.6 0 0 1 1.6-1.6z"], "out": ["M3.4 14c1.1-.9 2.2-.9 3.3 0s2.2.9 3.3 0 2.2-.9 3.3 0 2.2.9 3.3 0 2.2-.9 3.3 0"]}),
  // moon (Nightlife): R3 party popper picked 12-15 11:24 (confetti dots = out h0, stay when on)
  moon: P({"body": ["M3.6 20.4l3.4-9.6 6.2 6.2z"], "out": ["M12.4 7.6c1-1.6 1-3.2 0-4.4", "M16.2 11.6c1.6-1 3.2-1 4.4 0", "M16.6 4.6h0", "M19.6 7.8h0", "M9 4.4h0", "M20 15.2h0"]}),
  // wine: G1 empty classic glass (Shahin pick 2026-12-15 11:36)
  wine: P({"body": ["M7.4 3h9.2l.5 4.6c.3 3.3-2.1 5.8-5.1 5.8s-5.4-2.5-5.1-5.8z"], "out": ["M12 13.4V20.4", "M8.4 20.4h7.2"], "inl": [], "holes": [], "dots": [], "fills": [], "cuts": []}),
  // N3 picked 2026-12-15: push pin for a spot
  shapes: P({"body": ["M9 3h6a1 1 0 0 1 1 1v.6a1 1 0 0 1-1 1h-.6l.8 5.2c1.9.7 3.3 1.9 3.3 3.4H5.5c0-1.5 1.4-2.7 3.3-3.4L9.6 5.6H9a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z"], "out": ["M12 14.6V21"]}),
  // I2 picked 2026-12-15: rounder infinity
  infinity: P({"out": ["M12 12c-1.4-1.9-2.9-3.6-5-3.6a3.6 3.6 0 1 0 0 7.2c2.1 0 3.6-1.7 5-3.6s2.9-3.6 5-3.6a3.6 3.6 0 1 1 0 7.2c-2.1 0-3.6-1.7-5-3.6z"]}),
  // basics (lines only)
  back: P({ out: ['M18.4 12H5.6', 'M11 6.6 5.6 12l5.4 5.4'] }), // K3 picked 2026-12-15 (shorter tail and arms); one 1.75 line like every icon (Shahin 2026-12-19)
  up: P({ out: ['M12 18.4V5.6', 'M6.6 11 12 5.6l5.4 5.4'] }),
  close: P({ out: ['M7 7l10 10', 'M17 7 7 17'] }),
  plus: P({ out: ['M12 5.6v12.8', 'M5.6 12h12.8'] }),
  minus: P({ out: ['M5.6 12h12.8'] }),
  check: P({ out: ['M5.7 12.4l4 4L18.2 7.6'] }),
  chevR: P({ out: ['M9.8 6.6 15.2 12l-5.4 5.4'] }),
  chevD: P({ out: ['M6.6 9.8 12 15.2l5.4-5.4'] }),
  chevU: P({ out: ['M6.6 14.2 12 8.8l5.4 5.4'] }),
  dotsV: P({ dots: [[12, 5.5, 1.85], [12, 12, 1.85], [12, 18.5, 1.85]] }), // D2 picked 2026-12-15, dots a bit smaller 13:40 (2.2 -> 1.85)
  dotsH: P({ dots: [[5.5, 12, 1.85], [12, 12, 1.85], [18.5, 12, 1.85]] }), // same as dotsV, turned
  // add-ons (small marks that ride on a part)
  // A picked 2026-12-15: corner to corner line, as today
  slash: P({ out: ['M4 4l16 16'] }),
  bPlus: P({ out: ['M18.5 14.5v7', 'M15 18h7'] }),
  bMinus: P({ out: ['M15 19.2h7'] }), // 02:29 lower (Shahin)
  bCheck: P({ out: ['M14.8 18.2l2.2 2.2 4.4-4.6'] }),
  ground: P({ out: ['M7 21.2h10'] }),
  insideI: P({ inl: ['M12 11v5.2'], dots: [[12, 7.9, 1.1]] }),
  insideBang: P({ inl: ['M12 7.4v5.4'], dots: [[12, 16.2, 1.1]] }),
  insideCheck: P({ inl: ['M8.2 12.3l2.6 2.6 5-5.2'] }),
  insideMinus: P({ inl: ['M9.3 9.8h5.4'] }),
  insideRange: P({"fills": ["M6.6 14.9a1.4 1.4 0 1 0 2.8 0a1.4 1.4 0 1 0-2.8 0z", "M8 14.3h8v1.2h-8Z", "M14.6 14.9a1.4 1.4 0 1 0 2.8 0a1.4 1.4 0 1 0-2.8 0z"]}), // T1 picked 2026-12-15: start and end joined
  insideNext: P({"fills": ["M6.6 15a1.4 1.4 0 1 0 2.8 0a1.4 1.4 0 1 0-2.8 0z", "M8 14.4h5v1.2h-5Z", "M12.4 12.8Q12.4 12.2 12.91 12.52L16.29 14.68Q16.8 15 16.29 15.32L12.91 17.48Q12.4 17.8 12.4 17.2Z"]}), // V1 picked 2026-12-15: start dot with an arrow
  insidePerson: P({ inl: ['M9.7 12.4h4.6a1.55 1.55 0 0 1 0 3.1H9.7a1.55 1.55 0 0 1 0-3.1z'], holes: [[12, 8.4, 1.8]] }),
  insideBar: P({ inl: ['M9.3 8h5.4'] }),
};
const PART_NAMES = {
  pin: 'Pin', spotBy: 'Spot by', around: 'Around', person: 'Person', camera: 'Camera', photo: 'Photo', heart: 'Heart', flame: 'Flame', bell: 'Bell', bookmark: 'Bookmark',
  calendar: 'Calendar', globe: 'Globe', lock: 'Lock', eye: 'Eye', eyeClosed: 'Closed eye', backpack: 'Backpack', map: 'Folded map', compass: 'Hot air balloon', browser: 'Browser window', dotsV: 'Three dots', boxArrow: 'Open outside', refresh: 'Try again', share: 'Share box', plane: 'Paper plane', lines: 'Clear all', tiles: 'Tiles', shapes: 'Spot kind', cup: 'Cup', umbrella: 'Beach', ticket: 'Entertainment', clapper: 'Cinema', ball: 'Sports', lotus: 'Spa', balloon: 'Kids', book: 'Library', bag: 'Shopping', stall: 'Market', basket: 'Groceries', bed: 'Stay', tent: 'Camping', key: 'Rental', pump: 'Fuel', sign: 'Parking', note: 'Money', cross: 'Health', wc: 'Toilets', pill: 'Pharmacy', office: 'Public office', insideRange: 'A time period (mark inside calendar)', insideNext: 'Upcoming (mark inside calendar)', paw: 'Paw', tree: 'Tree', mountain: 'Mountains', wheel: 'Ferris wheel', binoculars: 'Viewpoint', castle: 'Castle', obelisk: 'Landmark', loaf: 'Bread', burger: 'Burger', moon: 'Night', wine: 'Wine glass', cutlery: 'Cutlery', cocktail: 'Glass', bubble: 'Speech bubble',
  magnifier: 'Magnifier', star: 'Star', sparkle: 'Sparkle', house: 'House', arrowNav: 'Arrow', layers: 'Layers', flag: 'Flag', clock: 'Clock',
  shield: 'Shield', gear: 'Gear', pencil: 'Pencil', trash: 'Bin', envelope: 'Envelope', circle: 'Circle', cabin: 'Vehicle front', bus: 'Bus', bike: 'Bike', album: 'Album', walker: 'Walker', hull: 'Boat', road: 'Street', towers: 'City', cake: 'Cake', at: 'At sign', ballot: 'Vote', broom: 'Clear', infinity: 'All time', back: 'Back arrow', blocks: 'District', hut: 'Village', stopSign: 'Public transport', funnel: 'Funnel', spotlight: 'Spotlight', ring: 'Route start', target: 'My location', corners: 'Fit the day',
  slash: 'Slash', bPlus: 'Plus mark', bMinus: 'Minus mark', bCheck: 'Check mark', ground: 'Ground line',
};
const L = (p, x = 0, y = 0, k = 1, knock = false) => ({ p, x, y, k, knock });
const one = (p) => [L(p)];
const off = (p, ...more) => [L(p, ...more), L('slash', 0, 0, 1, true)];
const badge = (p, b, x = 0, y = 0, k = 1, gap = true) => [L(p, x, y, k), L(b, 0, 0, 1, gap)];
const twoPeople = [L('person', 3.6, -1.4, .8), L('person', -2.4, 1.2, .9, true)];
const ICONS = {
  Trip: one('backpack'), TripOn: one('backpack'), Explore: one('compass'), ExploreOn: one('compass'), Map: one('map'), Spotlight: one('spotlight'), SpotlightOff: off('spotlight'), TravelExplore: one('around'),
  Search: one('magnifier'), Person: one('person'), PersonOn: one('person'), Settings: one('gear'), Notifications: one('bell'), Sparkle: one('sparkle'),
  Flame: one('flame'), FlameOn: one('flame'), Heart: one('heart'), HeartOn: one('heart'), Bookmark: one('bookmark'), BookmarkOn: one('bookmark'),
  BookmarkRemove: [L('bookmark'), L('insideMinus')], NearMe: one('arrowNav'), NearMeOn: one('arrowNav'), Layers: one('layers'), LayersOff: off('layers'),
  PersonAdd: badge('person', 'bPlus', -1.4, .2, .96, 2.1), PersonRemove: badge('person', 'bMinus', -1.4, .2, .96, 2.1), PersonCheck: badge('person', 'bCheck', -1.4, .2, .96, 2.1),
  Group: twoPeople, Community: [L('person', -5.2, -1.2, .72), L('person', 5.2, -1.2, .72), L('person', 0, 1.6, .86, true)],
  PersonPin: one('spotBy'), Comment: one('bubble'),
  Place: one('pin'), PinDrop: [L('pin', 0, -.9, .95), L('ground')], MyLocation: one('target'), FitView: one('corners'), GpsOff: off('target'),
  LocationOff: off('target'), Directions: one('diamond'), RouteStart: one('ring'), Website: one('browser'), Public: one('globe'), Calendar: one('calendar'),
  EditDates: [L('calendar', -.9, -.9, .94), L('pencilSmall', .6, -.6, 1, true)], Schedule: one('clock'),
  Camera: one('camera'), AddAPhoto: [L('camera', -1.1, -1, .92), L('bPlus', 0, -1.2, 1, true)], Photos: one('album'), AddPhoto: [L('photo', -1.1, -1, .92), L('bPlus', 0, -1.2, 1, true)],
  Walk: one('walker'), Bike: one('bike'), Car: one('car'), Tram: [L('cabin'), L('pantograph')], Train: [L('cabin'), L('rails')],
  Subway: [L('cabin'), L('underground')], Bus: one('bus'), Boat: one('hull'), Transit: one('stopSign'),
  House: one('house'), Street: one('road'), Village: one('hut'), District: one('blocks'), City: one('towers'),
  Info: [L('circle'), L('insideI')], Error: [L('circle'), L('insideBang')], Flag: one('flag'), Block: [L('circle'), L('blockBar')], Hidden: one('eyeClosed'),
  Lock: one('lock'), Email: one('envelope'), Username: one('at'), Birthday: one('cake'), Star: one('star'), Verified: one('shield'), Vote: one('ballot'), CleanUp: one('broom'),
  Back: one('back'), Close: one('close'), Add: one('plus'), Check: one('check'), CheckCircle: [L('circle'), L('insideCheck')], MoreVert: one('dotsV'), MoreHoriz: one('dotsH'),
  ChevronRight: one('chevR'), ChevronDown: one('chevD'), ChevronUp: one('chevU'), ArrowUp: one('up'), Swap: one('swap'), OpenInNew: one('boxArrow'),
  Refresh: one('refresh'), Remove: one('minus'), Link: one('link'), Edit: one('pencil'), Delete: one('trash'), Share: one('share'), Send: one('plane'),
  Leave: one('door'), Filter: one('funnel'), FilterOff: off('funnel'), ClearAll: [L('trash', 4.136, 1.92, 0.84), L('lines')], Grid: one('tiles'),
  k_other: one('shapes'), k_photo_spot: one('camera'), k_romantic: one('heart'), k_cafe: one('cup'), k_restaurant: one('cutlery'), k_bar: one('cocktail'),
  k_bakery: one('loaf'), k_fast_food: one('burger'), k_nightlife: one('moon'), k_winery: one('wine'), k_attraction: one('wheel'), k_viewpoint: one('binoculars'),
  k_museum: one('columns'), k_historic: one('castle'), k_landmark: one('obelisk'), k_zoo: one('paw'), k_park: one('tree'), k_nature: one('mountain'),
  k_beach: one('umbrella'), k_entertainment: one('ticket'), k_cinema: one('clapper'), k_sports: one('ball'), k_spa: one('lotus'), k_kids: one('balloon'),
  k_library: one('book'), k_shopping: one('bag'), k_market: one('stall'), k_groceries: one('basket'), k_stay: one('bed'), k_camping: one('tent'),
  k_rental: one('key'), k_fuel: one('pump'), k_parking: one('sign'), k_money: one('note'), k_health: one('cross'), k_pharmacy: one('pill'),
  k_toilets: one('wc'), k_education: one('cap'), k_public_office: one('office'), k_a_time_period: [L('calendar:bare'), L('insideRange')],
  k_all_time: one('infinity'), k_upcoming: [L('calendar:bare'), L('insideNext')],
};
// small helper parts made from big ones
Object.assign(PARTS, {
  magnifierSmall: P({ body: [ci(17.2, 17.2, 3.4)], out: ['M19.6 19.6l1.7 1.7'] }),
  pencilSmall: P({ body: ['M19.6 12.9a1.4 1.4 0 0 1 2 0l.4.4a1.4 1.4 0 0 1 0 2L16 21.3l-3 .5.5-3z'] }),
  // T1 picked 2026-12-15: same gap on top and right
  // album: AL12 AL10, line a bit further away (AL10, line a bit further away)
  album: P({"body": ["M4.22 5.21h11.64a2.42 2.42 0 0 1 2.42 2.42v8.73a2.42 2.42 0 0 1-2.42 2.42h-11.64a2.42 2.42 0 0 1-2.42-2.42v-8.73a2.42 2.42 0 0 1 2.42-2.42z"], "out": ["M21.6 7.4v9.2"], "inl": ["M2.67 15.39l3.59 -3.49 3.59 3.4 2.52 -2.42 5.04 3.3"], "holes": [[13.53, 9.48, 1.46]], "dots": [], "fills": [], "cuts": []}),
  stackBack: P({ out: ['M8.6 3.4h9.6a2.4 2.4 0 0 1 2.4 2.4v9.1'] }),
  pantograph: P({ out: ['M9.4 2.2h5.2', 'M10.6 2.2l-.7 2.4', 'M13.4 2.2l.7 2.4', 'M9.2 19.5v1.8', 'M14.8 19.5v1.8'] }),
  rails: P({ out: ['M8.8 19.5l-1.2 2', 'M15.2 19.5l1.2 2', 'M7.4 21.5h9.2'] }),
  underground: P({ out: ['M9.2 19.5v1.3', 'M14.8 19.5v1.3', 'M3.8 21.7h16.4'] }),
  wheels: P({ out: ['M9.2 19.5v1.8', 'M14.8 19.5v1.8', 'M3.7 9v2.6', 'M20.3 9v2.6'] }),
  // S2 picked 2026-12-15: square sign with the foot from A
  stopSign: P({"body": ["M9.5 3.5h5a3 3 0 0 1 3 3v4a3 3 0 0 1-3 3h-5a3 3 0 0 1-3-3v-4a3 3 0 0 1 3-3Z"], "out": ["M12 13.5v7", "M9 20.5h6"], "inl": ["M10.2 6.4v4.2", "M13.8 6.4v4.2", "M10.2 8.5h3.6"]}),
  blockBar: P({ inl: ['M6 18 18 6'] }),
});
// which parts each icon uses (for the page)
const ON_ICONS = { TripOn: 1, ExploreOn: 1, PersonOn: 1, FlameOn: 1, HeartOn: 1, BookmarkOn: 1, NearMeOn: 1 };

let kitN = 0;
function partSvg(p, on, wk) {
  const w = W * wk * (p.w || 1); // p.w: stroke weight for a part (Shahin 2026-12-15: basics a bit thicker)
  const st = (d) => `<path d="${d}" fill="none" stroke="currentColor" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round"/>`;
  const dots = p.dots.map(([x, y, r]) => `<circle cx="${x}" cy="${y}" r="${r}" fill="currentColor"/>`).join('') + (p.fills || []).map((d) => `<path d="${d}" fill="currentColor"/>`).join('');
  if (!on || !p.body.length) {
    return (p.offPaths || p.body).map(st).join('') + p.out.map(st).join('') + p.inl.map(st).join('') +
      p.holes.map(([x, y, r]) => `<circle cx="${x}" cy="${y}" r="${r}" fill="none" stroke="currentColor" stroke-width="${w}"/>`).join('') + dots;
  }
  const id = 'kt' + (kitN++);
  const m = `<mask id="${id}" maskUnits="userSpaceOnUse" x="-6" y="-6" width="36" height="36"><rect x="-6" y="-6" width="36" height="36" fill="#000"/>` +
    p.body.map((d) => `<path d="${d}" fill="#fff" stroke="#fff" stroke-width="${w}" stroke-linejoin="round"/>`).join('') +
    [...p.inl, ...(p.cuts || [])].map((d) => `<path d="${d}" fill="none" stroke="#000" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round"/>`).join('') +
    p.holes.map(([x, y, r]) => `<circle cx="${x}" cy="${y}" r="${r}" fill="#000"/>`).join('') +
    p.dots.map(([x, y, r]) => `<circle cx="${x}" cy="${y}" r="${r}" fill="#000"/>`).join('') + (p.fills || []).map((d) => `<path d="${d}" fill="#000"/>`).join('') + (p.cutFills || []).map((d) => `<path d="${d}" fill="#000"/>`).join('') + '</mask>'; // cutFills: areas cut only when on, not drawn when off
  return `<defs>${m}</defs><rect x="-6" y="-6" width="36" height="36" fill="currentColor" mask="url(#${id})"/>` + p.out.map(st).join('');
}
// silhouette of a layer, grown by the gap, used to cut the layers under it
function knockShape(l) {
  const p = getPart(l.p), g = (W + 2 * (typeof l.knock === 'number' ? l.knock : GAP)) / l.k; // knock may be a number: a wider gap
  const s = (d) => `<path d="${d}" fill="none" stroke="#000" stroke-width="${g}" stroke-linecap="round" stroke-linejoin="round"/>`;
  const inner = p.body.map((d) => `<path d="${d}" fill="#000"/>` + s(d)).join('') + p.out.map(s).join('');
  return `<g transform="translate(${l.x} ${l.y}) scale(${l.k})">${inner}</g>`;
}
function layerSvg(l, on) {
  const p = getPart(l.p);
  if (!p) throw new Error('no part ' + l.p);
  const inner = partSvg(p, on, 1 / l.k);
  return l.k === 1 && !l.x && !l.y ? inner : `<g transform="translate(${l.x} ${l.y}) scale(${l.k})">${inner}</g>`;
}
function iconSvg(name, on) {
  const layers = ICONS[name];
  if (!layers) throw new Error('no icon ' + name);
  on = on || !!ON_ICONS[name];
  // inside marks (insideX) ride on the part under them: when on they are cut out of it
  let out = '';
  layers.forEach((l, i) => {
    if (l.knock && out) {
      const id = 'kk' + (kitN++);
      out = `<defs><mask id="${id}" maskUnits="userSpaceOnUse" x="-6" y="-6" width="36" height="36"><rect x="-6" y="-6" width="36" height="36" fill="#fff"/>${knockShape(l)}</mask></defs><g mask="url(#${id})">${out}</g>`;
    }
    const p = getPart(l.p);
    if (on && i > 0 && !p.body.length && !p.out.length && (p.inl.length || p.holes.length || p.dots.length)) {
      // inside mark on a filled part: draw it in the page colour so it reads as cut out
      out += `<g style="color:var(--kt-cut)">${layerSvg({ ...l, p: l.p }, false)}</g>`;
      return;
    }
    out += layerSvg(l, on);
  });
  return out;
}
const kitIcon = (name, px, on) => `<svg width="${px}" height="${px}" viewBox="0 0 24 24" style="overflow:visible">${iconSvg(name, on)}</svg>`;
const kitPart = (name, px, on) => `<svg width="${px}" height="${px}" viewBox="0 0 24 24" style="overflow:visible">${partSvg(PARTS[name], on, 1)}</svg>`;
function partsOf(name) { return [...new Set(ICONS[name].map((l) => l.p.split(':')[0]))]; }
// 'calendar:bare' = the same part without its dots and holes, for icons that put their own mark inside
function getPart(n) { const [b, m] = n.split(':'); const p = PARTS[b]; return m === 'bare' ? { ...p, dots: [], holes: [], fills: [] } : p; }

// Review state, updated by Claude as Shahin approves icons one by one.
const APPROVED = ['part:around', 'TravelExplore', 'part:castle', 'k_historic', 'part:pin', 'Place', 'part:camera', 'Camera', 'k_photo_spot', 'part:person', 'Person', 'part:photo', 'part:bell', 'Notifications', 'part:heart', 'Heart', 'HeartOn', 'k_romantic', 'part:bookmark', 'Bookmark', 'BookmarkOn', 'part:calendar', 'Calendar', 'part:globe', 'Public', 'part:lock', 'Lock', 'part:eye', 'part:eyeClosed', 'Hidden', 'part:pencil', 'Edit', 'part:bubble', 'Comment', 'part:magnifier', 'Search', 'part:clock', 'Schedule', 'part:backpack', 'Trip', 'TripOn', 'ExploreOn', 'PersonOn', 'part:star', 'Star', 'part:sparkle', 'Sparkle', 'part:arrowNav', 'NearMe', 'NearMeOn', 'part:shield', 'Verified', 'part:gear', 'Settings', 'part:slash', 'part:bPlus', 'part:bCheck', 'part:trash', 'Delete', 'part:flag', 'Flag', 'part:envelope', 'Email', 'part:ring', 'RouteStart', 'part:layers', 'Layers', 'part:map', 'Map', 'part:bMinus', 'part:spotlight', 'Spotlight', 'SpotlightOff', 'part:circle', 'part:ground', 'part:funnel', 'Filter', 'BookmarkRemove', 'LayersOff', 'Community', 'Group', 'PinDrop', 'part:spotBy', 'PersonPin', 'part:cabin', 'part:target', 'MyLocation', 'PersonAdd', 'PersonCheck', 'PersonRemove', 'GpsOff', 'LocationOff', 'part:diamond', 'Directions', 'EditDates', 'Tram', 'Subway', 'part:pantograph', 'part:underground', 'part:car', 'Car', 'AddAPhoto', 'AddPhoto', 'part:corners', 'FitView', 'part:bike', 'Bike', 'part:bus', 'Bus', 'Train', 'part:rails', 'part:hull', 'Boat', 'part:walker', 'Walk', 'part:stopSign', 'Transit', 'Info', 'part:insideI', 'Error', 'Block', 'part:insideBang', 'part:blockBar', 'part:blocks', 'District', 'part:towers', 'City', 'part:road', 'Street', 'part:cake', 'Birthday', 'part:at', 'Username', 'part:infinity', 'k_all_time', 'part:ballot', 'Vote', 'part:broom', 'CleanUp', 'part:back', 'Back', 'part:browser', 'Website', 'part:compass', 'Explore', 'part:hut', 'Village', 'part:house', 'House', 'part:chevR', 'ChevronRight', 'part:chevD', 'ChevronDown', 'part:chevU', 'ChevronUp', 'part:up', 'ArrowUp', 'part:swap', 'Swap', 'part:close', 'Close', 'part:plus', 'Add', 'part:check', 'Check', 'CheckCircle', 'part:insideCheck', 'part:dotsV', 'part:dotsH', 'MoreVert', 'MoreHoriz', 'part:boxArrow', 'OpenInNew', 'part:link', 'Link', 'part:share', 'Share', 'part:refresh', 'Refresh', 'part:minus', 'Remove', 'part:door', 'Leave', 'FilterOff', 'part:tiles', 'Grid', 'part:plane', 'Send', 'part:lines', 'ClearAll', 'part:shapes', 'k_other', 'part:cutlery', 'k_restaurant', 'part:burger', 'k_fast_food', 'part:cup', 'k_cafe', 'part:cocktail', 'k_bar', 'part:loaf', 'k_bakery', 'part:columns', 'k_museum', 'part:moon', 'k_nightlife', 'part:binoculars', 'k_viewpoint', 'part:obelisk', 'k_landmark', 'part:wine', 'k_winery', 'part:mountain', 'k_nature', 'part:umbrella', 'k_beach', 'part:paw', 'k_zoo', 'part:ball', 'k_sports', 'part:wheel', 'k_attraction', 'part:clapper', 'k_cinema', 'part:ticket', 'k_entertainment', 'part:lotus', 'k_spa', 'part:bag', 'k_shopping', 'part:bed', 'k_stay', 'part:stall', 'k_market', 'part:tree', 'k_park', 'part:balloon', 'k_kids', 'part:basket', 'k_groceries', 'part:tent', 'k_camping', 'part:cross', 'k_health', 'part:pump', 'k_fuel', 'part:sign', 'k_parking', 'part:cap', 'k_education', 'part:insideRange', 'k_a_time_period', 'part:insideNext', 'k_upcoming', 'part:note', 'k_money', 'part:wc', 'k_toilets', 'part:key', 'k_rental', 'part:pill', 'k_pharmacy', 'part:album', 'Photos', 'part:book', 'k_library', 'part:office', 'k_public_office', 'part:flame', 'Flame', 'FlameOn'
];          // icon or part keys Shahin approved ('part:pin' for a part)
const UPDATED = {};           // key -> what changed in the last redraw, waiting for his OK

// Options to choose from when a redraw needs a pick: key -> [[letter, name, part]]
const OPTIONS = {






































































};
// draw an icon as if a part were swapped for an option
function withPart(name, part, fn) { const old = PARTS[name]; PARTS[name] = part; try { return fn(); } finally { PARTS[name] = old; } }
