// SkyGlass's page: the newest release from GitHub on the download buttons, the film, the islands with their cards, things coming in
// as they are reached, and the pause button for motion. No library.
(() => {
	const REPO = 'Noxtryn/SkyGlass';
	const root = document.documentElement;
	const $$ = (s, el = document) => [...el.querySelectorAll(s)];

	// ---- the floating island behind the headline: moves while it is in view and motion is allowed
	const loop = document.querySelector('[data-loop]');
	let near = true;
	const rest = () => { if (loop) { if (near && !root.classList.contains('calm')) loop.play().catch(() => { /* the picture stays */ }); else loop.pause(); } };
	if (loop) new IntersectionObserver(e => { near = e[e.length - 1].isIntersecting; rest(); }).observe(loop);

	// ---- the film: any play button starts it, with sound
	const movie = document.getElementById('movie'), screen = movie.parentElement;
	$$('[data-play]').forEach(b => b.addEventListener('click', () => { movie.play().catch(() => { /* the controls are there */ }); }));
	movie.controls = false; // they come with the first play; without scripts they are there from the start
	movie.addEventListener('play', () => { movie.controls = true; screen.classList.add('is-playing'); });
	movie.addEventListener('ended', () => screen.classList.remove('is-playing'));

	// ---- the islands: [picture, headline, text, [card, width, height, what it shows] ...]
	const PLACES = {
		mining: ['Mining', 'Coins per hour, gem by gem. A guide for every commission, powder and forge timers.', ['profit-1', 556, 684, 'Mining profit card: coins per hour, items and your goal'], ['mining-1', 492, 513, 'Scatha farming card']],
		hollows: ['Crystal Hollows', 'Every room on the map, and what each crystal still needs.', ['map', 406, 406, 'Map of the Crystal Hollows'], ['mining-0', 513, 606, 'Crystal Nucleus card with the five crystals']],
		fishing: ['Fishing', 'Know what bites: catches per hour, rare sea creatures and your trophy collection.', ['trophy', 710, 404, 'Trophy fish card'], ['wild-0', 534, 641, 'Fishing card: catches and sea creatures']],
		farming: ['Farming', 'The harvest by the hour, Jacob\'s contests and who is next on the leaderboard.', ['farming-1', 481, 382, 'Farming weight card'], ['farming-0', 481, 361, 'Jacob\'s contest card']],
		slayer: ['Slayer', 'The next boss, the next drop, and what both cost you.', ['combat-0', 534, 364, 'Voidgloom session card'], ['combat-1', 534, 484, 'Revenant card: the boss is up, goal and items']],
		end: ['The End', 'Every zealot counted, every special in sight.', ['combat-3', 534, 337, 'Bestiary card for the island'], ['combat-2', 481, 414, 'The End card: zealots since the last special']],
		foraging: ['Foraging', 'Tree by tree: progress, gifts and what your axe really does.', ['wild-1', 502, 481, 'Foraging card: tree progress and gifts']],
		hunting: ['Hunting', 'The shards you still need, with the planner inside.', ['wild-4', 545, 374, 'Hunting Box card'], ['wild-3', 502, 406, 'Shards card: shards per hour and what to catch']],
	};
	const place = document.getElementById('place'), tabs = $$('[data-place]'), pics = place.querySelector('.place-pics'), cards = place.querySelector('.place-cards');
	let own = false, at = 0;
	const picture = key => {
		let img = pics.querySelector(`[src$="/${key}.webp"]`);
		if (!img) { img = new Image(1600, 900); img.alt = ''; img.src = `assets/place/${key}.webp`; pics.appendChild(img); }
		return img;
	};
	const show = i => {
		at = i;
		const key = tabs[i].dataset.place, [title, text, ...list] = PLACES[key], img = picture(key);
		tabs.forEach((t, n) => { t.setAttribute('aria-selected', String(n === i)); t.tabIndex = n === i ? 0 : -1; });
		const strip = tabs[i].parentElement;
		strip.scrollTo({ left: tabs[i].offsetLeft - strip.clientWidth / 2 + tabs[i].clientWidth / 2, behavior: root.classList.contains('calm') ? 'auto' : 'smooth' });
		place.setAttribute('aria-labelledby', tabs[i].id);
		img.decode().catch(() => { /* shown anyway */ }).then(() => { if (at === i) [...pics.children].forEach(p => p.classList.toggle('is-on', p === img)); });
		cards.replaceChildren(...list.map(([name, w, h, alt]) => Object.assign(new Image(w, h), { alt, src: `assets/card/${name}.webp` })));
		place.querySelector('h3').textContent = title;
		place.querySelector('p').textContent = text;
		picture(tabs[(i + 1) % tabs.length].dataset.place);
	};
	tabs.forEach((t, i) => {
		t.addEventListener('click', () => { own = true; show(i); });
		t.addEventListener('keydown', e => {
			const to = e.key === 'ArrowRight' ? (i + 1) % tabs.length : e.key === 'ArrowLeft' ? (i + tabs.length - 1) % tabs.length : -1;
			if (to < 0) return;
			e.preventDefault(); own = true; show(to); tabs[to].focus();
		});
	});
	// it goes on by itself until the visitor picks one, points at it or wants no motion
	let seen = false, over = false;
	new IntersectionObserver(e => { seen = e[e.length - 1].isIntersecting; }, { threshold: .5 }).observe(place);
	place.addEventListener('pointerenter', () => { over = true; });
	place.addEventListener('pointerleave', () => { over = false; });
	setInterval(() => { if (seen && !own && !over && !document.hidden && !root.classList.contains('calm') && !place.parentElement.contains(document.activeElement)) show((at + 1) % tabs.length); }, 5000);

	// ---- motion: the visitor's own choice wins over the system's
	const motion = document.querySelector('[data-motion]');
	if (motion) {
		const say = () => motion.setAttribute('aria-label', root.classList.contains('calm') ? 'Play motion' : 'Pause motion');
		say();
		motion.addEventListener('click', () => {
			const calm = root.classList.toggle('calm');
			try { localStorage.setItem('motion', calm ? 'off' : 'on'); } catch (e) { /* private mode: only for this visit */ }
			say();
			rest();
			if (calm) $$('.reveal').forEach(el => el.classList.add('is-in'));
		});
	}

	// ---- the newest release (not the texture pack's: those tags do not start with "v")
	fetch(`https://api.github.com/repos/${REPO}/releases/latest`, { headers: { Accept: 'application/vnd.github+json' } })
		.then(r => (r.ok ? r.json() : null))
		.then(rel => {
			if (!rel || !/^v\d/.test(rel.tag_name || '')) return;
			const version = rel.tag_name.slice(1);
			// 6.0: a release has a legit and a cheat jar per Minecraft version - the button leads to them, the visitor picks
			$$('[data-download]').forEach(a => { if (rel.html_url) a.href = rel.html_url; });
			$$('[data-download-label]').forEach(el => { el.textContent = `Download SkyGlass ${version}`; });
			$$('[data-version]').forEach(el => { el.textContent = `Version ${version}`; });
			const meta = document.querySelector('[data-release-meta]');
			if (meta && rel.published_at) {
				const when = new Date(rel.published_at).toLocaleDateString('en', { year: 'numeric', month: 'long', day: 'numeric' });
				meta.textContent = `Version ${version}, ${when} · Free and open source · Fabric · Minecraft 26.2, 26.3 and 26.4`;
			}
		})
		.catch(() => { /* offline or rate-limited: the buttons lead to the releases page */ });

	// ---- the nav turns to glass once the page moves under it
	const nav = document.getElementById('nav');
	const onScroll = () => nav && nav.classList.toggle('is-stuck', scrollY > 8);
	addEventListener('scroll', onScroll, { passive: true });
	onScroll();

	// ---- reveal
	const reveals = $$('.reveal');
	if ('IntersectionObserver' in window && !root.classList.contains('calm')) {
		const io = new IntersectionObserver(entries => {
			entries.forEach(e => {
				if (!e.isIntersecting) return;
				const i = [...e.target.parentElement.children].indexOf(e.target);
				e.target.style.transitionDelay = `${Math.min(i, 8) * 45}ms`;
				e.target.classList.add('is-in');
				io.unobserve(e.target);
			});
		}, { rootMargin: '0px 0px -8% 0px' });
		reveals.forEach(el => io.observe(el));
	} else reveals.forEach(el => el.classList.add('is-in'));
})();
