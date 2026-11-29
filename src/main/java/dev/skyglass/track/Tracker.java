package dev.skyglass.track;

import dev.skyglass.board.BoardTracker;
import dev.skyglass.board.SlayerCalc;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.mining.PowderChests;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;

/**
 * What you gain while you play, in two glass cards (both can be moved in the HUD editor):
 * <ul>
 * <li><b>Item pickup log</b> - what just went into or out of your inventory and your sacks ("+64 Enchanted Diamond  +82k"), each line for a
 * few seconds. Read from the inventory itself (not while a chest menu is open, so moving items is not counted) and from the hover text of
 * SkyBlock's "[Sacks] +123 items" message.</li>
 * <li><b>Profit tracker</b> - everything gained this session with its value (Bazaar instant sell, else lowest BIN, else NPC price): the most
 * valuable items, the total, coins per hour, how long you have been at it; slayer quest costs are taken off, powder chests and their powder
 * are listed while there are any. Every scenario (slayer, fishing, powder mining, Garden, each island ...) has its own session. The clock stops after two minutes without a gain. {@code /skyglass profit reset} starts over.</li>
 * </ul>
 * The "[Sacks]" chat line also gets the value of what it added.
 */
public final class Tracker {
	private Tracker() {
	}

	/** One line of the pickup log. */
	private static final class Recent {
		final String key;
		final String name;
		long delta;
		long at;

		Recent(String key, String name) {
			this.key = key;
			this.name = name;
		}
	}

	/** One item of the session. */
	private static final class Entry {
		final String id;
		String name;
		long count;
		long changedAt;

		Entry(String id, String name) {
			this.id = id;
			this.name = name;
		}
	}

	private static final Map<String, Recent> RECENT = new LinkedHashMap<>();
	/** One session per scenario (see {@link #scenario}): slayer, powder mining, fishing, the Garden ... do not mix. */
	private static final class Session {
		final Map<String, Entry> items = new HashMap<>();
		long activeMs;
		long lastGainAt;
	}

	private static final Map<String, Session> SESSIONS = new HashMap<>();
	private static int chestsSeen;
	private static long chestAt;
	private static long fishingAt;

	/** The same per scenario, over all sessions (kept in config/skyglass/tracker.json). */
	private static final Map<String, Session> TOTALS = new HashMap<>();
	private static java.nio.file.Path file;
	private static long savedAt;
	private static boolean dirty;
	private static long hookWetSince;

	private static Session cur() {
		return SESSIONS.computeIfAbsent(scenario(), k -> new Session());
	}

	private static Session total() {
		return TOTALS.computeIfAbsent(scenario(), k -> new Session());
	}

	/** What is written to tracker.json for one scenario. */
	private static final class Saved {
		Map<String, Long> counts = new HashMap<>();
		Map<String, String> names = new HashMap<>();
		long activeMs;
	}

	private static void load() {
		if (file == null || !java.nio.file.Files.exists(file)) return;
		try (java.io.Reader r = java.nio.file.Files.newBufferedReader(file, java.nio.charset.StandardCharsets.UTF_8)) {
			Map<String, Saved> m = new com.google.gson.Gson().fromJson(r, new com.google.gson.reflect.TypeToken<Map<String, Saved>>() { }.getType());
			if (m == null) return;
			for (Map.Entry<String, Saved> e : m.entrySet()) {
				Session ses = new Session();
				ses.activeMs = e.getValue().activeMs;
				for (Map.Entry<String, Long> c : e.getValue().counts.entrySet()) {
					String key = c.getKey(), name = e.getValue().names.getOrDefault(key, key);
					if (!key.isEmpty() && !Character.isLetterOrDigit(key.charAt(0))) { // saved before 1.56.10 from a name that began with a glyph
						name = dev.skyglass.data.Icons.clean(name);
						String id = dev.skyglass.data.Icons.idOf(name);
						key = id != null ? id : name.toUpperCase(Locale.ROOT).replace(' ', '_');
						dirty = true;
					}
					String shown = name;
					ses.items.computeIfAbsent(key, k -> new Entry(k, shown)).count += c.getValue();
				}
				TOTALS.put(e.getKey(), ses);
			}
		} catch (Exception e) {
			dev.skyglass.SkyGlass.LOGGER.warn("Could not read tracker.json: {}", e.toString());
		}
	}

