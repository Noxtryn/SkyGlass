package dev.skyglass.combat;

import java.util.Locale;

/**
 * Gemstones on the ghost card in Fine ones (3.1, the owner's wish): with the Personal Compactor, Rough turns into Flawed and Flawed into
 * Fine. Counting every quality as Fine makes the row right whatever comes in - the Rough and Flawed the compactor takes count minus, the
 * Fine it makes plus - and a Rough or Flawed drop shows as a part of a Fine. Pure (tests).
 */
public final class GhostGems {
	private GhostGems() {
	}

	private static final java.util.regex.Pattern BY_KEY = java.util.regex.Pattern.compile("^(ROUGH|FLAWED|FINE|FLAWLESS|PERFECT)_([A-Z]+)_GEM(?:STONE)?$");
	private static final java.util.regex.Pattern BY_NAME = java.util.regex.Pattern.compile("(?i)\\b(rough|flawed|fine|flawless|perfect) ([a-z]+) gemstones?\\b");

	/**
	 * The gemstone's SkyBlock id ("ROUGH_JADE_GEM") from the tracker's key or the item's name ("Rough Jade Gemstone", glyph or colours
	 * before it are fine), or null when it is no gemstone.
	 */
	public static String id(String key, String name) {
		java.util.regex.Matcher m = key == null ? null : BY_KEY.matcher(key.strip().toUpperCase(Locale.ROOT).replace(' ', '_'));
		if (m != null && m.matches()) return m.group(1) + "_" + m.group(2) + "_GEM";
		m = name == null ? null : BY_NAME.matcher(dev.skyglass.util.Rx.noCodes(name));
		if (m != null && m.find()) return (m.group(1) + "_" + m.group(2) + "_GEM").toUpperCase(Locale.ROOT);
		return null;
	}

	/** How many Fine gemstones {@code n} of a quality make: 80 Rough = 1 Flawed, 80 Flawed = 1 Fine, 80 Fine = 1 Flawless, 5 Flawless = 1 Perfect. */
	static double asFine(String quality, long n) {
		return switch (quality) {
			case "ROUGH" -> n / 6400.0;
			case "FLAWED" -> n / 80.0;
			case "FLAWLESS" -> n * 80.0;
			case "PERFECT" -> n * 400.0;
			default -> n;
		};
	}

	/** "12", "2.4", "0.05": whole Fine ones without a point, parts with one place (two below 0.1, never "0" for a part). */
	static String fineCount(double fine) {
		if (fine < 0) fine = 0;
		if (fine == 0 || fine >= 0.5 && Math.abs(fine - Math.rint(fine)) < 0.005) return String.format(Locale.ROOT, "%,d", Math.round(fine));
		if (fine >= 0.1) return String.format(Locale.ROOT, "%.1f", fine);
		return String.format(Locale.ROOT, "%.2f", Math.max(0.01, fine));
	}
}
