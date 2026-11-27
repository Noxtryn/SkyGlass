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
	/** The page a sub page belongs to (null in the sidebar). */
	Page parent;

	Page(String title, String blurb, Symbols.Glyph symbol, int color) {
		this.title = title;
		this.blurb = blurb;
		this.symbol = symbol;
		this.color = color;
	}

	public Page parent() {
		return parent;
	}

	/** Adds a group of settings (and tells each setting where it lives). */
	Page group(String header, String footer, Opt... opts) {
		Group g = new Group(header, footer, List.of(opts));
		for (Opt o : opts) {
			o.owner = this;
			o.group = g;
			if (o.page != null) o.page.parent = this;
		}
		groups.add(g);
		return this;
	}
}
