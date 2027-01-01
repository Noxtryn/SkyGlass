package dev.skyglass.board;
import dev.skyglass.combat.Ghosts;
import dev.skyglass.garden.GardenState;
import dev.skyglass.garden.PestProfit;
import dev.skyglass.nav.HubRaces;
import java.util.Map.Entry;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Everything the board remembers between frames: per-hour rates of the numbers on the sidebar, the slayer tracker, the skill tracker,
 * HotM XP, short alerts and session counters. Fed by {@link BoardReader} (sidebar + tab) and by the chat / action bar hooks.
 * What cannot be seen on screen (HotM XP, slayer XP) is saved per profile in {@code board-state.json}.
 */
public final class BoardTracker {
	private BoardTracker() {
	}

	/** A short-lived note ("Golden Goblin spawned"). */
	public record Alert(String text, int color, long until) {
	}

	/** Saved data of one profile. */
	static final class Profile {
		double hotmXp = -1;
		/** 1.59.36: total HotF EXP from the Heart of the Forest menu, and the board's "HOTF:" number at that moment (-1: none). */
		double hotfXp = -1;
		double hotfBoardAt = -1;
		/** 2.6: Forest and Desert Whispers as the Heart of the Forest menu showed them last (-1: never). */
		long forestWhispers = -1, desertWhispers = -1;
		Map<String, Double> slayer = new TreeMap<>();
		String power = "";
		int magicalPower = -1;
		double powderBuff = -1;
		List<String> tunings = new ArrayList<>(); // "name|icon|value"
		CrimsonReputation.State crimson = new CrimsonReputation.State();
		String arrow = "";
		int arrows = -1;
		/** 6.12.2026: bits still to farm (the Booster Cookie menu's "Bits Available", counted down since) and what a cookie adds; -1: never seen. */
		long bitsAvailable = -1, bitsPerCookie = -1;
		/** 6.12.2026: each skill's level and the XP into it ({level, xp}), from Your Skills and the action bar - for the skill goal. */
		Map<String, double[]> skills = new TreeMap<>();
		/** 6.12.2026: the Garden of this profile - crops, loadouts, farming per day (garden/GardenState). */
		dev.skyglass.garden.GardenState garden = new dev.skyglass.garden.GardenState();
	}

	static final class Store {
		Map<String, Profile> profiles = new TreeMap<>();
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Pattern TREE = Pattern.compile("([A-Z][A-Za-z ]{2,20}?)\\s+TREE\\s+(\\d{1,3})%");
	private static final Pattern COMMISSION = Pattern.compile("(.+?)\\s+Commission Complete!");
	private static final Pattern PEST_KILL = Pattern.compile("You received \\d+x .+ for killing an? .+!");
	private static final Pattern PITY = Pattern.compile("([\\d,]+)\\s*/\\s*([\\d,]+)");

	private static final Map<String, Rates.Series> series = new HashMap<>();
	public static final SlayerCalc.Tracker slayer = new SlayerCalc.Tracker();
	public static final SkillTracker skill = new SkillTracker();
	private static final Map<String, Integer> counters = new TreeMap<>();
	private static final List<Alert> alerts = new ArrayList<>();
	private static Path file;
	private static Store store = new Store();
	private static String profile = "default";
	private static boolean dirty;
	/** Demo boards (and tests) never touch the saved file. */
	private static boolean memoryOnly;
	private static long lastSave;
	private static long sessionStart = Rates.now();
	private static double hotmXp = Double.NaN;
	/** 1.59.36: HotF EXP from the menu, the board's "HOTF:" number then and now (it grows with every gain: the menu's total plus that). */
	private static double hotfXp = Double.NaN, hotfBoardAt = Double.NaN, hotfBoardNow = Double.NaN;
	private static String power = "";
	private static int magicalPower = -1;
	private static final List<MenuData.Tuning> tunings = new ArrayList<>();
	private static String arrow = "";
	private static int arrows = -1;
	private static String hotmSource = "";
	private static String treeName = "";
	private static int treePct;
	private static long treeAt;

