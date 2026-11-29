/*
 * SkyGlass - the page's behaviour. No library, no build step.
 *   1. the newest release from GitHub: the download buttons lead straight to the jar and say its version
 *   2. the hero: a small pixel sky (canvas) or your own picture / loop, and SkyGlass's cards living over it
 *   3. the studio: theme, accent, glass density and corners of the preview - the mod's real choices
 *   4. the island chips, the arriving of sections, the gallery from assets/media/manifest.json
 */
(() => {
	'use strict';
	const $ = (s, r = document) => r.querySelector(s);
	const $$ = (s, r = document) => [...r.querySelectorAll(s)];
	const reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;
	const fmt = n => Math.round(n).toLocaleString('en-US');
	document.documentElement.classList.add('js');

	// ---------------------------------------------------------------------------------------------- 1. release
	const REPO = 'Noxtryn/SkyGlass';
	fetch(`https://api.github.com/repos/${REPO}/releases/latest`, { headers: { Accept: 'application/vnd.github+json' } })
		.then(r => (r.ok ? r.json() : Promise.reject(new Error(r.status))))
		.then(rel => {
			const version = String(rel.tag_name || '').replace(/^v/i, '');
			const jar = (rel.assets || []).find(a => /^skyglass-.*\.jar$/i.test(a.name));
			if (!version || !jar) return;
			$$('[data-download]').forEach(a => { a.href = jar.browser_download_url; });
			$$('[data-download-label]').forEach(el => { el.textContent = `Download SkyGlass ${version}`; });
			const size = (jar.size / 1048576).toFixed(1);
			const day = new Date(rel.published_at).toLocaleDateString('en', { year: 'numeric', month: 'short', day: 'numeric' });
			$$('[data-release-meta]').forEach(el => { el.textContent = `Version ${version} · ${size} MB · ${day} · Free and open source`; });
			const ver = $$('.update .ver');
			if (ver.length === 2 && /^\d+\.\d+/.test(version)) { // "it updates itself": from the version before to this one
				const [major, minor] = version.split('.').map(Number);
				ver[1].textContent = version;
				ver[0].textContent = minor > 0 ? `${major}.${minor - 1}` : `${major - 1}.x`;
			}
		})
		.catch(() => { /* offline or rate limited: the buttons keep leading to the release page */ });

	const nav = $('#nav');
	const onScroll = () => nav.classList.toggle('scrolled', scrollY > 24);
	addEventListener('scroll', onScroll, { passive: true });
	onScroll();

	// ---------------------------------------------------------------------------------------------- 2. the hero
	const stage = $('#stage');
	const sky = $('#sky');
	let stageVisible = true;
	let skyRunning = false;

	function rng(seed) {
		let a = seed | 0;
		return () => {
			a = (a + 0x6D2B79F5) | 0;
			let t = Math.imul(a ^ (a >>> 15), 1 | a);
			t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
			return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
		};
	}
	const hex = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];
	const mix = (a, b, t) => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t];
	const css = c => `rgb(${c[0] | 0},${c[1] | 0},${c[2] | 0})`;
	const layer = (w, h) => { const c = document.createElement('canvas'); c.width = w; c.height = h; return c; };

	/** A dusk sky over a sea of clouds with floating islands, in a few hundred pixels: drawn once in layers, then only moved. */
	function startSky() {
		const W = sky.width, H = sky.height;
		const ctx = sky.getContext('2d');
		if (!ctx) return;
		const HAZE = hex('#6B4E9A');

		// the sky itself: a banded gradient, dithered like pixel art, with the sun low on the right
		const back = layer(W, H);
		{
			const c = back.getContext('2d');
			const img = c.createImageData(W, H);
			const stops = [[0, hex('#060A22')], [.26, hex('#131946')], [.48, hex('#35296E')], [.63, hex('#733D8A')], [.74, hex('#D1697E')], [.82, hex('#F6A070')], [.9, hex('#B56C8E')], [1, hex('#3A2A66')]];
			const bayer = [0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5];
			const BANDS = 30;
			const at = t => {
				for (let i = 1; i < stops.length; i++) {
					if (t <= stops[i][0]) return mix(stops[i - 1][1], stops[i][1], (t - stops[i - 1][0]) / (stops[i][0] - stops[i - 1][0]));
				}
				return stops[stops.length - 1][1];
			};
			const SX = W * .69, SY = H * .78;
			for (let y = 0; y < H; y++) {
				for (let x = 0; x < W; x++) {
					const d = (bayer[(y & 3) * 4 + (x & 3)] / 16 - .5) / BANDS;
					let col = at(Math.min(1, Math.max(0, Math.round((y / H + d) * BANDS) / BANDS)));
					const r = Math.hypot(x - SX, (y - SY) * 1.15);
					const glow = Math.max(0, 1 - r / 78) + d * 3; // the sun's light, in steps
					if (glow > 0) col = mix(col, hex('#FFD9A8'), Math.min(.75, Math.round(glow * 6) / 6 * .7));
					if (r < 15) col = hex(r < 10 ? '#FFF3D6' : '#FFE0A8');
					const i = (y * W + x) * 4;
					img.data[i] = col[0]; img.data[i + 1] = col[1]; img.data[i + 2] = col[2]; img.data[i + 3] = 255;
				}
			}
			c.putImageData(img, 0, 0);
		}

		const starRnd = rng(11);
		const stars = Array.from({ length: 70 }, () => ({ x: (starRnd() * W) | 0, y: (starRnd() * H * .5) | 0, p: starRnd() * 6.28, s: .6 + starRnd() * 1.6, b: .35 + starRnd() * .65 }));

		// islands: grass on top, earth under it, stone hanging down - far ones small and in the haze
		const falls = [];
		function island(c, cx, top, half, depth, haze, seed, trees, fall) {
			const r = rng(seed);
			const tone = h => css(mix(hex(h), HAZE, haze));
			const cols = [];
			for (let dx = -half; dx <= half; dx++) {
				const k = Math.abs(dx) / half;
				const under = Math.max(2, Math.round(depth * Math.pow(1 - Math.pow(k, 1.7), .85) * (.72 + r() * .5)));
				const lift = k > .82 ? 1 : r() < .16 ? 1 : 0;
				cols.push({ x: cx + dx, top: top + lift, bottom: top + under });
			}
			for (const col of cols) {
				for (let y = col.top; y <= col.bottom; y++) {
					const into = y - col.top, deep = into / Math.max(1, col.bottom - col.top);
					let h;
					if (into === 0) h = r() < .3 ? '#9BE37A' : '#7ACB62';
					else if (into === 1) h = '#4F9C4C';
					else if (into < 4 + (r() * 2 | 0)) h = r() < .25 ? '#6B4632' : '#855A3E';
					else h = deep > .7 ? '#34375A' : r() < .2 ? '#6E7296' : '#50547A';
					c.fillStyle = tone(h);
					c.fillRect(col.x, y, 1, 1);
				}
			}
			for (const t of trees) { // a trunk and a round crown
				const base = cols[t.at + half] ? cols[t.at + half].top : top;
				const x = cx + t.at, hgt = t.h;
				c.fillStyle = tone('#4B3324');
				c.fillRect(x, base - hgt, 1, hgt);
				const cr = t.r;
				for (let yy = -cr; yy <= cr; yy++) {
					for (let xx = -cr; xx <= cr; xx++) {
						if (xx * xx + yy * yy * 1.25 > cr * cr + .6) continue;
						c.fillStyle = tone(yy < 0 && xx <= 0 ? '#7FD46F' : yy > 0 ? '#2F7D4A' : '#4FAE5A');
						c.fillRect(x + xx, base - hgt - cr + yy, 1, 1);
					}
				}
			}
			if (fall != null) falls.push({ x: cx + fall, y: (cols[fall + half] || cols[0]).top + 1, len: depth + 22, haze });
		}
		const far = layer(W, H), near = layer(W, H);
		{
			const c = far.getContext('2d');
			island(c, 42, 60, 11, 8, .62, 3, [{ at: -3, h: 3, r: 2 }], null);
			island(c, 236, 24, 12, 9, .6, 5, [{ at: 4, h: 3, r: 2 }, { at: -6, h: 2, r: 1 }], null);
			island(c, 268, 70, 16, 11, .52, 7, [{ at: -2, h: 4, r: 2 }], 6);
		}
		{
			const c = near.getContext('2d');
			island(c, 192, 100, 25, 19, .26, 21, [{ at: -12, h: 5, r: 3 }, { at: 6, h: 6, r: 3 }, { at: 15, h: 3, r: 2 }], -4);
			island(c, 92, 120, 48, 36, .08, 9, [{ at: -30, h: 7, r: 4 }, { at: -14, h: 9, r: 5 }, { at: 8, h: 6, r: 3 }, { at: 24, h: 8, r: 4 }, { at: 37, h: 4, r: 2 }], 16);
			island(c, 312, 168, 44, 30, 0, 31, [{ at: -28, h: 8, r: 4 }, { at: -12, h: 6, r: 3 }], null);
		}

		// clouds: soft blobs with a lit edge, on strips twice as wide as the picture so they wrap without a seam
		function clouds(count, h, minR, maxR, light, shade, alpha, seed) {
			const c = layer(W * 2, h), g = c.getContext('2d'), r = rng(seed);
			for (let n = 0; n < count; n++) {
				const cx = r() * W * 2, cy = h * (.45 + r() * .4), puffs = 3 + (r() * 4 | 0);
				for (let p = 0; p < puffs; p++) {
					const rad = minR + r() * (maxR - minR), px = cx + (p - puffs / 2) * rad * .9 + r() * 4, py = cy - r() * rad * .5;
					for (const off of [-W * 2, 0, W * 2]) {
						for (let yy = -rad; yy <= rad * .55; yy++) {
							const half = Math.round(Math.sqrt(Math.max(0, rad * rad - yy * yy)) * 1.5);
							g.fillStyle = yy < -rad * .35 ? light : shade;
							g.globalAlpha = alpha;
							g.fillRect(Math.round(px + off - half), Math.round(py + yy), half * 2, 1);
						}
					}
				}
			}
			return c;
		}
		const cloudFar = clouds(7, 46, 3, 6, '#F1D9F2', '#B98AC9', .5, 41);
		const cloudMid = clouds(6, 54, 4, 8, '#FFE9E0', '#D39ABF', .72, 43);
		const sea = clouds(16, 60, 8, 15, '#F7D5DA', '#8E6BB0', .96, 47);

		function draw(t) {
			ctx.globalAlpha = 1;
			ctx.drawImage(back, 0, 0);
			for (const s of stars) {
				ctx.globalAlpha = s.b * (.55 + .45 * Math.sin(t * s.s + s.p));
				ctx.fillStyle = '#fff';
				ctx.fillRect(s.x, s.y, 1, 1);
			}
			ctx.globalAlpha = 1;
			const wrap = (img, speed, y) => {
				const off = (t * speed) % (W * 2);
				ctx.drawImage(img, -off, y);
				ctx.drawImage(img, -off + W * 2, y);
			};
			wrap(cloudFar, 1.6, 44);
			ctx.drawImage(far, 0, 0);
			wrap(cloudMid, 3.2, 86);
			ctx.drawImage(near, 0, 0);
			for (const f of falls) { // falling water: light pixels that run down and thin out
				for (let i = 0; i < f.len; i++) {
					const a = (1 - i / f.len) * (1 - f.haze) * (.5 + .5 * Math.sin(i * .9 - t * 9));
					if (a <= .05) continue;
					ctx.globalAlpha = Math.min(.9, a);
					ctx.fillStyle = '#D9F3FF';
					ctx.fillRect(f.x, f.y + i, 1, 1);
				}
			}
			ctx.globalAlpha = 1;
			wrap(sea, 5.5, H - 52);
		}
		let last = 0;
		function loop(now) {
			if (!skyRunning) return;
			requestAnimationFrame(loop);
			if (now - last < 80 || !stageVisible || document.hidden) return; // twelve pictures a second are plenty for pixels
			last = now;
			draw(now / 1000);
		}
		draw(1); // the first picture at once (and the only one with reduced motion)
		if (!reduce) {
			skyRunning = true;
			requestAnimationFrame(loop);
		}
	}

	if (stage && sky) {
		startSky();
		new IntersectionObserver(es => { stageVisible = es[0].isIntersecting; }, { threshold: .05 }).observe(stage);

		// the cards float a little with the pointer, each by its own depth
		$$('.hud', stage).forEach(el => el.style.setProperty('--d', (Number(el.dataset.depth) || 0) * .55));
		if (!reduce && matchMedia('(hover: hover)').matches) {
			stage.addEventListener('pointermove', e => {
				const r = stage.getBoundingClientRect();
				stage.style.setProperty('--mx', (((e.clientX - r.left) / r.width) * 2 - 1).toFixed(3));
				stage.style.setProperty('--my', (((e.clientY - r.top) / r.height) * 2 - 1).toFixed(3));
			});
			stage.addEventListener('pointerleave', () => { stage.style.setProperty('--mx', 0); stage.style.setProperty('--my', 0); });
		}

		// what the cards say changes as it would in the game
		const title = $('.hud-title', stage), titleMain = $('[data-title]', stage), titleSub = $('[data-title-sub]', stage);
		const titles = [['JADE 1', 'Glacite Mineshaft', '#6BE88A'], ['DONE', 'Mithril Miner', '#FF7AD9'], ['RUBY CRYSTAL', 'Gemstone Crystal inside', '#FF5C6C'], ['FORGE READY', 'Refined Titanium', '#FFD76B'], ['VANGUARD', 'Vanguard Corpse · Fairy Soul', '#FFD21F']];
		const log = $('[data-log]', stage);
		const drops = [['+64', 'Mithril'], ['+3', 'Enchanted Mithril'], ['+12', 'Titanium'], ['+1', 'Rough Jade Gemstone'], ['+2', 'Enchanted Titanium'], ['+140', 'Glacite Powder'], ['+1', 'Treasurite']];
		const places = ['Royal Mines', 'Forge Basin', 'Cliffside Veins', 'Rampart’s Quarry'];
		const navName = $('.hud-nav span', stage), navDist = $('[data-nav-dist]', stage);
		const purse = $('[data-count="purse"]', stage), powder = $('[data-count="powder"]', stage);
		const mana = $('[data-mana]', stage), manaText = $('[data-mana-text]', stage);
		const bars = $$('.hud-board .bar', stage);
		let purseNow = 12480210, powderNow = 4215644, dist = 84, place = 0, step = 0, miner = 62;
		title.style.setProperty('--title', titles[0][2]);

		function addDrop() {
			const d = drops[step % drops.length];
			const li = document.createElement('li');
			li.innerHTML = `<b>${d[0]}</b>${d[1]}`;
			log.append(li);
			const all = $$('li:not(.out)', log);
			if (all.length > 3) {
				all[0].classList.add('out');
				setTimeout(() => all[0].remove(), 460);
			}
		}
		function tick() {
			if (!stageVisible || document.hidden) return;
			step++;
			purseNow += 40 + ((step * 7919) % 380);
			powderNow += 18 + ((step * 104729) % 55);
			purse.textContent = fmt(purseNow);
			powder.textContent = fmt(powderNow);
			dist -= 5 + (step % 3);
			if (dist <= 3) { place = (place + 1) % places.length; dist = 60 + ((step * 31) % 70); navName.textContent = places[place]; }
			navDist.textContent = `${dist} m`;
			const m = 1050 + ((step * 53) % 350);
			mana.style.setProperty('--v', `${(m / 1400) * 100}%`);
			manaText.textContent = `${fmt(m)} / 1,400`;
			if (step % 2 === 0) addDrop();
			if (step % 3 === 0 && bars[0]) {
				miner = miner >= 100 ? 18 : Math.min(100, miner + 4);
				bars[0].querySelector('i').style.setProperty('--v', `${miner}%`);
				bars[0].querySelector('em').textContent = miner >= 100 ? 'Done' : `${miner}%`;
			}
			if (step % 4 === 0) {
				const t = titles[(step / 4) % titles.length];
				titleMain.textContent = t[0];
				titleSub.textContent = t[1];
				title.style.setProperty('--title', t[2]);
				title.classList.remove('swap');
				void title.offsetWidth; // start the pop again
				title.classList.add('swap');
			}
		}
		addDrop();
		if (!reduce) setInterval(tick, 1100);
	}

	// ---------------------------------------------------------------------------------------------- 3. the studio
	const preview = $('#preview'), controls = $('#controls');
	if (preview && controls) {
		const ACCENTS = [['#62C4FF', 'Sky'], ['#0A84FF', 'Blue'], ['#B48CFF', 'Lavender'], ['#BF5AF2', 'Violet'], ['#FF7AB6', 'Pink'], ['#FF453A', 'Red'], ['#FFB454', 'Orange'], ['#FFD60A', 'Yellow'], ['#6BE88A', 'Green'], ['#8E8E93', 'Graphite']];
		const HINTS = {
			glassy: 'Frosted and see-through, with soft shadows and a sheen.',
			supra: 'Royal and starry: night blue, a gold double frame, a gem beside each title.',
			cupertino: 'Calm like a system app in dark mode. Colour only in titles and symbols.',
		};
		const swatches = $('[data-swatches]', controls);
		ACCENTS.forEach(([c, name], i) => {
			const b = document.createElement('button');
			b.type = 'button';
			b.id = `accent-${name.toLowerCase()}`;
			b.style.setProperty('--c', c);
			b.setAttribute('role', 'radio');
			b.setAttribute('aria-checked', String(i === 0));
			b.setAttribute('aria-label', name);
			b.title = name;
			b.addEventListener('click', () => {
				$$('button', swatches).forEach(o => o.setAttribute('aria-checked', String(o === b)));
				document.documentElement.style.setProperty('--accent', c); // every card on the page follows, as in the game
			});
			swatches.append(b);
		});
		const density = $('#density'), radius = $('#radius');
		const fill = el => el.style.setProperty('--fill', `${((el.value - el.min) / (el.max - el.min)) * 100}%`);
		function apply() {
			const theme = new FormData(controls).get('theme') || 'glassy';
			preview.dataset.theme = theme;
			$('[data-theme-hint]', controls).textContent = HINTS[theme];
			density.disabled = theme !== 'glassy'; // the other two bring their own density
			preview.style.setProperty('--pv-a', (density.value / 100).toFixed(2));
			preview.style.setProperty('--pv-r', `${(radius.value * 2.2).toFixed(1)}px`);
			$('[data-density-out]', controls).textContent = theme === 'glassy' ? `${density.value}%` : 'Set by the theme';
			$('[data-radius-out]', controls).textContent = radius.value;
			fill(density); fill(radius);
		}
		controls.addEventListener('input', apply);
		controls.addEventListener('submit', e => e.preventDefault());
		$$('.switch', preview).forEach(s => s.parentElement.addEventListener('click', () => s.classList.toggle('on')));
		apply();
	}

	// ---------------------------------------------------------------------------------------------- 4. islands, arriving, gallery
	const board = $('[data-island-board]');
	if (board) {
		const B = (name, v) => ({ bar: name, v });
		const ISLANDS = {
			mines: ['⏣ Dwarven Mines', [['Commissions', '2 / 4'], B('Mithril Miner', 62), B('Goblin Slayer', 35), ['Mithril Powder', '4,215,644'], ['Pity', '1,640 / 2,000 · ≈ 6 min'], ['Forge', 'Refined Titanium · 1h 12m']]],
			garden: ['⏣ The Garden · Plot 3', [['Pests', '3 alive · Plots 3, 5'], ['Visitors', '4 / 6'], B('Wheat milestone 22', 54), ['Jacob’s Contest', '19m left'], ['Copper', '8,412'], ['Composter', 'Runs 2h 40m']]],
			isle: ['⏣ Crimson Isle', [['Sea creatures nearby', '7 / 10'], B('Lord Jawbus', 45), ['Totem of Corruption', '2:41'], ['Golden Fish', '6:12'], ['Trophy fish', '14 / 18'], ['Last kill', '23.4 s']]],
		};
		const draw = key => {
			const [where, rows] = ISLANDS[key];
			board.replaceChildren();
			const head = document.createElement('p');
			head.className = 'row place';
			head.textContent = where;
			board.append(head, document.createElement('hr'));
			rows.forEach(r => {
				const el = document.createElement(r.bar ? 'div' : 'p');
				if (r.bar) {
					el.className = 'bar';
					el.innerHTML = `<i style="--v:${r.v}%"></i><span></span><em>${r.v}%</em>`;
					el.querySelector('span').textContent = r.bar;
				} else {
					el.className = 'row';
					const a = document.createElement('span'), b = document.createElement('b');
					a.className = 'dim'; a.textContent = r[0]; b.textContent = r[1];
					el.append(a, b);
				}
				board.append(el);
			});
			[...board.children].forEach((el, i) => el.style.setProperty('--i', i));
		};
		const tabs = $$('[data-island]');
		tabs.forEach(t => t.addEventListener('click', () => {
			tabs.forEach(o => o.setAttribute('aria-selected', String(o === t)));
			draw(t.dataset.island);
		}));
		draw('mines');
	}

	if ('IntersectionObserver' in window && !reduce) {
		const targets = $$('.section-head, .studio, .tile, .steps li, .faq details, .facts li, .shot');
		targets.forEach(el => {
			el.classList.add('reveal');
			el.style.setProperty('--i', [...el.parentElement.children].indexOf(el) % 6);
		});
		const io = new IntersectionObserver(es => es.forEach(e => {
			if (!e.isIntersecting) return;
			e.target.classList.add('in');
			io.unobserve(e.target);
		}), { rootMargin: '0px 0px -8% 0px', threshold: .08 });
		targets.forEach(el => io.observe(el));
		// should the observer stay silent, nothing in view is left unseen
		setTimeout(() => targets.forEach(el => { const r = el.getBoundingClientRect(); if (r.top < innerHeight && r.bottom > 0) el.classList.add('in'); }), 1400);
	}

	// your own pictures and loops: assets/media/manifest.json names them ({ "hero": "hero.mp4", "gallery": [{ "src": "mining.webp", "caption": "Dwarven Mines" }] })
	fetch('assets/media/manifest.json')
		.then(r => (r.ok ? r.json() : Promise.reject(new Error(r.status))))
		.then(m => {
			const media = (src, alt) => {
				const url = `assets/media/${src}`;
				if (/\.(mp4|webm)$/i.test(src)) {
					const v = document.createElement('video');
					v.src = url; v.muted = true; v.loop = true; v.playsInline = true; v.autoplay = !reduce;
					v.setAttribute('aria-label', alt || '');
					return v;
				}
				const img = new Image();
				img.src = url; img.alt = alt || ''; img.loading = 'lazy'; img.decoding = 'async';
				return img;
			};
			if (m.hero && stage) {
				const el = media(m.hero, '');
				const ready = () => { skyRunning = false; sky.hidden = true; };
				el.addEventListener(el.tagName === 'VIDEO' ? 'loadeddata' : 'load', ready, { once: true });
				$('#heroMedia').append(el);
			}
			const list = Array.isArray(m.gallery) ? m.gallery.filter(g => g && g.src) : [];
			if (!list.length) return;
			const holder = $('[data-gallery]');
			list.forEach(g => {
				const fig = document.createElement('figure');
				fig.className = 'shot';
				fig.append(media(g.src, g.caption));
				if (g.caption) {
					const cap = document.createElement('figcaption');
					cap.textContent = g.caption;
					fig.append(cap);
				}
				holder.append(fig);
			});
			$('#gallery').hidden = false;
		})
		.catch(() => { /* no pictures yet: the pixel sky stays */ });
})();
