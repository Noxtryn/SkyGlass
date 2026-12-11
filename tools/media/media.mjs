// SkyGlass's moving pictures for the web page and the README, made from the offline painter's pictures (no game, no video tool).
//
//   1. paint every window twice, over black and over white (the painter's look tests):
//        LOOK_BACKDROP=black LOOK_OUT=<dir>/black gradlew test --tests "dev.skyglass.look.LookTest"   (and the same with white)
//   2. node tools/media/media.mjs cut <dir> <name>...      -> site/assets/scenes/<name>.json + .webp pieces, cut out of the two
//      node tools/media/media.mjs still <scene> <seconds> <out.png>   -> one frame, to look at
//   3. node tools/media/media.mjs record <scene> <out.webp> [--fps 20] [--width 1920] [--height 1080]
//        -> an animated WebP of one of site/scenes.js's scenes (for the README; the page itself plays them live)
//
// The animated WebP is put together here: Chrome takes each frame as a still WebP, and only the part of the screen that moved goes
// into the file (ANMF frames with their own place), so a card coming in costs only its own size.
import { readFileSync, writeFileSync, mkdirSync, readdirSync, unlinkSync } from 'node:fs';
import { resolve, join, dirname } from 'node:path';
import { pathToFileURL, fileURLToPath } from 'node:url';
import { open } from './chrome.mjs';

const here = dirname(fileURLToPath(import.meta.url)), root = resolve(here, '../..');
const args = process.argv.slice(2);
const flag = (name, d) => { const i = args.indexOf(`--${name}`); return i < 0 ? d : args.splice(i, 2)[1]; };
const [what, ...rest] = args;


async function cut(dir, names) {
	const out = join(root, 'site/assets/scenes');
	mkdirSync(out, { recursive: true });
	const c = await open(400, 300);
	try {
		await c.go(pathToFileURL(join(here, 'cut.html')).href);
		for (const name of names) {
			const url = f => 'data:image/png;base64,' + readFileSync(join(dir, f, name + '.png')).toString('base64');
			const r = await c.eval(`cut(${JSON.stringify(url('black'))}, ${JSON.stringify(url('white'))})`);
			const mine = new RegExp(`^${name.replace(/[^a-z0-9]/gi, '\\$&')}-\\d+\\.webp$`); // this picture's pieces from before go first
			for (const f of readdirSync(out)) if (mine.test(f)) unlinkSync(join(out, f));
			const pieces = r.pieces.map((p, i) => {
				const file = `${name}-${i}.webp`;
				writeFileSync(join(out, file), Buffer.from(p.data.split(',')[1], 'base64'));
				return { file, x: p.x, y: p.y, w: p.w, h: p.h };
			});
			writeFileSync(join(out, name + '.json'), JSON.stringify({ width: r.width, height: r.height, pieces }, null, '\t') + '\n');
			console.log(`${name}: ${pieces.length} pieces`);
		}
	} finally {
		await c.close();
	}
	// all pictures' pieces in one script for the page (a file opened from disk cannot fetch its JSON)
	const looks = {};
	for (const f of readdirSync(out).filter(f => f.endsWith('.json')).sort()) looks[f.slice(0, -5)] = JSON.parse(readFileSync(join(out, f), 'utf8'));
	writeFileSync(join(out, 'looks.js'), '// Made by tools/media/media.mjs cut - the pieces of every cut-out picture and their places.\nwindow.SKYGLASS_LOOKS = ' + JSON.stringify(looks) + ';\n');
}

// ---------------------------------------------------------------------------------------------------- record

/** Waits until the page has painted what seek() set (two frames). */
const PAINTED = 'new Promise(r => requestAnimationFrame(() => requestAnimationFrame(r)))';

async function still(scene, t, file) {
	const c = await open(1920, 1080);
	try {
		await c.go(pathToFileURL(join(root, 'site/scene.html')).href + `?scene=${encodeURIComponent(scene)}&still`);
		await c.eval('window.sceneReady');
		await c.eval(`window.seek(${t})`);
		await c.eval(PAINTED);
		const shot = await c.tab('Page.captureScreenshot', { format: file.endsWith('.png') ? 'png' : 'webp', quality: 85 });
		writeFileSync(file, Buffer.from(shot.data, 'base64'));
	} finally {
		await c.close();
	}
}

