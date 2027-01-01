package dev.skyglass.coach;

import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import java.util.Locale;

/** The parts of SkyBlock the coach sorts everything into, in the order of the window: name, symbol and the colour the scoreboard gives it. */
public enum Area {
	LEVEL("Level", Signs.STAR, Hues.ISLAND), MINING("Mining", Signs.PICKAXE, Hues.MINING), COMBAT("Combat", Signs.SWORD, Hues.COMBAT),
	SLAYER("Slayer", Signs.SKULL, Hues.SLAYER), DUNGEONS("Dungeons", Signs.LOC_DUNGEON, Hues.DUNGEON), CRIMSON("Crimson Isle", Signs.VOLCANO, Hues.CRIMSON),
	FORAGING("Foraging", Signs.TREE, Hues.FORAGING), FARMING("Farming", Signs.WHEAT, Hues.FARMING), FISHING("Fishing", Signs.FISH, Hues.FISHING),
	HUNTING("Hunting", Signs.LASSO, Hues.WHISPERS), RIFT("Rift", Signs.PORTAL, Hues.RIFT), SKILLS("Skills", Signs.POTION, Hues.SKILL),
	ACCESSORIES("Accessories", Signs.MEDAL, Hues.MAYOR), PETS("Pets", Signs.PAW, Hues.PERKS), ECONOMY("Economy", Signs.COIN, Hues.MONEY);

	public final String title;
	public final int sign, color;

	Area(String title, int sign, int color) {
		this.title = title;
		this.sign = sign;
		this.color = color;
	}

	/** "mining" as the coach's files write it; null for any other word. */
	static Area named(String word) {
		for (Area a : values()) if (a.key().equals(word)) return a;
		return null;
	}

	String key() {
		return name().toLowerCase(Locale.ROOT);
	}
}
