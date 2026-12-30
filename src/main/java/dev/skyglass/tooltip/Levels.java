package dev.skyglass.tooltip;

/**
 * A colour for every level of an enchantment (25.12.2026, asked for). Once around the colour wheel, every one equally bright to the eye and at least
 * 6.9 : 1 against the dark glass: grey, ice, green, teal, blue, violet, rose, coral, orange, gold - green, blue, violet and gold in the order everyone
 * knows from the colours of loot. A level that is the highest there is also gets a filled field, so it can be told without the colour.
 */
final class Levels {
	private Levels() {
	}

	private static final int[] RGB = {0xAAB2BE, 0xA2D4E1, 0x6ED889, 0x51D5CE, 0x64B6F8, 0xAC94FD, 0xF57FC6, 0xFA7C7B, 0xFEA250, 0xF9D047};
	/** Ultimate enchantments: Hypixel's pink, as bright as the others. */
	static final int ULTIMATE = 0xF07BF2;

	static int of(int level) {
		return RGB[Math.max(1, Math.min(RGB.length, level)) - 1];
	}
}
