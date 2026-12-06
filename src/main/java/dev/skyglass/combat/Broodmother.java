package dev.skyglass.combat;

import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.util.Locale;

/**
 * The Broodmother in the Spider's Den (6.12.2026: one place - the title used to stand in ServerAlerts): the tab list's widget says where
 * she is ("Broodmother: Soon", "Imminent", "Alive!", "Slain"). A title when she is alive and, on its own switch, one when she is
 * imminent - time to go up to her; the board shows the stage in its colour.
 */
public final class Broodmother {
	private Broodmother() {
	}

	static final int NONE = 0, SLAIN = 1, WAITING = 2, IMMINENT = 3, ALIVE = 4;
	private static int last = NONE;

	/** The stage the widget names: alive, imminent, slain, any other (dormant, soon, awakening) or none. */
	static int stage(String widget) {
		if (widget == null || widget.isBlank()) return NONE;
		String v = widget.strip().toLowerCase(Locale.ROOT);
		if (v.startsWith("alive")) return ALIVE;
		if (v.startsWith("imminent")) return IMMINENT;
		if (v.startsWith("slain")) return SLAIN;
		return WAITING;
	}

	/** The board's colour for the stage: alive red, imminent yellow, slain dim. */
	public static int color(String widget) {
		return switch (stage(widget)) {
			case ALIVE -> 0xFF6A5C;
			case IMMINENT -> 0xFFD76B;
			case SLAIN -> 0x8A94A6;
			default -> 0xE4EAF4;
		};
	}

	/** Once a tick (from ServerAlerts): a title when the stage turns to imminent or alive. */
	static void tick(TabInfo tab) {
		if (tab == null) return; // the tab list is not there for a moment: nothing changed
		int s = stage(tab.kv.get("broodmother"));
		if (s == last) return;
		GlassConfig cfg = GlassConfig.get();
		if (s == ALIVE && cfg.broodmotherAlert) Titles.show("BROODMOTHER", "has spawned", 0xFF5555);
		else if (s == IMMINENT && cfg.broodmotherImminent) Titles.show("BROODMOTHER", "spawns soon - go up to her", 0xFFAA00);
		last = s;
	}
}
