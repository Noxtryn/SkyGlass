package dev.skyglass.events;

import dev.skyglass.gui.Titles;
import java.util.Locale;

/**
 * The colours of Diana's mobs, in one place (6.4, asked for: each mob its own): the Sphinx pink to purple, the Inquisitor blue to light
 * blue, King Minos orange, yellow and gold, the Manticore white, grey and black. For their titles, waypoints, boxes and chat lines.
 */
public final class DianaColors {
	private DianaColors() {
	}

	/**
	 * @param flow what runs through the letters of its title
	 * @param line boxes and lines in the world
	 * @param text words in the world and in the chat - light enough to read
	 * @param glow the soft light behind the title's letters
	 */
	public record Look(int[] flow, int line, int text, int glow) {
	}

	private static final Look SPHINX = new Look(new int[] {0xFF6AD5, 0xFFB0EC, 0xC774FF, 0x9B5CFF}, 0xFF7AD9, 0xFFB3EA, 0xC05CFF);
	private static final Look INQUISITOR = new Look(new int[] {0x3D7BFF, 0x6FB4FF, 0xB5E8FF, 0x5AA2FF}, 0x4C8DFF, 0xA9D8FF, 0x2F7BFF);
	private static final Look KING = new Look(new int[] {0xFF8A1F, 0xFFC02E, 0xFFEC7A, 0xFFB22E}, 0xFFB02E, 0xFFE08A, 0xFF8A1F);
	/** Black letters stand in front of a white glow, so they can be read on anything. */
	private static final Look MANTICORE = new Look(new int[] {0xF7F9FC, 0xA9B1BE, 0x3C424D, 0x14161A, 0x6B7380}, 0x7C8594, 0xD9DEE6, 0xE8ECF2);
	private static final Look OTHER = new Look(new int[] {0xFFAA00, 0xFFD070}, 0xFFAA00, 0xFFC95C, 0xFFAA00);
	private static final Look PLACE = new Look(new int[] {0x9CD6FF}, 0x7CC4FF, 0xC4E6FF, 0x7CC4FF);

	/** The look of a mob by its name; null: a place without a mob. */
	public static Look of(String mob) {
		if (mob == null) return PLACE;
		return switch (mob) {
			case "Sphinx" -> SPHINX;
			case "Minos Inquisitor" -> INQUISITOR;
			case "King Minos" -> KING;
			case "Manticore" -> MANTICORE;
			default -> OTHER;
		};
	}

	/** A mob's name as short as it can be said: big on the screen every letter counts. */
	static String brief(String mob) {
		return mob == null ? "Shared spot" : mob.equals("Minos Inquisitor") ? "Inquisitor" : mob;
	}

	/** Its title in its own colours: "SPHINX", with {@code word} "SPHINX DOWN". */
	static void title(String mob, String word, String sub) {
		Look look = of(mob);
		Titles.flow((brief(mob) + (word.isEmpty() ? "" : " " + word)).toUpperCase(Locale.ROOT), sub, look.flow(), look.glow());
	}
}
