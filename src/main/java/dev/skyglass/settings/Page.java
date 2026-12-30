package dev.skyglass.settings;

import dev.skyglass.ui.Symbols;
import java.util.ArrayList;
import java.util.List;

/** A page of the settings: in the sidebar (with its symbol and colour), or a sub page one level deeper ("Scoreboard › Lines"). */
public final class Page {
	public final String title;
	public final String blurb;
	public final Symbols.Glyph symbol;
	public final int color;
	public final List<Group> groups = new ArrayList<>();

	/** Puts these groups at the end of the page, in this order: what one needs most stands first. */
	Page last(String... headers) {
		for (String h : headers) {
			List<Group> moved = groups.stream().filter(g -> g.header().equals(h)).toList();
			groups.removeAll(moved);
			groups.addAll(moved);
		}
		return this;
	}
	/** The page a sub page belongs to (null in the sidebar). */
	Page parent;
	/** The main switch of an area page (Mining, Fishing …) that turns all its features on and off, or null. */
	Opt master;
	/** A page of an extra part (a build of its own). */
	boolean foreign;
	/** The area's short name ("Slayer" for Combat & Slayer). */
	String tile;
	private List<Opt> features;
	/** Its package (settings/Packs), or null. */
	private Group packed;

	Page(String title, String blurb, Symbols.Glyph symbol, int color) {
		this.title = title;
		this.blurb = blurb;
		this.symbol = symbol;
		this.color = color;
	}

	public Page parent() {
		return parent;
	}

	/** The main switch of this area, or null. */
	public Opt master() {
		return master;
	}

	/** The short name of an area (its title when it has none). */
	public String tile() {
		return tile != null ? tile : title;
	}

	/** Adds a group of settings (and tells each setting where it lives). */
	Page group(String header, String footer, Opt... opts) {
		groups.add(own(new Group(header, footer, List.of(opts))));
		return this;
	}

	/** Puts the area's main switch on top of the page, with a footer under it; everything else shows only while it is on. */
	Page master(Opt main, String footer) {
		master = main;
		groups.add(0, own(new Group("", footer, List.of(main))));
		return this;
	}

	/** The package on top: one choice for all the switches under it. */
	void pack(Opt choice, int at) {
		packed = own(new Group("", "Quiet: no titles, sounds or shows. Normal: what most players want. Full: everything here.", List.of(choice)));
		groups.add(Math.min(at, groups.size()), packed);
	}

	/** The row that chooses this page's package, or null. */
	Opt choice() {
		return packed == null ? null : packed.opts().get(0);
	}

	private Group own(Group g) {
		for (Opt o : g.opts()) {
			o.owner = this;
			o.group = g;
			if (o.page != null) o.page.parent = this;
		}
		return g;
	}

	/** Every feature on this page and its sub pages (built once). */
	List<Opt> features() {
		if (features == null) {
			List<Opt> out = new ArrayList<>();
			collect(this, out);
			features = List.copyOf(out);
		}
		return features;
	}

	private static void collect(Page p, List<Opt> out) {
		for (Group g : p.groups) {
			for (Opt o : g.opts()) {
				if (o.feature) out.add(o);
				if (o.kind == Opt.Kind.LINK && o.page != null) collect(o.page, out);
			}
		}
	}
}
