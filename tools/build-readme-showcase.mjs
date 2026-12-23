// Builds the README banner, screen strip, widget boards and social preview from the
// emulator captures in docs/images (see tools/capture-showcase.ps1). Light images use the
// Porcelain captures; dark images use the Default theme.
// Run `npm install --prefix tools` once, then `node tools/build-readme-showcase.mjs`.
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';
import fs from 'node:fs';
import path from 'node:path';
const require = createRequire(import.meta.url);
const sharp = require('sharp');
const root = fileURLToPath(new URL('../docs/images/', import.meta.url));
const at = (file, type = 'png') => path.join(root, `${file}.${type}`);
// Dark gradients need more shades than a 256-colour PNG has. WebP keeps them smooth in a smaller file.
const smooth = { quality: 92, smartSubsample: true, effort: 6 };
const sans = 'Segoe UI, Helvetica, Arial, sans-serif';
const mono = 'Consolas, Menlo, monospace';

const modes = {
  dark: {
    suffix: '', ink: '#eef5fb', muted: '#a3adbb', accent: '#b7ead4', faint: '#7d8794',
    pill: { fill: '#26705c', opacity: 0.18, stroke: '#2e5a55', text: '#b7ead4' },
    bg: ['#1a3a46', '#131d26', '#0b1117'], glowA: '#b7ead4', glowB: '#73bdf5', glow: 0.12,
    rim: ['#6a7682', '#283038', '#12171c', '#323a42'], rimLine: 'rgba(255,255,255,0.22)', statusInk: '#eef5fb', shadow: 0.55,
  },
  light: {
    suffix: '-porcelain', ink: '#182d41', muted: '#4b5967', accent: '#26705c', faint: '#647080',
    pill: { fill: '#e3f4ec', opacity: 1, stroke: '#a9d8c6', text: '#1d5e4b' },
    bg: ['#d9efe7', '#eef3f7', '#f8fafc'], glowA: '#7fd3b4', glowB: '#73bdf5', glow: 0.2,
    rim: ['#f5f7f9', '#c6cdd4', '#9ca5ae', '#e1e6ea'], rimLine: 'rgba(255,255,255,0.8)', statusInk: '#1c1f26', shadow: 0.22,
  },
};

const text = (x, y, value, { size = 24, color, weight = 400, family = sans, spacing = 0, anchor = 'start' } = {}) =>
  `<text x="${x}" y="${y}" font-family="${family}" font-size="${size}" font-weight="${weight}" fill="${color}" letter-spacing="${spacing}" text-anchor="${anchor}">${value}</text>`;
const svg = (width, height, body) => Buffer.from(`<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}">${body}</svg>`);

const backdrop = (m, width, height) => `
  <defs>
    <radialGradient id="bg" cx="0.78" cy="0.15" r="1.1"><stop stop-color="${m.bg[0]}"/><stop offset="0.45" stop-color="${m.bg[1]}"/><stop offset="1" stop-color="${m.bg[2]}"/></radialGradient>
    <filter id="blur" x="-60%" y="-60%" width="220%" height="220%"><feGaussianBlur stdDeviation="90"/></filter>
  </defs>
  <rect width="${width}" height="${height}" fill="url(#bg)"/>
  <circle cx="${width * 0.8}" cy="${height * 0.2}" r="${height * 0.32}" fill="${m.glowA}" opacity="${m.glow}" filter="url(#blur)"/>
  <circle cx="${width * 0.18}" cy="${height * 0.95}" r="${height * 0.28}" fill="${m.glowB}" opacity="${m.glow * 0.7}" filter="url(#blur)"/>`;

async function rounded(file, width, radius) {
  const buffer = await sharp(at(file)).resize({ width }).png().toBuffer();
  const { height } = await sharp(buffer).metadata();
  const mask = svg(width, height, `<rect width="${width}" height="${height}" rx="${radius}" fill="#fff"/>`);
  return { buffer: await sharp(buffer).composite([{ input: mask, blend: 'dest-in' }]).png().toBuffer(), width, height, radius };
}

/**
 * A modern phone around a 393×820 dp capture: thin even bezel, punch-hole camera, side keys,
 * an edge highlight and a clean 12:00 status bar drawn into the capture's empty status band.
 */
