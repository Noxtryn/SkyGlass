package dev.skyglass.mining;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;

/**
 * Which Glacite Mineshaft you are in (1.59.36, asked for): right when you enter one, a title names it - "JADE 1", "ONYX 2",
 * "RUBY CRYSTAL", "VANGUARD" - in its gem's colour, how many corpses you can open, and MONEY or NO MONEY ({@link ShaftPlan}). Hypixel shows the shaft's code on the
 * scoreboard while you are in one (wiki "Glacite Mineshafts", Types and Variants: TITA_1, RUBY_2, AQUA_C, FAIR_1, LITT_L ...): _1 and _2
 * are the variants (_2 has the biggest veins), _C has a Gemstone Crystal, FAIR is the one with the Vanguard Corpse and a Fairy Soul,
 * LITT_L is Littlefoot's Den. Once per mineshaft: leaving it arms the next one.
 */
public final class ShaftType {
	private ShaftType() {
	}

	/** The code on the scoreboard: four letters, an optional "_", then 1, 2, C or L (as a word of its own). */
	private static final Pattern CODE = Pattern
			.compile("\\b(TITA|TUNG|UMBE|JADE|AMBE|TOPA|SAPP|SAPH|AMET|JASP|RUBY|OPAL|ONYX|PERI|CITR|AQUA|FAIR|LITT)_?([12CL])\\b");

	/** The code of this visit ("JADE_1"), "" while it is not known yet or outside a mineshaft. */
	private static String current = "";
	/** The mineshaft's title waits for the tab list's corpses: looks left until it comes without them. */
	private static int waits;
	private static boolean titled;
	/** The corpses you could open as you came in (-1: the tab list did not say), and whether the visit is worth its gems. */
	private static int openable = -1;
	private static final int MONEY = 0x55FF6A, NO_MONEY = 0xFF4B4B, GRIND = 0xFFC83D;
	private static int ticks = dev.skyglass.pace.Beat.phase();

	public static void init() {
		ShaftRoutes.readOwn();
		Beat.end("mining.ShaftType", ShaftType::tick);
	}

	/** The code of the mineshaft you are in ("JADE_1", "RUBY_C"), "" elsewhere or before the scoreboard shows it. */
	public static String current() {
		return current;
	}

	/** Whether this mineshaft is mined ({@link ShaftPlan}): worth it, as decided when you came in, or your main gemstone. */
	static boolean money() {
		return grind() || ShaftPlan.money(current, openable);
	}

	/** Whether it is one of the gemstone you grind: then money does not matter. */
	static boolean grind() {
		return ShaftPlan.main(current, GlassConfig.get().shaftGem);
	}

	/** The choices for the main gemstone: none, then each by its name. */
	public static String[] gems() {
		String[] out = new String[ShaftPlan.GEMS.size() + 1];
		out[0] = "None";
		for (int i = 1; i < out.length; i++) out[i] = name(ShaftPlan.GEMS.get(i - 1));
		return out;
	}

	public static int gem(GlassConfig c) {
		return ShaftPlan.GEMS.indexOf(c.shaftGem == null ? "" : c.shaftGem) + 1;
	}

	public static void gem(GlassConfig c, int i) {
		c.shaftGem = i <= 0 || i > ShaftPlan.GEMS.size() ? "" : ShaftPlan.GEMS.get(i - 1);
	}

	static int openable() {
		return openable;
	}

	/** Whether that is decided: the title was there, and the tab list said how many corpses there are (or the gems rule it out). */
	static boolean decided() {
		return titled && (openable >= 0 || grind() || !ShaftPlan.hard(current));
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || ++ticks % 10 != 0) return;
		if (BoardReader.island() != Island.MINESHAFT) {
			current = ""; // out of it: the next mineshaft gets its title again
			titled = false;
			openable = -1;
			return;
		}
		if (!current.isEmpty()) { // only once, right at the start
			if (!titled) greet();
			return;
		}
		BoardState st = BoardReader.state();
		Matcher m = st == null ? null : st.find(CODE);
		if (m == null) return; // the scoreboard of the mineshaft is not there yet
		current = m.group(1) + "_" + m.group(2);
		ShaftStats.entered(m.group(1), m.group(2).charAt(0)); // 15.12.2026: how often each type came
		waits = 12;
		greet();
	}

	/**
	 * All there is to know at the start, at once (1.1.2027, asked for): the mineshaft, how many corpses you can open, MONEY or NO MONEY.
	 * The tab list comes a moment after the scoreboard - six seconds at most, then the title comes without the corpses.
	 */
	private static void greet() {
		openable = ShaftRun.openable();
		if (openable < 0 && --waits > 0) return;
		titled = true;
		if (!GlassConfig.get().shaftTitle) return;
		String type = current.substring(0, 4), under = ShaftPlan.corpses(openable);
		if (GlassConfig.get().shaftKeysLine) under += " · " + ShaftRun.keys(type);
		int rgb = color(type);
		if (Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255)) < 0xA0) rgb = dev.skyglass.gui.Glass.lighten(rgb, 0.45f) & 0xFFFFFF; // onyx is nearly black: in a dark mineshaft nobody could read it
		Titles.arrival(title(type, current.charAt(5)), rgb, under, !decided() ? "" : grind() ? "GRIND" : money() ? "MONEY" : "NO MONEY", grind() ? GRIND : money() ? MONEY : NO_MONEY);
	}

	/** The name of the type as players say it ("Jade", "Vanguard", "Littlefoot's Den"). */
	static String name(String type) {
		return switch (type) {
			case "TITA" -> "Titanium";
			case "TUNG" -> "Tungsten";
			case "UMBE" -> "Umber";
			case "JADE" -> "Jade";
			case "AMBE" -> "Amber";
			case "TOPA" -> "Topaz";
			case "SAPP", "SAPH" -> "Sapphire";
			case "AMET" -> "Amethyst";
			case "JASP" -> "Jasper";
			case "RUBY" -> "Ruby";
			case "OPAL" -> "Opal";
			case "ONYX" -> "Onyx";
			case "PERI" -> "Peridot";
			case "CITR" -> "Citrine";
			case "AQUA" -> "Aquamarine";
			case "FAIR" -> "Vanguard";
			case "LITT" -> "Littlefoot's Den";
			default -> type;
		};
	}

	/** "JADE 1", "ONYX 2", "RUBY CRYSTAL"; the two that come in one form only without a number ("VANGUARD", "LITTLEFOOT'S DEN"). */
	static String title(String type, char variant) {
		String n = name(type).toUpperCase(Locale.ROOT);
		if (type.equals("FAIR") || type.equals("LITT")) return n;
		return n + (variant == 'C' ? " CRYSTAL" : " " + variant);
	}

	/** Its gem's colour; the ores as their corpses glow (Tungsten grey, Umber orange, Vanguard gold). */
	static int color(String type) {
		return switch (type) {
			case "TITA" -> 0xD7DCE6;
			case "TUNG" -> 0xB4B8BF;
			case "UMBE" -> 0xFF8A1F;
			case "FAIR" -> 0xFFD21F;
			case "LITT" -> MiningFx.gemColor("aquamarine");
			default -> MiningFx.gemColor(name(type));
		};
	}
}
