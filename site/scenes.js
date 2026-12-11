// SkyGlass's moving scenes: real windows and cards of the mod (cut out of the offline painter's pictures by tools/media) coming in over
// the owner's island pictures, on a 1920 x 1080 stage. The page plays them live where they are in view; tools/media/media.mjs records the
// same scenes frame by frame (site/scene.html?scene=…&still) for the README. One clock for both: seek(t) sets everything from the time.
(() => {
	const W = 1920, H = 1080;
	const BASE = (document.currentScript && document.currentScript.src.replace(/[^/]*$/, '')) || '';

	// shots: one painter's picture each, shown from `at` seconds; `bg` changes the island behind it
	const SCENES = {
		hero: { length: 9, shots: [{ look: 'hud-glassy', bg: 'hero' }] },
		islands: { length: 13.5, shots: [{ look: 'cards-mining-glassy', bg: 'mines' }, { look: 'cards-farming-glassy', bg: 'garden', at: 4.5 }, { look: 'cards-wild-glassy', bg: 'fishing', at: 9 }] },
		storage: { length: 10, shots: [{ look: 'storage-glassy', bg: 'hollows' }, { look: 'items-glassy', bg: 'desert', at: 5, zoom: 0.84 }] },
		settings: { length: 13.5, shots: [{ look: 'settings-glassy-farming', bg: 'glass', zoom: 0.84 }, { look: 'settings-glassy-search-title', bg: 'glass', at: 4.5, zoom: 0.84 }, { look: 'settings-glassy-look', bg: 'glass', at: 9, zoom: 0.84 }] },
		themes: { length: 10, shots: [{ look: 'hud-glassy', bg: 'forest' }, { look: 'hud-classic', bg: 'forest', at: 5 }] },
		ai: { length: 8, shots: [{ look: 'ai-glassy', bg: 'glass', zoom: 0.84 }] },
	};
	const IN = 0.75, STAGGER = 0.11, OUT = 0.4, BG_FADE = 0.9;

	const ease = x => 1 - Math.pow(1 - Math.min(1, Math.max(0, x)), 3);
	const load = src => new Promise((ok, fail) => { const i = new Image(); i.onload = () => i.decode().then(() => ok(i), () => ok(i)); i.onerror = fail; i.src = src; });

	/** Builds a scene into `host` (which it fills, keeping 16:9). Resolves to { length, seek(t) -> changed box or null, el }. */
	async function build(host, name, { still = false } = {}) {
		const def = SCENES[name];
		if (!def) throw new Error('no scene ' + name);
		const stage = document.createElement('div');
		stage.className = 'scene-stage';
		host.appendChild(stage);
		const shots = def.shots.map((s, i) => ({ ...s, at: s.at || 0, until: i + 1 < def.shots.length ? def.shots[i + 1].at : def.length - OUT - 0.2 }));
		const bgs = {}, pieces = [];
		shots.forEach((s, k) => { (bgs[s.bg] = bgs[s.bg] || { img: null, spans: [] }).spans.push([s.at, s.until, k]); }); // before any waiting
		await Promise.all(Object.entries(bgs).map(async ([name, b]) => {
			b.img = await load(`${BASE}assets/media/${name}.webp`);
			b.img.className = 'scene-bg';
			b.img.alt = '';
		}));
		await Promise.all(shots.map(async (s, k) => {
			const look = (window.SKYGLASS_LOOKS || {})[s.look];
			if (!look) throw new Error('no cut-out picture ' + s.look);
			const scale = Math.min(W / look.width, H / look.height) * (s.zoom || 1), ox = (W - look.width * scale) / 2, oy = (H - look.height * scale) / 2;
			const order = look.pieces.map((p, i) => [p.x + p.y * 0.6, i]).sort((a, b) => a[0] - b[0]).map(e => e[1]);
			await Promise.all(look.pieces.map(async (p, i) => {
				const img = await load(`${BASE}assets/scenes/${p.file}`);
				img.className = 'scene-piece';
				img.alt = '';
				const box = { x: ox + p.x * scale, y: oy + p.y * scale, w: p.w * scale, h: p.h * scale };
				Object.assign(img.style, { left: box.x + 'px', top: box.y + 'px', width: box.w + 'px', height: box.h + 'px' });
				const whole = box.w * box.h > W * H * 0.8; // a window over a dimmed screen: it only fades, its edges stay put
				pieces.push({ img, box, whole, shot: k, enter: s.at + 0.15 + order.indexOf(i) * STAGGER, exit: s.until, last: '' });
			}));
		}));
		for (const b of Object.values(bgs)) stage.appendChild(b.img);
		pieces.sort((a, b) => a.shot - b.shot).forEach(p => stage.appendChild(p.img));

		const fit = () => { const r = host.getBoundingClientRect(); stage.style.transform = `scale(${r.width / W})`; };
		if (!still) { fit(); new ResizeObserver(fit).observe(host); }

		const bgList = Object.values(bgs);
		let lastBg = '';
		const fade = still ? 0.4 : BG_FADE; // a recording keeps the change short: every frame of it is a whole picture
		function seek(t) {
			let x0 = Infinity, y0 = Infinity, x1 = -Infinity, y1 = -Infinity;
			const grow = (x, y, w, h) => { x0 = Math.min(x0, x); y0 = Math.min(y0, y); x1 = Math.max(x1, x + w); y1 = Math.max(y1, y + h); };
			// the islands: each shows while one of its shots does, fading into the next; slowly closer while the page plays
			let bgKey = '';
			for (const b of bgList) {
				let o = 0;
				for (const [a, u, k] of b.spans) {
					const from = k === 0 ? -1 : a, to = u + (k === shots.length - 1 ? 99 : 0);
					o = Math.max(o, Math.min(ease((t - from) / fade), 1 - ease((t - to) / fade)));
				}
				const zoom = still ? 1 : 1 + 0.045 * (t / def.length);
				b.img.style.opacity = o.toFixed(3);
				b.img.style.transform = `scale(${zoom.toFixed(4)})`;
				bgKey += o.toFixed(3) + ',';
			}
			if (bgKey !== lastBg) { if (lastBg) grow(0, 0, W, H); lastBg = bgKey; }
			for (const p of pieces) {
				const i = ease((t - p.enter) / IN), o = 1 - ease((t - p.exit) / OUT);
				const op = Math.min(i, o), dy = p.whole ? 0 : (1 - i) * 26, sc = p.whole ? 1 : 0.965 + 0.035 * i;
				const key = op <= 0 ? 'hidden' : `${op.toFixed(3)}|${dy.toFixed(2)}|${sc.toFixed(4)}`;
				if (key === p.last) continue;
				const was = p.last;
				p.last = key;
				p.img.style.opacity = op <= 0 ? '0' : op.toFixed(3);
				p.img.style.transform = `translateY(${dy.toFixed(2)}px) scale(${sc.toFixed(4)})`;
				if (was !== '' || op > 0) grow(p.box.x - 4, p.box.y - 4, p.box.w + 8, p.box.h + 34);
			}
			return x1 > x0 ? [Math.max(0, x0), Math.max(0, y0), Math.min(W, x1) - Math.max(0, x0), Math.min(H, y1) - Math.max(0, y0)] : null;
		}
		seek(0);
		return { length: def.length, seek, el: stage };
	}

	/** Plays a scene in a frame of the page while it is in view; the page's "calm" shows its last picture without motion. */
	function play(host) {
		const name = host.dataset.scene;
		let scene = null, start = 0, raf = 0, seen = false;
		const calm = () => document.documentElement.classList.contains('calm');
		const tick = now => {
			if (!scene) return;
			scene.seek(((now - start) / 1000) % scene.length);
			raf = requestAnimationFrame(tick);
		};
		const run = () => {
			cancelAnimationFrame(raf);
			if (!scene) return;
			if (calm()) { scene.seek(Math.min(scene.length - OUT - 0.5, 3.2)); return; } // everything in, nothing moving
			if (!seen) return;
			start = performance.now();
			raf = requestAnimationFrame(tick);
		};
		new IntersectionObserver(es => {
			seen = es.some(e => e.isIntersecting);
			if (seen && !scene) build(host, name).then(s => { scene = s; host.classList.add('is-ready'); run(); }).catch(() => host.classList.add('is-broken'));
			else run();
		}, { rootMargin: '200px 0px' }).observe(host);
		new MutationObserver(run).observe(document.documentElement, { attributes: true, attributeFilter: ['class'] });
	}

	window.SkyGlassScenes = { build, play, SCENES, W, H };
	if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', () => document.querySelectorAll('[data-scene]').forEach(play));
	else document.querySelectorAll('[data-scene]').forEach(play);
})();