	private static void save() {
		if (file == null || !dirty) return;
		dirty = false;
		Map<String, Saved> m = new HashMap<>();
		for (Map.Entry<String, Session> e : TOTALS.entrySet()) {
			Saved sv = new Saved();
			sv.activeMs = e.getValue().activeMs;
			for (Entry en : e.getValue().items.values()) {
				if (en.count == 0) continue;
				sv.counts.put(en.id, en.count);
				sv.names.put(en.id, en.name);
			}
			m.put(e.getKey(), sv);
		}
		try (java.io.Writer w = java.nio.file.Files.newBufferedWriter(file, java.nio.charset.StandardCharsets.UTF_8)) {
			new com.google.gson.Gson().toJson(m, w);
		} catch (Exception e) {
			dev.skyglass.SkyGlass.LOGGER.warn("Could not save tracker.json: {}", e.toString());
		}
	}

	/** /skyglass profit reset all: the all-time numbers too. */
	public static void resetAll() {
		reset();
		TOTALS.clear();
		dirty = true;
		save();
	}

	/**
	 * What you are doing right now, each with its own tracker: "Slayer" while a slayer quest runs, "Fishing" while your bobber really lay in
	 * water or lava for a few seconds in the last two minutes (a rod thrown to click something is not fishing), "Powder mining" in the Crystal Hollows while you opened a powder chest in the last five, "Glacite Tunnels" /
	 * "Mineshaft" / "Dwarven Mines" / "Crystal Hollows", "Garden", "Dungeon", "Kuudra" - else the island you are on.
	 */
	public static String scenario() {
		long now = System.currentTimeMillis();
		Minecraft mc = Minecraft.getInstance();
		// fishing: the bobber has been out for a few seconds (in water, in lava, wherever), or something was just caught
		boolean out = mc.player != null && mc.player.fishing != null;
		if (!out) {
			if (hookWetSince != 0 && now - hookWetSince > 1500) fishEventAt = now; // reeled in: what comes now was caught
			hookWetSince = 0;
		} else if (hookWetSince == 0) hookWetSince = now;
		else if (now - hookWetSince > 3000) fishingAt = now;
		if (now - fishEventAt < 20_000) fishingAt = Math.max(fishingAt, fishEventAt);
		// on the Crimson Isle a rod in the hand means fishing (in the mines a rod is also used to claim commissions, so not there)
		if (mc.player != null && dev.skyglass.board.BoardReader.island() == dev.skyglass.board.Island.CRIMSON
				&& mc.player.getMainHandItem().getItem() instanceof net.minecraft.world.item.FishingRodItem) fishingAt = now;
		if (PowderChests.opened != chestsSeen) {
			chestsSeen = PowderChests.opened;
			if (chestsSeen > 0) chestAt = now;
		}
		dev.skyglass.board.Island is = dev.skyglass.board.BoardReader.island();
		if (BoardTracker.slayer.active()) return "Slayer";
		if (now - fishingAt < 120_000) return "Fishing";
		switch (is) {
			case HOLLOWS -> {
				return now - chestAt < 300_000 ? "Powder mining" : "Crystal Hollows";
			}
			case DWARVEN -> {
				dev.skyglass.board.BoardState st = dev.skyglass.board.BoardReader.state();
				String loc = st == null || st.location == null ? "" : st.location.toLowerCase(Locale.ROOT);
				return loc.contains("glacite") || loc.contains("tunnel") || loc.contains("base camp") ? "Glacite Tunnels" : "Dwarven Mines";
			}
			case CATACOMBS -> {
				return "Dungeon";
			}
			default -> {
				return is.display.isEmpty() ? "Session" : is.display;
			}
		}
	}
	private static final java.util.regex.Pattern MINING = java.util.regex.Pattern.compile(
			"mithril|titanium|glacite|umber|tungsten|gemstone|_gem$|(rough|flawed|fine|flawless|perfect) |ruby|amber|amethyst|jade|sapphire|topaz|jasper|opal|onyx|aquamarine|citrine|peridot"
					+ "|hard.?stone|cobblestone|stone|ore$| ore|coal|iron|gold|diamond|emerald|lapis|redstone|quartz|obsidian|glowstone|gravel|sand|flint|ice|snow"
					+ "|powder|sludge|treasurite|oil.?barrel|goblin|starfall|bob.?omb|biofuel|volta|fossil|scrap|suspicious|plasma|refined|bejeweled|drill|pickonimbus|prehistoric"
					+ "|control.?switch|electron.?transmitter|ftx|robotron|superlite|synthetic.?heart|yoggie|wishing.?compass|ascension.?rope|jungle.?heart|worm.?membrane|magma.?core|dwarven|shattered|frozen|corpse|key$| key|tunnel",
			java.util.regex.Pattern.CASE_INSENSITIVE);