async function phone(file, m, screenWidth) {
  const k = screenWidth / 1179;
  const bezel = Math.round(screenWidth * 0.03), rim = Math.max(3, Math.round(screenWidth * 0.012));
  const radius = Math.round(screenWidth * 0.13);
  const screen = await sharp(at(file)).resize({ width: screenWidth }).png().toBuffer();
  const sh = (await sharp(screen).metadata()).height;
  const cy = 58 * k, font = 38 * k, u = 30 * k, right = screenWidth - 60 * k;
  const status = svg(screenWidth, sh, `
    ${text(70 * k, cy + font * 0.36, '12:00', { size: font, color: m.statusInk, weight: 600 })}
    <g fill="${m.statusInk}">
      <rect x="${right - u * 1.05}" y="${cy - u * 0.42}" width="${u * 1.05}" height="${u * 0.84}" rx="${u * 0.22}"/>
      <rect x="${right + 2 * k}" y="${cy - u * 0.16}" width="${4 * k + 1}" height="${u * 0.32}" rx="1"/>
      <path d="M${right - u * 2.5} ${cy + u * 0.42}L${right - u * 1.45} ${cy + u * 0.42}L${right - u * 1.45} ${cy - u * 0.55}Z"/>
      <path d="M${right - u * 3.25} ${cy + u * 0.46}L${right - u * 3.95} ${cy - u * 0.12}A${u} ${u} 0 0 1 ${right - u * 2.55} ${cy - u * 0.12}Z"/>
    </g>
    <circle cx="${screenWidth / 2}" cy="${cy}" r="${19 * k + 1}" fill="#030405"/>
    <circle cx="${screenWidth / 2}" cy="${cy}" r="${8 * k + 0.5}" fill="#16202a"/>`);
  const inner = radius - bezel - rim;
  const mask = svg(screenWidth, sh, `<rect width="${screenWidth}" height="${sh}" rx="${inner}" fill="#fff"/>`);
  const shown = await sharp(screen).composite([{ input: status }, { input: mask, blend: 'dest-in' }]).png().toBuffer();
  const key = Math.max(3, Math.round(screenWidth * 0.011));
  const body = screenWidth + (bezel + rim) * 2, width = body + key, height = sh + (bezel + rim) * 2;
  const frame = svg(width, height, `
    <defs><linearGradient id="rim" x1="0" y1="0" x2="1" y2="1"><stop stop-color="${m.rim[0]}"/><stop offset="0.25" stop-color="${m.rim[1]}"/><stop offset="0.7" stop-color="${m.rim[2]}"/><stop offset="1" stop-color="${m.rim[3]}"/></linearGradient>
    <linearGradient id="key" x1="0" x2="1"><stop stop-color="${m.rim[2]}"/><stop offset="1" stop-color="${m.rim[0]}"/></linearGradient></defs>
    <rect x="${body - 3}" y="${height * 0.2}" width="${key + 3}" height="${height * 0.07}" rx="${key / 2}" fill="url(#key)"/>
    <rect x="${body - 3}" y="${height * 0.3}" width="${key + 3}" height="${height * 0.13}" rx="${key / 2}" fill="url(#key)"/>
    <rect x="0.5" y="0.5" width="${body - 1}" height="${height - 1}" rx="${radius}" fill="url(#rim)"/>
    <rect x="${rim}" y="${rim}" width="${body - rim * 2}" height="${height - rim * 2}" rx="${radius - rim}" fill="#05070a"/>
    <rect x="1.5" y="1.5" width="${body - 3}" height="${height - 3}" rx="${radius - 1}" fill="none" stroke="${m.rimLine}" stroke-width="1.5"/>`);
  const buffer = await sharp(frame).composite([{ input: shown, left: rim + bezel, top: rim + bezel }]).png().toBuffer();
  return { buffer, width, height, radius };
}

