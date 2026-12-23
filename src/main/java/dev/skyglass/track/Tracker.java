package dev.skyglass.track;

import static dev.skyglass.track.TrackerCard.*;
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
 * What you gain while you play (the cards can be moved in the HUD editor):
 * <ul>
 * <li><b>Item pickup log</b> - what just went into or out of your inventory and your sacks ("+64 Enchanted Diamond  +82k"), each line for a
 * few seconds. Read from the inventory itself (not while a chest menu is open, so moving items is not counted) and from the hover text of
 * SkyBlock's "[Sacks] +123 items" message.</li>
 * <li><b>Profit tracker</b> (2.2, rebuilt) - per island and on it per activity ("Dwarven Mines · Mining", "Hub · Combat", "Garden ·
 * Farming"): what you are doing comes from the skill XP in the action bar (and a slayer quest, the fishing rod, the Garden). Only items
 * that fit that activity count ({@link ProfitRules}, tested with real grinds) - no moved gear, no bait, no other skill's materials.
 * Crafting is followed by its recipe: the materials that went in come off, what came out counts. What you sell, use or give away stays
 * counted (7.12.2026; {@link Moves} tells it from what only moves between the inventory and the sacks). An item without a market price is
 * worth what its recipe is ({@link #price}). It is the book-keeping behind the money making cards ({@code mmm/Grinds}; its own card went on
 * 7.12.2026: two cards of the same thing) and keeps their numbers of all time in tracker.json. The clock stops after two minutes without
 * a gain. {@code /skyglass profit reset} starts over.</li>
 * </ul>
 * The "[Sacks]" chat line also gets the value of what it added.
 */
public final class Tracker {
	private Tracker() {
	}

	/** One line of the pickup log. */
	static final class Recent {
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
	static final class Entry {
		final String id;
		String name;
		long count;
		long changedAt;

		Entry(String id, String name) {
			this.id = id;
			this.name = name;
		}
	}

	static final Map<String, Recent> RECENT = new LinkedHashMap<>();
	/** One session per scenario (see {@link #scenario}): slayer, powder mining, fishing, the Garden ... do not mix. */
	static final class Session {
		final Map<String, Entry> items = new HashMap<>();
		long activeMs;
		long lastGainAt;
	}

	static final Map<String, Session> SESSIONS = new HashMap<>();
	static int chestsSeen;
	static long chestAt;
	static long fishingAt;

	/** The same per scenario, over all sessions (kept in config/skyglass/tracker.json). */
	static final Map<String, Session> TOTALS = new HashMap<>();
	static java.nio.file.Path file;
	static long savedAt;
	static boolean dirty;
	static long hookWetSince;

	/** The tracker of what you do now; a quiet one (never shown) while you do nothing that is tracked. */
	static Session cur() {
		String s = scenario();
		return s == null ? IDLE : SESSIONS.computeIfAbsent(s, k -> new Session());
	}

	static Session total() {
		String s = scenario();
		return s == null ? IDLE_TOTAL : TOTALS.computeIfAbsent(s, k -> new Session());
	}

	static final Session IDLE = new Session(), IDLE_TOTAL = new Session();

	/** What is written to tracker.json for one scenario. */
	static final class Saved {
		Map<String, Long> counts = new HashMap<>();
		Map<String, String> names = new HashMap<>();
		long activeMs;
	}

	static void load() {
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

	static void save() {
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

	/** Writes the all-time numbers now (the game is closing). */
	public static void flush() {
		save();
	}

	/** What an activity brought in all the time it was counted: how many of each item, their names, and the time you were at it. */
	public record AllTime(Map<String, Long> counts, Map<String, String> names, long activeMs) {
	}

	/** Everything booked so far for an activity on the islands given (only what still fits it - a rule may have changed since). */
	public static AllTime allTime(ProfitRules.Activity activity, java.util.function.Predicate<dev.skyglass.board.Island> place) {
		Map<String, Long> counts = new HashMap<>();
		Map<String, String> names = new HashMap<>();
		long ms = 0;
		for (Map.Entry<String, Session> e : TOTALS.entrySet()) {
			if (activityOf(e.getKey()) != activity || !place.test(islandOf(e.getKey()))) continue;
			ms += e.getValue().activeMs;
			for (Entry en : e.getValue().items.values()) {
				if (en.count <= 0 || !rules().fits(activity, en.id)) continue;
				counts.merge(en.id, en.count, Long::sum);
				names.putIfAbsent(en.id, en.name);
			}
		}
		return new AllTime(counts, names, ms);
	}

	/** The island of a tracker's name ("Glacite Tunnels · Mining" lies in the Dwarven Mines). */
	static dev.skyglass.board.Island islandOf(String scenario) {
		int i = scenario.lastIndexOf(SEP);
		String place = i < 0 ? scenario : scenario.substring(0, i);
		if (place.equals("Glacite Tunnels")) return dev.skyglass.board.Island.DWARVEN;
		for (dev.skyglass.board.Island is : dev.skyglass.board.Island.values()) if (is.display.equals(place)) return is;
		return dev.skyglass.board.Island.UNKNOWN;
	}

	/** /skyglass profit reset all: the all-time numbers too. */
	public static void resetAll() {
		reset();
		dev.skyglass.mmm.Grinds.resetAll();
		dev.skyglass.mining.PowderLoot.resetAll();
		TOTALS.clear();
		dirty = true;
		save();
	}

	/** The rules: which items fit which activity (made on first use; the Bazaar list is asked live). */
	static ProfitRules rules;

	static ProfitRules rules() {
		if (rules == null) rules = new ProfitRules(id -> Prices.bazaar(id) != null);
		return rules;
	}

	/** The skills whose XP in the action bar says what you are doing (in this order when two came in the same moment). */
	static final String[] SKILLS = {"Mining", "Farming", "Foraging", "Combat"};
	static final long SKILL_MS = 60_000;

	/**
	 * What you are doing right now (2.2): a slayer quest you work on (2.6: not only an open one); fishing (the bobber lay in water or lava a few seconds in the last two minutes, or
	 * a catch); farming on the Garden; else the skill that last got XP in the action bar within a minute; in the mines and on Galatea
	 * mining / foraging as long as nothing else did. Null: nothing - nothing counts as profit then.
	 */
	public static ProfitRules.Activity activity() {
		long now = System.currentTimeMillis();
		Minecraft mc = Minecraft.getInstance();
		boolean out = mc.player != null && mc.player.fishing != null;
		if (!out) {
			if (hookWetSince != 0 && now - hookWetSince > 1500) fishEventAt = now; // reeled in: what comes now was caught
			hookWetSince = 0;
		} else if (hookWetSince == 0) hookWetSince = now;
		else if (now - hookWetSince > 3000) fishingAt = now;
		if (now - fishEventAt < 20_000) fishingAt = Math.max(fishingAt, fishEventAt);
		dev.skyglass.board.Island is = dev.skyglass.board.BoardReader.island();
		// on the Crimson Isle a rod in the hand means fishing (in the mines a rod is also used to claim commissions, so not there)
		if (mc.player != null && is == dev.skyglass.board.Island.CRIMSON && mc.player.getMainHandItem().getItem() instanceof net.minecraft.world.item.FishingRodItem) fishingAt = now;
		if (PowderChests.opened != chestsSeen) {
			chestsSeen = PowderChests.opened;
			if (chestsSeen > 0) chestAt = now;
		}
		if (is == dev.skyglass.board.Island.CATACOMBS || is == dev.skyglass.board.Island.KUUDRA) return null; // their own chests and cards
		// 2.6 (asked for): in the Dwarven Mines (and the tunnels) fighting is for commissions - Goblin and Glacite Walker armour are no slayer loot
		boolean mines = is == dev.skyglass.board.Island.DWARVEN;
		// 2.6 (asked for): an open slayer quest alone says nothing - only while you clearly do slayer, with a kill in the last minute (6.4: the same rule as the cards)
		if (!mines && BoardTracker.slayer.doing(SKILL_MS)) return ProfitRules.Activity.SLAYER;
		if (now - fishingAt < 120_000) return ProfitRules.Activity.FISHING;
		if (is == dev.skyglass.board.Island.GARDEN) return ProfitRules.Activity.FARMING; // crops and pests: both are farming there
		String best = null;
		long bestAt = now - SKILL_MS;
		for (String sk : SKILLS) {
			Long t = dev.skyglass.board.SkillTracker.LAST_XP.get(sk);
			if (t != null && t > bestAt) {
				bestAt = t;
				best = sk;
			}
		}
		if (best != null) return switch (best) {
			case "Mining" -> ProfitRules.Activity.MINING;
			case "Farming" -> ProfitRules.Activity.FARMING;
			case "Foraging" -> ProfitRules.Activity.FORAGING;
			default -> mines ? ProfitRules.Activity.COMMISSIONS : ProfitRules.Activity.COMBAT;
		};
		return switch (is) { // where one thing is done: it, until the action bar says otherwise (a corpse or a chest gives no XP)
			case DWARVEN, HOLLOWS, MINESHAFT -> ProfitRules.Activity.MINING;
			case GALATEA, PARK -> ProfitRules.Activity.FORAGING;
			default -> null;
		};
	}

	/** The island (the Dwarven Mines and the Glacite Tunnels apart), as the card's title says it. */
	public static String place() {
		dev.skyglass.board.Island is = dev.skyglass.board.BoardReader.island();
		if (is == dev.skyglass.board.Island.DWARVEN) {
			dev.skyglass.board.BoardState st = dev.skyglass.board.BoardReader.state();
			String loc = st == null || st.location == null ? "" : st.location.toLowerCase(Locale.ROOT);
			return loc.contains("glacite") || loc.contains("tunnel") || loc.contains("base camp") ? "Glacite Tunnels" : "Dwarven Mines";
		}
		return is.display.isEmpty() ? "SkyBlock" : is.display;
	}

	/** The tracker of what you are doing where: "Dwarven Mines · Mining"; null when you are doing nothing that is tracked. */
	public static String scenario() {
		ProfitRules.Activity a = activity();
		return a == null ? null : place() + SEP + a.label;
	}

	static final String SEP = " \u00b7 ";

	/** A catch, or a fished creature around you: for a moment after it what enters the inventory counts as fishing profit. */
	public static void fishEvent() {
		fishEventAt = System.currentTimeMillis();
	}

	static long fishEventAt;

	static boolean fits(String scenario, String key, String name) {
		ProfitRules.Activity a = activityOf(scenario);
		return a != null && rules().fits(a, key);
	}

	/** The activity of a tracker's name ("Hub · Combat" -> COMBAT); null for one saved before 2.2. */
	static ProfitRules.Activity activityOf(String scenario) {
		if (scenario == null) return null;
		int i = scenario.lastIndexOf(SEP);
		if (i < 0) return null;
		String label = scenario.substring(i + SEP.length());
		for (ProfitRules.Activity a : ProfitRules.Activity.values()) if (a.label.equals(label)) return a;
		return null;
	}

	static Map<String, long[]> lastInv; // key -> {count}
	static Map<String, String> lastNames = new HashMap<>();
	public static final Map<String, net.minecraft.world.item.ItemStack> ICONS = new HashMap<>();
	static int ticks;
	static long settleUntil;
	static Object lastLevel;
	static long lastTickAt;
	static final long AFK_MS = 120_000;
	static final Pattern SACK_LINE = Pattern.compile("^\\s*([+-][\\d,]+) (.+) \\((.+)\\)\\s*$");
	static final Pattern SACK_MSG = Pattern.compile("^\\[Sacks] ");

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
		MADE_OF.clear();
		MOVES.clear();
		RECENT.clear();
		forgetOwned();
		PowderChests.resetCounters();
		dev.skyglass.mining.PowderLoot.reset(); // 1.59.35: the powder card
		dev.skyglass.mmm.Grinds.reset();
		dev.skyglass.mining.CorpseProfit.reset(); // the keys and, since 1.57.1, the corpses by kind
		dev.skyglass.mining.ShaftRun.reset();
		dev.skyglass.mining.Excavations.newSession();
		dev.skyglass.garden.PestProfit.reset();
	}

	// ------------------------------------------------------------------------------------------------ input --

	static final Map<String, long[]> PEAK = new HashMap<>(); // key -> {most held, when}
	/** Uuids of the items that are yours (seen on you or in any menu you had open) and of the ones that came back: never loot. */
	static final java.util.Set<String> OWNED = new java.util.HashSet<>(), RETURNED = new java.util.HashSet<>();
	static java.util.Set<String> lastUuids = new java.util.HashSet<>();

	static final Moves MOVES = new Moves();
	/** The sacks' menu is open: what the inventory held when it was opened (or last looked at). What is less of it now went into the sacks. */
	private static Map<String, Long> beforeSacks;

	/** What the inventory holds, by normalised id. */
	private static Map<String, Long> held(Minecraft mc) {
		Map<String, Long> out = new HashMap<>();
		for (int i = 0; i < 36; i++) {
			ItemStack s = mc.player.getInventory().getItem(i);
			String id = SbKey.idOf(s);
			if (!id.isEmpty()) out.merge(ProfitRules.norm(id), (long) s.getCount(), Long::sum);
		}
		return out;
	}

	/** What was put into the sacks in their menu since the last look: it is no gain when they tell of it. */
	private static void intoSacks(Minecraft mc, boolean open, long now) {
		if (mc.player == null || !open && beforeSacks == null) return;
		Map<String, Long> is = held(mc);
		if (beforeSacks != null) beforeSacks.forEach((id, n) -> {
			long less = n - is.getOrDefault(id, 0L);
			if (less > 0) MOVES.went(id, less, now);
		});
		beforeSacks = open ? is : null;
	}

	/** Forgets which items are yours; the next look at the inventory is the new start (nothing in it counts as a gain then). */
	static void forgetOwned() {
		OWNED.clear();
		RETURNED.clear();
		lastUuids = new java.util.HashSet<>();
		lastInv = null;
	}

	static void tick(Minecraft mc) {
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
		boolean generalTracking = cfg.pickupLog || dev.skyglass.mmm.Grinds.wanted(cfg);
		boolean dianaTracking = cfg.diana && dev.skyglass.board.BoardReader.island() == dev.skyglass.board.Island.HUB;
		if (mc.player == null || mc.level == null || !(generalTracking || dianaTracking)) {
			lastInv = null;
			return;
		}
		if (mc.level != lastLevel) { // a new world: the inventory arrives piece by piece, nothing of that is a pickup
			lastLevel = mc.level;
			lastInv = null;
			beforeSacks = null;
			settleUntil = now + 4000;
		}
		if (ticks++ % 4 != 0) return;
		boolean menu = mc.gui.screen() instanceof AbstractContainerScreen<?> && !(mc.gui.screen() instanceof InventoryScreen);
		boolean sacks = menu && dev.skyglass.data.Sacks.menu(mc.gui.screen());
		if (sacks != (beforeSacks != null)) intoSacks(mc, sacks, now);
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
			ICONS.putIfAbsent(key, s.copyWithCount(1)); // what the item looks like, for the cards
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
			// Something leaving the inventory is no loss (dropped, used, put away, moved to a sack or a bag, sold). 2.2: only a
			// craft takes materials off - found by its recipe: the product came in and its ingredients went out in the same moment (a
			// compactor, the crafting table), or out of the sacks a moment later (crafting takes from the sacks).
			java.util.Set<String> crafted = crafts(deltas, now);
			// An item that only comes back (it vanished for a moment, was worn, put away and taken out again) is no gain: a gain counts only
			// above the most you held of it in the last five minutes.
			for (Object[] d : deltas) {
				String key = (String) d[0];
				if (crafted.contains(key)) continue; // a craft's ingredient: taken off in crafts()
				long delta = (Long) d[2];
				if (dianaTracking && delta > 0) dev.skyglass.events.Diana.onItem(key, (String) d[1], delta);
				if (!generalTracking) continue;
				String name = (String) d[1], id = ProfitRules.norm(key);
				if (delta < 0) {
					log(key, name, delta);
					takeOff(key, name, MOVES.went(id, -delta, now));
					continue;
				}
				long held = inv.containsKey(key) ? inv.get(key)[0] : 0;
				long[] peak = PEAK.get(key);
				if (peak != null && now - peak[1] < 300_000) delta = Math.max(0, held - Math.max(held - delta, peak[0]));
				if (delta == 0) continue;
				log(key, name, delta);
				long fresh = MOVES.came(id, delta, now);
				if (book(key, name, fresh)) MOVES.counted(id, fresh, now);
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

	/** A line in the pickup log: so many more of an item, or fewer. */
	private static void log(String key, String name, long delta) {
		long now = System.currentTimeMillis();
		Recent r = RECENT.remove(key);
		if (r == null || now - r.at > GlassConfig.get().pickupLogSeconds * 1000L) r = new Recent(key, name);
		r.delta += delta;
		r.at = now;
		if (r.delta != 0) RECENT.put(key, r);
	}

	/** {@code n} of an item came in: part of the profit when they fit what you are doing. Whether they counted. */
	private static boolean book(String key, String name, long n) {
		if (n <= 0) return false;
		dev.skyglass.combat.Ghosts.onItem(key, name, n); // gemstones while you grind ghosts (1.56.17)
		dev.skyglass.foraging.Foraging.onItem(name, n); // logs per hour on the Foraging card
		long now = System.currentTimeMillis();
		String scen = scenario();
		if (scen == null || !fits(scen, key, name)) return false;
		if (activityOf(scen) == ProfitRules.Activity.FISHING && now - fishEventAt > 15_000) return false; // not from a catch
		dev.skyglass.mmm.Grinds.onGain(activityOf(scen), key, name, n); // 4.17: the money making cards count the same drops (before TOTALS below: see Grind.total)
		for (Session target : new Session[] {cur(), total()}) {
			Entry e = target.items.computeIfAbsent(key, k -> new Entry(k, name));
			e.count += n;
			e.changedAt = target.lastGainAt = now;
		}
		dirty = true;
		if (lastTickAt == 0) lastTickAt = now;
		return true;
	}

	/**
	 * Coins for one of it: Bazaar instant sell, else lowest BIN, else NPC (on an Ironman profile only what the NPC pays, 1.57.0). 2.2: an
	 * item without any price is worth what its recipe is made of (a crafted item nobody trades), three steps down at most. 0 when unknown.
	 */
	public static double price(String key) {
		return price(key, 0);
	}

	static final Map<String, Double> MADE_OF = new HashMap<>();

	static double price(String key, int depth) {
		if (key == null) return 0;
		boolean ironman = GlassConfig.get().ironman();
		if (!ironman) {
			double[] bz = Prices.bazaar(key);
			if (bz != null && bz[1] > 0) return bz[1];
			Double bin = Prices.bin(key);
			if (bin != null && bin > 0) return bin;
		}
		Double npc = Prices.npc(key);
		if (npc != null && npc > 0) return npc;
		if (depth >= 3) return 0;
		Double made = MADE_OF.get(key);
		if (made != null) return made;
		double v = 0;
		dev.skyglass.planner.ForgeData.Recipe r = dev.skyglass.planner.ForgeData.recipe(ProfitRules.norm(key));
		if (r != null && !r.npc()) {
			for (dev.skyglass.planner.ForgeData.Ing i : r.inputs()) {
				if (dev.skyglass.planner.ForgeData.COINS.equals(i.id())) continue;
				v += price(i.id().replace('-', ':'), depth + 1) * i.amount();
			}
			v /= Math.max(1, r.count());
		}
		if (MADE_OF.size() > 4096) MADE_OF.clear();
		MADE_OF.put(key, v); // prices change slowly; a reset forgets these
		return v;
	}

	// ------------------------------------------------------------------------------------------------ crafting (2.2) --

	/**
	 * The crafts in one look at the inventory: every item that came in whose recipe's ingredients went out with it (the whole of them, for
	 * as many as came in). The product counts as a gain as any other; what went into it comes off the session (only as much as the session
	 * had, see {@link #takeOff}). Ingredients that were not in the inventory came from the sacks: they come off when the sacks' line says
	 * so. Returns the inventory ingredients handled here.
	 */
	static java.util.Set<String> crafts(List<Object[]> deltas, long now) {
		Map<String, Long> byId = new HashMap<>();
		Map<String, Object[]> rows = new HashMap<>();
		for (Object[] d : deltas) {
			String n = ProfitRules.norm((String) d[0]);
			byId.merge(n, (Long) d[2], Long::sum);
			rows.put(n, d);
		}
		ProfitRules.Crafts c = ProfitRules.crafts(byId);
		java.util.Set<String> used = new java.util.HashSet<>();
		for (Map.Entry<String, Long> e : c.fromInventory().entrySet()) {
			Object[] d = rows.get(e.getKey());
			used.add((String) d[0]);
			takeOff((String) d[0], (String) d[1], e.getValue());
		}
		c.fromSacks().forEach((id, n) -> MOVES.owed(id, n, now));
		return used;
	}

	/** {@code n} of an item became something else (a craft, the sack's press) or only came out of a sack: off the count, never below nothing. */
	private static void takeOff(String key, String name, long n) {
		if (n <= 0) return;
		dev.skyglass.combat.Ghosts.onItem(key, name, -n);
		dev.skyglass.mmm.Grinds.onGain(activityOf(scenario()), key, name, -n);
		for (Session target : new Session[] {cur(), total()}) {
			Entry e = target.items.get(key);
			if (e != null) e.count = Math.max(0, e.count - n);
		}
		dirty = true;
	}

	/** "[Sacks] +123 items. (Last 5s.)": the items are in the hover text of its parts. */
	static Component onSacks(Component msg) {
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
		boolean log = cfg.pickupLog && cfg.pickupLogSacks, books = log || dev.skyglass.mmm.Grinds.wanted(cfg);
		List<Moves.Line> changes = new ArrayList<>();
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
			if (cfg.diana) dev.skyglass.events.Diana.onItem(id, name, delta);
			if (log) log(id, name, delta);
			if (books) changes.add(new Moves.Line(id, name, delta));
			else dev.skyglass.foraging.Foraging.onItem(name, delta); // the Foraging card counts its logs whatever the tracker is set to
			value += price(id) * delta;
		}
		if (!changes.isEmpty()) {
			long now = System.currentTimeMillis();
			if (beforeSacks != null) intoSacks(Minecraft.getInstance(), true, now); // the message came while their menu is still open
			for (Moves.Line b : MOVES.sacks(changes, now)) {
				if (b.delta() > 0) book(b.id(), b.name(), b.delta());
				else takeOff(b.id(), b.name(), -b.delta());
			}
		}
		if (!cfg.sackPrices || Math.abs(value) < 1) return msg;
		return msg.copy().append(Component.literal(" " + (value > 0 ? "+" : "-") + Prices.fmt(Math.abs(value)) + " coins").withStyle(value > 0 ? ChatFormatting.GOLD : ChatFormatting.RED));
	}
}