	/**
	 * Whether an item belongs to what you are doing. While you mine, only things mining gives count - a bait you moved, a rod you swapped
	 * or whatever else changes in the inventory is not mining profit. Other scenarios take everything.
	 */
	/** A catch, or a fished creature around you: for a moment after it what enters the inventory counts as fishing profit. */
	public static void fishEvent() {
		fishEventAt = System.currentTimeMillis();
	}

	private static long fishEventAt;

	static boolean fits(String scenario, String key, String name) {
		// bait is never profit, wherever you are: it is something you carry and use up
		if (((key == null ? "" : key) + " " + (name == null ? "" : name)).toLowerCase(Locale.ROOT).contains("bait")) return false;
		if (scenario.equals("Fishing")) {
			// only what the rod brought: no bait (you had that already), nothing that turns up without a catch or a fished creature
			String n = ((key == null ? "" : key) + " " + (name == null ? "" : name)).toLowerCase(Locale.ROOT);
			return !n.contains("bait");
		}
		boolean mining = scenario.equals("Powder mining") || scenario.equals("Crystal Hollows") || scenario.equals("Glacite Tunnels") || scenario.equals("Dwarven Mines")
				|| scenario.toLowerCase(Locale.ROOT).contains("mineshaft");
		if (!mining) return true;
		// the mining world's materials by the item data (all forge recipes down to their raw materials: Divan fragments, Corleonite, ...), else by the name
		return dev.skyglass.planner.ForgeData.mining(key) || (key != null && MINING.matcher(key).find()) || (name != null && MINING.matcher(name).find());
	}

	private static Map<String, long[]> lastInv; // key -> {count}
	private static Map<String, String> lastNames = new HashMap<>();
	public static final Map<String, net.minecraft.world.item.ItemStack> ICONS = new HashMap<>();
	private static int ticks;
	private static long settleUntil;
	private static Object lastLevel;
	private static long lastTickAt;
	private static final long AFK_MS = 120_000;
	private static final Pattern SACK_LINE = Pattern.compile("^\\s*([+-][\\d,]+) (.+) \\((.+)\\)\\s*$");
	private static final Pattern SACK_MSG = Pattern.compile("^\\[Sacks] ");

