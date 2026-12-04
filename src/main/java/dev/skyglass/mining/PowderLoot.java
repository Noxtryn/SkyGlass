package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState.Stat;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.Prices;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * What the powder chests gave (1.59.35), read from their chat block ("CHEST LOCKPICKED", "REWARDS", one line per reward):
 * <ul>
 * <li><b>The powder card</b> - only what the chests gave. On top, big and pink, the gemstone powder per hour; then the items, most valuable
 * first, as many lines as the profit tracker shows; the rest as one grey line at the very bottom ("+ 4 others" and what they are worth
 * together), however much that is. In the Crystal Hollows while chests are being opened; the profit tracker steps aside meanwhile.</li>
 * <li><b>One chat line for many chests</b> - a chest without a real drop (only powder, rough or flawed gemstones, essence) joins the last
 * powder chest line: the amounts add up and "(2x)" counts the chests. A chest with a drop starts a line of its own.</li>
 * </ul>
 * Every reward is written in its colour: gemstone powder pink, gemstones in their gem's colour, Gold Essence gold, Diamond Essence diamond
 * blue, goblin eggs in their egg's colour, Sludge Juice green, the precursor parts blue and grey letter by letter; the rest in its rarity's.
 */
public final class PowderLoot {
	private PowderLoot() {
	}

	private static final int PINK = 0xFF55FF;
	/** The clock runs while a chest came (uncovered or opened) in the last two minutes. */
	private static final long ACTIVE_MS = 120_000;
	private static final Set<String> PRECURSOR = Set.of("control switch", "electron transmitter", "ftx 3070", "robotron reflector", "superlite motor", "synthetic heart");
	/** Each gemstone in the colour Hypixel writes its symbol in. */
	private static final String[] GEMS = {"ruby", "amber", "sapphire", "jade", "amethyst", "topaz", "jasper", "opal", "onyx", "aquamarine", "citrine", "peridot"};
	private static final int[] GEM_COLORS = {0xFF5555, 0xFFAA00, 0x55FFFF, 0x55FF55, 0xC77DFF, 0xFFFF55, 0xFF55FF, 0xFFFFFF, 0x8A8A8A, 0x55C8D0, 0xE8B34A, 0x6FBF4A};
	private static final Pattern AMOUNT = Pattern.compile("^(.+?)\\s+x([\\d,]+)$");

	/** One reward line: the symbol Hypixel writes in front (a gemstone's), the name and how many. */
	record Reward(String glyph, String name, long count) {
	}

	/** One item on the card. */
	private static final class Item {
		final String name, id;
		long count;

		Item(String name) {
			this.name = name;
			this.id = Icons.idOf(name);
		}
	}

	private static final Map<String, Item> ITEMS = new LinkedHashMap<>();
	private static long gemstone, activeMs, lastAt, tickAt;
	private static int chests;
	/** The reward lines of the chest being read (null: none). */
	private static List<String> collecting;
	private static long collectAt;
	private static double chestBuff;
	private static boolean chestDouble;
	private static Object eventWorld;
	private static long doubleUntil, doubleEnded;
	private static final PowderBalance BALANCE = new PowderBalance();
	private static final Stat[] POWDERS = {Stat.GEMSTONE, Stat.MITHRIL, Stat.GLACITE};
	private static String balanceProfile = "";
	private static Widget card;
	private static long builtAt;

