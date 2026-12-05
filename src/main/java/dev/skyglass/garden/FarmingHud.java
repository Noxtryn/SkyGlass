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
	/** 5.2: the line as Hypixel writes it now - "Cultivating VIII 3,282,040" (at Cultivating X the number is gone: the item's data has it). */
	private static final Pattern CULTIVATING = Pattern.compile("^Cultivating [IVX]+ (\\d[\\d,]*)$");
	/** 5.2: the crop of the tool in hand, the tool the counts belong to, the last rate seen per crop, and every block hit on the Garden. */
	private static Crop cropNow;
	private static String countsFor = "";
	private static final java.util.Map<Crop, Long> RATE = new java.util.EnumMap<>(Crop.class);
	private static long totalBreaks, activeMs;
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
			// only on the Garden (1.56.29: every block hit anywhere was kept until the card next drew, which is never off the Garden); 5.2: with
			// the card or without - Jacob's contest and the milestones count them too
			if (level.isClientSide() && player == Minecraft.getInstance().player && BoardReader.island() == Island.GARDEN) {
				long now = System.currentTimeMillis();
				totalBreaks++;
				if (now - lastBreak < 1500) activeMs += now - lastBreak; // time spent farming: gaps over a second and a half do not count
				BREAKS.addLast(now);
				lastBreak = now;
				while (now - BREAKS.peekFirst() > 3000) BREAKS.pollFirst(); // the newest stays: the queue is never empty here
			}
			return InteractionResult.PASS;
		});
		// 5.2: the tool's count also without the card, while you farm (the milestones' time, /sg farm)
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.player == null) return;
			long now = System.currentTimeMillis();
			if (now - lastBreak < 10_000 && now - readAt > 500 && BoardReader.island() == Island.GARDEN) {
				readAt = now;
				read(mc, now);
			}
		});
	}

	/**
	 * 5.2: the count of a farming tool - its data's "farmed_cultivating" (Hypixel's tools keep it there; their lore shows it only below
	 * Cultivating X), else the lore's counter line. {@code named}: the crop the line names, when it names one. -1 for no count.
	 */
	static long counter(net.minecraft.nbt.CompoundTag data, java.util.List<String> lore, String[] named) {
		if (data != null) {
			long v = data.getLongOr("farmed_cultivating", -1);
			if (v >= 0) return v;
		}
		for (String l : lore) {
			String s = l.strip();
			Matcher m = COUNTER.matcher(s);
			if (m.matches()) {
				if (m.group(2) != null && named != null) named[0] = m.group(2);
				return Long.parseLong(m.group(1).replace(",", ""));
			}
			Matcher k = CULTIVATING.matcher(s);
			if (k.matches()) return Long.parseLong(k.group(1).replace(",", ""));
		}
		return -1;
	}

	private static ItemStack slowFor;
	private static boolean slowTool;

	/**
	 * 5.2 (phase 9, when chosen): how much your mouse turns you while you hold a farming tool on the Garden - a finer aim for the angle
	 * of a farm. 1 everywhere else. Asked for every mouse movement: the tool is looked at again only when the stack in your hand changes.
	 */
	public static double mouseFactor() {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.farmMouseSlow) return 1;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.screen() != null || BoardReader.island() != Island.GARDEN) return 1;
		ItemStack s = mc.player.getMainHandItem();
		if (s != slowFor) {
			slowFor = s;
			slowTool = Crop.ofTool(dev.skyglass.data.SbKey.idOf(s)) != null;
		}
		return slowTool ? Math.clamp(cfg.farmMouseFactor / 100.0, 0.05, 1.0) : 1;
	}

	/** 5.2: the crops per hour from the tool's count while you farm (a block in the last five seconds); 0 otherwise. */
	public static long perHour() {
		long now = System.currentTimeMillis();
		if (COUNTS.size() < 2 || now - lastBreak > 5000) return 0;
		long[] a = COUNTS.peekFirst(), b = COUNTS.peekLast();
		return b[0] > a[0] ? Math.round((b[1] - a[1]) * 3_600_000.0 / (b[0] - a[0])) : 0;
	}

	/** 5.2: the crop of the farming tool last read in your hand (null: none). */
	public static Crop crop() {
		return cropNow;
	}

	/** 5.2: the last crops per hour seen while you farmed this crop (0: never). */
	public static long rate(Crop c) {
		Long r = RATE.get(c);
		return r == null ? 0 : r;
	}

	/** 5.2: every block hit on the Garden since the start, and the time spent farming (for Jacob's contest). */
	public static long breaks() {
		return totalBreaks;
	}

	public static long activeMs() {
		return activeMs;
	}

	private static void read(Minecraft mc, long now) {
		ItemStack tool = mc.player.getMainHandItem();
		String[] named = {null};
		long c = counter(dev.skyglass.data.SbKey.data(tool), ItemUtil.lore(tool), named);
		if (c < 0) return;
		String id = dev.skyglass.data.SbKey.idOf(tool);
		Crop tc = Crop.ofTool(id);
		if (tc == null && named[0] != null) tc = Crop.byName(named[0]);
		if (named[0] != null) crop = named[0];
		else if (tc != null) crop = tc.label();
		cropNow = tc;
		if (!id.equals(countsFor)) { // 5.2: another tool - its count is another count, the rate starts over
			countsFor = id;
			COUNTS.clear();
		}
		String key = id + "|" + crop;
		if (!key.equals(unitFor)) { // another tool (or its crop was read): what one crop is worth, once
			unitFor = key;
			String cropId = tc != null ? tc.item() : !crop.isEmpty() ? Visitors.idOf(crop) : null;
			unit = cropId == null ? 0 : dev.skyglass.data.ItemValue.unit(cropId);
		}
		if (c != counter || COUNTS.isEmpty()) COUNTS.addLast(new long[] {now, c});
		counter = c;
		while (COUNTS.size() > 2 && now - COUNTS.peekFirst()[0] > 60_000) COUNTS.pollFirst();
		long r = perHour();
		if (r > 0 && tc != null) RATE.put(tc, r);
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
		long perHour = perHour();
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
