package dev.skyglass.fishing;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * When you stop fishing (two minutes without a catch, the rod put away) after at least ten catches: a recap of the session slides in -
 * catches, per hour, time, double hooks, rare ones, the best streak and the creature you met most - each line appearing after the other,
 * and slides out again after ten seconds.
 */
public final class FishingRecap {
	private FishingRecap() {
	}

	private static long shownAt;
	private static double[] nums;
	private static String top;

	public static void tick(Minecraft mc) {
		if (!GlassConfig.get().fishingRecap || mc.player == null || SeaCreatures.recapShown) return;
		long now = System.currentTimeMillis();
		double[] n = SeaCreatures.sessionNumbers();
		if (n[0] < 10 || mc.player.fishing != null || now - SeaCreatures.lastCatchAt() < 120_000) return;
		SeaCreatures.recapShown = true;
		nums = n;
		top = SeaCreatures.topCreature();
		shownAt = now;
	}

	/** For the dev check and a command: show the recap now. */
	public static void showNow() {
		nums = SeaCreatures.sessionNumbers();
		top = SeaCreatures.topCreature();
		shownAt = System.currentTimeMillis();
	}

	private static float ease(float t) {
		return 1 - (float) Math.pow(1 - t, 3);
	}

	public static void render(GuiGraphicsExtractor g) {
		if (nums == null) return;
		long el = System.currentTimeMillis() - shownAt;
		if (el > 10_600) {
			nums = null;
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() != null) return;
		Font font = mc.font;
		GlassConfig cfg = GlassConfig.get();
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("hud.FishingRecap.render");
		String[][] rows = {
				{"Catches", String.format(Locale.ROOT, "%,d", (long) nums[0]), "FFFFFF"},
				{"Per hour", nums[1] > 0 ? String.format(Locale.ROOT, "%,d", Math.round(nums[1])) : "-", "FFC94A"},
				{"Time", String.format(Locale.ROOT, "%dh %02dm", (long) nums[5] / 60, (long) nums[5] % 60), "C9D3E3"},
				{"Double hooks", String.valueOf((long) nums[2]), "76D8FF"},
				{"Rare creatures", String.valueOf((long) nums[3]), "FF7AD9"},
				{"Best streak", "×" + (long) nums[4], "FF8A2E"},
				{"Met most", top, "9BE3FF"}};
		int w = 190, h = 26 + rows.length * 12 + 6;
		// slide in from above, slide out at the end
		float in = ease(Math.min(1f, el / 450f));
		float out = el > 10_100 ? ease(Math.min(1f, (el - 10_100) / 500f)) : 0f;
		int x = (g.guiWidth() - w) / 2;
		int y = Math.round(g.guiHeight() * 0.22f - (1 - in) * 40 - out * 60);
		float alpha = Math.min(in, 1 - out);
		g.pose().pushMatrix();
		Fx.sprite(g, Fx.GLOW, x + w / 2f, y + h / 2f, w * 1.5f, 0x4FC3F7, 0.25f * alpha);
		GlassKit.pane(g, x, y, w, h, Math.max(5, cfg.cornerRadius + 2));
		Glass.round(g, x + 2, y + 2, w - 4, 18, Math.max(4, cfg.cornerRadius), Glass.argb((int) (0x60 * alpha), 0x4FC3F7), Glass.argb((int) (0x18 * alpha), 0x4FC3F7));
		g.pose().pushMatrix();
		g.pose().translate(x + 6, y + 4);
		g.pose().scale(0.75f, 0.75f);
		g.item(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FISHING_ROD), 0, 0);
		g.pose().popMatrix();
		Glass.text(g, font, "Fishing session", x + 21, y + 6, Glass.mulAlpha(0xFF9BE3FF, alpha));
		for (int i = 0; i < rows.length; i++) {
			float t = Math.min(1f, Math.max(0f, (el - 300 - i * 90) / 260f));
			if (t <= 0) continue;
			float a = t * alpha;
			int ry = y + 26 + i * 12;
			int dx = Math.round((1 - ease(t)) * 14);
			g.text(font, rows[i][0], x + 8 + dx, ry, Glass.mulAlpha(0xFFC9D3E3, a), true);
			g.text(font, rows[i][1], x + w - 8 - font.width(rows[i][1]) + dx, ry, Glass.mulAlpha(0xFF000000 | Integer.parseInt(rows[i][2], 16), a), true);
		}
		g.pose().popMatrix();
	}
}