	/** The chat line's chests: their rewards added up, by name, in the order they came. */
	private static final Map<String, Reward> GROUP = new LinkedHashMap<>();
	private static int groupChests;
	private static long groupAt;
	private static boolean merged;

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) onChat(message.getString());
		});
		ClientTickEvents.END_CLIENT_TICK.register(PowderLoot::tick);
	}

	// ------------------------------------------------------------------------------------------------ reading --

	/** "⸕ Rough Amber Gemstone x64" → ⸕, Rough Amber Gemstone, 64; null for a line that is no reward. */
	static Reward parse(String line) {
		String s = dev.skyglass.util.Rx.noCodes(line).strip();
		PowderReward.Credit powder = PowderReward.parse(s);
		if (powder != null) {
			String name = Character.toUpperCase(powder.name().charAt(0)) + powder.name().substring(1).replace(" powder", " Powder");
			return new Reward("", name, powder.amount());
		}
		if (s.isEmpty() || s.indexOf('!') >= 0 || s.equalsIgnoreCase("REWARDS")) return null; // "SERENDIPITOUS! ..." is no reward
		int i = 0;
		while (i < s.length() && (s.charAt(i) <= ' ' || s.charAt(i) > 0x7F)) i++; // the symbol in front is no part of the name
		String glyph = s.substring(0, i).strip();
		String name = s.substring(i).strip();
		if (name.isEmpty()) return null;
		long n = 1;
		Matcher m = AMOUNT.matcher(name);
		if (m.matches()) {
			name = m.group(1).strip();
			try {
				n = Long.parseLong(m.group(2).replace(",", ""));
			} catch (NumberFormatException e) {
				n = 1;
			}
		}
		return new Reward(glyph, name, n);
	}

	/** 0 a real drop, 1 a rough or flawed gemstone, 2 essence, 3 powder - also the order in the chat line. */
	static int kind(String name) {
		String n = name.toLowerCase(Locale.ROOT);
		if (n.endsWith(" powder")) return 3;
		if (n.endsWith(" essence")) return 2;
		if (n.endsWith(" gemstone") && (n.startsWith("rough ") || n.startsWith("flawed "))) return 1;
		return 0;
	}

	/** Every chat message (a block may come as one message with line breaks): the rewards of a lockpicked chest are collected. */
	static void onChat(String text) {
		if (text.indexOf('\n') < 0) {
			onLine(text);
			return;
		}
		for (String l : text.split("\n")) onLine(l);
	}

	private static void onLine(String raw) {
		if (collecting == null && BoardReader.island() != Island.HOLLOWS) return; // chests are a thing of the Crystal Hollows
		String p = dev.skyglass.util.Rx.noCodes(raw).strip();
		Minecraft mc = Minecraft.getInstance();
		checkWorld(mc);
		if (PowderReward.mentionsDouble(p)) {
			String upper = p.toUpperCase(Locale.ROOT);
			long now = System.currentTimeMillis();
			if (upper.endsWith("STARTED!")) { doubleUntil = now + 900_000; doubleEnded = 0; }
			else if (upper.endsWith("ENDED!")) { doubleUntil = 0; doubleEnded = now; }
		}
		if (p.contains("CHEST LOCKPICKED")) {
			if (collecting != null) finish();
			collecting = new ArrayList<>();
			collectAt = System.currentTimeMillis();
			chestDouble = doubled(mc, collectAt);
			chestBuff = dev.skyglass.board.BoardTracker.powderBuff();
			if (BoardReader.island() == Island.HOLLOWS) BALANCE.open(collectAt);
			lastAt = collectAt;
			return;
		}
		if (collecting == null) {
			if (p.equals("You uncovered a treasure chest!")) lastAt = System.currentTimeMillis(); // you are mining: the clock runs
			return;
		}
		if (dev.skyglass.chat.ChatPipeline.isSeparator(p)) finish();
		else if (!p.isEmpty() && !p.equalsIgnoreCase("REWARDS")) collecting.add(p);
	}

	private static void finish() {
		List<String> lines = collecting;
		collecting = null;
		if (lines == null) return;
		PowderChests.opened++;
		boolean any = false;
		Map<Stat, Long> credits = new EnumMap<>(Stat.class);
		for (String l : lines) {
			PowderReward.Credit powder = PowderReward.parse(l);
			if (powder != null) {
				long gain = powder.credited(chestBuff, chestDouble);
				PowderChests.onReward(powder.name(), gain);
				Stat stat = Stat.byLabel(powder.name());
				if (stat != null && gain > 0) credits.merge(stat, gain, Long::sum);
				if (powder.name().equals("gemstone powder")) gemstone += gain;
				any = true;
				continue;
			}
			Reward r = parse(l);
			if (r == null) continue;
			any = true;
			if (kind(r.name()) != 3) ITEMS.computeIfAbsent(r.name(), Item::new).count += r.count();
		}
		if (BoardReader.island() == Island.HOLLOWS) BALANCE.close(credits, System.currentTimeMillis());
		if (!any) return;
		chests++;
		lastAt = System.currentTimeMillis();
		card = null; // built again with this chest
	}

	private static int sampleTick;

	private static void tick(Minecraft mc) {
		checkWorld(mc);
		long now = System.currentTimeMillis();
		// four times a second is plenty: a balance settles over 850 ms
		if (++sampleTick % 5 == 0 && BoardReader.island() == Island.HOLLOWS && !BoardReader.isDemo()) sampleBalances(now);
		if (collecting != null && now - collectAt > 1500) finish(); // the closing line never came
		BALANCE.update(now);
		if (tickAt > 0 && lastAt > 0 && now - lastAt < ACTIVE_MS && dev.skyglass.board.BoardReader.island() == dev.skyglass.board.Island.HOLLOWS)
			activeMs += Math.min(1000, now - tickAt);
		tickAt = now;
	}

	/** /skyglass profit reset. */
	public static void reset() {
		collecting = null;
		BALANCE.reset();
		ITEMS.clear();
		gemstone = 0;
		chests = 0;
		activeMs = 0;
		lastAt = 0;
		card = null;
	}

	public static void observeBuff(List<String> lore) {
		dev.skyglass.board.BoardTracker.powderBuff(PowderReward.hotmPercent(lore));
	}

	private static void checkWorld(Minecraft mc) {
		if (eventWorld == mc.level) return;
		if (collecting != null) finish();
		eventWorld = mc.level;
		BALANCE.reset();
		doubleUntil = doubleEnded = 0;
	}

	private static void sampleBalances(long now) {
		String profile = dev.skyglass.board.BoardTracker.profileName();
		if (!profile.equals(balanceProfile)) {
			BALANCE.reset();
			balanceProfile = profile;
		}
		var sidebar = BoardReader.state();
		var tab = BoardReader.tab();
		var rows = tab == null ? Map.<String, String>of() : tab.pairs("powders");
		for (Stat stat : POWDERS) {
			Long full = null;
			for (var row : rows.entrySet()) {
				if (Stat.byLabel(row.getKey()) == stat) full = PowderBalance.parseExact(row.getValue());
			}
			if (full != null) {
				BALANCE.sample(stat, new PowderBalance.Reading(full, true), now);
			} else if (sidebar != null && sidebar.stats.containsKey(stat)) {
				full = PowderBalance.parseExact(sidebar.stats.get(stat).value());
				if (full != null) BALANCE.sample(stat, new PowderBalance.Reading(full, false), now);
			}
		}
	}

	private static boolean doubled(Minecraft mc, long now) {
		if (now < doubleUntil) return true;
		if (now - doubleEnded < 2000) return false;
		if (!(mc.gui.hud.getBossOverlay() instanceof dev.skyglass.gui.BossBars.Access access)) return false;
		for (var event : access.skyglass$events()) {
			String title = event.getName().getString();
			if (PowderReward.mentionsDouble(title) && title.toUpperCase(Locale.ROOT).contains("RUNNING")) return true;
		}
		return false;
	}

	// ------------------------------------------------------------------------------------------------ colours --

	/** A reward's own colour, or -1: then its rarity's. */
	static int color(String name) {
		String n = name.toLowerCase(Locale.ROOT);
		switch (n) {
			case "gemstone powder" -> {
				return PINK;
			}
			case "mithril powder" -> {
				return 0x00AA00;
			}
			case "glacite powder" -> {
				return 0x55FFFF;
			}
			case "gold essence" -> {
				return 0xFFAA00;
			}
			case "diamond essence" -> {
				return 0x55FFFF;
			}
			case "sludge juice" -> {
				return 0x55FF55;
			}
			default -> {
			}
		}
		if (n.endsWith("goblin egg")) {
			if (n.startsWith("red ")) return 0xFF5555;
			if (n.startsWith("yellow ")) return 0xFFFF55;
			if (n.startsWith("blue ")) return 0x5B8CFF;
			if (n.startsWith("green ")) return 0x55FF55;
			return 0xF2E8D5; // the plain one: egg white
		}
		if (PRECURSOR.contains(n)) return 0x5555FF;
		if (n.endsWith(" gemstone")) for (int i = 0; i < GEMS.length; i++) if (n.contains(GEMS[i])) return GEM_COLORS[i];
		return -1;
	}

	private static int colorOf(String name, String id) {
		int c = color(name);
		if (c >= 0) return c;
		return switch (Icons.tier(id)) {
			case "UNCOMMON" -> 0x55FF55;
			case "RARE" -> 0x5555FF;
			case "EPIC" -> 0xAA00AA;
			case "LEGENDARY" -> 0xFFAA00;
			case "MYTHIC" -> 0xFF55FF;
			case "DIVINE" -> 0x55FFFF;
			case "SPECIAL", "VERY_SPECIAL" -> 0xFF5555;
			default -> 0xFFFFFF;
		};
	}

	/** The name for the chat: in its colour, a precursor part blue and grey letter by letter. */
	private static MutableComponent name(Reward r) {
		int c = colorOf(r.name(), Icons.idOf(r.name()));
		MutableComponent out = Component.empty();
		if (!r.glyph().isEmpty()) out.append(Component.literal(r.glyph() + " ").withColor(c));
		if (!PRECURSOR.contains(r.name().toLowerCase(Locale.ROOT))) return out.append(Component.literal(r.name()).withColor(c));
		boolean blue = true;
		for (int i = 0; i < r.name().length(); i++) {
			char ch = r.name().charAt(i);
			if (ch == ' ') {
				out.append(Component.literal(" "));
				continue;
			}
			out.append(Component.literal(String.valueOf(ch)).withColor(blue ? 0x5555FF : 0xAAAAAA));
			blue = !blue;
		}
		return out;
	}

	/** The same for the card: the name with colour codes when a precursor part's letters take turns. */
	private static String label(Item it) {
		if (!PRECURSOR.contains(it.name.toLowerCase(Locale.ROOT))) return it.name;
		StringBuilder b = new StringBuilder();
		boolean blue = true;
		for (int i = 0; i < it.name.length(); i++) {
			char ch = it.name.charAt(i);
			if (ch == ' ') {
				b.append(' ');
				continue;
			}
			b.append(blue ? "§9" : "§7").append(ch);
			blue = !blue;
		}
		return b.toString();
	}

	// ------------------------------------------------------------------------------------------------ chat --

	/**
	 * The chat line of a lockpicked chest (the compact chat block). A chest without a real drop joins the last powder chest line while that
	 * is still in the chat ({@code joinable}) and not older than five minutes: the amounts add up, "(2x)" counts the chests. A chest with a
	 * drop starts a line of its own.
	 */
	public static Component chatLine(List<String> lines, boolean joinable) {
		List<Reward> rewards = new ArrayList<>();
		boolean drop = false;
		for (String l : lines) {
			Reward r = parse(l);
			if (r == null) continue;
			rewards.add(r);
			if (kind(r.name()) == 0) drop = true;
		}
		long now = System.currentTimeMillis();
		merged = !drop && joinable && groupChests > 0 && now - groupAt < 300_000;
		if (!merged) {
			GROUP.clear();
			groupChests = 0;
		}
		for (Reward r : rewards) GROUP.merge(r.name(), r, (a, b) -> new Reward(a.glyph().isEmpty() ? b.glyph() : a.glyph(), a.name(), a.count() + b.count()));
		groupChests++;
		groupAt = now;
		List<Reward> all = new ArrayList<>(GROUP.values());
		all.sort(Comparator.comparingInt(r -> kind(r.name()))); // drops first, then gemstones, essence, powder (a stable sort: in the order they came)
		MutableComponent out = Component.empty()
				.append(Component.literal("◆ ").withStyle(ChatFormatting.LIGHT_PURPLE))
				.append(Component.literal("Powder chest").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD))
				.append(Component.literal("  "));
		for (int i = 0; i < all.size(); i++) {
			Reward r = all.get(i);
			if (i > 0) out.append(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY));
			out.append(name(r));
			if (r.count() > 1) out.append(Component.literal(" x" + String.format(Locale.ROOT, "%,d", r.count())).withStyle(ChatFormatting.DARK_GRAY));
		}
		if (groupChests > 1) out.append(Component.literal(" (" + groupChests + "x)").withStyle(ChatFormatting.GRAY));
		return out;
	}

	/** Whether the last {@link #chatLine} joined the line before it (asked once): that line goes, the new one stands for both. */
	public static boolean takeMerged() {
		boolean m = merged;
		merged = false;
		return m;
	}

	// ------------------------------------------------------------------------------------------------ card --

	/** The card shows in the Crystal Hollows while chests are being opened (and while the inventory is open). */
	public static boolean active() {
		if (chests == 0 || !GlassConfig.get().powderCard) return false;
		if (dev.skyglass.board.BoardReader.island() != dev.skyglass.board.Island.HOLLOWS) return false;
		return System.currentTimeMillis() - lastAt < 180_000 || Minecraft.getInstance().gui.screen() instanceof InventoryScreen;
	}

	/** The powder chests as a money making method: its card stands in {@link dev.skyglass.mmm.MoneyHud} (4.17). */
	public static final dev.skyglass.mmm.Method METHOD = new dev.skyglass.mmm.Method() {
		@Override public String key() {
			return "powder";
		}

		@Override public boolean active(long now) {
			return PowderLoot.active();
		}

		@Override public long activityAt() {
			return lastAt;
		}

		@Override public Widget card(long now, Font font) {
			if (card == null || now - builtAt >= 1000) { // once a second (the clock, the prices), at once after a chest
				builtAt = now;
				card = build(font, now);
			}
			return card;
		}

		@Override public int[] spot(GuiGraphicsExtractor g) {
			int y = Math.round(g.guiHeight() * 0.62f);
			if (card != null && y + card.height() > g.guiHeight() - 4) y = g.guiHeight() - 4 - card.height();
			return new int[] {6, y};
		}
	};

	private static Widget build(Font font, long now) {
		GlassConfig cfg = GlassConfig.get();
		Widget w = Widget.of("powder", dev.skyglass.ui.Symbols.GEM, PINK, "Powder", 170).trailing(chests + (chests == 1 ? " chest" : " chests"));
		double hours = Math.max(activeMs, 60_000) / 3_600_000.0; // the first minute counts as a whole one: no wild number at the start
		w.hero(Prices.fmt(gemstone / hours), "powder/h").heroColor(0xFF000000 | PINK);
		long sec = activeMs / 1000;
		String time = (sec >= 3600 ? sec / 3600 + "h " : "") + (sec / 60 % 60) + "m" + (now - lastAt > ACTIVE_MS ? " · paused" : "");
		w.caption(String.format(Locale.ROOT, "%,d", gemstone) + " in total · " + time);
		if (BALANCE.result().isEmpty()) w.row("Balance check", BALANCE.pending() ? "Waiting…" : "No exact comparison");
		else for (Stat stat : POWDERS) {
			var check = BALANCE.result().get(stat);
			if (check == null) continue;
			String observed = String.format(Locale.ROOT, "%+,d", check.observed());
			String details = check.matches() ? "Matches chest chat" : String.format(Locale.ROOT, "Chest chat %+,d", check.estimated());
			w.row(stat.shown + " balance", observed, details);
		}
		List<Object[]> valued = new ArrayList<>(); // each price looked up once, not in every comparison
		for (Item it : ITEMS.values()) valued.add(new Object[] {it, it.id == null ? 0.0 : dev.skyglass.track.Tracker.price(it.id) * it.count});
		valued.sort((a, b) -> Double.compare((Double) b[1], (Double) a[1]));
		int shown = Math.min(Math.max(1, cfg.profitItems), valued.size());
		if (valued.size() == shown + 1) shown++; // one left over: that one instead of "+ 1 others"
		for (int i = 0; i < shown; i++) {
			Item it = (Item) valued.get(i)[0];
			double v = (Double) valued.get(i)[1];
			int c = 0xFF000000 | dev.skyglass.gui.Glass.lighten(colorOf(it.name, it.id), 0.2f);
			w.row(Icons.of(it.id), label(it), c, v >= 1 ? Prices.fmt(v) : "-", String.format(Locale.ROOT, "%,d×", it.count));
		}
		if (valued.size() > shown) { // the rest: one grey line at the very bottom, whatever they are worth together
			double rest = 0;
			for (int i = shown; i < valued.size(); i++) rest += (Double) valued.get(i)[1];
			w.row(null, "+ " + (valued.size() - shown) + " others", Ui.SECONDARY, rest >= 1 ? Prices.fmt(rest) : "", "", Ui.SECONDARY);
		}
		return w.layout(font);
	}
}