	public static void init() {
		file = GlassConfig.dir().resolve("tracker.json");
		load();
		ClientTickEvents.END_CLIENT_TICK.register(Tracker::tick);
		ClientReceiveMessageEvents.MODIFY_GAME.register((msg, overlay) -> {
			if (overlay) return msg;
			try {
				var out = onSacks(msg);
				if (out != msg && dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.chat("Tracker.modify", msg.getString());
				return out;
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("track.Tracker:261", e);
				return msg;
			}
		});
	}

	public static void reset() {
		SESSIONS.clear();
		RECENT.clear();
		forgetOwned();
		PowderChests.resetCounters();
		dev.skyglass.mining.PowderLoot.reset(); // 1.59.35: the powder card
		dev.skyglass.mining.CorpseProfit.reset(); // the keys and, since 1.57.1, the corpses by kind
		dev.skyglass.garden.PestProfit.reset();
	}

	// ------------------------------------------------------------------------------------------------ input --

	private static final Map<String, long[]> PEAK = new HashMap<>(); // key -> {most held, when}
	/**
	 * Uuids of the items that are yours (seen on you or in your own storage menus) and of the ones that came back: never loot. 1.56.29:
	 * only from your own menus (not the Auction House or a trade), at most {@link #OWNED_MAX}, forgotten on a new world and by a reset.
	 */
	private static final java.util.Set<String> OWNED = new java.util.HashSet<>(), RETURNED = new java.util.HashSet<>();
	private static final int OWNED_MAX = 4096;
	private static java.util.Set<String> lastUuids = new java.util.HashSet<>();
	/** The menu last asked whether it is one of your own storage menus (wardrobe, storage, backpacks, ender chest, equipment). */
	private static java.lang.ref.WeakReference<net.minecraft.client.gui.screens.Screen> ownMenuFor = new java.lang.ref.WeakReference<>(null);
	private static boolean ownMenu;

	/** Forgets which items are yours; the next look at the inventory is the new start (nothing in it counts as a gain then). */
	private static void forgetOwned() {
		OWNED.clear();
		RETURNED.clear();
		lastUuids = new java.util.HashSet<>();
		lastInv = null;
	}

	private static void tick(Minecraft mc) {
		long now = System.currentTimeMillis();
		Session ses = cur();
		if (ses.lastGainAt > 0 && now - ses.lastGainAt < AFK_MS && lastTickAt > 0) {
			long add = Math.min(1000, now - lastTickAt);
			ses.activeMs += add;
			total().activeMs += add;
		}
		if (now - savedAt > 60_000) {
			savedAt = now;
			save();
		}
		lastTickAt = now;
		GlassConfig cfg = GlassConfig.get();
		if (mc.player == null || mc.level == null || !(cfg.pickupLog || cfg.profitTracker)) {
			lastInv = null;
			return;
		}
		if (mc.level != lastLevel) { // a new world: the inventory arrives piece by piece, nothing of that is a pickup
			lastLevel = mc.level;
			lastInv = null;
			settleUntil = now + 4000;
		}
		if (ticks++ % 4 != 0) return;
		boolean menu = mc.gui.screen() instanceof AbstractContainerScreen<?> && !(mc.gui.screen() instanceof InventoryScreen);
		if (menu) { // moving items in a menu is no pickup; compare again once it is closed
			lastInv = null;
			settleUntil = Math.max(settleUntil, now + 300);
			// everything with its own id in this menu (wardrobe, storage, backpacks, the ender chest) is yours: it is no loot later
			for (net.minecraft.world.inventory.Slot sl : ((AbstractContainerScreen<?>) mc.gui.screen()).getMenu().slots) {
				if (!sl.hasItem()) continue;
				net.minecraft.nbt.CompoundTag t = SbKey.data(sl.getItem());
				String u = t == null ? "" : t.getStringOr("uuid", "");
				if (!u.isEmpty()) OWNED.add(u);
			}
			return;
		}
		Map<String, long[]> inv = new HashMap<>();
		Map<String, String> names = new HashMap<>();
		java.util.Set<String> nowUuids = new java.util.HashSet<>();
		// What you wear or hold in the other hand is never loot (nothing drops into those slots), and it stays yours: a piece taken off
		// later is not a gain either. Only the 36 inventory slots are counted.
		for (net.minecraft.world.entity.EquipmentSlot slot : new net.minecraft.world.entity.EquipmentSlot[] {net.minecraft.world.entity.EquipmentSlot.HEAD,
				net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET,
				net.minecraft.world.entity.EquipmentSlot.OFFHAND}) {
			net.minecraft.nbt.CompoundTag t = SbKey.data(mc.player.getItemBySlot(slot));
			String u = t == null ? "" : t.getStringOr("uuid", "");
			if (!u.isEmpty()) OWNED.add(u);
		}
		for (int i = 0; i < 36; i++) {
			ItemStack s = mc.player.getInventory().getItem(i);
			if (s.isEmpty()) continue;
			// a piece with its own id that you were seen with before is yours, however it comes back (wardrobe, storage, armour, a trade back)
			net.minecraft.nbt.CompoundTag own = SbKey.data(s);
			String uuid = own == null ? "" : own.getStringOr("uuid", "");
			if (!uuid.isEmpty()) {
				if (RETURNED.contains(uuid)) continue;
				boolean fresh = OWNED.add(uuid);
				if (!fresh && lastInv != null && !lastUuids.contains(uuid)) {
					RETURNED.add(uuid);
					continue;
				}
				nowUuids.add(uuid);
			}
			String id = SbKey.idOf(s);
			if (id.isEmpty() || id.equals("SKYBLOCK_MENU")) continue;
			SbKey k = SbKey.of(s);
			String key = k != null && k.auction() != null ? k.auction() : id;
			inv.computeIfAbsent(key, x -> new long[1])[0] += s.getCount();
			names.putIfAbsent(key, s.getHoverName().getString());
			ICONS.putIfAbsent(key, s.copyWithCount(1)); // what the item looks like, for the profit card
		}
		ItemStack carried = mc.player.containerMenu.getCarried();
		if (now >= settleUntil && lastInv != null && carried.isEmpty()) {
			List<Object[]> deltas = new ArrayList<>(); // key, name, delta
			for (Map.Entry<String, long[]> e : inv.entrySet()) {
				long before = lastInv.containsKey(e.getKey()) ? lastInv.get(e.getKey())[0] : 0;
				if (e.getValue()[0] != before) deltas.add(new Object[] {e.getKey(), names.get(e.getKey()), e.getValue()[0] - before});
			}
			for (Map.Entry<String, long[]> e : lastInv.entrySet()) {
				if (!inv.containsKey(e.getKey())) deltas.add(new Object[] {e.getKey(), lastNames.getOrDefault(e.getKey(), e.getKey()), -e.getValue()[0]});
			}
			// Something leaving the inventory is no loss by itself (dropped, used, put away, moved to a sack or a bag). It only counts
			// when something else came in at the same moment and is worth about as much - a compactor or a craft turning items into others.
			double gain = 0, loss = 0;
			for (Object[] d : deltas) {
				double v = price((String) d[0]) * (Long) d[2];
				if (v > 0) gain += v;
				else loss -= v;
			}
			boolean conversion = gain > 0 && loss > 0 && loss >= gain * 0.4 && loss <= gain * 2.5;
			// An item that only comes back (it vanished for a moment, was worn, put away and taken out again) is no gain: a gain counts only
			// above the most you held of it in the last five minutes.
			for (Object[] d : deltas) {
				String key = (String) d[0];
				long held = inv.containsKey(key) ? inv.get(key)[0] : 0;
				long[] peak = PEAK.get(key);
				long d2 = (Long) d[2];
				if (d2 > 0 && peak != null && now - peak[1] < 300_000) {
					long before = held - d2;
					d2 = Math.max(0, held - Math.max(before, peak[0]));
				}
				if (d2 != 0 || (Long) d[2] < 0) change(key, (String) d[1], d2 != 0 ? d2 : (Long) d[2], ((Long) d[2] > 0 && d2 > 0) || (conversion && (Long) d[2] < 0));
			}
		}
		for (Map.Entry<String, long[]> e : inv.entrySet()) {
			long[] pk = PEAK.get(e.getKey());
			if (pk == null || e.getValue()[0] >= pk[0] || now - pk[1] >= 300_000) PEAK.put(e.getKey(), new long[] {e.getValue()[0], now});
			else if (e.getValue()[0] >= pk[0]) pk[1] = now;
		}
		if (carried.isEmpty()) {
			lastInv = inv;
			lastNames = names;
			lastUuids = nowUuids;
		}
	}

	/**
	 * How many of an item came in per hour of active play, over all saved sessions - in the scenario where it came fastest (mining it, not
	 * picking it up by chance). 0 when it was never tracked long enough to tell.
	 */
	public static double perHour(String id) {
		double best = 0;
		for (Session s : TOTALS.values()) {
			Entry e = s.items.get(id);
			if (e == null || e.count <= 0 || s.activeMs < 300_000) continue; // five minutes at least, or it is luck, not a rate
			best = Math.max(best, e.count / (s.activeMs / 3_600_000.0));
		}
		return best;
	}

	/** An item count changed by {@code delta}: always a line in the pickup log; part of the profit only when {@code counts}. */
	public static void change(String key, String name, long delta, boolean counts) {
		if (delta == 0) return;
		long now = System.currentTimeMillis();
		Recent r = RECENT.remove(key);
		if (r == null || now - r.at > GlassConfig.get().pickupLogSeconds * 1000L) r = new Recent(key, name);
		r.delta += delta;
		r.at = now;
		if (r.delta != 0) RECENT.put(key, r);
		dev.skyglass.combat.Ghosts.onItem(key, name, delta); // gemstones while you grind ghosts (1.56.17)
		dev.skyglass.foraging.Foraging.onItem(name, delta); // logs per hour on the Foraging card
		if (!counts || scenario().equals("Dungeon") || !fits(scenario(), key, name)) return;
		if (scenario().equals("Fishing") && (delta < 0 || now - fishEventAt > 15_000)) return; // not from a catch
		Session ses = cur();
		for (Session target : new Session[] {ses, total()}) {
			Entry e = target.items.computeIfAbsent(key, k -> new Entry(k, name));
			e.count = Math.max(0, e.count + delta); // never below nothing: you cannot lose what the tracker never saw you get
			e.changedAt = now;
		}
		dirty = true;
		if (delta > 0) {
			total().lastGainAt = now;
			ses.lastGainAt = now;
			if (lastTickAt == 0) lastTickAt = now;
		}
	}

	/** Coins for one of it: Bazaar instant sell, else lowest BIN, else NPC. 0 when unknown. */
	public static double price(String key) {
		double[] bz = Prices.bazaar(key);
		if (bz != null && bz[1] > 0) return bz[1];
		Double bin = Prices.bin(key);
		if (bin != null && bin > 0) return bin;
		Double npc = Prices.npc(key);
		return npc == null ? 0 : npc;
	}

	/** "[Sacks] +123 items. (Last 5s.)": the items are in the hover text of its parts. */
	private static Component onSacks(Component msg) {
		String plain = msg.getString();
		if (!SACK_MSG.matcher(plain).find()) return msg;
		GlassConfig cfg = GlassConfig.get();
		List<String> lines = new ArrayList<>();
		msg.visit((style, text) -> {
			HoverEvent h = style.getHoverEvent();
			if (h instanceof HoverEvent.ShowText st) {
				for (String l : st.value().getString().split("\n")) if (!lines.contains(l)) lines.add(l);
			}
			return Optional.empty();
		}, Style.EMPTY);
		double value = 0;
		for (String l : lines) {
			Matcher m = SACK_LINE.matcher(l);
			if (!m.matches()) continue;
			long delta = Long.parseLong(m.group(1).replace(",", "").replace("+", ""));
			// without the glyph Hypixel's font puts before a gemstone: with it the item found neither its picture nor its price (1.56.10)
			String name = dev.skyglass.data.Icons.clean(m.group(2));
			// the sacks' own id for it (from a table made once per item list), so the sack, the planners and the tracker know it by one
			// id (1.56.29: the tracker had its own lookup)
			String id = dev.skyglass.data.Sacks.idFor(name);
			dev.skyglass.data.Sacks.change(name, delta);
			boolean log = cfg.pickupLog && cfg.pickupLogSacks;
			if (log || cfg.profitTracker) change(id, name, delta, true);
			else dev.skyglass.foraging.Foraging.onItem(name, delta); // the Foraging card counts its logs whatever the tracker is set to
			value += price(id) * delta;
		}
		if (!cfg.sackPrices || Math.abs(value) < 1) return msg;
		return msg.copy().append(Component.literal(" " + (value > 0 ? "+" : "-") + Prices.fmt(Math.abs(value)) + " coins").withStyle(value > 0 ? ChatFormatting.GOLD : ChatFormatting.RED));
	}

	// -------------------------------------------------------------------------------------------------- draw --

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		GlassConfig cfg = GlassConfig.get();
		if (cfg.pickupLog) pickupLog(g, mc.font, cfg);
		if (cfg.profitTracker) profit(g, mc, cfg);
	}

