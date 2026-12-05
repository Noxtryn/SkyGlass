package dev.skyglass.garden;

import java.util.regex.Pattern;

/**
 * The Garden's pests (5.2, phase 9) and the crop each one belongs to - what its rare drop is made of (the SkyHanni-REPO's
 * "pest_rare_drops": a Fly drops Enchanted Hay Bales, a Rat Polished Pumpkins ...). The Field Mouse belongs to none.
 */
public enum Pest {
	DRAGONFLY("Dragonfly", Crop.SUNFLOWER), FIREFLY("Firefly", Crop.MOONFLOWER), FLY("Fly", Crop.WHEAT), CRICKET("Cricket", Crop.CARROT),
	LOCUST("Locust", Crop.POTATO), EARTHWORM("Earthworm", Crop.MELON), RAT("Rat", Crop.PUMPKIN), MOSQUITO("Mosquito", Crop.SUGAR_CANE),
	MOTH("Moth", Crop.COCOA_BEANS), MITE("Mite", Crop.CACTUS), SLUG("Slug", Crop.MUSHROOM), BEETLE("Beetle", Crop.NETHER_WART),
	PRAYING_MANTIS("Praying Mantis", Crop.WILD_ROSE), FIELD_MOUSE("Field Mouse", null);

	private final String label;
	private final Crop crop;
	private final Pattern word;

	Pest(String label, Crop crop) {
		this.label = label;
		this.crop = crop;
		this.word = Pattern.compile("\\b" + label + "\\b"); // "Fly" is no part of "Dragonfly"
	}

	public String label() {
		return label;
	}

	/** The crop the pest belongs to (null for the Field Mouse). */
	public Crop crop() {
		return crop;
	}

	/** The pest a name tag or a text names ("ൠ Slug 1❤", "Slow and Groovy (Slug)"); null when it names none. */
	public static Pest of(String text) {
		if (text == null || text.isEmpty()) return null;
		for (Pest p : values()) if (p.word.matcher(text).find()) return p;
		return null;
	}
}
