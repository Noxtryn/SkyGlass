package dev.skyglass.combat;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Whether a name is a slayer boss's (5.2) - only from the name, no game needed (tested). The "Spawned by" tag is also over Diana's
 * mythological mobs (a Harpy), over what you hunt with a Black Hole and others, so the stack's own name decides: Revenant / Atoned Horror, Tarantula Broodfather, Sven
 * Packmaster, Voidgloom Seraph, Inferno Demonlord, Riftstalker Bloodfiend - never a miniboss of theirs.
 */
public final class SlayerNames {
	private SlayerNames() {
	}

	private static final String[] BOSS = {"revenant horror", "atoned horror", "broodfather", "conjoined brood", "packmaster", "voidgloom seraph", "demonlord", "bloodfiend"};

	/** Whether {@code name} is a slayer boss's; {@code minis}: the minibosses' names (they never are). */
	public static boolean boss(String name, List<String> minis) {
		if (name == null || name.isBlank()) return false;
		for (String m : minis) if (name.contains(m)) return false;
		String l = name.toLowerCase(Locale.ROOT);
		for (String b : BOSS) if (l.contains(b)) return true;
		return false;
	}

	// since SkyBlock 0.28 (8.12.2026) "MINIBOSS! A Revenant Champion spawned!", before "SLAYER MINIBOSS! The Voidling Devotee spawned!", long ago "SLAYER MINI-BOSS Sven Alpha has spawned!"
	private static final Pattern MINIBOSS = Pattern.compile("^(?:SLAYER )?MINI-?BOSS!? (?:(?:The|An?) )?(.{2,40}?)(?: has)? spawned!$");

	/** The miniboss of your quest that a chat line (plain) says is there, or null. */
	public static String miniboss(String line) {
		if (line == null || !line.endsWith(" spawned!")) return null;
		Matcher m = MINIBOSS.matcher(line);
		return m.matches() ? m.group(1) : null;
	}
}