/** Bakes a soft drop shadow from an item's own alpha, then rotates both together. */
async function lifted(item, opacity, degrees = 0) {
  const pad = 70;
  const alpha = await sharp(item.buffer).extractChannel('alpha').toBuffer();
  const shape = await sharp({ create: { width: item.width, height: item.height, channels: 3, background: '#000' } }).joinChannel(alpha).png().toBuffer();
  const shadow = await sharp(shape).extend({ top: pad, bottom: pad, left: pad, right: pad, background: { r: 0, g: 0, b: 0, alpha: 0 } }).blur(24).png().toBuffer();
  const W = item.width + pad * 2, H = item.height + pad * 2;
  const faded = await sharp(shadow).composite([{ input: svg(W, H, `<rect width="${W}" height="${H}" fill="#fff" fill-opacity="${opacity}"/>`), blend: 'dest-in' }]).png().toBuffer();
  let buffer = await sharp(faded).composite([{ input: item.buffer, left: pad, top: pad - 18 }]).png().toBuffer();
  if (degrees) buffer = await sharp(buffer).rotate(degrees, { background: { r: 0, g: 0, b: 0, alpha: 0 } }).png().toBuffer();
  const meta = await sharp(buffer).metadata();
  // Offsets locate the item's original top-left inside the padded, rotated canvas.
  return { buffer, width: meta.width, height: meta.height, dx: (meta.width - item.width) / 2, dy: (meta.height - item.height) / 2 };
}

async function render(name, m, W, H, layers, overlay) {
  const composites = [];
  for (const { item, left, top } of layers) {
    // Clip each layer to the canvas; sharp rejects overlays that reach past its edges.
    const x = Math.round(left - (item.dx ?? 0)), y = Math.round(top - (item.dy ?? 0));
    const { width, height } = await sharp(item.buffer).metadata();
    const cx = Math.max(0, -x), cy = Math.max(0, -y);
    const cw = Math.min(width - cx, W - Math.max(0, x)), ch = Math.min(height - cy, H - Math.max(0, y));
    if (cw <= 0 || ch <= 0) continue;
    const input = await sharp(item.buffer).extract({ left: cx, top: cy, width: cw, height: ch }).png().toBuffer();
    composites.push({ input, left: Math.max(0, x), top: Math.max(0, y) });
  }
  if (overlay) composites.push({ input: svg(W, H, overlay), left: 0, top: 0 });
  // Square corners on a solid backdrop, so pictures line up with GitHub's square tables.
  await sharp(svg(W, H, backdrop(m, W, H))).composite(composites).webp(smooth).toFile(at(name, 'webp'));
}

const icon = { buffer: await sharp(at('app-icon')).resize(96).png().toBuffer() };