	private static void pickupLog(GuiGraphicsExtractor g, Font font, GlassConfig cfg) {
		long now = System.currentTimeMillis();
		long life = cfg.pickupLogSeconds * 1000L;
		RECENT.values().removeIf(r -> now - r.at > life);
		if (RECENT.isEmpty()) return;
		List<Recent> list = new ArrayList<>(RECENT.values());
		if (list.size() > 8) list = list.subList(list.size() - 8, list.size());
		// a quiet list in the system look: the item, +N in green (or -N in red), the name, its value in grey; each line fades as it goes
		int w = 0;
		List<String[]> rows = new ArrayList<>();
		for (Recent r : list) {
			double v = price(r.key) * r.delta;
			String a = (r.delta > 0 ? "+" : "-") + String.format(Locale.ROOT, "%,d", Math.abs(r.delta));
			String val = Math.abs(v) >= 1 ? Prices.fmt(Math.abs(v)) : "";
			rows.add(new String[] {a, Glass.ellipsize(font, r.name, 120), val});
			w = Math.max(w, font.width(a) + 4 + font.width(rows.get(rows.size() - 1)[1]) + (val.isEmpty() ? 0 : 10 + font.width(val)));
		}
		w += 16 + 13;
		int h = rows.size() * 11 + 9;
		int x = g.guiWidth() / 2 + 100, y = g.guiHeight() - 28 - h;
		HudLayout.begin(g, "pickup", x, y, w, h);
		try {
			GlassKit.pane(g, x, y, w, h, Math.max(6, Math.min(12, cfg.cornerRadius + 4)));
			for (int i = 0; i < rows.size(); i++) {
				String[] r = rows.get(i);
				Recent rec = list.get(i);
				float fade = Math.min(1f, (life - (now - rec.at)) / 600f);
				int ry = y + 5 + i * 11;
				boolean plus = r[0].startsWith("+");
				net.minecraft.world.item.ItemStack pic = dev.skyglass.data.Icons.of(rec.key);
				if (pic != null) {
					g.pose().pushMatrix();
					g.pose().translate(x + 7, ry - 1);
					g.pose().scale(0.5f, 0.5f);
					g.item(pic, 0, 0);
					g.pose().popMatrix();
				}
				g.text(font, r[0], x + 19, ry, Glass.mulAlpha(0xFF000000 | (plus ? dev.skyglass.ui.Ui.GREEN : dev.skyglass.ui.Ui.RED), fade), false);
				g.text(font, r[1], x + 19 + font.width(r[0]) + 4, ry, Glass.mulAlpha(dev.skyglass.ui.Ui.LABEL, fade), false);
				if (!r[2].isEmpty()) g.text(font, r[2], x + w - 8 - font.width(r[2]), ry, Glass.mulAlpha(dev.skyglass.ui.Ui.SECONDARY, fade), false);
			}
		} finally {
			HudLayout.end(g);
		}
	}

