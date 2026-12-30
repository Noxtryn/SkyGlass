package dev.skyglass.config;

import java.util.ArrayList;
import java.util.List;

/** One widget of the settings' dashboard (settings/Dashboard): a ready-made one, a category, or one of the player's own with up to six settings. */
public final class DashWidget {
	/** "place" (where you are), "hud", "look", "app" (a category: its name is the title), "own". */
	public String kind = "own";
	public String title = "";
	public int color = 0x0A84FF;
	/** 0 small, 1 wide, 2 large. */
	public int size;
	/** The settings of an own one: "Page / Title". */
	public List<String> opts = new ArrayList<>();

	public DashWidget() {
	}

	public DashWidget(String kind, String title, int color, int size, String... opts) {
		this.kind = kind;
		this.title = title;
		this.color = color;
		this.size = size;
		this.opts.addAll(List.of(opts));
	}

	public DashWidget copy() {
		return new DashWidget(kind, title, color, size, opts.toArray(String[]::new));
	}
}
