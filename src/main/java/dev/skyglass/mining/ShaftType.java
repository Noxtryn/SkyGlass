package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/**
 * Which Glacite Mineshaft you are in (1.59.36, asked for): right when you enter one, a title names it - "JADE 1", "ONYX 2",
 * "RUBY CRYSTAL", "VANGUARD" - in its gem's colour, with what is special about it under it. Hypixel shows the shaft's code on the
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

	/** Under the title of a mineshaft with nothing special about it. */
	private static final String PLAIN = "Glacite Mineshaft";
	/** The code of this visit ("JADE_1"), "" while it is not known yet or outside a mineshaft. */
	private static String current = "";
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(ShaftType::tick);
	}

	/** The code of the mineshaft you are in ("JADE_1", "RUBY_C"), "" elsewhere or before the scoreboard shows it. */
	public static String current() {
		return current;
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || ++ticks % 10 != 0) return;
		if (BoardReader.island() != Island.MINESHAFT) {
			current = ""; // out of it: the next mineshaft gets its title again
			return;
		}
		if (!current.isEmpty()) return; // only once, right at the start
		BoardState st = BoardReader.state();
		Matcher m = st == null ? null : st.find(CODE);
		if (m == null) return; // the scoreboard of the mineshaft is not there yet
		current = m.group(1) + "_" + m.group(2);
		ShaftStats.entered(m.group(1), m.group(2).charAt(0)); // 15.12.2026: how often each type came
		if (!GlassConfig.get().shaftTitle) return;
		String under = sub(m.group(1), m.group(2).charAt(0));
		if (GlassConfig.get().shaftKeys) { // 15.12.2026: your keys beside what is special about it
			String keys = ShaftRun.keys(m.group(1));
			under = under.equals(PLAIN) ? keys : under + " · " + keys;
		}
		Titles.show(title(m.group(1), m.group(2).charAt(0)), under, color(m.group(1)));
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

	/** What is special about it, in a few words. */
	static String sub(String type, char variant) {
		if (type.equals("FAIR")) return "Vanguard Corpse · Fairy Soul";
		if (type.equals("LITT")) return "Littlefoot spawns here";
		if (variant == 'C') return "Gemstone Crystal inside";
		if (variant == '2') return "Biggest veins";
		return PLAIN;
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
