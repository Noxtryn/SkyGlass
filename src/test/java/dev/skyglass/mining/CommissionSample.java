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
		paint(g, font, cfg, entry("Mithril Miner", "45%", 0.45f, false), entry("Titanium Miner", "12%", 0.12f, false), entry("Goblin Slayer", "88%", 0.88f, false), entry("Upper Mines Mithril", "100%", 1f, true));
	}

	/** The Glacite Tunnels' ones, the first of them followed by the guide. */
	public static void tunnels(GuiGraphicsExtractor g, Font font, GlassConfig cfg) {
		follow("Onyx Gemstone Collector");
		try {
			paint(g, font, cfg, entry("Onyx Gemstone Collector", "45.2%", 0.452f, false), entry("Corpse Looter", "0%", 0f, false), entry("Tungsten Collector", "71%", 0.71f, false), entry("Glacite Collector", "100%", 1f, true));
		} finally {
			follow(null);
		}
	}

	private static void paint(GuiGraphicsExtractor g, Font font, GlassConfig cfg, CommissionHud.Entry... list) {
		dev.skyglass.gui.Theme.hud = true;
		try {
			CommissionHud.draw(g, font, cfg, List.of(list));
		} finally {
			dev.skyglass.gui.Theme.hud = false;
		}
	}

	private static void follow(String name) {
		try {
			for (Object[] o : new Object[][] {{"on", name != null}, {"name", name}}) {
				var f = CommissionGuide.class.getDeclaredField((String) o[0]);
				f.setAccessible(true);
				f.set(null, o[1]);
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static CommissionHud.Entry entry(String name, String value, float frac, boolean done) {
		return new CommissionHud.Entry(name, value, frac, done);
	}
}