for (const [mode, m] of Object.entries(modes)) {
  const s = m.suffix;
  // Banner: three dashboard captures and the Pages widget. 1600×800.
  {
    const home = await lifted(await phone('home' + s, m, 330), m.shadow);
    const left = await lifted(await phone('trends' + s, m, 290), m.shadow, -8);
    const right = await lifted(await phone('limits' + s, m, 290), m.shadow, 8);
    const widget = await lifted(await rounded('widget-pages-overview' + s, 480, 28), m.shadow);
    const pills = ['PRIVATE HUB', 'READ ONLY', 'NO ANALYTICS'].map((label, i) => {
      const x = 96 + [0, 200, 378][i], w = [184, 162, 202][i];
      return `<rect x="${x}" y="584" width="${w}" height="44" rx="22" fill="${m.pill.fill}" fill-opacity="${m.pill.opacity}" stroke="${m.pill.stroke}" stroke-width="1.5"/>` +
        text(x + w / 2, 613, label, { size: 17, color: m.pill.text, weight: 700, family: mono, spacing: 1.5, anchor: 'middle' });
    }).join('');
    await render(`readme-banner-${mode}`, m, 1600, 800, [
      { item: icon, left: 88, top: 96 },
      { item: left, left: 812, top: 118 },
      { item: right, left: 1208, top: 118 },
      { item: home, left: 1012, top: 44 },
      { item: widget, left: 748, top: 492 },
    ], text(204, 154, 'TOKEN MONITOR  ·  ANDROID', { size: 22, color: m.accent, weight: 700, family: mono, spacing: 4 }) +
      text(92, 300, 'Your desktop usage.', { size: 70, color: m.ink, weight: 700 }) +
      text(92, 382, 'In your pocket.', { size: 70, color: m.ink, weight: 700 }) +
      text(96, 454, 'Totals, limits, models and trends from the', { size: 28, color: m.muted }) +
      text(96, 494, 'Token Monitor Hub on your own desktop.', { size: 28, color: m.muted }) +
      text(96, 534, 'The phone reads. The desktop stays in control.', { size: 28, color: m.muted }) + pills +
      // No version here, so the banner stays accurate across releases.
      text(96, 734, 'Android 8+  ·  made-up demonstration data', { size: 19, color: m.faint, family: mono }));
  }
  // Screens strip: five dashboard captures with short captions. 1600×760.
  {
    const shots = [['home', 'Command center', 'Totals, limits and tools'], ['filtered-models', 'Tap a tool', 'Spending and models'],
      ['trends', 'Busy days', 'Streaks and heatmap'], ['limits', 'Limits', 'Windows and resets'], ['projects', 'Projects', 'Searchable usage']];
    const layers = [];
    let captions = '';
    for (const [i, [file, title, line]] of shots.entries()) {
      const p = await phone(file + s, m, 258);
      const cx = 64 + i * 294.4 + 147.2;
      layers.push({ item: await lifted(p, m.shadow), left: cx - p.width / 2, top: 44 });
      captions += text(cx, 44 + p.height + 60, title, { size: 26, color: m.ink, weight: 700, anchor: 'middle' }) +
        text(cx, 44 + p.height + 96, line, { size: 21, color: m.muted, anchor: 'middle' });
    }
    await render(`readme-screens-${mode}`, m, 1600, 760, layers, captions);
  }
  // Pages widget board: the four production renders. 1600×1040.
  {
    const pages = ['overview', 'limits', 'breakdown', 'activity'];
    const pos = [[72, 96], [838, 96], [72, 566], [838, 566]];
    const layers = [];
    for (const [i, page] of pages.entries()) layers.push({ item: await lifted(await rounded(`widget-pages-${page}${s}`, 690, 34), m.shadow), left: pos[i][0], top: pos[i][1] });
    await render(`readme-widgets-${mode}`, m, 1600, 1040, layers,
      pages.map((p, i) => text(pos[i][0] + 4, pos[i][1] - 28, p.toUpperCase(), { size: 20, color: m.accent, weight: 700, family: mono, spacing: 4 })).join('') +
      text(72, 1002, 'Production renders with made-up data. Tap the left or right edge of the widget to switch pages.', { size: 21, color: m.faint }));
  }
  // Pair guide: the first-run screen and Settings → Connection with made-up addresses. 1200×860.
  {
    const shots = [['pair-welcome', 'First run', 'Hub address and secret'], ['pair-connection', 'Settings → Connection', 'Home Wi-Fi address and Find']];
    const layers = [];
    let captions = '';
    for (const [i, [file, title, line]] of shots.entries()) {
      const p = await phone(file + s, m, 300);
      const cx = 300 + i * 600;
      layers.push({ item: await lifted(p, m.shadow), left: cx - p.width / 2, top: 40 });
      captions += text(cx, 40 + p.height + 56, title, { size: 26, color: m.ink, weight: 700, anchor: 'middle' }) +
        text(cx, 40 + p.height + 92, line, { size: 21, color: m.muted, anchor: 'middle' });
    }
    await render(`pair-steps-${mode}`, m, 1200, 860, layers, captions);
  }
  // Theme board: the Pages widget Overview in each preset theme, on this mode's backdrop. 1600×500.
  {
    const themes = [['default', ''], ['obsidian', '-obsidian'], ['porcelain', '-porcelain']];
    const layers = [];
    for (const [i, [, file]] of themes.entries()) layers.push({ item: await lifted(await rounded(`widget-pages-overview${file}`, 468, 24), m.shadow), left: 72 + i * 504, top: 124 });
    await render(`readme-themes-${mode}`, m, 1600, 500, layers,
      themes.map(([t], i) => text(76 + i * 504, 96, t.toUpperCase(), { size: 20, color: m.accent, weight: 700, family: mono, spacing: 4 })).join('') +
      text(72, 462, 'Default, Obsidian and Porcelain, or paste a desktop theme code. Saved widgets recolour on the spot.', { size: 21, color: m.faint }));
  }
}
// Call-to-action buttons at 2× for crisp display at 300 px. The Download button is the same in
// both modes; the outlined Pair button has a light and a dark version.
{
  const W = 600, H = 128;
  const download = '<path d="M0 -15v22M-9 -2l9 9 9-9M-14 15h28" fill="none" stroke="#fff" stroke-width="3.4" stroke-linecap="round" stroke-linejoin="round"/>';
  const link = (c) => `<g fill="none" stroke="${c}" stroke-width="3.4" stroke-linecap="round"><path d="M-2 4a7 7 0 0 0 10 0l6-6a7 7 0 0 0-10-10l-2 2"/><path d="M2 -4a7 7 0 0 0-10 0l-6 6a7 7 0 0 0 10 10l2-2"/></g>`;
  const button = (fill, stroke, ink, sub, glyph, title, line) => svg(W, H, `
    <defs><linearGradient id="b" x1="0" y1="0" x2="0.4" y2="1"><stop stop-color="#2db0ff"/><stop offset="1" stop-color="#1f7cf2"/></linearGradient></defs>
    <rect x="2" y="2" width="${W - 4}" height="${H - 4}" rx="26" fill="${fill}" stroke="${stroke}" stroke-width="${stroke === 'none' ? 0 : 3}"/>
    <g transform="translate(62 ${H / 2})">${glyph}</g>
    ${text(112, 60, title, { size: 33, color: ink, weight: 700 })}
    ${text(113, 96, line, { size: 23, color: sub })}`);
  await sharp(button('url(#b)', 'none', '#ffffff', '#e3f1ff', download, 'Download for Android', 'Signed APK  ·  Android 8+')).png().toFile(at('readme-download'));
  for (const [mode, fill, stroke, ink, sub] of [['dark', '#121c26', '#3d566b', '#e6f1fa', '#a3adbb'], ['light', '#ffffff', '#c3d0dc', '#182d41', '#4b5967']]) {
    await sharp(button(fill, stroke, ink, sub, link(ink), 'Pair with your desktop', 'Tailscale  ·  Wi-Fi  ·  HTTPS')).png().toFile(at(`readme-pair-${mode}`));
  }
}
// Social preview: the dark banner with square corners at the 1280×640 card GitHub shows for links.
// Upload it under the repository's Settings → General → Social preview.
// GitHub accepts only PNG or JPG for the social preview.
await sharp(at('readme-banner-dark', 'webp')).flatten({ background: modes.dark.bg[2] }).resize(1280, 640)
  .png({ compressionLevel: 9 }).toFile(at('social-preview'));

