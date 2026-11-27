package dev.skyglass.garden;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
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
		// built every frame: yaw and pitch must follow the mouse at once while you line up
		float yaw = Mth.wrapDegrees(mc.player.getYRot()), pitch = mc.player.getXRot();
		int speed = bps >= 19 ? 0x6BE68A : bps >= 15 ? 0xFFC94A : 0xFF6A5C;
		dev.skyglass.ui.Widget.of("farming", dev.skyglass.ui.Symbols.LEAF, dev.skyglass.ui.Ui.YELLOW, "Farming", 140).trailing(crop)
				.hero(perHour > 0 ? String.format(Locale.ROOT, "%,d", perHour) : "-", "crops/h")
				.bar(null, "Blocks / s", 0xFF000000 | speed, String.format(Locale.ROOT, "%.1f", bps), "", (float) (bps / 20.0), speed)
				.row("Counter", counter >= 0 ? String.format(Locale.ROOT, "%,d", counter) : "-")
				.row("Yaw / pitch", String.format(Locale.ROOT, "%.1f° / %.1f°", yaw, pitch))
				.layout(mc.font).show(g, mc.font, 6, Math.round(g.guiHeight() * 0.36f));
	}
}
