// Makes PNG files smaller without changing a pixel: the picture is unpacked, every row gets the filter that packs best
// (tried all five, kept the one with the smallest sum), and it is packed again as tightly as zlib can. Other chunks stay.
//
//   node tools/dev/png_squeeze.mjs <folder or file> [...]        says what it would save
//   node tools/dev/png_squeeze.mjs --write <folder or file> ...  rewrites the files that get at least 3 % smaller
//
// Every result is unpacked again and compared with the original pixels before it is written. 8-bit pictures only
// (grey, RGB, palette, with or without alpha, not interlaced) - anything else is left alone. No dependencies.
import { readFileSync, writeFileSync, readdirSync, statSync } from 'node:fs';
import { join } from 'node:path';
import { inflateSync, deflateSync, constants, crc32 } from 'node:zlib';

const SIG = Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]);
const write = process.argv.includes('--write');
const targets = process.argv.slice(2).filter(a => a !== '--write');

function files(path) {
	if (statSync(path).isFile()) return path.toLowerCase().endsWith('.png') ? [path] : [];
	return readdirSync(path).flatMap(n => files(join(path, n)));
}

function chunks(buf) {
	const out = [];
	for (let at = 8; at < buf.length;) {
		const len = buf.readUInt32BE(at), type = buf.toString('latin1', at + 4, at + 8);
		out.push({ type, data: buf.subarray(at + 8, at + 8 + len) });
		at += 12 + len;
	}
	return out;
}

function chunk(type, data) {
	const head = Buffer.alloc(8), tail = Buffer.alloc(4);
	head.writeUInt32BE(data.length, 0);
	head.write(type, 4, 'latin1');
	tail.writeUInt32BE(crc32(Buffer.concat([head.subarray(4), data])) >>> 0, 0);
	return Buffer.concat([head, data, tail]);
}

const paeth = (a, b, c) => { const p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c); return pa <= pb && pa <= pc ? a : pb <= pc ? b : c; };

/** The raw pixel rows (no filter bytes) of an unpacked picture. */
function unfilter(raw, width, height, bpp) {
	const stride = width * bpp, out = Buffer.alloc(stride * height);
	for (let y = 0; y < height; y++) {
		const f = raw[y * (stride + 1)], src = y * (stride + 1) + 1, dst = y * stride;
		for (let x = 0; x < stride; x++) {
			const a = x >= bpp ? out[dst + x - bpp] : 0, b = y > 0 ? out[dst + x - stride] : 0, c = x >= bpp && y > 0 ? out[dst + x - stride - bpp] : 0;
			const v = raw[src + x];
			out[dst + x] = (f === 0 ? v : f === 1 ? v + a : f === 2 ? v + b : f === 3 ? v + ((a + b) >> 1) : v + paeth(a, b, c)) & 255;
		}
	}
	return out;
}

/** The rows with the filter that packs best in front of each. */
function filter(pixels, width, height, bpp) {
	const stride = width * bpp, out = Buffer.alloc((stride + 1) * height), tries = [0, 1, 2, 3, 4].map(() => Buffer.alloc(stride));
	for (let y = 0; y < height; y++) {
		const row = y * stride;
		let best = 0, bestSum = Infinity;
		for (let f = 0; f < 5; f++) {
			let sum = 0;
			const t = tries[f];
			for (let x = 0; x < stride; x++) {
				const v = pixels[row + x], a = x >= bpp ? pixels[row + x - bpp] : 0, b = y > 0 ? pixels[row + x - stride] : 0, c = x >= bpp && y > 0 ? pixels[row + x - stride - bpp] : 0;
				const d = (f === 0 ? v : f === 1 ? v - a : f === 2 ? v - b : f === 3 ? v - ((a + b) >> 1) : v - paeth(a, b, c)) & 255;
				t[x] = d;
				sum += d < 128 ? d : 256 - d;
			}
			if (sum < bestSum) { bestSum = sum; best = f; }
		}
		out[y * (stride + 1)] = best;
		tries[best].copy(out, y * (stride + 1) + 1);
	}
	return out;
}

function squeeze(buf) {
	if (!buf.subarray(0, 8).equals(SIG)) return null;
	const all = chunks(buf), ihdr = all[0].data;
	const width = ihdr.readUInt32BE(0), height = ihdr.readUInt32BE(4), depth = ihdr[8], colour = ihdr[9], interlace = ihdr[12];
	if (depth !== 8 || interlace !== 0) return null;
	const bpp = { 0: 1, 2: 3, 3: 1, 4: 2, 6: 4 }[colour];
	if (!bpp) return null;
	const raw = inflateSync(Buffer.concat(all.filter(c => c.type === 'IDAT').map(c => c.data)));
	const pixels = unfilter(raw, width, height, bpp);
	let packed = null;
	for (const rows of [filter(pixels, width, height, bpp), raw]) { // the new filters, and the picture's own ones packed tighter
		for (const strategy of [constants.Z_DEFAULT_STRATEGY, constants.Z_FILTERED]) {
			const p = deflateSync(rows, { level: 9, memLevel: 9, strategy });
			if (!packed || p.length < packed.length) packed = p;
		}
	}
	if (!unfilter(inflateSync(packed), width, height, bpp).equals(pixels)) throw new Error('pixels changed');
	const parts = [SIG];
	let done = false;
	for (const c of all) {
		if (c.type !== 'IDAT') parts.push(chunk(c.type, c.data));
		else if (!done) { parts.push(chunk('IDAT', packed)); done = true; }
	}
	return Buffer.concat(parts);
}

let before = 0, after = 0, changed = 0;
for (const file of targets.flatMap(files)) {
	const buf = readFileSync(file);
	let out = null;
	try { out = squeeze(buf); } catch (e) { console.log(`skipped ${file}: ${e.message}`); }
	before += buf.length;
	if (out && out.length <= buf.length * 0.97) {
		after += out.length;
		changed++;
		if (write) writeFileSync(file, out);
		console.log(`${String(buf.length).padStart(8)} -> ${String(out.length).padStart(8)}  ${file}`);
	} else after += buf.length;
}
console.log(`${changed} file(s) ${write ? 'rewritten' : 'would shrink'}: ${before} -> ${after} bytes (${before ? Math.round(100 * (before - after) / before) : 0} % less)`);