	private static dev.skyglass.ui.Widget profitCard;
	private static long profitAt;
	private static Session profitSes;
	private static String profitScen = "";

	/** The profit card: what this session brought (big), per hour and time under it, then the most valuable items. */
	private static void profit(GuiGraphicsExtractor g, Minecraft mc, GlassConfig cfg) {
		long now = System.currentTimeMillis();
		boolean inv = mc.gui.screen() instanceof InventoryScreen;
		String scen = scenario();
		if (scen.equals("Dungeon")) return; // no profit card in a dungeon: what moves through the inventory there is not profit
		if (dev.skyglass.combat.Ghosts.tracking()) return; // in the Mist the Ghosts card is the tracker: one card, not two over each other
		if (dev.skyglass.mining.PowderLoot.active()) return; // 1.59.35: the same with the powder card while chests are being opened
		boolean all = cfg.trackerAllTime;
		Session live = cur();
		Session ses = all ? total() : live;
		long lastGainAt = live.lastGainAt;
		if (ses.items.isEmpty() || (!inv && (lastGainAt == 0 || now - lastGainAt > 180_000))) return;
		if (profitCard == null || now - profitAt >= 500 || profitSes != ses || !scen.equals(profitScen)) { // twice a second, not every frame
			profitAt = now;
			profitSes = ses;
			profitScen = scen;
			profitCard = buildProfit(mc.font, cfg, ses, scen, all, now, lastGainAt);
		}
		if (profitCard == null) return;
		int y = Math.round(g.guiHeight() * 0.62f);
		if (y + profitCard.height() > g.guiHeight() - 4) y = g.guiHeight() - 4 - profitCard.height();
		profitCard.show(g, mc.font, 6, y);
	}

