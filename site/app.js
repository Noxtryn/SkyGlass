/*
 * SkyGlass - the page's behaviour. No library, no build step.
 *   1. the newest release from GitHub: the download buttons lead straight to the jar and say its version
 *   2. the hero: SkyGlass's cards living over the picture
 *   3. the studio: theme, accent, glass density and corners of the preview - the mod's real choices
 *   4. the island chips and the arriving of sections
 *   5. the living pictures: what moves in each one (SCENES)
 */
(() => {
	'use strict';
	const $ = (s, r = document) => r.querySelector(s);
	const $$ = (s, r = document) => [...r.querySelectorAll(s)];
	const fmt = n => Math.round(n).toLocaleString('en-US');
	const root = document.documentElement;
	root.classList.add('js');

	// "calm": less motion - the system asks for it, or the visitor paused the page with the round button on the picture (index.html
	// sets the class before the first paint). Lights still breathe and stars twinkle; nothing travels, drifts or pops.
	const calm = () => root.classList.contains('calm');
	const calmAtStart = calm();
	const motion = $('[data-motion]');
	function setCalm(on) {
		root.classList.toggle('calm', on);
		if (motion) motion.title = on ? 'Play motion' : 'Pause motion';
		if (motion) motion.setAttribute('aria-label', motion.title);
		const world = $('#stage');
		if (on && world) { world.style.setProperty('--mx', 0); world.style.setProperty('--my', 0); } // the cards go back to their places
	}
	setCalm(calmAtStart);
	if (motion) {
		motion.addEventListener('click', () => {
			setCalm(!calm());
			try { localStorage.setItem('motion', calm() ? 'off' : 'on'); } catch (e) { /* no storage: it holds until the page is left */ }
		});
	}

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
	let stageVisible = true;

	/** A small random generator with a seed: the same sparks in the same places on every visit. */
	function rng(seed) {
		let a = seed | 0;
		return () => {
			a = (a + 0x6D2B79F5) | 0;
			let t = Math.imul(a ^ (a >>> 15), 1 | a);
			t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
			return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
		};
	}

	if (stage) {
		new IntersectionObserver(es => { stageVisible = es[0].isIntersecting; }, { threshold: .05 }).observe(stage);

		// the cards float a little with the pointer, each by its own depth
		$$('.hud', stage).forEach(el => el.style.setProperty('--d', (Number(el.dataset.depth) || 0) * .55));
		if (matchMedia('(hover: hover)').matches) {
			stage.addEventListener('pointermove', e => {
				if (calm()) return;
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
			if (all.length > 2) {
				all[0].classList.add('out');
				setTimeout(() => all[0].remove(), 460);
			}
		}
		function tick() {
			if (calm() || !stageVisible || document.hidden) return;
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
		setInterval(tick, 1100);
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

	if ('IntersectionObserver' in window && !calmAtStart) {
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

	// ---------------------------------------------------------------------------------------------- 5. the living pictures
	/*
	 * What moves in each picture. Everything is in per cent of the picture: x from its left edge, y from its top, sizes of its width.
	 *   move:  [seconds, zoom, x, y, from x, from y]                        the slow drift of the whole picture: it grows to "zoom"
	 *                                                                       out of the point "from" and slides by x, y
	 *   glow:  [x, y, size, 'r,g,b', strength, seconds, kind, shape, turn]  a light; kind 'flicker' is a flame, any other breathes;
	 *                                                                       shape = width / height, turn in degrees
	 *   motes: [kind, count or [[x, y], ...], x0, y0, x1, y1, 'r,g,b', size, seconds]
	 *                                                                       star | ember | spark | dust | fly | glint, spread over the
	 *                                                                       box x0 y0 - x1 y1 (a glint: along the line between the two)
	 *   band:  [y, height, 'r,g,b', strength, seconds]                      mist that slides
	 *   fall:  [x, y, width, height, 'r,g,b', strength, seconds]            running water
	 * The lights sit on what the picture shows (a lantern, a crystal): change a picture, and its numbers change with it.
	 */
	const WARM = '255,190,110', ORE = '70,255,215';
	const SCENES = {
		hero: {
			move: [46, 1.08, .5, -.4, 16, 55],
			glow: [[87.6, 73.6, 34, '255,170,120', .42, 9], [31.4, 79, 15, '150,235,255', .2, 6]],
			motes: [['star', 20, 37, 3, 99, 34, '255,255,255', .2, 4], ['star', 7, 2, 2, 36, 24, '255,255,255', .2, 4]],
			band: [[79, 22, '170,150,255', .16, 54], [86, 16, '255,160,205', .12, 38]],
			fall: [[30.7, 52.4, 1.35, 28, '225,255,250', .5, 2.2]],
		},
		mines: {
			move: [40, 1.09, 1, -.6],
			glow: [
				[44, 32, 7, WARM, .55, 3.1, 'flicker'], [60.6, 33, 7, WARM, .55, 2.7, 'flicker'], [82, 34.6, 7.5, WARM, .55, 3.4, 'flicker'],
				[91.1, 43.5, 15, '255,180,100', .5, 2.9, 'flicker'], [35.1, 34.3, 4, WARM, .5, 3.3, 'flicker'], [27, 25.1, 3.5, WARM, .5, 2.6, 'flicker'],
				[31.4, 16.8, 3.5, WARM, .5, 3.6, 'flicker'], [40.9, 14.8, 3.5, WARM, .5, 3, 'flicker'], [49.1, 20.6, 3, WARM, .5, 2.8, 'flicker'],
				[65.2, 55.8, 3, WARM, .5, 3.2, 'flicker'], [73.1, 56.9, 3, WARM, .5, 2.5, 'flicker'],
				[86.9, 82.5, 15, ORE, .3, 6], [93.3, 27.5, 10, ORE, .28, 7.5], [78.7, 67.1, 7, ORE, .3, 5.5], [39.2, 48.6, 7, ORE, .3, 6.5],
				[88.5, 7.8, 6, ORE, .28, 7], [24, 12.4, 7, ORE, .28, 8], [38, 24.3, 6, ORE, .28, 6],
				[77.5, 21, 24, '90,170,255', .22, 8],
			],
			motes: [['dust', 16, 44, 2, 64, 40, '200,225,255', .22, 16]],
		},
		hollows: {
			move: [42, 1.08, -.9, .5],
			glow: [
				[12, 48, 30, '70,255,150', .3, 6.5], [34, 18, 22, '190,90,255', .32, 7.5], [42, 43, 12, '255,70,70', .34, 5.5],
				[86.5, 37.5, 13, '255,190,60', .34, 6], [89, 62, 24, '70,150,255', .3, 7], [67.5, 90, 14, '255,90,40', .3, 4.5],
				[69, 33, 20, '120,190,255', .2, 9],
			],
			motes: [
				['spark', 5, 4, 30, 22, 60, '150,255,190', .22, 9], ['spark', 4, 28, 14, 40, 34, '215,150,255', .22, 10],
				['spark', 3, 38, 38, 46, 48, '255,140,130', .2, 8], ['spark', 3, 83, 32, 90, 42, '255,215,130', .2, 9],
				['spark', 5, 80, 50, 98, 72, '150,200,255', .22, 9],
			],
		},
		fishing: {
			move: [44, 1.08, -1, -.4],
			glow: [[45, 61, 9, WARM, .6, 3, 'flicker'], [45.7, 79, 11, '255,150,70', .3, 3.6, 'flicker', 1.6], [60, 88, 70, '255,90,30', .22, 7, '', 3.2]],
			motes: [
				['ember', 20, 27, 66, 99, 97, '255,150,70', .24, 9],
				['star', [[90.7, 4.7], [53.4, 5.8], [79.2, 12.2], [96.2, 18], [67.4, 4.6], [62.5, 13.6], [72.4, 15.9]], 0, 0, 0, 0, '255,255,255', .2, 4],
			],
		},
		forest: {
			move: [48, 1.07, .6, -.8],
			glow: [
				[51.7, 48, 5.5, '170,245,255', .34, 8, '', .24, 13.5], [49.3, 64.6, 16, '150,255,255', .3, 6, '', 3],
				[28, 9, 30, '80,255,220', .16, 9], [70, 12, 30, '170,110,255', .16, 11],
			],
			motes: [['fly', 12, 22, 44, 82, 72, '255,244,200', .34, 13]],
			band: [[57, 13, '170,200,255', .14, 60]],
		},
		garden: {
			move: [44, 1.07, -.6, -.6],
			glow: [[11.1, 41.1, 22, '255,225,150', .4, 8], [43.6, 44.3, 4.5, '255,235,150', .5, 3.4, 'flicker'], [60.8, 38.1, 4, '255,235,150', .5, 3.9, 'flicker']],
			motes: [['glint', 6, 42.9, 54, 37.8, 70.5, '255,255,255', .5, 5], ['glint', 6, 60.2, 54.5, 67.8, 69, '255,255,255', .5, 5.6]],
			band: [[84, 18, '255,170,220', .12, 56]],
		},
		desert: {
			move: [46, 1.08, .8, -.5],
			glow: [
				[11.6, 33.8, 15, '255,205,110', .36, 6.5], [34.4, 29.6, 8, '255,200,120', .36, 7.5], [93.2, 41, 7, '255,200,120', .36, 6],
				[89.8, 58.6, 12, '255,205,115', .36, 7], [81.7, 43.5, 9, '190,255,190', .4, 5], [50, 68, 26, '90,235,225', .14, 8, '', 2.4],
			],
			motes: [['glint', 7, 38, 66, 64, 74, '255,255,255', .5, 6], ['dust', 10, 5, 40, 95, 62, '255,235,210', .16, 18]],
		},
		glass: {
			move: [14, 1.03, 0, -1.6],
			glow: [[76.2, 55.3, 9, '255,255,255', .5, 3.2], [70, 50, 60, '120,170,255', .12, 7]],
			motes: [['glint', [[76.2, 55.3], [72.4, 58.6], [79.5, 57.5]], 0, 0, 0, 0, '255,255,255', 1.1, 4.5]],
		},
	};
	// how each kind of mote travels: [animation, sideways from-to, up or down from-to (per cent of the picture), strength from-to]
	const MOTES = {
		star: ['mote-twinkle', 0, 0, 0, 0, .5, 1],
		glint: ['mote-glint', 0, 0, 0, 0, .7, 1],
		ember: ['mote-rise', -3, 3, -22, -10, .5, .95],
		spark: ['mote-rise', -1.5, 1.5, -9, -4, .4, .8],
		dust: ['mote-rise', 1, 4, 2, 6, .25, .55],
		fly: ['mote-wander', -5, 5, -6, 6, .7, 1],
	};

	function scene(el) {
		const name = el.dataset.live, s = SCENES[name], fx = $('.live-fx', el), box = $('.live-move', el);
		if (!s || !fx || !box) return;
		const [seconds, zoom, tx, ty, ox = 50, oy = 50] = s.move;
		box.style.setProperty('--drift', `${seconds}s`);
		box.style.setProperty('--z', zoom);
		box.style.setProperty('--tx', `${tx}%`);
		box.style.setProperty('--ty', `${ty}%`);
		box.style.setProperty('--ox', `${ox}%`);
		box.style.setProperty('--oy', `${oy}%`);
		const r = rng([...name].reduce((n, ch) => n * 31 + ch.charCodeAt(0), 7));
		const between = (a, b) => a + (b - a) * r();
		const add = (cls, vars) => {
			const i = document.createElement('i');
			i.className = cls;
			for (const k in vars) i.style.setProperty(`--${k}`, vars[k]);
			fx.append(i);
		};
		const late = t => `${(-r() * t).toFixed(2)}s`; // each one somewhere in its round already, so nothing starts together
		for (const [x, y, size, rgb, o, t, kind, shape, turn] of s.glow || []) {
			add(`glow${kind ? ` ${kind}` : ''}`, { x: `${x}%`, y: `${y}%`, s: `${size}%`, c: `rgb(${rgb})`, o, t: `${t}s`, dl: late(t), ga: shape || 1, r: `${turn || 0}deg` });
		}
		for (const [kind, count, x0, y0, x1, y1, rgb, size, t] of s.motes || []) {
			const [anim, sx0, sx1, sy0, sy1, o0, o1] = MOTES[kind];
			const spots = Array.isArray(count) ? count : Array.from({ length: count }, (_, n) => {
				if (kind !== 'glint') return [between(x0, x1), between(y0, y1)];
				const k = (n + r()) / count; // along the line, a little beside it
				return [x0 + (x1 - x0) * k + between(-1, 1), y0 + (y1 - y0) * k + between(-.8, .8)];
			});
			for (const [x, y] of spots) {
				const time = t * between(.7, 1.4);
				add(`mote ${kind}`, { x: `${x.toFixed(2)}%`, y: `${y.toFixed(2)}%`, c: `rgb(${rgb})`, s: `${size}cqw`, a: anim, t: `${time.toFixed(2)}s`, dl: late(time), dx: between(sx0, sx1).toFixed(2), dy: between(sy0, sy1).toFixed(2), o: between(o0, o1).toFixed(2) });
			}
		}
		for (const [y, h, rgb, o, t] of s.band || []) add('band', { y: `${y}%`, h: `${h}%`, c: `rgb(${rgb})`, o, t: `${t}s`, dl: late(t) });
		for (const [x, y, w, h, rgb, o, t] of s.fall || []) add('fall', { x: `${x}%`, y: `${y}%`, s: `${w}%`, h: `${h}%`, c: `rgb(${rgb})`, o, t: `${t}s` });
	}

	// A picture only moves while it is on the screen. Its lights are built when it first comes near - and only once the picture itself
	// is there: lights without their lanterns would hang in the dark.
	function light(el) {
		if (el.dataset.built) return;
		const img = $('img', el);
		if (img && !(img.complete && img.naturalWidth)) {
			img.addEventListener('load', () => light(el), { once: true });
			return;
		}
		el.dataset.built = '1';
		scene(el);
	}
	const lives = $$('.live');
	if ('IntersectionObserver' in window) {
		const io = new IntersectionObserver(es => es.forEach(e => {
			if (e.isIntersecting) light(e.target);
			e.target.classList.toggle('playing', e.isIntersecting);
		}), { rootMargin: '160px' });
		lives.forEach(el => io.observe(el));
	} else {
		lives.forEach(el => { light(el); el.classList.add('playing'); });
	}
})();