// Line icons for the README and Pair guide. One teal that reads on GitHub's light and dark
// backgrounds, drawn on a 24-unit grid and saved at 64 px for display at 20–32 px.
{
  const teal = '#2f9e83';
  const icons = {
    receipt: '<path d="M6 3h12v18l-3-2-3 2-3-2-3 2z"/><path d="M9 8h6M9 12h6M9 16h3"/>',
    gauge: '<path d="M4 15a8 8 0 1 1 16 0"/><path d="M12 15l4-5"/><circle cx="12" cy="15" r="1.2"/>',
    pin: '<path d="M9 3h6l-1 6 3 3H7l3-3z"/><path d="M12 12v9"/>',
    coins: '<ellipse cx="9" cy="7" rx="5" ry="2.5"/><path d="M4 7v4c0 1.4 2.2 2.5 5 2.5s5-1.1 5-2.5V7"/><path d="M10 15.5c.6 1.2 2.6 2 5 2 2.8 0 5-1.1 5-2.5v-4c0-1.4-2.2-2.5-5-2.5"/>',
    zap: '<path d="M13 3L5 14h6l-1 7 8-11h-6z"/>',
    shield: '<path d="M12 3l7.5 3v5.5c0 4.6-3.2 8.3-7.5 9.5-4.3-1.2-7.5-4.9-7.5-9.5V6z"/><path d="M8.7 12.2l2.3 2.3 4.4-4.6"/>',
    pie: '<path d="M12 3a9 9 0 1 0 9 9h-9z"/><path d="M15 3.5A9 9 0 0 1 20.5 9H15z"/>',
    report: '<rect x="4" y="3" width="16" height="18" rx="2"/><path d="M8 16v-3M12 16V9M16 16v-5"/>',
    flame: '<path d="M12 21c-3.9 0-6.5-2.6-6.5-6.2 0-3.4 2.6-5.3 3.6-8.8 1.8 1.3 2.6 3 2.6 4.6 1-.6 1.6-1.7 1.8-3 2.4 2 4 4.4 4 7.2 0 3.6-2.6 6.2-5.5 6.2z"/>',
    globe: '<circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3c2.8 2.8 2.8 15.2 0 18M12 3c-2.8 2.8-2.8 15.2 0 18"/>',
    pages: '<rect x="3" y="5" width="18" height="14" rx="3"/><path d="M9 16h6"/><circle cx="10" cy="16" r=".5"/><path d="M6 10l-1.5 2L6 14M18 10l1.5 2L18 14"/>',
    resize: '<rect x="3" y="3" width="18" height="18" rx="3"/><path d="M14 10l4-4M18 6h-4M18 6v4M10 14l-4 4M6 18h4M6 18v-4"/>',
    refresh: '<path d="M20 11a8 8 0 0 0-14.5-4.5L4 8"/><path d="M4 3v5h5"/><path d="M4 13a8 8 0 0 0 14.5 4.5L20 16"/><path d="M20 21v-5h-5"/>',
    live: '<circle cx="12" cy="12" r="2"/><path d="M8 8a5.7 5.7 0 0 0 0 8M16 8a5.7 5.7 0 0 1 0 8M5 5a10 10 0 0 0 0 14M19 5a10 10 0 0 1 0 14"/>',
    clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
    wifi: '<path d="M2.5 9a14 14 0 0 1 19 0M5.5 12.5a9.5 9.5 0 0 1 13 0M8.5 16a5 5 0 0 1 7 0"/><circle cx="12" cy="19.2" r="1"/>',
    tailnet: '<circle cx="12" cy="5" r="2"/><circle cx="5" cy="19" r="2"/><circle cx="19" cy="19" r="2"/><path d="M11 6.8L6 17.2M13 6.8l5 10.4M7 19h10"/>',
    internet: '<mask id="m"><rect width="24" height="24" fill="#fff"/><rect x="13" y="12.5" width="11" height="11.5" rx="2" fill="#000"/></mask><g mask="url(#m)"><circle cx="11" cy="11" r="8"/><path d="M3 11h16M11 3c2.4 2.4 2.4 13.6 0 16M11 3c-2.4 2.4-2.4 13.6 0 16"/></g><rect x="15" y="16" width="7" height="5.5" rx="1.2"/><path d="M16.5 16v-1.3a2 2 0 0 1 4 0V16"/>',
    eye: '<path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z"/><circle cx="12" cy="12" r="3"/>',
    key: '<circle cx="8" cy="12" r="4"/><path d="M12 12h9M18 12v3M15.5 12v2.2"/>',
    toggle: '<rect x="2.5" y="7" width="19" height="10" rx="5"/><circle cx="16.5" cy="12" r="3"/>',
    noads: '<circle cx="12" cy="12" r="9"/><path d="M5.6 5.6l12.8 12.8"/>',
    verified: '<path d="M12 3l2.3 1.7 2.8-.2.9 2.7 2.4 1.5-.9 2.7.9 2.7-2.4 1.5-.9 2.7-2.8-.2L12 21l-2.3-1.7-2.8.2-.9-2.7-2.4-1.5.9-2.7-.9-2.7 2.4-1.5.9-2.7 2.8.2z"/><path d="M8.8 12.2l2.2 2.2 4.2-4.4"/>',
    chat: '<path d="M4 5h16v11H9l-5 4z"/><path d="M8 9h8M8 12h5"/>',
    desktop: '<rect x="2.5" y="4" width="19" height="12" rx="2"/><path d="M8 20h8M12 16v4"/>',
    phone: '<rect x="6.5" y="2.5" width="11" height="19" rx="2.5"/><path d="M11 18.5h2"/>',
    search: '<circle cx="11" cy="11" r="6.5"/><path d="M16 16l4.5 4.5"/>',
    check: '<circle cx="12" cy="12" r="9"/><path d="M8 12.3l2.7 2.7L16.2 9.5"/>',
    alert: '<path d="M12 3.5l9.5 16.5h-19z"/><path d="M12 10v4.5"/><circle cx="12" cy="17.3" r=".6"/>',
    stack: '<path d="M12 3l9 5-9 5-9-5z"/><path d="M3 13l9 5 9-5"/>',
    download: '<path d="M12 3.5v11M7.5 10l4.5 4.5 4.5-4.5M4.5 19.5h15"/>',
  };
  fs.mkdirSync(path.join(root, 'icons'), { recursive: true });
  for (const [name, body] of Object.entries(icons)) {
    const art = `<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64" viewBox="0 0 24 24" fill="none" stroke="${teal}" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">${body}</svg>`;
    await sharp(Buffer.from(art)).png({ compressionLevel: 9 }).toFile(path.join(root, 'icons', `${name}.png`));
  }
}

console.log('Rendered README banner, screens, widget and theme boards in light and dark, and the social preview.');
