package dev.skyglass.combat;

import dev.skyglass.pace.Beat;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.skyglass.util.Num;
import dev.skyglass.ui.Widget;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Hues;
import dev.skyglass.mmm.MoneySession;
import dev.skyglass.mmm.MoneyCards;
import dev.skyglass.mmm.Grind;
import dev.skyglass.data.Prices;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.Rarity;
import dev.skyglass.gui.DropFly;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.planner.ForgeData;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Ghost grinding in the Dwarven Mines' Mist:
 * <ul>
 * <li>every drop - Sorrow, Plasma, Volta, Ghostly Boots, a Bag of Cash - flies into your inventory ({@link DropFly}) with "+1 Sorrow";
 * a Sorrow tells after how many kills it came, and a new fastest one is called out;</li>
 * <li>the "Ghosts" card: kills and each drop with how many per hour (of active grinding), kills since the last Sorrow and the average,
 * the coins of the bags, what all of it is worth, the average Magic Find and the best kill combo - it is the only tracker in the Mist
 * (the other money cards stay away there);</li>
 * <li>a "LOW HEALTH" title while you are at 15% of your health or less;</li>
 * <li>the ghosts themselves outlined (they are invisible), only in the Mist, within the ESP range;</li>
 * <li>a short look back when you leave the Mist, and a small moment every 1,000 kills.</li>
 * </ul>
 * Kills come from the tab list's bestiary widget ("Ghost 17: 2,345/3,000") when it is there, else from the combat XP in the action bar
 * (one gain, one kill). Chat and tab list formats from the SkyHanni-REPO regexes (MIT, data/ghosts.LICENSE.txt). All-time numbers in
 * config/skyglass/ghosts.json.
 */
public final class Ghosts {
	private Ghosts() {
	}

	private static final Pattern DROP = Pattern.compile("^RARE DROP! (.+?)(?: \\(\\+(\\d+)%? ?\\S* Magic Find\\))?$");
	private static final Pattern CASH = Pattern.compile("^The ghost's death materialized ([\\d,]+) coins from the mists!");
	private static final Pattern GHOST_POWDER = Pattern.compile("^BUSTED!\\s+You found ([0-9][0-9,]*) Mithril Powder from a\\s+Ghost!$", Pattern.CASE_INSENSITIVE);
	private static final Pattern SPACES = Pattern.compile("\\s+");
	private static final Pattern COMBO = Pattern.compile("^Your Kill Combo has expired! You reached a ([\\d,.]+) Kill Combo!");
	private static final Pattern BESTIARY = Pattern.compile("^\\s*Ghost (\\d+|[XVI]+): ([\\d,.]+)/([\\d,.]+)");
	private static final Pattern COMBAT_XP = Pattern.compile("\\+([\\d,.]+) Combat \\(([^)]*)\\)");
	/** What ghosts drop, the rarest first (the card's order). */
	private static final String[] DROPS = {"Sorrow", "Plasma", "Ghostly Boots", "Volta"};

	/** The numbers of a session, or of all time. */
	static final class Stats {
		long kills;
		long coins;
		long bags;
		long mithrilPowder;
		long bestCombo;
		long sinceSorrow;
		long fastestSorrow;
		long longestDry;
		long mfSum;
		long mfCount;
		long activeMs;
		Map<String, Long> drops = new HashMap<>();
		/** (7.12.2026, all time only) The gemstones and shards by their ids, and their names. */
		Map<String, Long> items = new HashMap<>();
		Map<String, String> names = new HashMap<>();

