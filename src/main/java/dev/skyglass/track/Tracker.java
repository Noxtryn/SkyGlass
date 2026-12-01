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
 * <li><b>Profit tracker</b> (2.2, rebuilt) - per island and on it per activity ("Dwarven Mines · Mining", "Hub · Combat", "Garden ·
 * Farming"): what you are doing comes from the skill XP in the action bar (and a slayer quest, the fishing rod, the Garden). Only items
 * that fit that activity count ({@link ProfitRules}, tested with real grinds) - no moved gear, no bait, no other skill's materials.
 * Crafting is followed by its recipe: the materials that went in come off, what came out counts. An item without a market price is worth
 * what its recipe is ({@link #price}). The card shows the island's total, a pill per activity on it, and the items of the current one
 * with their picture and a white name. The clock stops after two minutes without a gain. {@code /skyglass profit reset} starts over.</li>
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

	/** The tracker of what you do now; a quiet one (never shown) while you do nothing that is tracked. */
	private static Session cur() {
		String s = scenario();
		return s == null ? IDLE : SESSIONS.computeIfAbsent(s, k -> new Session());
	}

	private static Session total() {
		String s = scenario();
		return s == null ? IDLE_TOTAL : TOTALS.computeIfAbsent(s, k -> new Session());
	}

	private static final Session IDLE = new Session(), IDLE_TOTAL = new Session();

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

	/** The rules: which items fit which activity (made on first use; the Bazaar list is asked live). */
	private static ProfitRules rules;

	static ProfitRules rules() {
		if (rules == null) rules = new ProfitRules(id -> Prices.bazaar(id) != null);
		return rules;
	}

	/** The skills whose XP in the action bar says what you are doing (in this order when two came in the same moment). */
	private static final String[] SKILLS = {"Mining", "Farming", "Foraging", "Combat"};
	private static final long SKILL_MS = 60_000;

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
		// 2.6 (asked for): an open slayer quest alone says nothing - only while its bar moves (a minute), its boss is up or was just slain
		if (!mines && BoardTracker.slayer.busy(SKILL_MS)) return ProfitRules.Activity.SLAYER;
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

	private static long fishEventAt;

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
		MADE_OF.clear();
		PENDING.clear();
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
		boolean generalTracking = cfg.pickupLog || cfg.profitTracker;
		boolean dianaTracking = cfg.diana && dev.skyglass.board.BoardReader.island() == dev.skyglass.board.Island.HUB;
		if (mc.player == null || mc.level == null || !(generalTracking || dianaTracking)) {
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
			// Something leaving the inventory is no loss by itself (dropped, used, put away, moved to a sack or a bag, sold). 2.2: only a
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
				long held = inv.containsKey(key) ? inv.get(key)[0] : 0;
				long[] peak = PEAK.get(key);
				long d2 = delta;
				if (d2 > 0 && peak != null && now - peak[1] < 300_000) {
					long before = held - d2;
					d2 = Math.max(0, held - Math.max(before, peak[0]));
				}
				if (d2 != 0 || delta < 0) change(key, (String) d[1], d2 != 0 ? d2 : delta, delta > 0 && d2 > 0);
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
		if (delta < 0 && PENDING.containsKey(ProfitRules.norm(key))) { // a craft took it out of the sacks: off the session now
			takeOff(key, name, -delta, PENDING.get(ProfitRules.norm(key)));
			return;
		}
		String scen = scenario();
		if (!counts || scen == null || !fits(scen, key, name)) return;
		if (activityOf(scen) == ProfitRules.Activity.FISHING && (delta < 0 || now - fishEventAt > 15_000)) return; // not from a catch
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

	/**
	 * Coins for one of it: Bazaar instant sell, else lowest BIN, else NPC (on an Ironman profile only what the NPC pays, 1.57.0). 2.2: an
	 * item without any price is worth what its recipe is made of (a crafted item nobody trades), three steps down at most. 0 when unknown.
	 */
	public static double price(String key) {
		return price(key, 0);
	}

	private static final Map<String, Double> MADE_OF = new HashMap<>();

	private static double price(String key, int depth) {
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

	/** Ingredients a craft took from the sacks, not yet seen leaving them: normalised id -> {amount left, until}. */
	private static final Map<String, long[]> PENDING = new HashMap<>();

	/**
	 * The crafts in one look at the inventory: every item that came in whose recipe's ingredients went out with it (the whole of them, for
	 * as many as came in). The product counts as a gain as any other; what went into it comes off the session (only as much as the session
	 * had, see {@link #takeOff}). Ingredients that were not in the inventory came from the sacks: they come off when the sacks' line says
	 * so (within ten seconds). Returns the inventory ingredients handled here.
	 */
	private static java.util.Set<String> crafts(List<Object[]> deltas, long now) {
		PENDING.values().removeIf(p -> p[1] < now);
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
			takeOff((String) d[0], (String) d[1], e.getValue(), null);
		}
		for (Map.Entry<String, Long> e : c.fromSacks().entrySet()) {
			PENDING.merge(e.getKey(), new long[] {e.getValue(), now + 10_000}, (x, y) -> new long[] {x[0] + y[0], y[1]});
		}
		return used;
	}

	/** {@code n} of an item went into a craft: off the session's count (never below what the session gained of it). */
	private static void takeOff(String key, String name, long n, long[] pending) {
		if (pending != null) {
			long take = Math.min(n, pending[0]);
			pending[0] -= take;
			if (pending[0] <= 0) PENDING.remove(ProfitRules.norm(key));
			n = take;
		}
		if (n <= 0) return;
		for (Session target : new Session[] {cur(), total()}) {
			Entry e = target.items.get(key);
			if (e != null) e.count = Math.max(0, e.count - n);
		}
		dirty = true;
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
			if (cfg.diana) dev.skyglass.events.Diana.onItem(id, name, delta);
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

	/**
	 * The profit card (2.2): the island's total (big) with its pace and time, a pill per activity tracked on this island (the current one
	 * in the accent colour), then the items of the current activity - picture, white name, how many, what they are worth - and its own
	 * rows (slayer quests, pests, corpses, powder chests, commissions).
	 */
	private static void profit(GuiGraphicsExtractor g, Minecraft mc, GlassConfig cfg) {
		long now = System.currentTimeMillis();
		boolean inv = mc.gui.screen() instanceof InventoryScreen;
		String scen = scenario();
		if (scen == null) {
			if (!inv || lastScen == null) return; // doing nothing tracked: the card of the last activity only in the inventory
			scen = lastScen;
		}
		if (dev.skyglass.combat.Ghosts.tracking()) return; // in the Mist the Ghosts card is the tracker: one card, not two over each other
		if (dev.skyglass.mining.PowderLoot.active()) return; // 1.59.35: the same with the powder card while chests are being opened
		boolean all = cfg.trackerAllTime;
		Session live = SESSIONS.computeIfAbsent(scen, k -> new Session());
		Session ses = all ? TOTALS.computeIfAbsent(scen, k -> new Session()) : live;
		if (ses.items.isEmpty() || (!inv && (live.lastGainAt == 0 || now - live.lastGainAt > 180_000))) return;
		lastScen = scen;
		if (profitCard == null || now - profitAt >= 500 || profitSes != ses || !scen.equals(profitScen)) { // twice a second, not every frame
			profitAt = now;
			profitSes = ses;
			profitScen = scen;
			profitCard = buildProfit(mc.font, cfg, scen, all, now, live.lastGainAt);
		}
		if (profitCard == null) return;
		int y = Math.round(g.guiHeight() * 0.62f);
		if (y + profitCard.height() > g.guiHeight() - 4) y = g.guiHeight() - 4 - profitCard.height();
		profitCard.show(g, mc.font, 6, y);
	}

	private static String lastScen;
	private static final Map<ProfitRules.Activity, ItemStack> TOOL = new java.util.EnumMap<>(ProfitRules.Activity.class);

	/** The picture of an activity's pill (made on first use: no item may be made while the game starts). */
	private static ItemStack tool(ProfitRules.Activity a) {
		return TOOL.computeIfAbsent(a, k -> new ItemStack(switch (k) {
			case MINING -> net.minecraft.world.item.Items.DIAMOND_PICKAXE;
			case FARMING -> net.minecraft.world.item.Items.GOLDEN_HOE;
			case FORAGING -> net.minecraft.world.item.Items.IRON_AXE;
			case FISHING -> net.minecraft.world.item.Items.FISHING_ROD;
			case COMBAT -> net.minecraft.world.item.Items.IRON_SWORD;
			case SLAYER -> net.minecraft.world.item.Items.NETHERITE_SWORD;
			case COMMISSIONS -> net.minecraft.world.item.Items.GOLDEN_SWORD;
		}));
	}

	/** What a tracker's items are worth (only those that fit it - an item saved before a rule changed drops out). */
	private static double worth(Session s, String scen) {
		double t = 0;
		for (Entry e : s.items.values()) if (e.count != 0 && fits(scen, e.id, e.name)) t += price(e.id) * e.count;
		return t;
	}

	private static dev.skyglass.ui.Widget buildProfit(Font font, GlassConfig cfg, String scen, boolean all, long now, long lastGainAt) {
		String place = scen.substring(0, scen.lastIndexOf(SEP));
		ProfitRules.Activity act = activityOf(scen);
		Map<String, Session> src = all ? TOTALS : SESSIONS;
		Session ses = src.get(scen);
		if (ses == null) return null;
		// the island: every activity tracked on it, with what it brought
		List<dev.skyglass.ui.Widget.Chip> chips = new ArrayList<>();
		double islandTotal = 0;
		long islandMs = 0;
		for (ProfitRules.Activity a : ProfitRules.Activity.values()) {
			String k = place + SEP + a.label;
			Session s = src.get(k);
			if (s == null || s.items.isEmpty()) continue;
			double v = worth(s, k) - extraCosts(k, a, all);
			islandTotal += v;
			islandMs += s.activeMs;
			chips.add(new dev.skyglass.ui.Widget.Chip(tool(a), a.label, Prices.fmt(v), a == act));
		}
		List<Object[]> valued = new ArrayList<>(); // each price looked up once, not in every comparison
		double total = 0;
		for (Entry e : ses.items.values()) {
			if (e.count == 0 || !fits(scen, e.id, e.name)) continue;
			double v = price(e.id) * e.count;
			total += v;
			valued.add(new Object[] {e, v});
		}
		valued.sort((a, b) -> Double.compare(Math.abs((Double) b[1]), Math.abs((Double) a[1])));
		double hours = islandMs / 3_600_000.0;
		long sec = islandMs / 1000;
		String time = (sec >= 3600 ? sec / 3600 + "h " : "") + (sec / 60 % 60) + "m" + (now - lastGainAt > AFK_MS ? " \u00b7 paused" : "");
		dev.skyglass.ui.Widget w = dev.skyglass.ui.Widget.of("profit", dev.skyglass.ui.Symbols.CHART, dev.skyglass.ui.Ui.GREEN, place, 196)
				.trailing(all ? "all time" : time);
		w.hero(Prices.fmt(islandTotal), "coins").caption(hours > 0.008 ? Prices.fmt(islandTotal / hours) + " per hour" : "just started");
		if (chips.size() > 1 || chips.size() == 1 && !chips.get(0).active()) w.chips(chips);
		else if (act != null) w.chips(List.of(new dev.skyglass.ui.Widget.Chip(tool(act), act.label, "", true)));
		w.rule();
		int shown = Math.min(cfg.profitItems, valued.size());
		for (int i = 0; i < shown; i++) {
			Entry e = (Entry) valued.get(i)[0];
			double v = (Double) valued.get(i)[1];
			boolean fresh = now - e.changedAt < 4000;
			// the name always in clear white (asked for); a fresh gain shows in its value, green for a moment
			w.item(dev.skyglass.data.Icons.of(e.id), e.name, dev.skyglass.ui.Ui.LABEL, Math.abs(v) >= 1 ? Prices.fmt(v) : "-",
					String.format(Locale.ROOT, "%,d\u00d7", e.count), fresh ? 0xFF6BE68A : 0xFFE4EAF4);
		}
		if (valued.size() > shown) w.row(null, "+ " + (valued.size() - shown) + " more", dev.skyglass.ui.Ui.SECONDARY, "", "");
		activityRows(w, cfg, scen, act, all, ses, hours);
		return w.layout(font);
	}

	/** What an activity cost that is no item: the slayer quests of this session. */
	private static double extraCosts(String scen, ProfitRules.Activity a, boolean all) {
		if (all || a != ProfitRules.Activity.SLAYER) return 0;
		SlayerCalc.Info si = BoardTracker.slayer.info();
		double c = si == null ? 0 : si.coinsSpent();
		if (scen.startsWith("Glacite Tunnels") || scen.startsWith("Mineshaft")) c += dev.skyglass.mining.CorpseProfit.keysSpent;
		return c;
	}

	/** The rows of the current activity that are no items (the items are in the list above). */
	private static void activityRows(dev.skyglass.ui.Widget w, GlassConfig cfg, String scen, ProfitRules.Activity act, boolean all, Session ses, double hours) {
		if (act == ProfitRules.Activity.SLAYER && !all) {
			SlayerCalc.Info si = BoardTracker.slayer.info();
			if (si != null && si.coinsSpent() > 0) w.row("Slayer quests (" + si.bosses() + ")", "-" + Prices.fmt(si.coinsSpent()));
		}
		if (scen.startsWith("Garden") && BoardTracker.counter("pests") > 0) {
			w.row("Pests killed", String.valueOf(BoardTracker.counter("pests")));
			if (!all && cfg.pestProfit && dev.skyglass.garden.PestProfit.any()) dev.skyglass.garden.PestProfit.rows(w);
		}
		if (act == ProfitRules.Activity.MINING) {
			if (BoardTracker.counter("commissions") > 0) w.row("Commissions", String.valueOf(BoardTracker.counter("commissions")));
			if (!all && (scen.startsWith("Glacite Tunnels") || scen.startsWith("Mineshaft")) && dev.skyglass.mining.CorpseProfit.looted() > 0) {
				dev.skyglass.mining.CorpseProfit.rows(w); // the corpses by kind; their keys come off the total (extraCosts)
			}
			if (!all && scen.startsWith("Crystal Hollows") && PowderChests.opened > 0 && System.currentTimeMillis() - chestAt < 300_000) {
				w.row("Powder chests", String.valueOf(PowderChests.opened));
				if (PowderChests.gemstone > 0) w.row("Gemstone powder", "+" + Prices.fmt(PowderChests.gemstone));
				if (PowderChests.mithril > 0) w.row("Mithril powder", "+" + Prices.fmt(PowderChests.mithril));
			}
		}
		if (scen.startsWith("The End")) { // summoning eyes: how many, and how many an hour at this pace
			Entry eye = ses.items.get("SUMMONING_EYE");
			if (eye != null && eye.count > 0) w.row("Summoning Eyes", String.valueOf(eye.count), hours > 0.008 ? String.format(Locale.ROOT, "%.1f/h", eye.count / hours) : "");
		}
	}
}
