// SkyGlass's page (5.0): the newest release from GitHub on the download buttons, the nav's glass once you scroll, things coming in as
// they are reached, the pause button for motion, and the screenshot frames whose picture is not there yet taken out. No library.
(() => {
	const REPO = 'Noxtryn/SkyGlass';
	// The store pages: filled in when the projects exist - until then their buttons say "with 5.0" and do nothing.
	const STORES = { modrinth: '', curseforge: '' };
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
			const jar = (rel.assets || []).find(a => /^skyglass-[\d.]+\.jar$/.test(a.name));
			$$('[data-download]').forEach(a => { if (jar) a.href = jar.browser_download_url; });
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

	// ---- screenshots: a frame without its picture goes; the whole row goes when none is there
	$$('[data-shots]').forEach(row => {
		let left = row.children.length;
		$$('img', row).forEach(img => {
			const gone = () => {
				img.closest('figure').remove();
				if (--left === 0) row.remove();
			};
			if (img.complete && img.naturalWidth === 0) gone();
			else img.addEventListener('error', gone, { once: true });
		});
	});
})();
