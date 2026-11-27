package dev.skyglass.garden;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.hud.HudLayout;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

/**
 * Farming on the Garden: a card with the blocks you break per second, the crops per hour (from the counter on your tool), the counter itself,
 * and your yaw and pitch to the tenth of a degree - for holding the angle of a farm.
 */
public final class FarmingHud {
	private FarmingHud() {
	}

	private static final Pattern COUNTER = Pattern.compile("^(?:Counter|Cultivating): ([\\d,]+)(?: (.+))?$");
	private static final ArrayDeque<Long> BREAKS = new ArrayDeque<>();
	private static final ArrayDeque<long[]> COUNTS = new ArrayDeque<>(); // {time, counter}
	private static long lastBreak, readAt, counter = -1;
	private static String crop = "";

	public static void init() {
		AttackBlockCallback.EVENT.register((player, level, hand, pos, dir) -> {
			if (level.isClientSide() && player == Minecraft.getInstance().player) {
				long now = System.currentTimeMillis();
				BREAKS.addLast(now);
				lastBreak = now;
			}
			return InteractionResult.PASS;
		});
	}

	private static void read(Minecraft mc, long now) {
		ItemStack tool = mc.player.getMainHandItem();
		long c = -1;
		for (String l : ItemUtil.lore(tool)) {
			Matcher m = COUNTER.matcher(l.strip());
			if (m.matches()) {
				c = Long.parseLong(m.group(1).replace(",", ""));
				if (m.group(2) != null) crop = m.group(2);
				break;
			}
		}
		if (c < 0) return;
		if (c != counter || COUNTS.isEmpty()) COUNTS.addLast(new long[] {now, c});
		counter = c;
		while (COUNTS.size() > 2 && now - COUNTS.peekFirst()[0] > 60_000) COUNTS.pollFirst();
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.farmingHud || mc.player == null || mc.gui.screen() != null || BoardReader.island() != Island.GARDEN) return;
		long now = System.currentTimeMillis();
		while (!BREAKS.isEmpty() && now - BREAKS.peekFirst() > 3000) BREAKS.pollFirst();
		if (now - readAt > 500) {
			readAt = now;
			read(mc, now);
		}
		if (now - lastBreak > 30_000) return; // only while farming
		double bps = BREAKS.size() / 3.0;
		long perHour = 0;
		if (COUNTS.size() >= 2 && now - lastBreak < 5000) {
			long[] a = COUNTS.peekFirst(), b = COUNTS.peekLast();
			if (b[0] > a[0]) perHour = Math.round((b[1] - a[1]) * 3_600_000.0 / (b[0] - a[0]));
		}
		float yaw = Mth.wrapDegrees(mc.player.getYRot()), pitch = mc.player.getXRot();
		String[][] rows = {
				{"Blocks / s", String.format(Locale.ROOT, "%.1f", bps), bps >= 19 ? "6BE68A" : bps >= 15 ? "FFC94A" : "FF6A5C"},
				{"Per hour", perHour > 0 ? String.format(Locale.ROOT, "%,d", perHour) : "-", "FFC94A"},
				{"Counter", counter >= 0 ? String.format(Locale.ROOT, "%,d", counter) : "-", "FFFFFF"},
				{"Yaw / pitch", String.format(Locale.ROOT, "%.1f° / %.1f°", yaw, pitch), "C9D3E3"}};
		Font font = mc.font;
		int w = 140, h = 18 + rows.length * 10 + 3;
		int x = 6, y = Math.round(g.guiHeight() * 0.36f);
		HudLayout.begin(g, "farming", x, y, w, h);
		try {
			GlassKit.pane(g, x, y, w, h, Math.max(4, cfg.cornerRadius));
			Glass.text(g, font, "Farming", x + 6, y + 5, 0xFF6BE68A);
			if (!crop.isEmpty()) g.text(font, crop, x + w - 6 - font.width(crop), y + 5, 0xFF8A94A6, true);
			g.fill(x + 6, y + 15, x + w - 6, y + 16, 0x30FFFFFF);
			for (int i = 0; i < rows.length; i++) {
				int ry = y + 19 + i * 10;
				g.text(font, rows[i][0], x + 6, ry, 0xFFC9D3E3, true);
				g.text(font, rows[i][1], x + w - 6 - font.width(rows[i][1]), ry, 0xFF000000 | Integer.parseInt(rows[i][2], 16), true);
			}
		} finally {
			HudLayout.end(g);
		}
	}
}
