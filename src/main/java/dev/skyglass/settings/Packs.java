package dev.skyglass.settings;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Packages (SkyGlass 7, phase 2): one choice per page in the place of dozens of switches. <b>Quiet</b> is what helps where you look anyway,
 * without titles, sounds and shows; <b>Normal</b> what most players want; <b>Full</b> everything on the page. The switches are still there,
 * right under it.
 * <p>
 * What you chose yourself is never lost: as soon as it is none of the three it is kept as <b>Yours</b>, and comes back with one tap. A package
 * leaves ESP and other soft cheats alone in both directions, and what acts for you or writes to other players, too.
 */
final class Packs {
	private Packs() {
	}

	static final int QUIET = 0, NORMAL = 1, FULL = 2, YOURS = 3;
	static final String[] NAMES = {"Quiet", "Normal", "Full", "Yours"};

	/** The package of one page: its switches, and which of the three is worth a choice of its own here. */
	static final class Pack {
		final Page page;
		final List<Opt> switches = new ArrayList<>();
		final List<Integer> levels = new ArrayList<>();
		private final boolean graded;

		Pack(Page page) {
			this.page = page;
			for (Group g : page.groups) for (Opt o : g.opts()) if (o.feature && !o.soft && !o.playersOwn && !o.apart && !o.aggregate) switches.add(o);
			graded = switches.stream().anyMatch(o -> o.recommended || o.essential);
			if (!same(QUIET, NORMAL) && switches.stream().anyMatch(o -> wants(o, QUIET))) levels.add(QUIET);
			levels.add(NORMAL); // where two of them are the same, it is called Normal
			if (!same(NORMAL, FULL)) levels.add(FULL);
		}

		boolean worthIt() {
			return switches.size() >= 3 && levels.size() >= 2;
		}

		/** Whether this switch is on in that package. */
		boolean wants(Opt o, int level) {
			boolean normal = o.essential || o.recommended || !graded;
			return level == FULL || normal && (level == NORMAL || !o.loud);
		}

		private boolean same(int a, int b) {
			return switches.stream().allMatch(o -> wants(o, a) == wants(o, b));
		}

		/** The package that is on right now, {@link #YOURS} when it is none. */
		int level(GlassConfig c) {
			for (int l : levels) if (is(c, l)) return l;
			return YOURS;
		}

		boolean is(GlassConfig c, int level) {
			return switches.stream().allMatch(o -> o.isOn.test(c) == wants(o, level));
		}

		private List<Integer> offered() {
			GlassConfig c = GlassConfig.get();
			List<Integer> out = new ArrayList<>(levels);
			if (c.packMine.containsKey(page.title) || level(c) == YOURS) out.add(YOURS);
			return out;
		}

		void set(GlassConfig c, int level) {
			if (level(c) == YOURS) {
				if (level == YOURS) return;
				List<String> mine = new ArrayList<>();
				for (Opt o : switches) if (o.isOn.test(c)) mine.add(o.title);
				c.packMine.put(page.title, mine);
			}
			List<String> mine = c.packMine.get(page.title);
			if (level == YOURS && mine == null) return; // nothing of your own to come back to
			Predicate<Opt> on = level == YOURS ? o -> mine.contains(o.title) : o -> wants(o, level);
			for (Opt o : switches) if (o.isOn.test(c) != on.test(o)) o.setOn.accept(c, on.test(o));
			Opt.dirty = true;
		}

		Opt row(String title) {
			Opt o = Catalog.choice(Opt.Kind.SEGMENTED, title, null, c -> offered().indexOf(level(c)), (c, i) -> {
				List<Integer> all = offered();
				set(c, all.get(Math.max(0, Math.min(all.size() - 1, i))));
			});
			o.lazyOptions = () -> offered().stream().map(l -> NAMES[l]).toArray(String[]::new);
			o.liveOptions = true;
			o.aggregate = true;
			return o.keywords("package pack preset quiet normal full yours level simple balance " + page.title);
		}
	}

	/** Every package there is, in the order of the pages. */
	static List<Pack> all = List.of();

	/**
	 * Gives these pages and their sub pages a package on top, where one makes sense.
	 * {@code above}: that many groups of the first page stay over it.
	 */
	static void give(List<Pack> out, int above, Page... pages) {
		for (Page p : pages) {
			List<Page> below = new ArrayList<>();
			for (Group g : p.groups) for (Opt o : g.opts()) if (o.kind == Opt.Kind.LINK && o.page != null) below.add(o.page);
			Pack pack = new Pack(p);
			if (pack.worthIt()) {
				out.add(pack);
				p.pack(pack.row("Package"), above + (p.master != null ? 1 : 0));
			}
			give(out, 0, below.toArray(new Page[0]));
		}
	}

	/** The page with all of them. */
	static Page overview() {
		Page page = Catalog.page("Packages", "How much SkyGlass does, one choice per part.", Symbols.LIST, Ui.GRAY);
		List<Opt> rows = new ArrayList<>();
		for (Pack p : all) rows.add(p.row(p.page.title));
		Opt every = Catalog.seg("All of them", NAMES, c -> {
			for (int l = QUIET; l <= FULL; l++) {
				int level = l;
				if (all.stream().allMatch(p -> p.is(c, level))) return l;
			}
			return YOURS;
		}, (c, i) -> {
			for (Pack p : all) p.set(c, i);
		}).keywords("package preset quiet normal full everything all");
		every.aggregate = true;
		page.group("Everything", "Quiet: fewer alerts. Yours restores your choices. ESP stays unchanged.", every);
		page.group("Part by part", "Only distinct presets appear. Fine-tune switches on each page.", rows.toArray(new Opt[0]));
		return page;
	}
}