	private static dev.skyglass.ui.Widget buildProfit(Font font, GlassConfig cfg, Session ses, String scen, boolean all, long now, long lastGainAt) {
		List<Object[]> valued = new ArrayList<>(); // each price looked up once, not in every comparison
		double total = 0;
		for (Entry e : ses.items.values()) {
			if (e.count == 0 || !fits(scen, e.id, e.name)) continue;
			double v = price(e.id) * e.count;
			total += v;
			valued.add(new Object[] {e, v});
		}
		if (valued.isEmpty()) return null;
		valued.sort((a, b) -> Double.compare(Math.abs((Double) b[1]), Math.abs((Double) a[1])));
		long activeMs = ses.activeMs;
		dev.skyglass.ui.Widget w = dev.skyglass.ui.Widget.of("profit", dev.skyglass.ui.Symbols.CHART, dev.skyglass.ui.Ui.GREEN, "Profit", 170)
				.trailing(scen + (all ? " \u00b7 all time" : ""));
		int shown = Math.min(cfg.profitItems, valued.size());
		for (int i = 0; i < shown; i++) {
			Entry e = (Entry) valued.get(i)[0];
			double v = (Double) valued.get(i)[1];
			int color = 0xFF000000 | Integer.parseInt(now - e.changedAt < 4000 ? "6BE68A" : nameColor(e.id), 16);
			w.row(dev.skyglass.data.Icons.of(e.id), e.name, color, Math.abs(v) >= 1 ? Prices.fmt(v) : "-", String.format(Locale.ROOT, "%,d\u00d7", e.count));
		}
		if (valued.size() > shown) w.row(null, "+ " + (valued.size() - shown) + " more", dev.skyglass.ui.Ui.SECONDARY, "", "");
		SlayerCalc.Info si = BoardTracker.slayer.info();
		long slayerCost = all || si == null || !scen.equals("Slayer") ? 0 : si.coinsSpent(); // session numbers only
		if (slayerCost > 0) {
			total -= slayerCost;
			w.row("Slayer quests (" + si.bosses() + ")", "-" + Prices.fmt(slayerCost));
		}
		if (scen.equals("Garden") && BoardTracker.counter("pests") > 0) {
			w.row("Pests killed", String.valueOf(BoardTracker.counter("pests")));
			// 1.58: by kind, what their drops were worth (session numbers; the drops are in the list above already)
			if (!all && cfg.pestProfit && dev.skyglass.garden.PestProfit.any()) dev.skyglass.garden.PestProfit.rows(w);
		}
		if ((scen.contains("Mines") || scen.contains("Hollows") || scen.contains("Tunnels") || scen.equals("Powder mining")) && BoardTracker.counter("commissions") > 0)
			w.row("Commissions", String.valueOf(BoardTracker.counter("commissions")));
		// the corpses of this session by kind (1.57.1, one row each: how many, what their keys cost, what their loot was worth). The loot is
		// in the list above already, so only the keys come off the total (before: one "Corpse keys" row)
		if (!all && (scen.equals("Glacite Tunnels") || scen.toLowerCase(Locale.ROOT).contains("mineshaft")) && dev.skyglass.mining.CorpseProfit.looted() > 0) {
			dev.skyglass.mining.CorpseProfit.rows(w);
			total -= dev.skyglass.mining.CorpseProfit.keysSpent;
		}
		if (!all && scen.equals("Powder mining") && PowderChests.opened > 0) {
			w.row("Powder chests", String.valueOf(PowderChests.opened));
			if (PowderChests.gemstone > 0) w.row("Gemstone powder", "+" + Prices.fmt(PowderChests.gemstone));
			if (PowderChests.mithril > 0) w.row("Mithril powder", "+" + Prices.fmt(PowderChests.mithril));
		}
		double hours = activeMs / 3_600_000.0;
		if (scen.equals("The End")) { // summoning eyes: how many, and how many an hour at this pace
			Entry eye = ses.items.get("SUMMONING_EYE");
			if (eye != null && eye.count > 0) w.row("Summoning Eyes", String.valueOf(eye.count), hours > 0.008 ? String.format(Locale.ROOT, "%.1f/h", eye.count / hours) : "");
		}
		long sec = activeMs / 1000;
		String time = (sec >= 3600 ? sec / 3600 + "h " : "") + (sec / 60 % 60) + "m" + (now - lastGainAt > AFK_MS ? " \u00b7 paused" : "");
		w.hero(Prices.fmt(total), "coins").caption((hours > 0.008 ? Prices.fmt(total / hours) + "/h \u00b7 " : "") + time);
		return w.layout(font);
	}

