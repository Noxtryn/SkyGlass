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
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.hud.HudLayout;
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
 * the coins of the bags, the average Magic Find and the best kill combo;</li>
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

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null) return;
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
			if (GlassConfig.get().ghostEsp) {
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
			dirty = true;
			if (GlassConfig.get().ghostFly) DropFly.show(new ItemStack(Items.GOLD_NUGGET), "+" + fmt(c) + " coins", "Bag of Cash", 0xFFC93A, true);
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
		if (GlassConfig.get().ghostFly && pic != null) DropFly.show(pic, "+1 " + item, sub, rgb, big);
		else if (GlassConfig.get().ghostFly) LuckShow.pop("+1 " + item, rgb, null);
		return true;
	}

	private static String id(String name) {
		String id = ForgeData.idOf(name);
		return id != null ? id : name.toUpperCase(Locale.ROOT).replace(' ', '_');
	}

	private static int colorOf(String id) {
		String tier = Icons.tier(id);
		try {
			if (!tier.isEmpty()) return Rarity.valueOf(tier).rgb;
		} catch (IllegalArgumentException ignored) {
			// an unknown rarity name: the default below
		}
		return 0x9FE7FF;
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
		lastKillAt = 0;
		cardAt = 0;
	}

	// ------------------------------------------------------------------------------------------------ the card --

	/** One row of the card; the label is already cut to the room the numbers leave, the widths measured (once a second, not per frame). */
	private record Line(String id, String label, String count, String rate, int color, int countW, int rateW) {
	}

	private static final int CARD_W = 158;
	private static List<Line> card = List.of();
	private static String cardTitle = "";
	private static int cardTitleW;
	/** The small grey lines under the rows (MF, combo, fastest Sorrow): one, or two when they do not fit in one. */
	private static List<String> cardFoot = List.of();
	private static long cardAt;

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.ghostCard || mc.player == null || mc.gui.screen() != null) return;
		long now = System.currentTimeMillis();
		if (!inMist && (session.kills == 0 || now - lastKillAt > 600_000)) return; // in the Mist, or right after a session
		Font font = mc.font;
		if (now - cardAt > 1000) build(now, font);
		int w = CARD_W, rows = card.size(), h = 20 + rows * 11 + cardFoot.size() * 10 + 3;
		int x = Math.round(g.guiWidth() * 0.215f), y = Math.round(g.guiHeight() * 0.084f); // beside the commissions card (the HUD editor moves it)
		HudLayout.begin(g, "ghosts", x, y, w, h);
		try {
			GlassKit.pane(g, x, y, w, h, 7);
			g.text(font, "Ghosts", x + 8, y + 6, 0xFF9FE7FF, true);
			g.text(font, cardTitle, x + w - 8 - cardTitleW, y + 6, 0x90B8C4D6, dev.skyglass.gui.Theme.textShadow());
			int ly = y + 19;
			for (Line l : card) {
				ItemStack pic = l.id() == null ? null : Icons.of(l.id());
				if (pic != null) {
					g.pose().pushMatrix();
					g.pose().translate(x + 7, ly - 1);
					g.pose().scale(0.625f, 0.625f);
					g.item(pic, 0, 0);
					g.pose().popMatrix();
				}
				g.text(font, l.label(), x + 20, ly, 0xFF000000 | l.color(), dev.skyglass.gui.Theme.textShadow());
				g.text(font, l.rate(), x + w - 8 - l.rateW(), ly, 0x90B8C4D6, dev.skyglass.gui.Theme.textShadow());
				g.text(font, l.count(), x + w - 14 - l.rateW() - l.countW(), ly, 0xFFE4EAF4, dev.skyglass.gui.Theme.textShadow());
				ly += 11;
			}
			for (String f : cardFoot) {
				g.text(font, f, x + 8, ly + 1, 0x90B8C4D6, dev.skyglass.gui.Theme.textShadow());
				ly += 10;
			}
		} finally {
			HudLayout.end(g);
		}
	}

	/** The card's lines, worked out once a second. */
	private static void build(long now, Font font) {
		cardAt = now;
		double h = Math.max(1 / 60.0, session.activeMs / 3_600_000.0);
		List<Line> out = new ArrayList<>();
		out.add(line(font, null, "Kills", fmt(session.kills), rate(session.kills, h), 0xE4EAF4));
		for (String d : DROPS) {
			long n = session.drop(d);
			int c = d.equals("Sorrow") ? 0xFFD25A : 0xC9D3E3;
			if (n > 0 || d.equals("Sorrow") || d.equals("Plasma")) out.add(line(font, id(d), d, fmt(n), rate(n, h), c));
		}
		if (session.bags > 0) out.add(line(font, null, "Bag of Cash", String.valueOf(session.bags), fmt(session.coins), 0xFFC93A));
		long sorrows = total.drop("Sorrow");
		String avg = sorrows > 0 ? "⌀ " + fmt(Math.max(1, (total.kills - total.sinceSorrow) / sorrows)) : "";
		out.add(line(font, null, "Since Sorrow", fmt(total.sinceSorrow), avg, 0xFFD25A));
		card = List.copyOf(out);
		long secs = session.activeMs / 1000;
		cardTitle = (secs >= 3600 ? secs / 3600 + "h " : "") + (secs / 60 % 60) + "m" + (inMist ? "" : " · paused");
		cardTitleW = font.width(cardTitle);
		List<String> parts = new ArrayList<>();
		if (session.mfCount > 0) parts.add("MF ⌀ " + session.mfSum / session.mfCount + "%");
		if (session.bestCombo > 0) parts.add("combo " + fmt(session.bestCombo));
		if (total.fastestSorrow > 0) parts.add("fastest Sorrow " + fmt(total.fastestSorrow));
		List<String> foot = new ArrayList<>();
		String cur = "";
		for (String p : parts) { // as many parts as fit on a line, then the next line
			String next = cur.isEmpty() ? p : cur + " · " + p;
			if (!cur.isEmpty() && font.width(next) > CARD_W - 14) {
				foot.add(cur);
				cur = p;
			} else cur = next;
		}
		if (!cur.isEmpty()) foot.add(cur);
		while (foot.size() > 2) foot.remove(foot.size() - 1);
		foot.replaceAll(s -> Glass.ellipsize(font, s, CARD_W - 14));
		cardFoot = List.copyOf(foot);
	}

	/** A row: the label (from x + 20) is cut where the count begins, so big numbers never run into it. */
	private static Line line(Font font, String id, String label, String count, String rate, int color) {
		int cw = font.width(count), rw = font.width(rate);
		int room = CARD_W - 14 - rw - cw - 20 - 4;
		return new Line(id, Glass.ellipsize(font, label, room), count, rate, color, cw, rw);
	}

	private static String rate(long n, double hours) {
		if (session.activeMs < 60_000) return "";
		double r = n / hours;
		return (r >= 100 ? fmt(Math.round(r)) : String.format(Locale.ROOT, "%.1f", r)) + "/h";
	}

	// ------------------------------------------------------------------------------------------------ the outline --

	/** The ghosts near you, outlined through walls (they are invisible); gone at once with the ghost. */
	public static void emit() {
		if (!inMist || GHOSTS.isEmpty() || !GlassConfig.get().ghostEsp) return;
		for (Entity e : GHOSTS) {
			if (!e.isAlive() || dev.skyglass.world.EspLive.gone(e)) continue;
			Gizmos.cuboid(e.getBoundingBox().inflate(0.05), GizmoStyle.strokeAndFill(0xFF9FE7FF, 2f, 0x149FE7FF)).setAlwaysOnTop();
		}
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
		if (dirty) save();
	}
}
