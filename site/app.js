// SkyGlass's page (5.5): the newest release from GitHub on the download buttons, the nav's glass once you scroll, things coming in as
// they are reached, and the pause button for motion (the scenes in scenes.js follow it). No library.
(() => {
	const REPO = 'Noxtryn/SkyGlass';
	// The store pages: filled in when the projects exist - until then their buttons say "with 5.5" and do nothing.
	const STORES = { curseforge: '' };
	const root = document.documentElement;
	const $$ = (s, el = document) => [...el.querySelectorAll(s)];

	// ---- motion: the visitor's own choice wins over the system's
	const motion = document.querySelector('[data-motion]');
	if (motion) {
		const say = () => motion.setAttribute('aria-label', root.classList.contains('calm') ? 'Play motion' : 'Pause motion');
		say();
		motion.addEventListener('click', () => {
			const calm = root.classList.toggle('calm');
			try { localStorage.setItem('motion', calm ? 'off' : 'on'); } catch (e) { /* private mode: only for this visit */ }
			say();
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
				meta.textContent = `Version ${version} · ${when} · Free and open source · MIT`;
			}
		})
		.catch(() => { /* offline or rate-limited: the buttons lead to the releases page */ });

	$$('[data-store]').forEach(a => {
		const url = STORES[a.dataset.store];
		if (!url) return;
		a.href = url;
		a.classList.remove('is-off');
		a.removeAttribute('aria-disabled');
		a.textContent = a.dataset.store === 'modrinth' ? 'Get it on Modrinth' : 'Get it on CurseForge';
	});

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