		long drop(String name) {
			Long n = drops.get(name);
			return n == null ? 0 : n;
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	/** The money side of the session (1.56.15): drops at their price, goals, records - shared by every money making method. */
	private static final dev.skyglass.mmm.MoneySession MONEY = new dev.skyglass.mmm.MoneySession("Ghosts", 0x9FE7FF);
	/** The same of all time (7.12.2026, "Shows: All time" on every money card), begun with what ghosts.json knows. */
	private static final dev.skyglass.mmm.MoneySession ALL = dev.skyglass.mmm.MoneySession.allTime("Ghosts", 0x9FE7FF);
	private static boolean allBegun;
	private static Stats session = new Stats();
	private static Stats total = new Stats();
	private static Path file;
	private static boolean dirty;
	private static long savedAt;
	/** Set by the dev harness: count as being in the Mist. */
	public static boolean debugMist;
	private static boolean inMist;
	private static boolean wasInMist;
	private static long lastKillAt;
	private static long lastTickAt;
	private static int ticks = dev.skyglass.pace.Beat.phase();
	private static String lastXpKey = "";
	private static long lastXpAt;
	private static int bestiaryLevel = -1;
	private static long bestiaryKills = -1;
	private static long bestiaryAt;
	private static long bestiaryTarget;
	private static long pendingXpKills;
	private static final List<Entity> GHOSTS = new ArrayList<>();

	public static void init() {
		GhostAreaPack.init();
		file = GlassConfig.dir().resolve("ghosts.json");
		try {
			if (Files.exists(file)) {
				Stats s = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Stats.class);
				if (s != null) {
					if (s.drops == null) s.drops = new HashMap<>();
					if (s.items == null) s.items = new HashMap<>();
					if (s.names == null) s.names = new HashMap<>();
					total = s;
				}
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Ghost numbers could not be read: {}", e.toString());
		}
		Beat.end("combat.Ghosts", Ghosts::tick);
	}

	/** The money of all time. Asked before something goes into {@link #total}: what is in there when it begins counts once, what comes after it too. */
	private static dev.skyglass.mmm.MoneySession all() {
		if (!allBegun) {
			allBegun = true;
			Map<String, Long> counts = new HashMap<>(total.items);
			Map<String, String> names = new HashMap<>(total.names);
			for (Map.Entry<String, Long> e : total.drops.entrySet()) {
				String id = id(e.getKey());
				counts.merge(id, e.getValue(), Long::sum);
				names.put(id, e.getKey());
			}
			ALL.start(counts, names, total.coins);
		}
		return ALL;
	}

	/** A gemstone or a shard (or, below nothing, one that went into a better one): into the session's money and into all time's. */
	private static void gain(String id, String name, long n) {
		all().gain(id, name, n);
		MONEY.gain(id, name, n);
		dev.skyglass.replay.Replay.gain(id, name, n);
		total.items.compute(id, (k, had) -> Math.max(0, (had == null ? 0 : had) + n));
		total.names.putIfAbsent(id, name);
		dirty = true;
	}

	/** The number waits for the flying coins, whichever of the two is shown. */
	private static void hold(long ms) {
		MONEY.hold(ms);
		all().hold(ms);
	}

	/** Whether you are in the Mist right now (worked out a few times a second). */
	public static boolean inMist() {
		return inMist;
	}

	/** The optional Vacuum skin is local-only, and only changes a Gemstone Gauntlet in the Mist. */
	public static boolean vacuumGauntlet(ItemStack stack) {
		// the item first (its id is kept per stack): this is asked for every item drawn, every frame
		return stack != null && !stack.isEmpty() && "GEMSTONE_GAUNTLET".equals(dev.skyglass.data.SbKey.idOf(stack)) && GhostAreaPack.selected();
	}

	/** Where the board said "The Mist" this game (min x, y, z, max x, y, z), or null - the area, a little wider (3.2). */
	private static double[] mistBox;
	/** How much wider than where the board says "The Mist": the ghosts roam past its edge (the owner, 3.2). */
	private static final double EDGE = 24, EDGE_Y = 8;

	/**
	 * In the Mist: where the board says so - and, since 3.2, also a little past its edge (Hypixel's area ends before the ghosts do): in the
	 * Dwarven Mines within {@link #EDGE} blocks of where the board said "The Mist", or with a ghost (an invisible creeper - the Mines
	 * have no other creepers) within 24 blocks.
	 */
	private static boolean mistNow() {
		if (debugMist) return true;
		BoardState st = BoardReader.state();
		Minecraft mc = Minecraft.getInstance();
		if (st != null && st.location != null && st.location.toLowerCase(Locale.ROOT).contains("the mist")) {
			if (mc.player != null) grow(mc.player.getX(), mc.player.getY(), mc.player.getZ());
			return true;
		}
		if (mc.player == null || mc.level == null || BoardReader.island() != dev.skyglass.board.Island.DWARVEN) return false;
		double x = mc.player.getX(), y = mc.player.getY(), z = mc.player.getZ();
		double[] b = mistBox;
		if (b != null && x >= b[0] - EDGE && x <= b[3] + EDGE && y >= b[1] - EDGE_Y && y <= b[4] + EDGE_Y && z >= b[2] - EDGE && z <= b[5] + EDGE) return true;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof Creeper && e.isAlive() && e.isInvisible() && e.distanceToSqr(mc.player) <= 24 * 24) return true;
		}
		return false;
	}

	private static void grow(double x, double y, double z) {
		double[] b = mistBox;
		if (b == null) {
			mistBox = new double[]{x, y, z, x, y, z};
			return;
		}
		b[0] = Math.min(b[0], x);
		b[1] = Math.min(b[1], y);
		b[2] = Math.min(b[2], z);
		b[3] = Math.max(b[3], x);
		b[4] = Math.max(b[4], y);
		b[5] = Math.max(b[5], z);
	}

	private static boolean lowHealth;

	/**
	 * Low health in the Mist (1.56.10): "LOW HEALTH" stands as long as you are at 15% or less, with one ping when it starts. The share
	 * is the one of Minecraft's own hearts (Hypixel scales them with your health).
	 */
	private static void lowHealth(Minecraft mc) {
		boolean low = false;
		if (inMist && GlassConfig.get().ghostLowHealth) {
			float max = mc.player.getMaxHealth(), hp = mc.player.getHealth();
			low = max > 0 && hp > 0 && hp <= max * 0.15f;
			if (low) {
				dev.skyglass.gui.Titles.holdTop("LOW HEALTH", Math.max(1, Math.round(hp / max * 100)) + "%", 0xFF5555);
				if (!lowHealth) dev.skyglass.sound.Tones.play(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 1f, 0.6f);
			}
		}
		lowHealth = low;
	}

