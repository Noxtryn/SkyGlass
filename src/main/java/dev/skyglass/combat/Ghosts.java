package dev.skyglass.combat;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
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
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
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
 * (the profit card stays away there);</li>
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
		long bestCombo;
		long sinceSorrow;
		long fastestSorrow;
		long longestDry;
		long mfSum;
		long mfCount;
		long activeMs;
		Map<String, Long> drops = new HashMap<>();

		long drop(String name) {
			Long n = drops.get(name);
			return n == null ? 0 : n;
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	/** The money side of the session (1.56.15): drops at their price, goals, records - shared by every money making method. */
	private static final dev.skyglass.mmm.MoneySession MONEY = new dev.skyglass.mmm.MoneySession("Ghosts", 0x9FE7FF);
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
	private static int ticks;
	private static String lastXpKey = "";
	private static long lastXpAt;
	private static int bestiaryLevel = -1;
	private static long bestiaryKills = -1;
	private static long bestiaryAt;
	private static final List<Entity> GHOSTS = new ArrayList<>();

	public static void init() {
		file = GlassConfig.dir().resolve("ghosts.json");
		try {
			if (Files.exists(file)) {
				Stats s = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Stats.class);
				if (s != null) {
					if (s.drops == null) s.drops = new HashMap<>();
					total = s;
				}
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Ghost numbers could not be read: {}", e.toString());
		}
		ClientTickEvents.END_CLIENT_TICK.register(Ghosts::tick);
	}

	/** Whether you are in the Mist right now (worked out a few times a second). */
	public static boolean inMist() {
		return inMist;
	}

	private static boolean mistNow() {
		if (debugMist) return true;
		BoardState st = BoardReader.state();
		return st != null && st.location != null && st.location.toLowerCase(Locale.ROOT).contains("the mist");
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
				if (!lowHealth) mc.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 1f, 0.6f);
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
		if (mc.player == null || mc.level == null) return;
		lowHealth(mc); // every tick: the warning is there and gone with its cause
		if (inMist && dev.skyglass.gui.Fx.full() && GhostLook.preset() != 0) { // a ghost that began to die this tick: its puff (1.56.20)
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof Creeper c && c.deathTime == 1 && c.distanceToSqr(mc.player) < 32 * 32) GhostLook.died(c);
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
			if (ticks % 40 == 0) readBestiary();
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
		for (String l : tab.lines("bestiary")) {
			Matcher m = BESTIARY.matcher(l);
			if (!m.find()) continue;
			int level = level(m.group(1));
			long k = num(m.group(2));
			if (bestiaryKills >= 0) {
				long add = level == bestiaryLevel ? k - bestiaryKills : level > bestiaryLevel ? k : 0;
				if (add > 0 && add < 500) kill((int) add);
			}
			bestiaryLevel = level;
			bestiaryKills = k;
			bestiaryAt = System.currentTimeMillis();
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
		if (!inMist || plain == null || System.currentTimeMillis() - bestiaryAt < 15_000) return;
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
		kill(1);
	}

	/** For the dev harness: {@code n} kills. */
	public static void debugKills(int n) {
		kill(n);
	}

	/** For the dev harness: {@code secs} seconds of grinding (so the per-hour numbers show without waiting a minute). */
	public static void debugActive(int secs) {
		session.activeMs += secs * 1000L;
		cardAt = 0;
	}

	private static void kill(int n) {
		long before = session.kills;
		session.kills += n;
		total.kills += n;
		session.sinceSorrow += n;
		total.sinceSorrow += n;
		lastKillAt = System.currentTimeMillis();
		dirty = true;
		if (session.kills / 1000 > before / 1000 && GlassConfig.get().ghostCard) // a small moment every thousand ghosts
			LuckShow.pop(fmt(session.kills / 1000 * 1000) + " ghosts this session", 0x9FE7FF, Icons.of(id("Sorrow")));
	}

	// ------------------------------------------------------------------------------------------------ drops --

	/** A chat line without colour codes. True when it was a ghost drop (its own moment: the usual drop show is left out). */
	public static boolean onChat(String t) {
		Matcher m = CASH.matcher(t);
		if (m.find()) {
			long c = num(m.group(1));
			session.coins += c;
			total.coins += c;
			session.bags++;
			total.bags++;
			MONEY.coins(c);
			dirty = true;
			if (GlassConfig.get().dropFly) DropFly.show(new ItemStack(Items.GOLD_NUGGET), "+" + fmt(c) + " coins", "Bag of Cash", 0xFFC93A, true);
			GhostMoney.burst(c, true, 1000); // the coins rush into the card once the bag has turned
			if (GhostMoney.on()) MONEY.hold(1000 + 700);
			return true;
		}
		m = COMBO.matcher(t);
		if (m.find()) {
			long c = num(m.group(1));
			if (inMist || debugMist) {
				session.bestCombo = Math.max(session.bestCombo, c);
				if (c > total.bestCombo) {
					total.bestCombo = c;
					if (c >= 50) LuckShow.pop("Best kill combo: " + fmt(c), 0xFFD76B, null);
				}
				dirty = true;
			}
			return false;
		}
		m = DROP.matcher(t);
		if (!m.matches()) return false;
		String item = m.group(1).strip();
		boolean ghostDrop = false;
		for (String d : DROPS) if (d.equalsIgnoreCase(item)) ghostDrop = true;
		if (!ghostDrop && !inMist) return false;
		session.drops.merge(item, 1L, Long::sum);
		total.drops.merge(item, 1L, Long::sum);
		MONEY.gain(id(item), item, 1);
		if (m.group(2) != null) {
			long mf = Long.parseLong(m.group(2));
			session.mfSum += mf;
			session.mfCount++;
			total.mfSum += mf;
			total.mfCount++;
		}
		dirty = true;
		String id = id(item);
		ItemStack pic = Icons.of(id);
		int rgb = colorOf(id);
		String sub = "";
		boolean big = item.equalsIgnoreCase("Sorrow") || item.equalsIgnoreCase("Ghostly Boots");
		if (item.equalsIgnoreCase("Sorrow")) {
			long after = total.sinceSorrow;
			boolean fastest = after > 0 && (total.fastestSorrow == 0 || after < total.fastestSorrow);
			if (after > 0) sub = "after " + fmt(after) + " kills" + (fastest ? " - fastest ever!" : "");
			if (fastest) total.fastestSorrow = after;
			total.longestDry = Math.max(total.longestDry, after);
			session.sinceSorrow = 0;
			total.sinceSorrow = 0;
		} else if (session.activeMs > 60_000) {
			double h = session.activeMs / 3_600_000.0;
			sub = String.format(Locale.ROOT, "%.1f/h this session", session.drop(item) / h);
		}
		if (GlassConfig.get().dropFly) DropFly.show(pic, "+1 " + item, sub, rgb, big); // without a picture: the words alone
		GhostMoney.burst(dev.skyglass.track.Tracker.price(id), big, big ? 1000 : 600); // and bursts into coins that fly into the card
		if (GhostMoney.on()) MONEY.hold((big ? 1000 : 600) + 700); // the number counts up as they arrive
		return true;
	}

	// ------------------------------------------------------------------------------------------------ gemstones and shards --

	/** "ROUGH_RUBY_GEM", "FINE_JADE_GEM" ...: {quality, gem}. */
	private static final Pattern GEM = Pattern.compile("^(ROUGH|FLAWED|FINE|FLAWLESS|PERFECT)_([A-Z]+)_GEM$");
	/** When each kind of gemstone last came in (its row lights up). */
	private static final Map<String, Long> GEM_LIT = new HashMap<>();
	private static long shardsSession, shardLitAt;

	/**
	 * An item count changed (track/Tracker, from the inventory and the sacks): in the Mist a gemstone - the Gemstone Gauntlet drops them
	 * from ghosts - counts into the session. A Fine one (dropped, or compacted from Rough and Flawed in your sack) gets its own show: it
	 * turns in the middle of the screen and splinters into small gems of its colour that fly into the money (1.56.17).
	 */
	public static void onItem(String key, String name, long delta) {
		if (!inMist || key == null || delta == 0) return;
		Matcher m = GEM.matcher(key);
		if (!m.matches()) return;
		MONEY.gain(key, name, delta);
		if (delta <= 0 || !m.group(1).equals("FINE")) return;
		ItemStack pic = Icons.of(key);
		int rgb = gemColor(m.group(2));
		String gem = m.group(2).charAt(0) + m.group(2).substring(1).toLowerCase(Locale.ROOT);
		GEM_LIT.put(gem, System.currentTimeMillis());
		if (GlassConfig.get().dropFly) DropFly.show(pic, "+" + delta + " Fine " + gem, "Gemstone", rgb, false);
		if (pic != null) {
			GhostMoney.burst(dev.skyglass.track.Tracker.price(key) * delta, false, 600, pic, rgb);
			if (GhostMoney.on()) MONEY.hold(600 + 700);
		}
	}

	/** A shard came in (foraging/Shards): a Ghost Shard in the Mist is part of the session and flies in like a drop. */
	public static boolean onShard(String name, int n, String id, ItemStack icon) {
		if (!inMist || !name.equalsIgnoreCase("Ghost")) return false;
		shardsSession += n;
		shardLitAt = System.currentTimeMillis();
		MONEY.gain(id, "Ghost Shard", n);
		if (GlassConfig.get().dropFly) DropFly.show(icon, "+" + n + " Ghost Shard", "", 0x9FE7FF, false);
		GhostMoney.burst(dev.skyglass.track.Tracker.price(id) * n, false, 600, icon, 0x9FE7FF);
		if (GhostMoney.on()) MONEY.hold(600 + 700);
		return true;
	}

	private static int gemColor(String gem) {
		return switch (gem) {
			case "RUBY" -> 0xFF5A5A;
			case "AMBER" -> 0xFFAA2A;
			case "TOPAZ" -> 0xFFE35A;
			case "JADE" -> 0x6BE68A;
			case "SAPPHIRE" -> 0x5AB4FF;
			case "AMETHYST" -> 0xC07AFF;
			case "JASPER" -> 0xFF6AD5;
			case "OPAL" -> 0xF2F2FF;
			case "ONYX" -> 0x8A8A9A;
			case "AQUAMARINE" -> 0x5AF0F0;
			case "CITRINE" -> 0xFFC24A;
			case "PERIDOT" -> 0x9AE65A;
			default -> 0x9FE7FF;
		};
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
		StringBuilder b = new StringBuilder(fmt(session.kills) + " kills");
		for (String d : DROPS) if (session.drop(d) > 0) b.append(" · ").append(session.drop(d)).append(' ').append(d);
		if (session.coins > 0) b.append(" · ").append(fmt(session.coins)).append(" coins");
		LuckShow.line("Ghost session", b.toString(), 0x9FE7FF, Icons.of(id("Sorrow")), 0, false, false);
		save();
	}

	/** {@code /skyglass ghosts reset}: a new session (the all-time numbers stay). */
	public static void reset() {
		session = new Stats();
		MONEY.reset();
		shardsSession = 0;
		GEM_LIT.clear();
		lastKillAt = 0;
		cardAt = 0;
	}

	// ------------------------------------------------------------------------------------------------ the card --

	private static final int TINT = 0x9FE7FF;
	private static long cardAt;

	/**
	 * Whether the Ghosts card is the tracker right now - in the Mist, and for a minute after you left it. The profit card stays away
	 * then (1.56.10): one card, not two on top of each other; the drops' worth stands on this one.
	 */
	public static boolean tracking() {
		return GlassConfig.get().ghostCard && (inMist || (session.kills > 0 && System.currentTimeMillis() - lastKillAt <= 60_000));
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.screen() != null) return;
		reach(g, mc);
		if (!tracking()) return;
		long now = System.currentTimeMillis();
		if (rows == null || now - cardAt > 1000) build(now, mc.font);
		dev.skyglass.mmm.MoneyCard.show(g, mc.font, "ghosts", Math.round(g.guiWidth() * 0.215f), Math.round(g.guiHeight() * 0.084f), MONEY,
				dev.skyglass.ui.Symbols.GHOST, trailing, rows, foot);
	}

	private static List<dev.skyglass.mmm.MoneyCard.Row> rows;
	private static List<String> foot = List.of();
	private static String trailing = "";

	/**
	 * The card, worked out once a second: kills per hour as the big number, a line per drop (count, per hour), the Bag of Cash, a bar
	 * from the last Sorrow towards the usual distance, and MF, combo and the fastest Sorrow at the foot.
	 */
	private static void build(long now, Font font) {
		cardAt = now;
		MONEY.update(session.activeMs);
		double h = Math.max(1 / 60.0, session.activeMs / 3_600_000.0);
		long secs = session.activeMs / 1000;
		trailing = (secs >= 3600 ? secs / 3600 + "h " : "") + (secs / 60 % 60) + "m" + (inMist ? "" : " · paused");
		List<dev.skyglass.mmm.MoneyCard.Row> r = new ArrayList<>();
		r.add(dev.skyglass.mmm.MoneyCard.Row.of(null, "Kills", 0xFFC9D3E3, fmt(session.kills), session.activeMs >= 60_000 ? fmt(Math.round(session.kills / h)) + "/h" : "", 0));
		for (String d : DROPS) { // each drop with what it brought; it lights up in its colour when one comes in
			long n = session.drop(d);
			if (n == 0 && !d.equals("Sorrow") && !d.equals("Plasma")) continue;
			String id = id(d);
			double value = 0;
			long at = 0;
			for (dev.skyglass.mmm.MoneySession.Line l : MONEY.lines()) if (l.id().equals(id)) {
				value = l.value();
				at = l.changedAt();
			}
			r.add(dev.skyglass.mmm.MoneyCard.Row.of(Icons.of(id), n + "× " + d, 0xFF000000 | colorOf(id), value >= 1 ? dev.skyglass.data.Prices.fmt(value) : "-", rate(n, h), at));
		}
		if (session.bags > 0) r.add(dev.skyglass.mmm.MoneyCard.Row.of(null, session.bags + "× Bag of Cash", 0xFFFFC93A, dev.skyglass.data.Prices.fmt(session.coins), "", 0));
		// gemstones (Gemstone Gauntlet): one row per kind, all qualities together; the Fine ones counted in the label
		Map<String, double[]> gems = new java.util.LinkedHashMap<>(); // gem -> {value, fine count}
		Map<String, String> gemIds = new HashMap<>();
		for (dev.skyglass.mmm.MoneySession.Line l : MONEY.lines()) {
			Matcher gm = GEM.matcher(l.id());
			if (!gm.matches() || l.count() == 0) continue;
			String gem = gm.group(2).charAt(0) + gm.group(2).substring(1).toLowerCase(Locale.ROOT);
			double[] gv = gems.computeIfAbsent(gem, k -> new double[2]);
			gv[0] += l.value();
			if (gm.group(1).equals("FINE")) {
				gv[1] += l.count();
				gemIds.put(gem, l.id());
			} else gemIds.putIfAbsent(gem, l.id());
		}
		int gemRows = 0;
		for (Map.Entry<String, double[]> e : gems.entrySet()) {
			if (gemRows++ >= 4) break;
			double[] gv = e.getValue();
			String label = (gv[1] > 0 ? (long) gv[1] + " Fine " : "") + e.getKey();
			r.add(dev.skyglass.mmm.MoneyCard.Row.of(Icons.of(gemIds.get(e.getKey())), label, 0xFF000000 | gemColor(e.getKey().toUpperCase(Locale.ROOT)),
					gv[0] >= 1 ? dev.skyglass.data.Prices.fmt(gv[0]) : "-", "", GEM_LIT.getOrDefault(e.getKey(), 0L)));
		}
		if (shardsSession > 0) {
			double sv = 0;
			for (dev.skyglass.mmm.MoneySession.Line l : MONEY.lines()) if (l.name().equals("Ghost Shard")) sv += l.value();
			r.add(dev.skyglass.mmm.MoneyCard.Row.of(Icons.of(dev.skyglass.foraging.Shards.idOfShard("Ghost")), shardsSession + "× Ghost Shard", 0xFF9FE7FF,
					sv >= 1 ? dev.skyglass.data.Prices.fmt(sv) : "-", rate(shardsSession, h), shardLitAt));
		}
		// the way to the next Sorrow: gold once you are past your usual distance - it is due
		long sorrows = total.drop("Sorrow");
		long usual = sorrows > 0 ? Math.max(1, (total.kills - total.sinceSorrow) / sorrows) : 0;
		boolean due = usual > 0 && total.sinceSorrow >= usual;
		if (usual > 0) r.add(dev.skyglass.mmm.MoneyCard.Row.bar(due ? "Sorrow is due" : "Since Sorrow", due ? 0xFFFFD25A : 0xFFC9D3E3, fmt(total.sinceSorrow), "⌀ " + fmt(usual),
				total.sinceSorrow / (float) usual, due ? 0xFFD25A : 0x9FE7FF));
		rows = r;
		List<String> parts = new ArrayList<>();
		if (session.mfCount > 0) parts.add("MF ⌀ " + session.mfSum / session.mfCount + "%");
		if (session.bestCombo > 0) parts.add("combo " + fmt(session.bestCombo));
		if (total.fastestSorrow > 0) parts.add("fastest Sorrow " + fmt(total.fastestSorrow));
		foot = dev.skyglass.mmm.MoneyCard.foot(font, parts);
	}

	private static String rate(long n, double hours) {
		if (session.activeMs < 60_000) return "";
		double r = n / hours;
		return (r >= 100 ? fmt(Math.round(r)) : String.format(Locale.ROOT, "%.1f", r)) + "/h";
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

	private static String fmt(long n) {
		return String.format(Locale.ROOT, "%,d", n);
	}

	private static void save() {
		dirty = false;
		savedAt = System.currentTimeMillis();
		try {
			Files.writeString(file, GSON.toJson(total), StandardCharsets.UTF_8);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Ghost numbers could not be saved: {}", e.toString());
		}
	}

	/** Writes the all-time numbers now (the game is closing). */
	public static void flush() {
		dev.skyglass.mmm.MoneyRecords.flush();
		if (dirty) save();
	}
}
