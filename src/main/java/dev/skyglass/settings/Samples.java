package dev.skyglass.settings;

import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;

/** Cards with made-up numbers for the heads of some pages and the first page (28.12.2026): drawn by the HUD's own widget, so they look the way they do in the game. */
final class Samples {
	private Samples() {
	}

	private static final int GREEN = 0x6BE68A;

	static Widget of(String page) {
		return switch (page) {
			case "Mining" -> Widget.of("sample-mining", Signs.PICKAXE, 0x4FE0C4, "Commissions", 150).trailing("1/4").bar(null, "Mithril Miner", Ui.FIELD, "45%", "", 0.45f, 0xFFC95A).bar(null, "Goblin Slayer", Ui.FIELD, "88%", "", 0.88f, GREEN);
			case "Farming" -> farming();
			case "Fishing" -> Widget.of("sample-fishing", Signs.FISH, 0x5AD8F0, "Sea creatures", 150).trailing("12/60").row("Per hour", "214").row("Rare", "3");
			case "Combat & Slayer" -> Widget.of("sample-slayer", Signs.SKULL, 0xFF7A6E, "Voidgloom IV", 150).trailing("1:12").bar(null, "Health", Ui.FIELD, "64%", "", 0.64f, 0xFF7A6E).row("Hits left", "18");
			case "Foraging & Hunting" -> Widget.of("sample-foraging", Signs.TREE, 0x7FDD74, "Foraging", 150).trailing("Fig").row("Logs / h", "41.2k").bar(null, "Tree", Ui.FIELD, "62%", "", 0.62f, GREEN);
			case "The End" -> Widget.of("sample-end", Signs.EYE, 0xB394FF, "The End", 150).row("Zealots", "318").row("Specials", "2");
			default -> null;
		};
	}

	static Widget farming() {
		int wheat = dev.skyglass.garden.Crop.WHEAT.color();
		return Widget.of("sample-farming", Signs.WHEAT, wheat, "Farming", 150).trailing("Wheat").hero("4.96M", "crops/h").heroColor(0xFF000000 | wheat).row("Coins / h", "8.3M", "NPC").sign(Signs.COIN, Hues.MONEY);
	}
}
