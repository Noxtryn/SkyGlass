package dev.skyglass.mining;

import dev.skyglass.config.GlassConfig;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Four commissions for the pictures of the themes (look/LookTest). */
public final class CommissionSample {
	private CommissionSample() {
	}

	public static void paint(GuiGraphicsExtractor g, Font font, GlassConfig cfg) {
		dev.skyglass.gui.Theme.hud = true;
		try {
			CommissionHud.draw(g, font, cfg, List.of(entry("Mithril Miner", "45%", 0.45f, false), entry("Titanium Miner", "12%", 0.12f, false), entry("Goblin Slayer", "88%", 0.88f, false),
					entry("Upper Mines Mithril", "100%", 1f, true)));
		} finally {
			dev.skyglass.gui.Theme.hud = false;
		}
	}

	private static CommissionHud.Entry entry(String name, String value, float frac, boolean done) {
		return new CommissionHud.Entry(name, value, frac, done);
	}
}