	static {
		slayer.setOnKnownChanged(BoardTracker::saveSlayer);
	}

	// ------------------------------------------------------------------------------------------------ storage ---

	/** Loads the saved state (call once at start; a null path keeps everything in memory only). */
	public static void init(Path path) {
		file = path;
		store = new Store();
		if (path != null && Files.isRegularFile(path)) {
			try {
				Store s = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), Store.class);
				if (s != null && s.profiles != null) store = s;
			} catch (Exception ignored) {
				// a broken file just means "start fresh"
			}
		}
		useProfile("default");
	}

	/** Back to what is saved on disk (after a demo). */
	public static void reload() {
		init(file);
	}

	/** Switches to a profile by name as the tab list would (used by demos to seed numbers). */
	public static void selectProfile(String name) {
		useProfile(profileKey(name));
	}

	private static Profile prof() {
		return store.profiles.computeIfAbsent(profile, k -> new Profile());
	}

	static CrimsonReputation.State crimsonReputation() { return prof().crimson; }
	static void crimsonChanged() { dirty = true; }

	/** 6.12.2026: bits still to farm on this profile (-1: the Booster Cookie menu was never opened on it). */
	public static long bitsAvailable() { return prof().bitsAvailable; }

	/** 6.12.2026: the bits one Booster Cookie adds on this profile (-1: unknown). */
	public static long bitsPerCookie() { return prof().bitsPerCookie; }

	static void bits(long available, long perCookie) {
		Profile p = prof();
		if (p.bitsAvailable == available && (perCookie < 0 || p.bitsPerCookie == perCookie)) return;
		p.bitsAvailable = available;
		if (perCookie >= 0) p.bitsPerCookie = perCookie;
		dirty = true;
	}

	/** 6.12.2026: a skill's level and the XP into it on this profile ({level, xp}), or null when SkyGlass never saw it. */
	public static double[] skillXp(String skill) {
		Map<String, double[]> m = prof().skills;
		return m == null ? null : m.get(skill);
	}

	static void skillXp(String skill, int level, double xp) {
		if (BoardReader.isDemo() || level < 0 || Double.isNaN(xp)) return;
		Profile p = prof();
		if (p.skills == null) p.skills = new TreeMap<>();
		double[] had = p.skills.get(skill);
		if (had != null && had[0] == level && Math.abs(had[1] - xp) < 0.05) return;
		p.skills.put(skill, new double[] {level, xp});
		dirty = true;
	}

	/** 6.12.2026: what SkyGlass knows about this profile's Garden. After a change: {@link #gardenChanged}. */
	public static dev.skyglass.garden.GardenState garden() {
		Profile p = prof();
		if (p.garden == null) p.garden = new dev.skyglass.garden.GardenState();
		return p.garden;
	}

	public static void gardenChanged() { dirty = true; }

	public static double powderBuff() { return prof().powderBuff; }

	public static void powderBuff(double percent) {
		if (percent < 0 || !Double.isFinite(percent) || percent == prof().powderBuff) return;
		prof().powderBuff = percent;
		dirty = true;
	}

	private static void useProfile(String name) {
		profile = name;
		Profile p = prof();
		hotmXp = p.hotmXp >= 0 ? p.hotmXp : Double.NaN;
		hotmSource = p.hotmXp >= 0 ? "saved" : "";
		hotfXp = p.hotfXp >= 0 ? p.hotfXp : Double.NaN;
		hotfBoardAt = p.hotfBoardAt >= 0 ? p.hotfBoardAt : Double.NaN;
		hotfBoardNow = Double.NaN;
		power = p.power == null ? "" : p.power;
		magicalPower = p.magicalPower;
		clearTuningPoints();
		tunings.clear();
		if (p.tunings != null) {
			for (String s : p.tunings) {
				String[] a = s.split("\\|", 3);
				if (a.length == 3) tunings.add(new MenuData.Tuning(a[0], a[1], a[2]));
			}
		}
		arrow = p.arrow == null ? "" : p.arrow;
		arrows = p.arrows;
		slayer.known().clear();
		for (Map.Entry<String, Double> e : p.slayer.entrySet()) {
			try {
				slayer.known().put(SlayerCalc.Type.valueOf(e.getKey()), e.getValue());
			} catch (IllegalArgumentException ignored) {
			}
		}
	}

	private static void saveSlayer() {
		Profile p = prof();
		p.slayer.clear();
		for (Map.Entry<SlayerCalc.Type, Double> e : slayer.known().entrySet()) p.slayer.put(e.getKey().name(), e.getValue());
		dirty = true;
	}

	private static void flush() {
		if (!dirty || file == null || memoryOnly || Rates.now() - lastSave < 5000) return;
		dirty = false;
		lastSave = Rates.now();
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(store), StandardCharsets.UTF_8);
		} catch (IOException ignored) {
		}
	}

	// -------------------------------------------------------------------------------------------------- state ---

	/** While true nothing is written to disk (demo boards). */
	public static void setMemoryOnly(boolean v) {
		memoryOnly = v;
	}

	public static String profileName() {
		return profile;
	}

	public static double hotmXp() {
		return hotmXp;
	}

	public static String hotmSource() {
		return hotmSource;
	}

	public static void setHotm(double totalXp, String source) {
		hotmXp = Math.max(0, Math.min(HotmCalc.CUM[HotmCalc.MAX_TIER], totalXp));
		hotmSource = source;
		prof().hotmXp = hotmXp;
		dirty = true;
	}

	/**
	 * Total HotF EXP (1.59.36), NaN until the Heart of the Forest menu showed it once: what the menu said, plus what the board's "HOTF:"
	 * number grew since (a fall - a new tier, another profile - adds nothing until the menu is opened again).
	 */
	public static double hotfXp() {
		if (Double.isNaN(hotfXp)) return Double.NaN;
		double top = HotmCalc.FOREST_CUM[HotmCalc.FOREST_CUM.length - 1];
		double grew = Double.isNaN(hotfBoardAt) || Double.isNaN(hotfBoardNow) ? 0 : hotfBoardNow - hotfBoardAt;
		return Math.min(top, hotfXp + (grew > 0 && grew < top ? grew : 0));
	}

	/** (2.6) Forest ('F') or Desert ('D') Whispers as the Heart of the Forest menu showed them last; -1 when never. */
	public static long whispers(char kind) {
		return kind == 'F' ? prof().forestWhispers : prof().desertWhispers;
	}

	/** (2.6) The Heart of the Forest menu showed your whispers. */
	public static void setWhispers(char kind, long v) {
		if (whispers(kind) == v) return;
		if (kind == 'F') prof().forestWhispers = v;
		else if (kind == 'D') prof().desertWhispers = v;
		else return;
		dirty = true;
	}

	private static void setHotf(double totalXp) {
		hotfXp = Math.max(0, Math.min(HotmCalc.FOREST_CUM[HotmCalc.FOREST_CUM.length - 1], totalXp));
		hotfBoardAt = hotfBoardNow;
		prof().hotfXp = hotfXp;
		prof().hotfBoardAt = Double.isNaN(hotfBoardAt) ? -1 : hotfBoardAt;
		dirty = true;
	}

	/** The "Tier N" items of the Heart of the Mountain or of the Forest (1.59.36): their lore says the tree's tier and XP. */
	public static void onTreeTiers(boolean forest, Map<Integer, List<String>> tiers) {
		double total = HotmCalc.fromTiers(forest ? HotmCalc.FOREST_CUM : HotmCalc.CUM, tiers);
		if (Double.isNaN(total)) return;
		if (forest) setHotf(total);
		else setHotm(total, "menu");
	}

	public static Rates.Series series(String key) {
		return series.computeIfAbsent(key, k -> new Rates.Series());
	}

	/**
	 * (1.57.1) The Glacite Mineshaft pity of the tab list's "Pity" widget ("Glacite Mineshafts: 1,640/2,000"): {now, full}, or null when it
	 * is not there. Read in one place for the board row and for its rate. {@code shown}: the board shows it, so the widget counts as used
	 * (no card of its own); the rate only reads it and leaves that alone.
	 */
	public static double[] pity(TabInfo tab, boolean shown) {
		if (tab == null) return null;
		String pity = null;
		TabInfo.Widget w = shown ? tab.w("pity") : tab.widgets.get("pity");
		if (w != null) {
			for (String l : w.lines()) {
				int c = l.indexOf(':');
				if (c > 0 && l.substring(0, c).trim().equals("Glacite Mineshafts")) {
					pity = l.substring(c + 1).trim();
					break;
				}
			}
		}
		if (pity == null || pity.isEmpty()) pity = shown ? tab.get("glacite mineshafts") : tab.kv.get("glacite mineshafts");
		if (pity == null || pity.isBlank()) return null;
		Matcher m = PITY.matcher(pity);
		if (!m.find()) return null;
		double a = BoardParser.number(m.group(1)), b = BoardParser.number(m.group(2));
		return Double.isNaN(a) || Double.isNaN(b) || b <= 0 ? null : new double[] {a, b};
	}

	/** The series only if it exists (so drawing never creates empty ones). */
	public static Rates.Series seriesIfAny(String key) {
		return series.get(key);
	}

	public static int counter(String key) {
		return counters.getOrDefault(key, 0);
	}

	public static Map<String, Integer> counters() {
		return counters;
	}

	public static long sessionMs() {
		return Rates.now() - sessionStart;
	}

	public static void resetSession() {
		series.clear();
		counters.clear();
		dev.skyglass.garden.PestProfit.reset(); // the kinds go with the "pests" counter
		alerts.clear();
		slayer.resetSession();
		skill.reset();
		sessionStart = Rates.now();
	}

	/** Forget everything (also what was saved for the profile in memory); used by tests and "demo off". */
	public static void resetAll() {
		resetSession();
		store = new Store();
		profile = "default";
		hotmXp = Double.NaN;
		hotmSource = "";
		hotfXp = Double.NaN;
		hotfBoardAt = Double.NaN;
		hotfBoardNow = Double.NaN;
		power = "";
		magicalPower = -1;
		clearTuningPoints();
		tunings.clear();
		arrow = "";
		arrows = -1;
		slayer.known().clear();
		treeName = "";
	}

	public static List<Alert> alerts() {
		long now = Rates.now();
		alerts.removeIf(a -> a.until() < now);
		return alerts;
	}

	public static void alert(String text, int color, long ms) {
		long now = Rates.now();
		alerts.removeIf(a -> a.text().equals(text));
		alerts.add(new Alert(text, color, now + ms));
		if (alerts.size() > 6) alerts.remove(0);
	}

	/** The tree being cut (name, percent) for a few seconds after the action bar showed it; null otherwise. */
	public static String[] tree() {
		if (treeName.isEmpty() || Rates.now() - treeAt > 8000) return null;
		return new String[] {treeName, String.valueOf(treePct)};
	}

	private static final java.util.regex.Pattern NOT_WORD = java.util.regex.Pattern.compile("[^A-Za-z0-9 ]");

	private static String profileKey(String raw) {
		if (raw == null) return "default";
		String s = NOT_WORD.matcher(BoardParser.clean(raw)).replaceAll("").trim();
		return s.isEmpty() ? "default" : s;
	}

	// ----------------------------------------------------------------------------------------------- per frame ---

	/** Call whenever the board is rebuilt (every frame; the work is tiny and only changes numbers). */
	public static void update(BoardState st, TabInfo tab) {
		if (tab != null) {
			String p = profileKey(tab.get("profile"));
			if (!p.equals(profile) && !p.equals("default")) {
				useProfile(p);
			}

			if (CrimsonReputation.observe(crimsonReputation(), tab)) {
				crimsonChanged();
			}
		}

		if (st != null) {
			Bits.onBoard(st, profile);
			BoardState.Entry hf = st.stats.get(BoardState.Stat.HOTF);
			double hv = hf == null ? Double.NaN : BoardParser.number(hf.value());
			if (!Double.isNaN(hv)) {
				hotfBoardNow = hv;
			}

			for (Entry<BoardState.Stat, BoardState.Entry> e : st.stats.entrySet()) {
				double v = BoardParser.number(e.getValue().value());
				if (!Double.isNaN(v)) {
					series(currencySeriesKey(e.getKey())).observe(v);
				}
			}

			for (Entry<String, BoardState.Entry> ex : st.essence.entrySet()) {
				double v = BoardParser.number(ex.getValue().value());
				if (!Double.isNaN(v)) {
					series("ess:" + ex.getKey()).observe(v);
				}
			}
		}

		if (tab != null) {
			Map<String, String> pw = tab.pairs("powders");

			for (BoardState.Stat s : new BoardState.Stat[]{BoardState.Stat.MITHRIL, BoardState.Stat.GEMSTONE, BoardState.Stat.GLACITE}) {
				if (st == null || !st.stats.containsKey(s)) {
					String v = pw.get(s.shown);
					double n = BoardParser.number(v);
					if (!Double.isNaN(n)) {
						series("stat:" + s.name()).observe(n);
					}
				}
			}

			Map<String, String> ess = tab.pairs("essence");

			for (Entry<String, String> exx : ess.entrySet()) {
				double n = BoardParser.number(exx.getValue());
				String name = exx.getKey().toLowerCase(Locale.ROOT).contains("essence") ? exx.getKey() : exx.getKey() + " Essence";
				if (!Double.isNaN(n) && (st == null || !st.essence.containsKey(name))) {
					series("ess:" + name).observe(n);
				}
			}

			double[] px = pity(tab, false);
			if (px != null) {
				series("pity").observe(px[0]);
			}
		}

		slayer.update(st, BoardReader.island());
		flush();
	}

	// ------------------------------------------------------------------------------------------------ messages ---

	/** Game messages: the action bar ({@code overlay}) and system chat. */
	public static void onMessage(String plain, boolean overlay) {
		if (plain == null || plain.isBlank()) return;
		if (overlay) {
			skill.onActionBar(plain);
			dev.skyglass.combat.Ghosts.onActionBar(plain);
			SbXp.onActionBar(plain); // 5.2: a SkyBlock XP gain, a few seconds on the board
			dev.skyglass.nav.HubRaces.onActionBar(plain); // which of Guildford's races runs
			dev.skyglass.seal.BeachBall.onActionBar(plain); // 27.12.2026: "Bounces: 12"
			Matcher t = TREE.matcher(BoardParser.clean(plain));
			if (t.find()) {
				treeName = t.group(1).trim();
				treePct = Integer.parseInt(t.group(2));
				treeAt = Rates.now();
			}
			return;
		}
		String m = BoardParser.clean(plain);
		slayer.onChat(m);
		String pw = MenuData.powerFromChat(m);
		if (pw != null) {
			power = pw;
			saveExtras();
		}
		String sel = MenuData.arrowSelected(m);
		if (sel != null && !sel.equals(arrow)) {
			arrow = sel;
			arrows = -1;
			saveExtras();
		}
		int added = MenuData.arrowsAdded(m);
		if (added > 0 && arrows >= 0) {
			arrows += added;
			saveExtras();
		}
		if (m.startsWith("Cleared your quiver") || m.contains("Your quiver is now completely empty")) {
			arrows = 0;
			saveExtras();
		}
		double g = HotmCalc.parseGain(m);
		if (!Double.isNaN(g) && !Double.isNaN(hotmXp)) setHotm(hotmXp + g, hotmSource.equals("manual") ? "manual" : "chat");
		Matcher c = COMMISSION.matcher(m);
		if (c.find() && m.contains("Commission Complete")) {
			bump("commissions");
			alert("✔ " + c.group(1).trim() + " (claim)", 0x6BE68A, 120_000);
			return;
		}
		String lower = m.toLowerCase(Locale.ROOT);
		if (lower.contains("it's a double hook")) bump("doublehook");
		else if (lower.contains("you spot a golden fish")) alert("Golden Fish!", 0xFFD76B, 90_000);
		else if (lower.contains("golden goblin has spawned")) alert("Golden Goblin spawned", 0xFFD76B, 120_000);
		else if (lower.contains("diamond goblin has spawned")) alert("Diamond Goblin spawned", 0x55E6E6, 120_000);
		else if (lower.contains("glacite mineshaft portal")) {
			bump("mineshaft");
			alert("Mineshaft portal found!", 0x76D8FF, 120_000);
		} else if (lower.contains("a vanquisher is spawning")) alert("Vanquisher spawning!", 0xFF6A5C, 90_000);
		else if (lower.contains("dragon down!")) bump("dragons");
		else if (lower.contains("kuudra down!")) bump("kuudra");
		else if (lower.contains("pest has appeared") || (lower.contains("pests have spawned") && lower.contains("plot"))) alert("Pest alert!", 0xFF6A5C, 60_000);
		else if (PEST_KILL.matcher(m).find()) {
			bump("pests");
			dev.skyglass.garden.PestProfit.onChat(m); // by kind, for the profit card (1.58)
		}
		else if (lower.contains("personal best") && lower.contains("jacob")) alert("Contest personal best!", 0xFFD76B, 60_000);
	}

	private static void bump(String key) {
		counters.merge(key, 1, Integer::sum);
	}

	// ---- Maxwell / quiver (read from menus and chat, kept per profile)

	public static String power() {
		return power;
	}

	public static int magicalPower() {
		return magicalPower;
	}

	static List<MenuData.Tuning> tunings() {
		return tunings;
	}

	/** Points on each stat as the Stats Tuning page says them (name -> points); empty until it was opened. */
	private static final Map<String, Integer> tuningPts = new java.util.HashMap<>();
	/** The tuning points in all and the free ones (-1: not seen). */
	private static int tuningAll = -1, tuningFree = -1;

	/** The points on a stat: as the Stats Tuning page said, else worked out from its bonus ("+34" Strength = 34); -1 when unknown. */
	static int tuningPoints(MenuData.Tuning t) {
		Integer p = tuningPts.get(t.name());
		if (p != null) return p;
		double per = MenuData.perPoint(t.name());
		double v = BoardParser.number(t.value());
		return per <= 0 || Double.isNaN(v) ? -1 : (int) Math.round(v / per);
	}

	static int tuningAll() {
		return tuningAll;
	}

	static int tuningFree() {
		return tuningFree;
	}

	private static void clearTuningPoints() {
		tuningPts.clear();
		tuningAll = tuningFree = -1;
	}

	/** The Stats Tuning page: the points on each stat, the points in all and the free ones. */
	static void onStatsTuning(Map<Integer, MenuData.Item> items) {
		Map<String, Integer> pts = new java.util.HashMap<>();
		int[] totals = {-1, -1};
		MenuData.statsTuning(items, pts, totals);
		if (!pts.isEmpty()) {
			tuningPts.clear();
			tuningPts.putAll(pts);
		}
		if (totals[0] >= 0) tuningAll = totals[0];
		if (totals[1] >= 0) tuningFree = totals[1];
	}

	public static String arrowType() {
		return arrow;
	}

	public static int arrowAmount() {
		return arrows;
	}

	private static void saveExtras() {
		Profile p = prof();
		p.power = power;
		p.magicalPower = magicalPower;
		p.tunings = new ArrayList<>();
		for (MenuData.Tuning t : tunings) p.tunings.add(t.name() + "|" + t.icon() + "|" + t.value());
		p.arrow = arrow;
		p.arrows = arrows;
		dirty = true;
	}

	/** The Accessory Bag Thaumaturgy menu (power, accessory power, tunings). */
	static void onThaumaturgy(Map<Integer, MenuData.Item> items) {
		String[] p = {null};
		int[] mp = {-1};
		List<MenuData.Tuning> t = new ArrayList<>();
		MenuData.thaumaturgy(items, p, mp, t);
		if (p[0] != null) power = p[0];
		if (mp[0] >= 0) magicalPower = mp[0];
		int[] tp = MenuData.thaumaturgyPoints(items);
		if (tp[0] >= 0) tuningAll = tp[0];
		if (tp[1] >= 0) tuningFree = tp[1];
		if (!t.isEmpty()) {
			tunings.clear();
			tunings.addAll(t);
		}
		saveExtras();
	}

	/** The "Your Bags" menu: the Accessory Bag item carries the selected power and the accessory power. */
	static void onBags(List<String> lore) {
		String p = MenuData.selectedPower(lore);
		if (p != null) power = p;
		int mp = MenuData.magicalPower(lore);
		if (mp >= 0) magicalPower = mp;
		if (p != null || mp >= 0) saveExtras();
	}

	/** The Quiver menu. */
	static void onQuiver(List<String> lore) {
		MenuData.Arrow a = MenuData.quiver(lore);
		if (a == null) return;
		arrow = a.type();
		arrows = a.amount();
		saveExtras();
	}

	/** What the tracker knows, as text for {@code /skyglass board dump}. */
	public static String report() {
		StringBuilder sb = new StringBuilder("\ntracker: profile=").append(profile);
		double h = hotmXp;
		sb.append(" hotm=").append(Double.isNaN(h) ? "unknown" : "tier " + HotmCalc.tierFor(h) + " (" + Math.round(h) + " XP, source " + hotmSource + ")").append('\n');
		double f = hotfXp();
		sb.append("  hotf: ").append(Double.isNaN(f) ? "unknown" : "tier " + HotmCalc.tierFor(f, HotmCalc.FOREST_CUM) + " (" + Math.round(f) + " XP; menu "
				+ Math.round(hotfXp) + ", board then " + hotfBoardAt + ", now " + hotfBoardNow + ")").append('\n');
		sb.append("  slayer known XP: ").append(slayer.known()).append('\n');
		SlayerCalc.Info si = slayer.info();
		if (si != null) sb.append("  slayer now: ").append(si).append('\n');
		sb.append("  skill: ").append(skill.info()).append('\n');
		sb.append("  maxwell: power=").append(power.isEmpty() ? "unknown" : power).append(" magical power=").append(magicalPower).append(" tunings=").append(tunings).append('\n');
		sb.append("  quiver: ").append(arrow.isEmpty() ? "unknown" : arrow + " " + arrows).append('\n');
		sb.append("  counters: ").append(counters).append(" session ").append(Rates.duration(sessionMs())).append('\n');
		return sb.toString();
	}

	/** The lore of the Heart of the Mountain item (called while its menu is open). */
	public static void onHotmLore(List<String> lore) {
		double total = HotmCalc.parseLore(lore);
		if (Double.isNaN(total)) return;
		setHotm(total, "menu"); // what the menu says is the truth, also over a number typed in earlier
	}

	static String currencySeriesKey(BoardState.Stat stat) {
		String key = "stat:" + stat.name();
		return stat == BoardState.Stat.SOWDUST ? key + ":" + profile : key;
	}
}
