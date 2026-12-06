package dev.skyglass.garden;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import dev.skyglass.util.Rx;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;

/**
 * What farming throws in besides crops (6.12.2026, asked for with SkyHanni's farming): the rare crops you got this session (Cropie,
 * Squash, Fermento, Dung ...) as a line under the milestone card, and the Crop Fever - a title when it starts and its seconds on the farming
 * card.
 * The game's lines are the SkyHanni-REPO's (constants/regexesModern.json, MIT): "RARE CROP! Cropie ...", "WOAH! You caught a case of the
 * CROP FEVER for 60 seconds!", "GONE! Your CROP FEVER has been cured!".
 */
public final class FarmLuck {
	private FarmLuck() {
	}

	private static final Pattern RARE = Pattern.compile("^(?:VERY )?RARE CROP! (.+)$");
	private static final Pattern FEVER = Pattern.compile("^WOAH! You caught a case of the CROP FEVER for (\\d{1,3}) seconds!$");
	private static final String CURED = "GONE! Your CROP FEVER has been cured!";
	/** Every rare crop the game names this way. */
	private static final List<String> NAMES = List.of("Aggourdian", "Botroot", "Burrowing Spores", "Cactus Flower", "Cane Knot", "Carrot Zest", "Tasty Cheese", "Compost",
			"Cornucopia", "Cropie", "Crystalized Moonlight", "Deepfries", "Designer Coffee Beans", "Dung", "Feastfungus", "Fermento", "Floral Gelatin", "Helianthus", "Honey Jar",
			"Jelly", "Melon Juice", "Plant Matter", "Rarefinder Chip", "Salted Sunflower Seeds", "Seasoning", "Squash", "Warty");

	private static final Map<String, Integer> COUNTS = new LinkedHashMap<>();
	private static long feverUntil;

	// ------------------------------------------------------------------------------------------------ the game's words (tested)

	/** "RARE CROP! Cropie (+120)" - "Cropie"; null for any other line. */
	static String rare(String plain) {
		Matcher m = RARE.matcher(plain);
		if (!m.matches()) return null;
		for (String n : NAMES) if (m.group(1).equals(n) || m.group(1).startsWith(n + " ")) return n;
		return null;
	}

	/** The seconds of a Crop Fever that starts with this line; 0 for the line that ends it, -1 for any other. */
	static int fever(String plain) {
		if (plain.equals(CURED)) return 0;
		Matcher m = FEVER.matcher(plain);
		return m.matches() ? Integer.parseInt(m.group(1)) : -1;
	}

	/** "Cropie 12 · Squash 3 · Dung 2": the most first, four at most, then how many kinds more. */
	static String text(Map<String, Integer> counts) {
		StringBuilder b = new StringBuilder();
		int[] n = {0};
		counts.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(4).forEach(e -> {
			if (n[0]++ > 0) b.append(" · ");
			b.append(e.getKey()).append(' ').append(e.getValue());
		});
		if (counts.size() > 4) b.append(" · +").append(counts.size() - 4);
		return b.toString();
	}

	// ------------------------------------------------------------------------------------------------ in the game

	/** The rare crops of this session, "" while there are none. */
	static String line() {
		return COUNTS.isEmpty() ? "" : text(COUNTS);
	}

	/** The milliseconds of Crop Fever left, 0 without one. */
	static long feverLeft() {
		return Math.max(0, feverUntil - System.currentTimeMillis());
	}

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			try {
				String text = message.getString();
				if (!text.contains("RARE CROP!") && !text.contains("CROP FEVER")) return;
				String plain = Rx.noCodes(text).strip();
				String rare = rare(plain);
				if (rare != null) {
					COUNTS.merge(rare, 1, Integer::sum);
					return;
				}
				int fever = fever(plain);
				if (fever < 0) return;
				feverUntil = fever == 0 ? 0 : System.currentTimeMillis() + fever * 1000L;
				if (fever > 0 && GlassConfig.get().cropFeverTitle && BoardReader.island() == Island.GARDEN) Titles.show("CROP FEVER", fever + " seconds", 0xFF7AD9);
			} catch (RuntimeException e) {
				dev.skyglass.combat.Alerts.chatError(e); // never out of the chat packet's handler
			}
		});
	}
}