	/** A ghost near you outlined in ice blue through walls (Outline through walls; a box instead only with ESP boxes on). */
	public static int glowColor(Entity e) {
		GlassConfig cfg = GlassConfig.get();
		if (!inMist || !cfg.ghostEsp || cfg.espBoxes || !(e instanceof Creeper) || GHOSTS.isEmpty()) return -1;
		return GHOSTS.contains(e) ? 0x9FE7FF : -1;
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null) {
			inMist = false;
			lastTickAt = 0;
			GhostSuction.clear();
			return;
		}
		GhostSuction.tick(mc);
		lowHealth(mc); // every tick: the warning is there and gone with its cause
		// a ghost that began to die this tick: the Vacuum pulls it in (4.10), or it gets its puff (1.56.20) - both only with Effects on Full
		boolean pull = GhostSuction.on(), puff = dev.skyglass.gui.Fx.full() && GhostLook.preset() != 0;
		if (inMist && (pull || puff)) {
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof Creeper c && c.deathTime == 1 && c.distanceToSqr(mc.player) < 32 * 32) {
					if (!(pull && GhostSuction.died(mc, c)) && puff) GhostLook.died(c);
				}
			}
		}
		if (++ticks % 10 != 0) return;
		long now = System.currentTimeMillis();
		inMist = mistNow();
		if (lastTickAt > 0 && inMist && now - lastKillAt < 120_000) { // active: in the Mist and killing (two quiet minutes stop the clock)
			long add = Math.min(2000, now - lastTickAt);
			session.activeMs += add;
			total.activeMs += add;
		}
		lastTickAt = now;
		if (inMist) {
			readBestiary();
			GHOSTS.clear(); // the ghosts near you, for their outline: invisible creepers, only in the Mist
			if (GlassConfig.get().ghostEsp || GlassConfig.get().ghostTracer) {
				double r = GlassConfig.get().espRange;
				for (Entity e : mc.level.entitiesForRendering()) {
					if (e instanceof Creeper && e.isAlive() && e.distanceToSqr(mc.player) <= r * r) GHOSTS.add(e);
				}
			}
		} else GHOSTS.clear();
		if (wasInMist && !inMist) recap();
		wasInMist = inMist;
		if (dirty && now - savedAt > 30_000) save();
	}

	// ------------------------------------------------------------------------------------------------ kills --

	/** The bestiary widget of the tab list: "Ghost 17: 2,345/3,000" - the kills that were added since the last look. */
	private static void readBestiary() {
		TabInfo tab = BoardReader.tab();
		if (tab == null) return;
		TabInfo.Widget widget = tab.wPrefix("bestiary");
		if (widget == null) return;
		for (String l : widget.lines()) {
			Matcher m = BESTIARY.matcher(dev.skyglass.util.Rx.noCodes(l));
			if (!m.find()) continue;
			int level = level(m.group(1));
			long k = num(m.group(2)), target = num(m.group(3));
			if (bestiaryKills >= 0) {
				long add = level == bestiaryLevel ? k - bestiaryKills
						: level == bestiaryLevel + 1 ? bestiaryTarget - bestiaryKills + k : 0;
				if (add > 0 && add < 500) {
					long credited = Math.min(add, pendingXpKills);
					pendingXpKills -= credited;
					if (add > credited) kill((int) (add - credited));
					bestiaryAt = System.currentTimeMillis();
				} else if (add < 0 || level < bestiaryLevel) pendingXpKills = 0;
			}
			bestiaryLevel = level;
			bestiaryKills = k;
			bestiaryTarget = target;
			return;
		}
	}

	private static int level(String s) {
		if (s.chars().allMatch(Character::isDigit)) return Integer.parseInt(s);
		int v = 0, prev = 0;
		for (int i = s.length() - 1; i >= 0; i--) {
			int d = switch (s.charAt(i)) {
				case 'I' -> 1;
				case 'V' -> 5;
				case 'X' -> 10;
				default -> 0;
			};
			v += d < prev ? -d : d;
			prev = Math.max(prev, d);
		}
		return v;
	}

	/** The action bar: a new combat XP gain in the Mist is a kill (unless the bestiary widget already counts them). */
	public static void onActionBar(String plain) {
		if (!inMist || plain == null || System.currentTimeMillis() - bestiaryAt < 2_500) return;
		Matcher m = COMBAT_XP.matcher(plain);
		if (!m.find()) return;
		String key = m.group(1) + "|" + m.group(2);
		long now = System.currentTimeMillis();
		if (key.equals(lastXpKey) && now - lastXpAt < 4000) { // the same bar shown again
			lastXpAt = now;
			return;
		}
		lastXpKey = key;
		lastXpAt = now;
		if (bestiaryKills >= 0) pendingXpKills++;
		kill(1);
	}

	private static void kill(int n) {
		long before = session.kills;
		session.kills += n;
		total.kills += n;
		session.sinceSorrow += n;
		total.sinceSorrow += n;
		lastKillAt = System.currentTimeMillis();
		cardAt = 0;
		dirty = true;
		// 3.2, the grind: your pace - the kills of the last minute, in six parts of ten seconds - against the best minute of the session
		int slot = (int) (lastKillAt / 10_000 % PACE.length);
		long stamp = lastKillAt / 10_000;
		if (PACE_AT[slot] != stamp) {
			PACE_AT[slot] = stamp;
			PACE[slot] = 0;
		}
		PACE[slot] += n;
		if (session.kills / 100 > before / 100) killsLitAt = lastKillAt; // every hundred: the kills row lights up
		if (session.kills / 1000 > before / 1000 && GlassConfig.get().ghostCard) // a small moment every thousand ghosts
			LuckShow.pop(dev.skyglass.util.Num.grouped(session.kills / 1000 * 1000) + " ghosts this session", 0x9FE7FF, Icons.of(id("Sorrow")));
	}

	private static final int[] PACE = new int[6];
	private static final long[] PACE_AT = new long[6];
	private static int bestMinute;
	private static long killsLitAt;

	/** Kills in the last minute. */
	private static int paceNow(long now) {
		long stamp = now / 10_000;
		int sum = 0;
		for (int i = 0; i < PACE.length; i++) if (stamp - PACE_AT[i] < PACE.length) sum += PACE[i];
		return sum;
	}

	// ------------------------------------------------------------------------------------------------ drops --

	/** A chat line without colour codes. True when it was a ghost drop (its own moment: the usual drop show is left out). */
	public static boolean onChat(String t) {
		if (t == null) return false;
		// only a line that can be it is cleaned and matched (this runs for every chat line)
		Matcher powder = t.indexOf("owder") < 0 && t.indexOf("OWDER") < 0 ? null : GHOST_POWDER.matcher(SPACES.matcher(dev.skyglass.util.Rx.noCodes(t).strip()).replaceAll(" "));
		if (powder != null && powder.matches()) {
			try {
				long amount = Long.parseLong(powder.group(1).replace(",", ""));
				if (amount <= 0) return false;
				// The server message is the credited reward: do not multiply powder buffs again.
				session.mithrilPowder += amount;
				total.mithrilPowder += amount;
				powderLitAt = System.currentTimeMillis();
				lastKillAt = powderLitAt;
				cardAt = 0;
				dirty = true;
			} catch (NumberFormatException ignored) {
				return false;
			}
			return true;
		}
		Matcher m = CASH.matcher(t);
		if (m.find()) {
			long c = num(m.group(1));
			all().coins(c);
			session.coins += c;
			total.coins += c;
			session.bags++;
			total.bags++;
			MONEY.coins(c);
			dirty = true;
			if (GlassConfig.get().dropFly) DropFly.show(new ItemStack(Items.GOLD_NUGGET), "+" + dev.skyglass.util.Num.grouped(c) + " coins", "Bag of Cash", 0xFFC93A, true);
			GhostMoney.burst(c, true, 1000); // the coins rush into the card once the bag has turned
			if (GhostMoney.on()) hold(1000 + 700);
			return true;
		}
		m = COMBO.matcher(t);
		if (m.find()) {
			long c = num(m.group(1));
			if (inMist || debugMist) {
				session.bestCombo = Math.max(session.bestCombo, c);
				if (c > total.bestCombo) {
					total.bestCombo = c;
					if (c >= 50) LuckShow.pop("Best kill combo: " + dev.skyglass.util.Num.grouped(c), 0xFFD76B, null);
				}
				dirty = true;
			}
			return false;
		}
		m = DROP.matcher(t);
		if (!m.matches()) return false;
		// Hypixel puts a glyph of its own font in front of some names ("RARE DROP! ☘ Fine Jade Gemstone"): it is no part of the name
		String item = Icons.clean(m.group(1));
		boolean ghostDrop = false;
		for (String d : DROPS) if (d.equalsIgnoreCase(item)) ghostDrop = true;
		if (!ghostDrop && !inMist) return false;
		if (m.group(2) != null) {
			long mf = Long.parseLong(m.group(2));
			session.mfSum += mf;
			session.mfCount++;
			total.mfSum += mf;
			total.mfCount++;
		}
		dirty = true;
		// 3.2: a gemstone a ghost dropped (Flawed, Fine ...) is told in the chat like any drop. With the glyph in its name it found neither
		// its id nor its row - it was counted nowhere. It is a gemstone row now; the item arriving in the inventory or the sacks a moment
		// later is the same one, not a second (CHAT_GEMS)
		String gemId = GhostGems.id(null, item);
		if (gemId != null) {
			long now = System.currentTimeMillis();
			gain(gemId, item, 1);
			GEM_LIT.put(gemId, now);
			long[] credit = CHAT_GEMS.computeIfAbsent(gemId, k -> new long[2]);
			if (now - credit[1] > 60_000) credit[0] = 0;
			credit[0]++;
			credit[1] = now;
			Matcher gm = GEM.matcher(gemId);
			boolean fine = gm.matches() && !gm.group(1).equals("ROUGH") && !gm.group(1).equals("FLAWED");
			ItemStack gpic = Icons.of(gemId);
			if (fine && gpic != null) {
				GhostMoney.burst(dev.skyglass.track.Tracker.price(gemId), false, 600, gpic, dev.skyglass.mining.GemColors.bright(gm.group(2)));
				if (GhostMoney.on()) hold(600 + 700);
			}
			GhostMoney.pulse(gm.matches() ? dev.skyglass.mining.GemColors.bright(gm.group(2)) : TINT, false);
			cardAt = 0;
			return true;
		}
		all().gain(id(item), item, 1);
		session.drops.merge(item, 1L, Long::sum);
		total.drops.merge(item, 1L, Long::sum);
		MONEY.gain(id(item), item, 1);
		dev.skyglass.replay.Replay.gain(id(item), item, 1);
		String id = id(item);
		ItemStack pic = Icons.of(id);
		int rgb = colorOf(id);
		String sub = "";
		boolean big = item.equalsIgnoreCase("Sorrow") || item.equalsIgnoreCase("Ghostly Boots");
		if (item.equalsIgnoreCase("Sorrow")) {
			long after = total.sinceSorrow;
			boolean fastest = after > 0 && (total.fastestSorrow == 0 || after < total.fastestSorrow);
			if (after > 0) sub = "after " + dev.skyglass.util.Num.grouped(after) + " kills" + (fastest ? " - fastest ever!" : "");
			// 3.2, the grind: how this Sorrow came compared with your usual distance stands on the card for a minute
			long had = total.drop("Sorrow") - 1, usual = had > 0 ? Math.max(1, (total.kills - after) / had) : 0;
			if (fastest && had > 0) luck("Fastest Sorrow ever: " + dev.skyglass.util.Num.grouped(after) + " kills");
			else if (usual > 0 && after > 0 && after * 3 <= usual) luck("Lucky! Sorrow after only " + dev.skyglass.util.Num.grouped(after) + " kills");
			else if (usual > 0 && after >= usual * 2) luck("Dry streak over after " + dev.skyglass.util.Num.grouped(after) + " kills");
			if (fastest) total.fastestSorrow = after;
			total.longestDry = Math.max(total.longestDry, after);
			lastSorrowAfter = after;
			session.sinceSorrow = 0;
			total.sinceSorrow = 0;
		} else if (session.activeMs > 60_000) {
			double h = session.activeMs / 3_600_000.0;
			sub = String.format(Locale.ROOT, "%.1f/h this session", session.drop(item) / h);
		}
		// The common Ghost drops share one compact pickup animation. Keep the larger rare-drop effects separate from its size.
		boolean fly = item.equalsIgnoreCase("Sorrow") || item.equalsIgnoreCase("Plasma") || item.equalsIgnoreCase("Volta")
				|| item.equalsIgnoreCase("Ghostly Boots");
		boolean largeFly = item.equalsIgnoreCase("Ghostly Boots");
		if (GlassConfig.get().dropFly && fly) DropFly.show(pic, "+1 " + item, sub, rgb, largeFly);
		GhostMoney.burst(dev.skyglass.track.Tracker.price(id), big, big ? 1000 : 600); // and bursts into coins that fly into the card
		if (GhostMoney.on()) hold((big ? 1000 : 600) + 700); // the number counts up as they arrive
		GhostMoney.pulse(rgb, big); // 3.2: every drop breathes its colour in from the screen's edge; a rare one also sends a ring out
		if (big) {
			flashAt = System.currentTimeMillis();
			flashRgb = rgb;
		}
		cardAt = 0;
		return true;
	}

	/** Gemstones the chat told of ({@link #onChat}): id -> {how many are still to arrive as items, when the last was told}. */
	private static final Map<String, long[]> CHAT_GEMS = new HashMap<>();
	/** After how many kills the last Sorrow came (for the chat line, whichever reads the line first). */
	private static long lastSorrowAfter;
	/** The card's edge lights up in a rare drop's colour. */
	private static long flashAt;
	private static int flashRgb;
	/** A gold line on the card for a minute: a lucky Sorrow, a dry streak that ended. */
	private static String luckText = "";
	private static long luckAt;

	private static void luck(String text) {
		luckText = text;
		luckAt = System.currentTimeMillis();
	}

	/** Kills since the last Sorrow as the chat line tells it: the count before it was set back. */
	static long sorrowAfter() {
		return total.sinceSorrow > 0 ? total.sinceSorrow : lastSorrowAfter;
	}

	static boolean fastestSorrow(long after) {
		return after > 0 && (total.fastestSorrow == 0 || after <= total.fastestSorrow);
	}

	/** The colour a drop is written in: a gemstone's own, else its rarity's. */
	static int colorOfName(String name) {
		String gem = GhostGems.id(null, name);
		Matcher gm = gem == null ? null : GEM.matcher(gem);
		if (gm != null && gm.matches()) return dev.skyglass.mining.GemColors.bright(gm.group(2));
		return colorOf(id(name));
	}

	// ------------------------------------------------------------------------------------------------ gemstones and shards --

	/** "ROUGH_RUBY_GEM", "FINE_JADE_GEM" ...: {quality, gem}. */
	private static final Pattern GEM = Pattern.compile("^(ROUGH|FLAWED|FINE|FLAWLESS|PERFECT)_([A-Z]+)_GEM$");
	/** When each kind of gemstone last came in (its row lights up). */
	private static final Map<String, Long> GEM_LIT = new HashMap<>();
	private static long shardLitAt;

	/**
	 * An item count changed (track/Tracker, from the inventory and the sacks): in the Mist a gemstone - the Gemstone Gauntlet drops them
	 * from ghosts - counts into the session. A Fine one (dropped, or compacted from Rough and Flawed in your sack) gets its own show: it
	 * turns in the middle of the screen and splinters into small gems of its colour that fly into the money (1.56.17).
	 */
	public static void onItem(String key, String name, long delta) {
		if (!inMist || key == null || delta == 0) return;
		// 3.2: the sacks' "[Sacks]" line may give "ROUGH_JADE_GEMSTONE" (its name in capitals) instead of the id - one id for both ways in
		String id = GhostGems.id(key, name);
		if (id == null) return;
		key = id;
		Matcher m = GEM.matcher(key);
		if (!m.matches()) return;
		if (delta > 0) { // the chat told of this one already ("RARE DROP! Fine Jade Gemstone"): the item arriving is no second drop
			long[] credit = CHAT_GEMS.get(key);
			if (credit != null && credit[0] > 0 && System.currentTimeMillis() - credit[1] < 60_000) {
				long take = Math.min(credit[0], delta);
				credit[0] -= take;
				delta -= take;
				if (delta == 0) return;
			}
		}
		gain(key, name, delta); // minus too: the Rough and Flawed the Personal Compactor turns into Fine
		if (delta <= 0) return;
		GEM_LIT.put(key, System.currentTimeMillis()); // every new gemstone lights its row
		cardAt = 0;
		if (!m.group(1).equals("FINE")) return;
		ItemStack pic = Icons.of(key);
		int rgb = dev.skyglass.mining.GemColors.bright(m.group(2));
		if (pic != null) {
			GhostMoney.burst(dev.skyglass.track.Tracker.price(key) * delta, false, 600, pic, rgb);
			if (GhostMoney.on()) hold(600 + 700);
		}
	}

	/** A shard came in (foraging/Shards): a Ghost Shard in the Mist is part of the session and flies in like a drop. */
	public static boolean onShard(String name, int n, String id, ItemStack icon) {
		if (!inMist || !name.equalsIgnoreCase("Ghost")) return false;
		shardLitAt = System.currentTimeMillis();
		gain(id, "Ghost Shard", n);
		GhostMoney.burst(dev.skyglass.track.Tracker.price(id) * n, false, 600, icon, 0x9FE7FF);
		if (GhostMoney.on()) hold(600 + 700);
		return true;
	}

	/** A drop's item id by its name, looked up once ("Ghostly Boots" is GHOST_BOOTS, not the name in capitals). */
	private static final Map<String, String> IDS = new HashMap<>();

	private static String id(String name) {
		String got = IDS.get(name);
		if (got != null) return got;
		String id = Icons.idOf(name);
		if (id == null) id = ForgeData.idOf(name);
		if (id == null) id = name.toUpperCase(Locale.ROOT).replace(' ', '_');
		IDS.put(name, id);
		return id;
	}

	private static int colorOf(String id) {
		return Rarity.rgbOf(Icons.tier(id), 0x9FE7FF);
	}

	/** You left the Mist: a short look back at the session. */
	private static void recap() {
		if (session.kills < 50 || !GlassConfig.get().ghostCard) return;
		StringBuilder b = new StringBuilder(dev.skyglass.util.Num.grouped(session.kills) + " kills");
		for (String d : DROPS) if (session.drop(d) > 0) b.append(" · ").append(session.drop(d)).append(' ').append(d);
		if (session.coins > 0) b.append(" · ").append(dev.skyglass.util.Num.grouped(session.coins)).append(" coins");
		LuckShow.line("Ghost session", b.toString(), 0x9FE7FF, Icons.of(id("Sorrow")), 0, false, false);
		save();
	}

	/** {@code /skyglass ghosts reset}: a new session (the all-time numbers stay). */
	public static void reset() {
		session = new Stats();
		MONEY.reset();
		GEM_LIT.clear();
		CHAT_GEMS.clear();
		java.util.Arrays.fill(PACE, 0);
		bestMinute = 0;
		luckText = "";
		lastKillAt = 0;
		cardAt = 0;
	}

	// ------------------------------------------------------------------------------------------------ the card --

	private static final int TINT = 0x9FE7FF;
	private static long cardAt;
	private static long powderLitAt;

	/**
	 * Whether the Ghosts card is the tracker right now - in the Mist, and for a minute after you left it. The other money cards stay away
	 * then (1.56.10): one card, not two on top of each other; the drops' worth stands on this one.
	 */
	public static boolean tracking() {
		return GlassConfig.get().ghostCard && (inMist || (session.kills > 0 && System.currentTimeMillis() - lastKillAt <= 60_000));
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.screen() != null) return;
		reach(g, mc);
	}

	/** Ghost grinding as a money making method: its card stands in {@link dev.skyglass.mmm.MoneyHud} (4.16). */
	public static final dev.skyglass.mmm.Method METHOD = new dev.skyglass.mmm.Method() {
		@Override public String key() {
			return "ghosts";
		}

		@Override public boolean active(long now) {
			return tracking();
		}

		@Override public boolean any() {
			return GlassConfig.get().ghostCard && (session.kills > 0 || GlassConfig.get().trackerAllTime && total.kills > 0 && lastKillAt > 0);
		}

		@Override public long activityAt() {
			return lastKillAt;
		}

		@Override public dev.skyglass.ui.Widget card(long now, Font font) {
			// worked out once a second - and ten times a second while the money still counts up to what a drop brought
			boolean all = GlassConfig.get().trackerAllTime;
			if (card == null || all != cardAll || now - cardAt > ((all ? ALL : MONEY).counting(now) ? 100 : 1000)) card = build(now, font, all);
			return card;
		}

		@Override public int[] spot(GuiGraphicsExtractor g) {
			return new int[] {Math.round(g.guiWidth() * 0.215f), Math.round(g.guiHeight() * 0.084f)};
		}
	};

	private static dev.skyglass.ui.Widget card;
	private static boolean cardAll;
	private static ItemStack bagIcon;
	private static final int WIDTH = 184, GOLD = 0xFFD25A, GREEN = 0x6BE68A, MAX_GEM_ROWS = 8;

	/** A drop's colour for the card: a little lighter, so it reads on the glass. */
	private static int bright(int rgb) {
		return 0xFF000000 | dev.skyglass.ui.Bands.readable(rgb);
	}

	/**
	 * The card: the money the session made, counting up as a drop pays in, and the kills; then what was dropped - each drop and from Flawed up each kind
	 * of gemstone a line with its picture, in its own colour, with what it is worth and how many, the Rough ones together -; then how the grind goes:
	 * your pace against your best minute, the way to the next goal, the way to the next Sorrow - and for a minute a gold line when something special
	 * happened. A line glows when it just got more. {@code all}: the numbers of all time instead of the session's. 7.12.2026: in the scoreboard's look.
	 */
	private static Widget build(long now, Font font, boolean all) {
		cardAt = now;
		cardAll = all;
		GlassConfig cfg = GlassConfig.get();
		MONEY.update(session.activeMs, all); // for its records it counts on, whatever is shown
		MoneySession money = all ? all() : MONEY;
		Stats of = all ? total : session;
		if (all) money.update(of.activeMs);
		boolean goals = cfg.mmmGoals, rates = of.activeMs >= 60_000;
		double h = Math.max(1 / 60.0, of.activeMs / 3_600_000.0);
		Widget w = Widget.of("ghosts", Signs.GHOST, TINT, "Ghosts", WIDTH).trailing(all ? "all time · " + Grind.time(of.activeMs) : Grind.time(of.activeMs) + (inMist ? "" : " · paused"));
		MoneyCards.money(w, money, now, goals, flashAt, flashRgb);
		w.row("Kills", Num.grouped(of.kills), rates ? Num.grouped(Math.round(of.kills / h)) + "/h" : "").sign(Signs.SWORD).lit(killsLitAt);
		if (of.mithrilPowder > 0) // only once a ghost left some
			w.row(null, "Mithril Powder", Ui.FIELD, Num.grouped(of.mithrilPowder), rates ? Num.grouped(Math.round(of.mithrilPowder / h)) + "/h" : "", 0xFF000000 | Hues.GOOD).sign(Signs.POWDER).lit(powderLitAt);

		w.band(Signs.BAG, "Drops", Hues.MONEY);
		for (String d : DROPS) { // the two that matter are there from the start
			long n = of.drop(d);
			if (n == 0 && !d.equals("Sorrow") && !d.equals("Plasma")) continue;
			String id = id(d);
			double value = 0;
			long at = 0;
			for (MoneySession.Line l : money.lines()) if (l.id().equals(id)) {
				value = l.value();
				at = l.changedAt();
			}
			w.item(Icons.of(id), d, n == 0 ? Ui.SECONDARY : bright(colorOf(id)), value >= 1 ? Prices.fmt(value) : "-", n + "×" + (n > 0 && d.equals("Sorrow") && rates ? "  " + rate(n, h) : ""),
					0xFF000000 | Hues.COINS).share(money.profit() > 0 ? value / money.profit() : 0).lit(at);
		}
		if (of.bags > 0) {
			if (bagIcon == null) bagIcon = new ItemStack(Items.GOLD_NUGGET);
			w.item(bagIcon, "Bag of Cash", 0xFFFFC93A, Prices.fmt(of.coins), of.bags + "×", 0xFF000000 | Hues.COINS).share(money.profit() > 0 ? of.coins / money.profit() : 0);
		}
		double shardValue = 0;
		long shards = 0;
		for (MoneySession.Line l : money.lines()) if (l.name().equals("Ghost Shard")) {
			shardValue += l.value();
			shards += l.count();
		}
		if (shards > 0) w.item(Icons.of(dev.skyglass.foraging.Shards.idOfShard("Ghost")), "Ghost Shard", 0xFF000000 | TINT, shardValue >= 1 ? Prices.fmt(shardValue) : "-", shards + "×",
				0xFF000000 | Hues.COINS).lit(shardLitAt);

		// Flawed, Fine and better each on a line of their own (what you have of them - the Personal Compactor's work counted in)
		w.band(Signs.GEM, "Gemstones", Hues.POWDER);
		long rough = 0, roughAt = 0;
		double roughValue = 0, restValue = 0;
		String roughId = null;
		int gemRows = 0, rest = 0;
		for (MoneySession.Line l : money.lines()) { // the most valuable first
			Matcher gm = GEM.matcher(l.id());
			if (!gm.matches() || l.count() <= 0) continue;
			if (gm.group(1).equals("ROUGH")) {
				rough += l.count();
				roughValue += l.value();
				roughAt = Math.max(roughAt, GEM_LIT.getOrDefault(l.id(), 0L));
				if (roughId == null) roughId = l.id();
				continue;
			}
			if (gemRows >= MAX_GEM_ROWS) {
				rest++;
				restValue += l.value();
				continue;
			}
			gemRows++;
			String quality = gm.group(1).charAt(0) + gm.group(1).substring(1).toLowerCase(Locale.ROOT);
			String gem = gm.group(2).charAt(0) + gm.group(2).substring(1).toLowerCase(Locale.ROOT);
			MoneyCards.item(w, l.id(), quality + " " + gem, l.count(), l.value(), money.profit()).lit(GEM_LIT.getOrDefault(l.id(), 0L));
		}
		if (rough > 0) w.item(Icons.of(roughId), "Rough gemstones", MoneyCards.QUIET, roughValue >= 1 ? Prices.fmt(roughValue) : "-", Num.grouped(rough) + "×", 0xFF000000 | Hues.COINS).lit(roughAt);
		if (rest > 0) MoneyCards.rest(w, rest, restValue);

		w.band(Signs.CHART, "The grind", TINT);
		// the kills of the last minute against your best minute - gold while you are at your best
		int cur = paceNow(now);
		if (session.activeMs >= 60_000) bestMinute = Math.max(bestMinute, cur);
		if (bestMinute >= 5) {
			boolean hot = cur >= 10 && cur >= bestMinute * 0.9f;
			w.bar(null, hot ? "On fire" : "Pace", hot ? 0xFF000000 | GOLD : MoneyCards.QUIET, cur + "/min", "best " + bestMinute, cur / (float) bestMinute, hot ? GOLD : TINT).sign(hot ? Signs.FLAME : Signs.BOLT, hot ? GOLD : TINT);
		}
		if (goals) MoneyCards.goal(w, money, TINT);
		// the way to the next Sorrow: gold once you are past your usual distance - it is due
		long sorrows = total.drop("Sorrow");
		long usual = sorrows > 0 ? Math.max(1, (total.kills - total.sinceSorrow) / sorrows) : 0;
		boolean due = usual > 0 && total.sinceSorrow >= usual;
		if (usual > 0) w.bar(null, due ? "Sorrow is due" : "Since Sorrow", due ? 0xFF000000 | GOLD : MoneyCards.QUIET, Num.grouped(total.sinceSorrow), "⌀ " + Num.grouped(usual),
				total.sinceSorrow / (float) usual, due ? GOLD : TINT).sign(Signs.HOURGLASS, due ? GOLD : TINT);
		String badge = !luckText.isEmpty() && now - luckAt < 60_000 ? luckText : goals ? money.badge(now) : "";
		if (!badge.isEmpty()) MoneyCards.badge(w, badge).lit(luckAt);
		List<String> parts = new ArrayList<>();
		if (of.mfCount > 0) parts.add("MF ⌀ " + of.mfSum / of.mfCount + "%");
		if (of.bestCombo > 0) parts.add("combo " + Num.grouped(of.bestCombo));
		if (total.fastestSorrow > 0) parts.add("fastest Sorrow " + Num.grouped(total.fastestSorrow));
		if (!parts.isEmpty()) w.foot(String.join(" · ", parts));
		return w.layout(font);
	}

	private static String rate(long n, double hours) {
		double r = n / hours;
		return (r >= 100 ? dev.skyglass.util.Num.grouped(Math.round(r)) : String.format(Locale.ROOT, "%.1f", r)) + "/h";
	}

	// ------------------------------------------------------------------------------------------------ the outline --

	/** The ghosts near you, outlined through walls (they are invisible); gone at once with the ghost. */
	public static void emit() {
		if (!inMist || GHOSTS.isEmpty()) return;
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		Entity nearest = null;
		double nearestSq = Double.MAX_VALUE;
		for (Entity e : GHOSTS) {
			if (!e.isAlive() || dev.skyglass.world.EspLive.gone(e)) continue;
			if (cfg.ghostEsp && cfg.espBoxes) Gizmos.cuboid(e.getBoundingBox().inflate(0.05), GizmoStyle.strokeAndFill(0xFF9FE7FF, 2f, 0x149FE7FF)).setAlwaysOnTop();
			double d = mc.player == null ? Double.MAX_VALUE : e.distanceToSqr(mc.player);
			if (d < nearestSq) {
				nearestSq = d;
				nearest = e;
			}
		}
		// a thin line to the nearest ghost (1.56.14) - not to one you already stand at
		if (cfg.ghostTracer && nearest != null && nearestSq > 12 && mc.player != null) {
			net.minecraft.world.phys.Vec3 look = mc.player.getViewVector(1f);
			net.minecraft.world.phys.Vec3 from = mc.gameRenderer.mainCamera().position().add(look.scale(0.6)).add(0, -0.08, 0);
			Gizmos.line(from, nearest.position().add(0, nearest.getBbHeight() * 0.5, 0), 0xFF9FE7FF, 2f).setAlwaysOnTop();
		}
	}

	/**
	 * The crosshair says when a hit lands (1.56.14): four short green strokes around it while a ghost is under it and within reach.
	 * Ghosts are hard to judge by eye - this is what the game itself would hit with a click. You still click.
	 */
	private static void reach(GuiGraphicsExtractor g, Minecraft mc) {
		if (!inMist || !GlassConfig.get().ghostReach) return;
		if (!(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit) || !(hit.getEntity() instanceof Creeper c) || !c.isAlive()) return;
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2, col = 0xFF6BE68A;
		g.fill(cx - 9, cy - 1, cx - 5, cy, col);
		g.fill(cx + 4, cy - 1, cx + 8, cy, col);
		g.fill(cx - 1, cy - 9, cx, cy - 5, col);
		g.fill(cx - 1, cy + 4, cx, cy + 8, col);
	}

	// ------------------------------------------------------------------------------------------------ helpers --

	private static long num(String s) {
		try {
			return Math.round(Double.parseDouble(s.replace(",", "")));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static void save() {
		dirty = false;
		savedAt = System.currentTimeMillis();
		try {
			dev.skyglass.util.Saver.write(file, GSON.toJson(total));
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Ghost numbers could not be saved: {}", e.toString());
		}
	}

	/** Writes the all-time numbers now (the game is closing). */
	public static void flush() {
		dev.skyglass.mmm.MoneyRecords.flush();
		if (dirty) save();
		dev.skyglass.util.Saver.flush();
	}
}