async function record(scene, file) {
	const fps = Number(flag('fps', 20)), width = Number(flag('width', 1920)), height = Number(flag('height', 1080));
	const c = await open(width, height);
	try {
		await c.go(pathToFileURL(join(root, 'site/scene.html')).href + `?scene=${encodeURIComponent(scene)}&still`);
		const length = await c.eval('window.sceneReady.then(s => s.length)');
		const frames = [];
		const step = 1 / fps, count = Math.round(length * fps);
		for (let i = 0; i < count; i++) {
			const box = await c.eval(`window.seek(${(i * step).toFixed(4)})`); // the part that changed since the frame before: [x, y, w, h] or null
			if (box || i === 0) await c.eval(PAINTED);
			if (i > 0 && !box) { frames[frames.length - 1].ms += 1000 / fps; continue; }
			let [x, y, w, h] = i === 0 ? [0, 0, width, height] : box;
			x = Math.max(0, x & ~1); y = Math.max(0, y & ~1); // a frame's place is kept in steps of two
			w = Math.min(width - x, Math.ceil(w) + 2); h = Math.min(height - y, Math.ceil(h) + 2);
			const shot = await c.tab('Page.captureScreenshot', { format: 'webp', quality: 82, clip: { x, y, width: w, height: h, scale: 1 }, captureBeyondViewport: false });
			frames.push({ x, y, w, h, ms: 1000 / fps, webp: Buffer.from(shot.data, 'base64') });
		}
		frames[frames.length - 1].ms += await c.eval('window.sceneHold || 0');
		const bytes = animated(width, height, frames);
		writeFileSync(file, bytes);
		console.log(`${scene}: ${frames.length} frames, ${(bytes.length / 1024 / 1024).toFixed(2)} MB -> ${file}`);
	} finally {
		await c.close();
	}
}

/** The chunks of a still WebP that carry its picture (VP8, or VP8L, with ALPH if it has one). */
function imageChunks(webp) {
	const parts = [];
	for (let p = 12; p + 8 <= webp.length;) {
		const id = webp.toString('ascii', p, p + 4), size = webp.readUInt32LE(p + 4), end = p + 8 + size + (size & 1);
		if (id === 'VP8 ' || id === 'VP8L' || id === 'ALPH') parts.push(webp.subarray(p, end));
		p = end;
	}
	return Buffer.concat(parts);
}

function chunk(id, body) {
	const head = Buffer.alloc(8);
	head.write(id, 0, 'ascii');
	head.writeUInt32LE(body.length, 4);
	return Buffer.concat(body.length & 1 ? [head, body, Buffer.alloc(1)] : [head, body]);
}

function u24(b, at, v) { b.writeUIntLE(v, at, 3); }

function animated(width, height, frames) {
	const vp8x = Buffer.alloc(10);
	vp8x[0] = 0x02; // animation
	u24(vp8x, 4, width - 1);
	u24(vp8x, 7, height - 1);
	const anim = Buffer.alloc(6); // background black, loop forever
	const out = [chunk('VP8X', vp8x), chunk('ANIM', anim)];
	for (const f of frames) {
		const head = Buffer.alloc(16);
		u24(head, 0, f.x / 2);
		u24(head, 3, f.y / 2);
		u24(head, 6, f.w - 1);
		u24(head, 9, f.h - 1);
		u24(head, 12, Math.max(10, Math.round(f.ms)));
		head[15] = 0x02; // no blending: the frame replaces what was there; nothing is disposed
		out.push(chunk('ANMF', Buffer.concat([head, imageChunks(f.webp)])));
	}
	const body = Buffer.concat(out);
	const riff = Buffer.alloc(12);
	riff.write('RIFF', 0, 'ascii');
	riff.writeUInt32LE(body.length + 4, 4);
	riff.write('WEBP', 8, 'ascii');
	return Buffer.concat([riff, body]);
}

// ---------------------------------------------------------------------------------------------------- what to do (last: everything above is defined)

if (what === 'cut') await cut(rest[0], rest.slice(1));
else if (what === 'record') await record(rest[0], rest[1]);
else if (what === 'still') await still(rest[0], Number(rest[1]), rest[2]);
else {
	console.error('usage: node tools/media/media.mjs cut <dir> <name>... | record <scene> <out.webp> [--fps 20]');
	process.exit(2);
}
