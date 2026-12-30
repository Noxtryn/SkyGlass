package dev.skyglass.board;

import dev.skyglass.ui.Hues;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.mining.OreEsp;
import dev.skyglass.util.Num;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class ShaftPityHud {
	private ShaftPityHud() {}

	private static final int WIDTH = 164, HEIGHT = 48;
	private static final int ICE = 0xFF80DFFF, WHITE = 0xFFF1F6FF;
	private static long refreshAt;
	private static TabInfo previous;
	private static View view;

	record View(float fraction, String percent, String points, String remaining, String eta) {}

	static View describe(double[] pity, double hourly) {
		if (pity == null || pity[1] <= 0) return new View(0, "—", "No Pity data", "Enable Pity in /tab", "");
		double full = pity[1], have = Math.clamp(pity[0], 0, full);
		double left = full - have;
		long minutes = hourly > 0 ? (long) Math.ceil(left * 60 / hourly) : 0;
		String eta = minutes <= 0 || minutes > 1440 ? "" : "≈ " + (minutes < 60
				? minutes + " min" : minutes / 60 + "h " + minutes % 60 + "m");
		return new View((float) (have / full), (int) (100 * have / full) + "%",
				Num.grouped(have) + " / " + Num.grouped(full),
				left == 0 ? "Pity full" : Num.grouped(left) + " left", eta);
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (cfg.hideShaftPityHud || mc.player == null || mc.gui.screen() != null
				|| BoardReader.island() != Island.DWARVEN
				|| !OreEsp.inTunnelMiningArea(Island.DWARVEN, mc.player.blockPosition().getZ())) return;
		TabInfo tab = BoardReader.tab();
		long now = System.currentTimeMillis();
		if (view == null || previous != tab || now >= refreshAt) {
			Rates.Series rate = BoardTracker.seriesIfAny("pity");
			view = describe(BoardTracker.pity(tab, false), rate == null ? Double.NaN : rate.perHour(600_000));
			previous = tab;
			refreshAt = now + 500;
		}
		int x = (g.guiWidth() - WIDTH) / 2, y = 58;
		int right = x + WIDTH - 7;
		int accent = view.fraction() >= 1 ? 0xFF78EDAC : ICE;
		HudLayout.begin(g, "shaft_pity", x, y, WIDTH, HEIGHT);
		try {
			dev.skyglass.gui.GlassKit.pane(g, x, y, WIDTH, HEIGHT, Math.min(9, cfg.cornerRadius), 1f, accent & 0xFFFFFF);
			Glass.text(g, mc.font, "Mineshaft Pity", x + 7, y + 5, ICE);
			Glass.text(g, mc.font, view.percent(), right - mc.font.width(view.percent()), y + 5, accent);
			Glass.progressBar(g, x + 7, y + 17, WIDTH - 14, 4, view.fraction(), 1f);
			Glass.text(g, mc.font, view.points(), x + 7, y + 24, WHITE);
			Glass.text(g, mc.font, view.eta(), right - mc.font.width(view.eta()), y + 24, ICE);
			Glass.text(g, mc.font, view.remaining(), x + 7, y + 36, accent);
		} finally {
			HudLayout.end(g);
		}
	}
}