	/** The colour an item's name is written in: its rarity colour when the item was seen, else by what it is. */
	private static String nameColor(String id) {
		net.minecraft.world.item.ItemStack s = ICONS.get(id);
		if (s != null) {
			int c = dev.skyglass.data.Rarity.colorOf(s);
			if (c >= 0) return String.format("%06X", dev.skyglass.gui.Glass.lighten(c & 0xFFFFFF, 0.25f));
		}
		int tc = switch (dev.skyglass.data.Icons.tier(id)) { // not seen: the rarity the item list gives it
			case "COMMON" -> 0xFFFFFF;
			case "UNCOMMON" -> 0x55FF55;
			case "RARE" -> 0x5555FF;
			case "EPIC" -> 0xAA00AA;
			case "LEGENDARY" -> 0xFFAA00;
			case "MYTHIC" -> 0xFF55FF;
			case "DIVINE" -> 0x55FFFF;
			case "SPECIAL", "VERY_SPECIAL" -> 0xFF5555;
			default -> -1;
		};
		if (tc >= 0) return String.format("%06X", dev.skyglass.gui.Glass.lighten(tc, 0.25f));
		String k = id.toUpperCase(Locale.ROOT);
		if (k.contains("RUBY")) return "FF6B6B";
		if (k.contains("AMBER") || k.contains("UMBER") || k.contains("CITRINE")) return "FFB454";
		if (k.contains("JADE") || k.contains("PERIDOT")) return "6BE68A";
		if (k.contains("SAPPHIRE") || k.contains("AQUAMARINE") || k.contains("GLACITE")) return "76D8FF";
		if (k.contains("AMETHYST") || k.contains("JASPER")) return "E08CFF";
		if (k.contains("TOPAZ") || k.contains("GOLD")) return "FFE066";
		if (k.contains("MITHRIL")) return "7FE9D0";
		if (k.contains("TITANIUM") || k.contains("TUNGSTEN") || k.contains("ONYX")) return "C8D2E0";
		return "E4EAF4";
	}
}
