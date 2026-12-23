// What the pages of this folder share: type, glass, line icons and pictures of the game.
import { gem } from './gem.js';
export const post = (u, b) => fetch(u, { method: 'POST', body: b });
export const C = { ink: '#0b0d15', text: '#f3f6ff', soft: '#a9b4cf', cyan: '#5fd2ff', blue: '#7c8bff', pink: '#ff8ad8', gold: '#ffc861', green: '#67e6a5', red: '#ff7a7a' };
export async function fonts() { const f = new FontFace('Russo', 'url(/src/main/resources/assets/skyglass/font/russo_one.ttf)'); await f.load(); document.fonts.add(f); }
export const load = async u => { const i = new Image(); i.src = u; await i.decode(); return i; };
export const shot = n => load(`/files/sg-${n}.png`);
export const canvas = (w, h) => { const c = document.createElement('canvas'); c.width = w; c.height = h; const g = c.getContext('2d'); g.imageSmoothingQuality = 'high'; return [c, g]; };
export const save = async (c, n) => post('/save/' + n, await new Promise(r => c.toBlob(r, 'image/png')));
export const stone = (w, h, o) => { const c = document.createElement('canvas'); c.width = w; c.height = h; gem(c)({ back: 0, glow: 0, AA: 4, ...o }); return c; };
export const rr = (g, x, y, w, h, r) => { g.beginPath(); g.roundRect(x, y, w, h, r); };
export const cover = (g, i, x, y, w, h) => { const iw = i.width, ih = i.height, s = Math.max(w / iw, h / ih); g.drawImage(i, x + (w - iw * s) / 2, y + (h - ih * s) / 2, iw * s, ih * s); };
export function type(g, s, x, y, size, fill = C.text, o = {}) { g.save(); g.font = `${size}px Russo`; g.textAlign = o.align || 'left'; g.textBaseline = 'alphabetic'; g.letterSpacing = (o.track || 0) + 'px'; if (o.glow) { g.shadowColor = o.glow; g.shadowBlur = size * .6; } g.fillStyle = fill; g.fillText(s, x, y); const w = g.measureText(s).width; g.restore(); return w; }
export const fit = (g, s, size, max) => { g.font = `${size}px Russo`; const w = g.measureText(s).width; return w > max ? size * max / w : size; };
export const grad = (g, x0, y0, x1, y1, ...c) => { const l = g.createLinearGradient(x0, y0, x1, y1); c.forEach((k, i) => l.addColorStop(i / (c.length - 1), k)); return l; };
/** A pane of smoked glass: shadow, body, light from above, one bright edge. */
export function pane(g, x, y, w, h, r, o = {}) {
	g.save(); g.shadowColor = 'rgba(0,0,0,.55)'; g.shadowBlur = o.shadow ?? 40; g.shadowOffsetY = (o.shadow ?? 40) * .4; g.fillStyle = `rgba(16,19,30,${o.fill ?? .82})`; rr(g, x, y, w, h, r); g.fill(); g.restore();
	g.save(); rr(g, x, y, w, h, r); g.clip(); g.fillStyle = grad(g, 0, y, 0, y + h, 'rgba(255,255,255,.10)', 'rgba(255,255,255,.02)', 'rgba(255,255,255,0)'); g.fillRect(x, y, w, h);
	if (o.tint) { const q = g.createRadialGradient(x + w * .1, y, 0, x + w * .1, y, w * .8); q.addColorStop(0, o.tint + '40'); q.addColorStop(1, o.tint + '00'); g.fillStyle = q; g.fillRect(x, y, w, h); } g.restore();
	g.lineWidth = o.line ?? 2; g.strokeStyle = grad(g, x, y, x, y + h, o.edge || 'rgba(190,225,255,.55)', 'rgba(140,160,220,.16)'); rr(g, x + 1, y + 1, w - 2, h - 2, r - 1); g.stroke();
}
/** A picture as a framed tile: round corners, a hairline of light. */
export function framed(img, w, h, r, sx, sy, sw, sh) { const [c, g] = canvas(w, h); rr(g, 0, 0, w, h, r); g.save(); g.clip(); g.drawImage(img, sx, sy, sw, sh, 0, 0, w, h); g.restore(); g.lineWidth = 3; g.strokeStyle = grad(g, 0, 0, 0, h, 'rgba(200,225,255,.42)', 'rgba(140,160,220,.14)'); rr(g, 1.5, 1.5, w - 3, h - 3, r - 1); g.stroke(); return [c, g]; }
/** Line icons on a field of 24, one stroke, round ends. */
export const I = {
	pick: 'M4 9.5C8 4.6 14.5 3.6 19.8 6.2M14.5 5.2C18 8.6 19.4 13 18.4 18M15.2 8.8 5 19',
	wheat: 'M12 21V8M12 8c-2.2-1-2.6-3.2 0-5 2.6 1.8 2.2 4 0 5ZM12 13c-3 .2-4.6-1.4-4.6-4 2.800 0 4.600 1.200 4.600 4ZM12 13c3 .2 4.600-1.400 4.600-4-2.800 0-4.600 1.200-4.600 4ZM12 18c-3 .2-4.600-1.400-4.600-4 2.800 0 4.600 1.200 4.600 4ZM12 18c3 .2 4.600-1.400 4.600-4-2.800 0-4.600 1.200-4.600 4Z',
	fish: 'M3 12c3.200-5 9.600-6.200 14-1.200l4-3v8.400l-4-3C12.600 18.200 6.200 17 3 12ZM8.200 11v.01',
	sword: 'M19.500 4.500 9 15M19.500 4.500h-3.600L7.600 12.800M19.500 4.500v3.600l-8.300 8.300M6.200 12.200l5.600 5.600M8.400 15.600 4.500 19.500',
	tree: 'M12 21v-7M12 3 6.500 10h2.700L5 15.500h14L14.800 10h2.700L12 3Z',
	chest: 'M4 10.500C4 7.500 5.500 6 8.200 6h7.600C18.500 6 20 7.500 20 10.500V18H4v-7.500ZM4 11.500h6M14 11.500h6M10.200 10h3.600v3.600h-3.600Z',
	spark: 'M12 3c.7 5 3 7.500 8 8.200-5 .9-7.300 3.300-8 8.300-.7-5-3-7.400-8-8.300 5-.7 7.300-3.200 8-8.200ZM19 3.200v3.600M17.200 5h3.600',
	panes: 'M4 5.500h9.500v7H4ZM10.500 12.500v6H20V9h-6.500',
	board: 'M5 4h14v16H5ZM8.500 8h7M8.500 12h7M8.500 16h4',
	down: 'M12 4v11M12 15l-4.500-4.500M12 15l4.500-4.500M5 20h14', globe: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18ZM3.200 12h17.600M12 3c3.200 3 3.200 15 0 18M12 3c-3.200 3-3.200 15 0 18',
	cube: 'M12 3l8 4.500v9L12 21l-8-4.500v-9L12 3ZM4 7.500l8 4.500 8-4.500M12 12v9', play: 'M8 5l11 7-11 7V5Z', list: 'M8.500 6.500H20M8.500 12H20M8.500 17.500H20M4.200 6.500v.01M4.200 12v.01M4.200 17.500v.01', bolt: 'M13 3 5.500 13.500H11L10 21l8-11h-5.600L13 3Z', layers: 'M12 4l8.500 4.500L12 13 3.500 8.500 12 4ZM3.500 12.500 12 17l8.500-4.500M3.500 16.200 12 20.700l8.500-4.500',
	cup: 'M5 9h12v5.500A4.500 4.500 0 0 1 12.500 19h-3A4.500 4.500 0 0 1 5 14.500V9ZM17 10.500h1.500a2.500 2.500 0 0 1 0 5H17M9 3.500c-1 1.200 1 1.800 0 3M13 3.500c-1 1.200 1 1.800 0 3' };
export function icon(g, k, x, y, s, stroke, w = 1.7) { g.save(); g.translate(x, y); g.scale(s / 24, s / 24); g.lineWidth = w; g.lineCap = g.lineJoin = 'round'; g.strokeStyle = stroke; g.stroke(new Path2D(I[k])); g.restore(); }
export const ink = c => { const [r, G, b] = [1, 3, 5].map(i => parseInt(c.slice(i, i + 2), 16) / 255); return [r, G, b]; };
