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
 * <p>
 * 1.58: a row with the coins per hour the crops are worth (what one crop is worth times the crops per hour - on an Ironman profile
 * what the NPC pays), and the mouse lock: a key of yours (Settings > Farming) keeps the camera where it is while you farm, so a bump of
 * the mouse does not ruin the angle. The lock only ignores your own mouse - SkyGlass never turns the camera, moves or clicks.
 */
public final class FarmingHud {
	private FarmingHud() {
	}

	private static final Pattern COUNTER = Pattern.compile("^(?:Counter|Cultivating): (\\d[\\d,]*)(?: (.+))?$");
	private static final ArrayDeque<Long> BREAKS = new ArrayDeque<>();
	private static final ArrayDeque<long[]> COUNTS = new ArrayDeque<>(); // {time, counter}
	private static long lastBreak, readAt, counter = -1;
	private static String crop = "";
	/** What one crop of the tool in your hand is worth (0: not known), looked up when the tool or its crop changes - not per frame. */
	private static double unit;
	private static String unitFor = "";
	/** The crop a farming tool counts, by the start of the tool's SkyBlock id (game facts). */
	private static final String[][] TOOL_CROP = {{"THEORETICAL_HOE_WHEAT", "WHEAT"}, {"THEORETICAL_HOE_CARROT", "CARROT_ITEM"},
			{"THEORETICAL_HOE_POTATO", "POTATO_ITEM"}, {"THEORETICAL_HOE_WARTS", "NETHER_STALK"}, {"THEORETICAL_HOE_CANE", "SUGAR_CANE"},
			{"PUMPKIN_DICER", "PUMPKIN"}, {"MELON_DICER", "MELON"}, {"COCO_CHOPPER", "INK_SACK:3"}, {"CACTUS_KNIFE", "CACTUS"},
			{"FUNGI_CUTTER", "RED_MUSHROOM"}};
	/** The mouse lock (your key): the camera stays while it is on. Only on the Garden, only in the world. */
	private static boolean mouseLock;
	/** When the lock was switched on or a block was last hit under it: a minute without either and it lets go by itself. */
	private static long lockUsedAt;
	private static boolean cardLock;
	private static double cardUnit = -1;
	/** The card as last built, and what it showed: built again only when one of the shown numbers changes (1.56.29: every frame). */
	private static dev.skyglass.ui.Widget card;
	private static long cardAngles = Long.MIN_VALUE, cardHour = Long.MIN_VALUE, cardCounter = Long.MIN_VALUE, cardAt;
	private static int cardBreaks = -1;
	private static String cardCrop = "";

	public static void init() {
		AttackBlockCallback.EVENT.register((player, level, hand, pos, dir) -> {
			if (mouseLock) lockUsedAt = System.currentTimeMillis();
			// only while the card can show (1.56.29: every block hit anywhere was kept until the card next drew, which is never off the Garden)
			if (level.isClientSide() && player == Minecraft.getInstance().player && GlassConfig.get().farmingHud && BoardReader.island() == Island.GARDEN) {
				long now = System.currentTimeMillis();
				BREAKS.addLast(now);
				lastBreak = now;
				while (now - BREAKS.peekFirst() > 3000) BREAKS.pollFirst(); // the newest stays: the queue is never empty here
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
		String id = dev.skyglass.data.SbKey.idOf(tool);
		String key = id + "|" + crop;
		if (!key.equals(unitFor)) { // another tool (or its crop was read): what one crop is worth, once
			unitFor = key;
			String cropId = null;
			for (String[] t : TOOL_CROP) if (id.startsWith(t[0])) cropId = t[1];
			if (cropId == null && !crop.isEmpty()) cropId = Visitors.idOf(crop);
			unit = cropId == null ? 0 : dev.skyglass.data.ItemValue.unit(cropId);
		}
		if (c != counter || COUNTS.isEmpty()) COUNTS.addLast(new long[] {now, c});
		counter = c;
		while (COUNTS.size() > 2 && now - COUNTS.peekFirst()[0] > 60_000) COUNTS.pollFirst();
	}

	/** The mouse lock key: on or off, with a short answer. Off the Garden it stays off. */
	public static void toggleLock() {
		if (BoardReader.island() != Island.GARDEN) {
			mouseLock = false;
			dev.skyglass.gui.LuckShow.say("Mouse lock: only in the Garden", 0xFFC94A);
			return;
		}
		mouseLock = !mouseLock;
		lockUsedAt = System.currentTimeMillis();
		dev.skyglass.gui.LuckShow.say(mouseLock ? "Mouse locked" : "Mouse free", mouseLock ? 0xFFC94A : 0x6BE68A);
	}

	/** Whether your mouse does not turn the camera right now (asked by the mixin for every mouse movement: two field reads when off). */
	public static boolean locked() {
		if (!mouseLock) return false;
		if (BoardReader.island() != Island.GARDEN) { // left the Garden: the lock does not come along
			mouseLock = false;
			return false;
		}
		if (System.currentTimeMillis() - lockUsedAt > 60_000) { // forgotten: a minute without farming and the mouse is yours again
			mouseLock = false;
			dev.skyglass.gui.LuckShow.say("Mouse free", 0x6BE68A);
			return false;
		}
		return true;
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
		// yaw and pitch must follow the mouse at once while you line up: the card is built again the moment they change (to the tenth
		// of a degree); the other numbers at most four times a second - not every frame (1.56.29)
		float yaw = Mth.wrapDegrees(mc.player.getYRot()), pitch = mc.player.getXRot();
		long angles = (((long) Math.round(yaw * 10)) & 0xFFFFFL) << 20 | (((long) Math.round(pitch * 10)) & 0xFFFFFL);
		boolean lock = mouseLock;
		boolean numbers = BREAKS.size() != cardBreaks || perHour != cardHour || counter != cardCounter || !crop.equals(cardCrop) || unit != cardUnit;
		if (lock != cardLock) card = null; // the lock row at once
		if (card == null || angles != cardAngles || numbers && now - cardAt >= 250) {
			cardAngles = angles;
			cardAt = now;
			cardBreaks = BREAKS.size();
			cardHour = perHour;
			cardCounter = counter;
			cardCrop = crop;
			cardLock = lock;
			cardUnit = unit;
			int speed = bps >= 19 ? 0x6BE68A : bps >= 15 ? 0xFFC94A : 0xFF6A5C;
			dev.skyglass.ui.Widget w = dev.skyglass.ui.Widget.of("farming", dev.skyglass.ui.Symbols.LEAF, dev.skyglass.ui.Ui.YELLOW, "Farming", 140).trailing(crop)
					.hero(perHour > 0 ? String.format(Locale.ROOT, "%,d", perHour) : "-", "crops/h");
			if (cfg.farmingCoins && unit > 0 && perHour > 0)
				w.row("Coins / h", "≈ " + dev.skyglass.data.Prices.fmt(perHour * unit), cfg.ironman() ? "NPC" : "");
			w.bar(null, "Blocks / s", 0xFF000000 | speed, String.format(Locale.ROOT, "%.1f", bps), "", (float) (bps / 20.0), speed)
					.row("Counter", counter >= 0 ? String.format(Locale.ROOT, "%,d", counter) : "-")
					.row("Yaw / pitch", String.format(Locale.ROOT, "%.1f° / %.1f°", yaw, pitch));
			if (lock) w.row("Mouse", "locked");
			card = w.layout(mc.font);
		}
		card.show(g, mc.font, 6, Math.round(g.guiHeight() * 0.36f));
	}
}
