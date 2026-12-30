package dev.skyglass.board;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reads the live sidebar and tab list and keeps the parsed result. Reading is cheap (at most 15 lines per frame); parsing only
 * happens when the text actually changed. The demo data replaces the real thing for {@code /skyglass board demo}.
 */
public final class BoardReader {
	private BoardReader() {
	}

	/** Fake sidebar, tab list and mayor for previews. */
	public record Demo(String title, List<String> lines, List<String> tab, Mayor.Info mayor) {
	}

	private static volatile Demo demo;
	/** A demo that changes while it runs (purse going up, kills counting); asked once per frame. */
	private static volatile java.util.function.Supplier<Demo> live;
	private static List<String> lastPlain = List.of();
	private static String lastTitle = "";
	private static BoardState state;
	private static Map<String, Integer> colors = new HashMap<>();
	private static Map<String, List<Double>> fills = new HashMap<>();
	private static List<String> lastTab = List.of();
	private static TabInfo tab = new TabInfo();
	private static long tabAt;

	public static void setDemo(Demo d) {
		setDemo(d, false);
	}

	/** {@code keepAnim}: a demo that is only "the same board a moment later" keeps the pop-up state, so the change shows as a gain. */
	public static void setDemo(Demo d, boolean keepAnim) {
		boolean wasDemo = demo != null;
		demo = d;
		live = null;
		BoardTracker.setMemoryOnly(d != null);
		if (!keepAnim) {
			BoardTracker.resetSession();
			if (d != null || wasDemo) BoardTracker.reload(); // a demo never leaves its numbers behind
		}
		lastPlain = List.of();
		lastTitle = "";
		lastTab = List.of();
		tab = new TabInfo(); // nor its tab list: that one says on which island you are
		tabAt = 0;
		readAt = 0;
		Mayor.setDemo(d == null ? null : d.mayor());
		if (!keepAnim) BoardOverlay.reset();
	}

	/** Starts a demo whose board is computed anew every frame. */
	public static void setLive(java.util.function.Supplier<Demo> supplier) {
		setDemo(null, false);
		live = supplier;
		demo = supplier.get();
		Mayor.setDemo(demo.mayor());
		BoardTracker.setMemoryOnly(true);
	}

	public static boolean isDemo() {
		return demo != null;
	}

	private static long readAt;

	/**
	 * The parsed sidebar, or null when there is none. Asked for by dozens of features, some for every entity of every frame: the sidebar is
	 * read again at most every 100 ms, in between the same state is handed out.
	 */
	/** The slayer quest the sidebar last showed, and whether it still runs (the chat says when it ends). */
	private static String keptBoss;
	private static boolean keptOn;

	/**
	 * Where the sidebar shows an objective instead (the Park's Spirit Cave and Howling Cave with the Campfire Trials - seen in a recording
	 * of 28.11.), the slayer quest's lines are gone although the quest runs. The quest is kept then, so the boss card, the titles and the
	 * tracker go on (1.57.13); only the kill count is not known there.
	 * <p>
	 * 27.12.2026: only where this quest is done at all. The sidebar of a dungeon (or a mineshaft) does not show it either, and there the combat XP of every
	 * kill counted it on: after three kills the slayer card lay over the dungeon's map.
	 */
	private static void keepSlayer(BoardState st) {
		if (st == null) return;
		if (!st.slayerBoss.isEmpty()) {
			keptBoss = st.slayerBoss;
			keptOn = true;
			keptShown = true;
			if (st.slayerNeeded > 0) { // "37/150 Kills": the real numbers, the estimate starts from them
				keptNeeded = st.slayerNeeded;
				keptLabel = st.slayerStatus;
				keptCurrent = st.slayerCurrent;
				keptSlay = false;
			} else if (st.slayerStatus.toLowerCase(java.util.Locale.ROOT).contains("slay")) {
				keptCurrent = keptNeeded; // "Slay the boss!"
				keptSlay = true;
			}
			return;
		}
		keptShown = false;
		if (st.skyblock && fromTab(st)) return; // the tab list's Slayer widget has the real numbers
		if (!keptOn || keptBoss == null || !st.skyblock || !island().supportsSlayer(keptBoss)) return;
		st.slayerBoss = keptBoss;
		// 5.2: "Slay the boss!" only when the game really said so - the estimate (counted from combat XP, which Wisdom makes larger) reached
		// the end too early and made a boss alert without a boss
		if (keptSlay) st.slayerStatus = "Slay the boss!";
		else if (keptNeeded > 0) { // counted on from the last real number (1.57.14): an estimate, marked as one, never quite full
			st.slayerNeeded = keptNeeded;
			st.slayerCurrent = Math.min(Math.max(0, keptCurrent), keptNeeded * 0.99);
			st.slayerStatus = "≈ " + keptLabel;
		}
	}

	/** What the quest needs and how far it is: the last real numbers, counted on while the sidebar does not show the quest. */
	private static double keptNeeded = -1, keptCurrent;
	/** 5.2: the game itself said "Slay the boss!" for the kept quest. */
	private static boolean keptSlay;
	private static String keptLabel = "";
	private static boolean keptShown;

	private static final java.util.regex.Pattern TAB_PROGRESS = java.util.regex.Pattern.compile("^\\(?([\\d,.]+[kKmM]?)\\s*/\\s*([\\d,.]+[kKmM]?)\\)?\\s*(.*)$");
	private static final java.util.regex.Pattern TAB_LEVEL = java.util.regex.Pattern.compile("^[A-Za-z ]+ Slayer \\d+.*$");
	private static boolean tabHad, tabSaysNone;

	/**
	 * The quest from the tab list's "Slayer:" widget (seen in a recording of 28.11.: "Sven Packmaster IV", "Wolf Slayer 7", "12/55 Kills"):
	 * the boss, the real progress or "Slay the boss!". False when the widget is not shown or names no quest.
	 */
	private static boolean fromTab(BoardState st) {
		tabHad = false;
		TabInfo t = tab();
		TabInfo.Widget w = t == null ? null : t.widgets.get("slayer");
		if (w == null) return false;
		String boss = "", status = "";
		double cur = -1, need = -1;
		for (String raw : w.lines()) {
			String line = raw.strip();
			if (line.isEmpty()) continue;
			java.util.regex.Matcher p = TAB_PROGRESS.matcher(line);
			if (p.matches()) {
				// only the quest's own line ("4/39 Kills", "(0/5k) Combat XP"), and only the first: the widget's last line is the slayer
				// level's XP ("101,805/400k"), which was taken for the quest before (1.57.18)
				String label = p.group(3).toLowerCase(java.util.Locale.ROOT);
				if (boss.isEmpty() || need > 0 || !(label.contains("kill") || label.contains("combat"))) continue;
				double a = BoardParser.number(p.group(1)), b = BoardParser.number(p.group(2));
				if (!Double.isNaN(a) && !Double.isNaN(b) && b > 0) {
					cur = a;
					need = b;
					status = p.group(3);
				}
			} else if (line.toLowerCase(java.util.Locale.ROOT).contains("slay the boss") || line.toLowerCase(java.util.Locale.ROOT).contains("boss slain")) {
				if (!boss.isEmpty() && status.isEmpty()) status = line;
			} else if (boss.isEmpty() && SlayerCalc.typeOf(line) != null && !TAB_LEVEL.matcher(line).matches() && !line.contains(":")) {
				boss = line; // a real boss name ("Sven Packmaster IV"), not "No quest" or the level line
			}
		}
		if (boss.isEmpty() || (need <= 0 && status.isEmpty())) {
			// the widget is there and names no running quest: there is none - nothing kept is shown either (1.57.18)
			if (keptOn) lastTitle = "\u0000";
			keptOn = false;
			tabSaysNone = true;
			return false;
		}
		tabSaysNone = false;
		tabHad = true;
		keptSlay = need <= 0 && status.toLowerCase(java.util.Locale.ROOT).contains("slay the boss");
		st.slayerBoss = boss;
		st.slayerStatus = status;
		if (need > 0) {
			st.slayerCurrent = cur;
			st.slayerNeeded = need;
			keptNeeded = need;
			keptCurrent = cur;
			keptLabel = status;
		}
		keptBoss = boss;
		keptOn = true;
		return true;
	}

	/** A combat XP gain from the action bar (one per kill or burst): the quest goes on while the sidebar hides it, where its mobs are. */
	public static void slayerGain(double xp) {
		if (keptOn && !keptShown) lastTitle = "\u0000"; // the tab list's number may have moved: read again
		if (!keptOn || keptShown || tabHad || keptNeeded <= 0 || keptCurrent >= keptNeeded || !keptMobs()) return;
		keptCurrent += keptLabel.toLowerCase(java.util.Locale.ROOT).contains("kill") ? 1 : xp;
		lastTitle = "\u0000";
	}

	/**
	 * Whether a kill here is one for the kept quest (27.12.2026): its mobs live here, and you are not digging Diana's burrows among them. Where that is not
	 * sure nothing is counted - every kill of a dungeon went to the quest before.
	 */
	private static boolean keptMobs() {
		return island().slayerMobs(SlayerCalc.typeOf(keptBoss)) && !dev.skyglass.events.Diana.active(System.currentTimeMillis());
	}

	/** A chat line (plain): the end of a slayer quest, or the start of the next one (auto-slayer starts the same boss again). */
	public static void slayerChat(String t) {
		boolean was = keptOn;
		if (t.equals("SLAYER QUEST COMPLETE!") || t.equals("SLAYER QUEST FAILED!") || t.equals("Your Slayer Quest has been cancelled!")) {
			keptOn = false;
			keptSlay = false;
		} else if (t.equals("SLAYER QUEST STARTED!")) {
			keptOn = keptBoss != null;
			keptCurrent = 0;
			keptSlay = false;
			lastTitle = "\u0000";
		}
		if (was != keptOn) lastTitle = "\u0000"; // read the board again with the new answer
	}

	public static BoardState state() {
		long nowRead = System.currentTimeMillis();
		if (nowRead - readAt < 100 && nowRead >= readAt) return state;
		readAt = nowRead;
		Minecraft mc = Minecraft.getInstance();
		java.util.function.Supplier<Demo> lv = live;
		if (lv != null) demo = lv.get();
		Demo d = demo;
		String title;
		List<Component> comps;
		if (d != null) {
			title = d.title();
			comps = new ArrayList<>();
			for (String l : d.lines()) comps.add(legacy(l));
		} else {
			Object[] r = readSidebar(mc);
			if (r == null) {
				state = null;
				lastPlain = List.of();
				return null;
			}
			title = (String) r[0];
			@SuppressWarnings("unchecked") List<Component> cs = (List<Component>) r[1];
			comps = cs;
		}
		List<String> plain = new ArrayList<>(comps.size());
		for (Component c : comps) plain.add(c.getString());
		if (state == null || !plain.equals(lastPlain) || !title.equals(lastTitle)) {
			lastPlain = plain;
			lastTitle = title;
			state = BoardParser.parse(title, plain);
			keepSlayer(state);
			Map<String, Integer> cm = new HashMap<>();
			Map<String, List<Double>> fm = new HashMap<>();
			for (Component c : comps) {
				int col = dominantColor(c);
				String clean = BoardParser.clean(c.getString());
				if (col >= 0) cm.put(clean, col);
				if (clean.indexOf('▎') >= 0) {
					fm.computeIfAbsent(clean, k -> new ArrayList<>()).add(fillOf(c)); // equal-looking bars keep their own fill, by order
				}
			}
			colors = cm;
			fills = fm;
		}
		refreshTab(mc, d);
		BoardTracker.update(state, tab);
		return state;
	}

	public static TabInfo tab() {
		return tab;
	}

	/** 6.12.2026: every tab title a module asked for this session (the widget settings mark the widgets SkyGlass reads). */
	private static final java.util.Set<String> ASKED = java.util.concurrent.ConcurrentHashMap.newKeySet();

	/** The tab titles SkyGlass's modules asked for this session, lower case ("powders", "pickaxe ability", "sb level"). */
	public static java.util.Set<String> asked() {
		keepAsked(tab);
		return ASKED;
	}

	private static void keepAsked(TabInfo t) {
		try {
			ASKED.addAll(t.touched);
		} catch (java.util.ConcurrentModificationException e) {
			// a module asked just now: kept with the next look
		}
	}

	/** The tab list as last read, one string per entry (for the debug recording). */
	public static List<String> tabLines() {
		return lastTab;
	}

	/** The island the player is on right now ({@link Island#UNKNOWN} without a board). */
	private static BoardState islandState;
	private static TabInfo islandTab;
	private static Island islandCache = Island.UNKNOWN;

	public static Island island() {
		// 5.5: the server's own word first (Hypixel Mod API) - it comes the moment you arrive; board and tab list only where it says nothing
		Island api = ModApi.island();
		if (api != Island.UNKNOWN) return api;
		BoardState st = state();
		if (st == null) return ModApi.island(); // no board yet (just joined): what the server itself said, if the Hypixel Mod API is there
		if (st != islandState || tab != islandTab) { // worked out again only when the board or the tab list changed
			islandState = st;
			islandTab = tab;
			islandCache = BoardModules.island(st, tab);
		}
		// 1.59.28: tab list and board do not say it (the "Area" widget off, a place SkyGlass does not know): the server's own word
		return islandCache == Island.UNKNOWN ? ModApi.island() : islandCache;
	}

	/** The colour (0xRRGGBB) the sidebar itself uses for most of a line; -1 if it has none. */
	public static int colorOf(String cleanedLine) {
		Integer c = colors.get(cleanedLine);
		return c == null ? -1 : c;
	}

	public static boolean onHypixel() {
		if (demo != null) return true;
		ServerData sd = Minecraft.getInstance().getCurrentServer();
		return sd != null && sd.ip != null && sd.ip.toLowerCase().contains("hypixel");
	}

	// ----------------------------------------------------------------------------------------------- reading ---

	private static Object[] readSidebar(Minecraft mc) {
		if (mc.level == null) return null;
		Scoreboard sb = mc.level.getScoreboard();
		Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
		if (obj == null) return null;
		List<PlayerScoreEntry> entries = new ArrayList<>();
		for (PlayerScoreEntry e : sb.listPlayerScores(obj)) if (!e.isHidden()) entries.add(e);
		// same order as vanilla's sidebar: highest score on top, ties by name, at most 15 lines
		entries.sort((a, b) -> {
			int c = Integer.compare(b.value(), a.value());
			return c != 0 ? c : a.owner().compareToIgnoreCase(b.owner());
		});
		if (entries.size() > 15) entries = entries.subList(0, 15);
		List<Component> lines = new ArrayList<>(entries.size());
		for (PlayerScoreEntry e : entries) lines.add(PlayerTeam.formatNameForTeam(sb.getPlayersTeam(e.owner()), e.ownerName()));
		return new Object[] {obj.getDisplayName().getString(), lines};
	}

	private static void refreshTab(Minecraft mc, Demo d) {
		long now = System.currentTimeMillis();
		if (now - tabAt < (tab.widgets.containsKey("commissions") ? 100 : 250)) return; // 15.12.2026: the commission card follows faster
		tabAt = now;
		List<String> lines = d != null ? d.tab() : readTab(mc);
		if (!lines.equals(lastTab)) {
			lastTab = lines;
			if (d == null) keepAsked(tab); // what the modules asked of the old list (a demo's asks are not kept)
			tab = TabInfo.parse(lines);
		}
	}

	/** The tab list in the order the game shows it, one string per entry; headings (bold / underlined) get {@link TabInfo#HEADING} in front. */
	static List<String> readTab(Minecraft mc) {
		ClientPacketListener conn = mc.getConnection();
		if (conn == null) return List.of();
		List<PlayerInfo> infos = new ArrayList<>(conn.getListedOnlinePlayers());
		infos.sort(Comparator.<PlayerInfo>comparingInt(i -> -i.getTabListOrder())
				.thenComparing(i -> i.getTeam() == null ? "" : i.getTeam().getName())
				.thenComparing(i -> i.getProfile().name(), String.CASE_INSENSITIVE_ORDER));
		List<String> out = new ArrayList<>(infos.size());
		for (PlayerInfo i : infos) {
			Component c = mc.gui.hud.getTabList().getNameForDisplay(i);
			String s = c.getString();
			out.add(isHeading(c) && !BoardParser.clean(s).isEmpty() ? TabInfo.HEADING + s : s);
		}
		return out;
	}

	private static boolean isHeading(Component c) {
		boolean[] r = {false};
		c.visit((style, text) -> {
			if (text.isBlank()) return Optional.empty();
			r[0] = style.isBold() || style.isUnderlined();
			return Optional.of(Boolean.TRUE);
		}, Style.EMPTY);
		return r[0];
	}

	private static final int[] LEGACY = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};

	/** Text with section-sign colour codes ("§aGreen§7grey", §l for bold) as a coloured component (demo boards only). */
	public static Component legacy(String s) {
		net.minecraft.network.chat.MutableComponent out = Component.empty();
		StringBuilder sb = new StringBuilder();
		int color = -1;
		boolean bold = false;
		for (int i = 0; i < s.length(); i++) {
			char ch = s.charAt(i);
			if (ch == '§' && i + 1 < s.length()) {
				flush(out, sb, color, bold);
				char code = Character.toLowerCase(s.charAt(++i));
				int idx = Character.digit(code, 16);
				if (idx >= 0) {
					color = LEGACY[idx];
					bold = false;
				} else if (code == 'l') bold = true;
				else if (code == 'r') {
					color = -1;
					bold = false;
				}
				continue;
			}
			sb.append(ch);
		}
		flush(out, sb, color, bold);
		return out;
	}

	private static void flush(net.minecraft.network.chat.MutableComponent out, StringBuilder sb, int color, boolean bold) {
		if (sb.length() == 0) return;
		Style st = Style.EMPTY;
		if (color >= 0) st = st.withColor(net.minecraft.network.chat.TextColor.fromRgb(color));
		if (bold) st = st.withBold(true);
		out.append(Component.literal(sb.toString()).withStyle(st));
		sb.setLength(0);
	}

	/** How much of a bar line (▎▎▎…) is coloured rather than grey: the progress the server drew with colours. */
	public static double barFill(String cleanedLine, int occurrence) {
		List<Double> f = fills.get(cleanedLine);
		return f == null || occurrence < 0 || occurrence >= f.size() ? Double.NaN : f.get(occurrence);
	}

	private static double fillOf(Component c) {
		int[] n = {0, 0};
		c.visit((style, text) -> {
			for (int i = 0; i < text.length(); i++) {
				if (text.charAt(i) != '▎') continue;
				n[1]++;
				int rgb = style.getColor() == null ? 0xFFFFFF : style.getColor().getValue();
				if (rgb != 0xAAAAAA && rgb != 0x555555 && rgb != 0x808080) n[0]++;
			}
			return Optional.empty();
		}, Style.EMPTY);
		return n[1] == 0 ? Double.NaN : n[0] / (double) n[1];
	}

	/** The colour that covers the most characters of a component. */
	private static int dominantColor(Component c) {
		Map<Integer, Integer> weight = new HashMap<>();
		c.visit((style, text) -> {
			if (style.getColor() != null && !BoardParser.clean(text).isEmpty()) weight.merge(style.getColor().getValue(), BoardParser.clean(text).length(), Integer::sum);
			return Optional.empty();
		}, Style.EMPTY);
		int best = -1;
		int bw = 0;
		for (Map.Entry<Integer, Integer> e : weight.entrySet()) {
			if (e.getValue() > bw) {
				bw = e.getValue();
				best = e.getKey();
			}
		}
		return best;
	}

	// -------------------------------------------------------------------------------------------------- dump ---

	/** A text report for adapting the parser: raw sidebar lines (with the odd characters escaped), the tab list and what was understood. */
	public static String dump() {
		Minecraft mc = Minecraft.getInstance();
		StringBuilder sb = new StringBuilder();
		Object[] r = demo != null ? null : readSidebar(mc);
		String title = demo != null ? demo.title() : r == null ? "" : (String) r[0];
		sb.append("sidebar title: ").append(escape(title)).append('\n');
		List<String> raw = new ArrayList<>();
		if (demo != null) raw.addAll(demo.lines());
		else if (r != null) {
			@SuppressWarnings("unchecked") List<Component> cs = (List<Component>) r[1];
			for (Component c : cs) raw.add(c.getString());
		}
		for (int i = 0; i < raw.size(); i++) sb.append(String.format("%2d | %s%n", i, escape(raw.get(i))));
		BoardState st = BoardParser.parse(title, raw);
		sb.append("\nunderstood:\n");
		sb.append("  skyblock=").append(st.skyblock).append(" date=").append(st.date).append(" lobby=").append(st.lobby).append('\n');
		sb.append("  skyblockDate=").append(st.skyblockDate).append(" time=").append(st.time).append('\n');
		sb.append("  location=").append(st.locationIcon).append(' ').append(st.location).append('\n');
		for (var e : st.stats.entrySet()) sb.append("  ").append(e.getKey().label).append(" = ").append(e.getValue().value()).append(e.getValue().gain().isEmpty() ? "" : " (" + e.getValue().gain() + ")").append('\n');
		if (st.hasSlayer()) sb.append("  slayer: ").append(st.slayerBoss).append(" / ").append(st.slayerStatus).append(" ").append(st.slayerCurrent).append('/').append(st.slayerNeeded).append('\n');
		for (String o : st.objective) sb.append("  objective: ").append(o).append('\n');
		for (String x : st.extras) sb.append("  other: ").append(x).append('\n');
		sb.append("\ntab list (").append(demo != null ? "demo" : "live").append("); [H] = heading:\n");
		List<String> tl = demo != null ? demo.tab() : readTab(mc);
		for (int i = 0; i < tl.size(); i++) {
			String t = tl.get(i);
			boolean h = !t.isEmpty() && t.charAt(0) == TabInfo.HEADING;
			sb.append(String.format("%2d | %s%s%n", i, h ? "[H] " : "    ", escape(h ? t.substring(1) : t)));
		}
		TabInfo ti = TabInfo.parse(tl);
		sb.append("\ntab widgets: ").append(ti.sections.keySet()).append('\n');
		sb.append("tab pairs: ").append(ti.kv).append('\n');
		sb.append("tab widgets (title -> value | lines):\n");
		for (var w : ti.widgets.values()) sb.append("  ").append(w.name()).append(" -> ").append(w.value()).append(" | ").append(w.lines()).append('\n');
		sb.append("island: ").append(BoardModules.island(st, ti)).append('\n');
		sb.append(BoardTracker.report());
		Mayor.Info m = Mayor.get(false);
		sb.append("\nmayor: ").append(m == null ? "(not loaded)" : m.name() + " perks=" + m.perks() + " minister=" + m.minister() + " (" + m.ministerPerk() + ")").append('\n');
		return sb.toString();
	}

	private static String escape(String s) {
		StringBuilder b = new StringBuilder();
		for (char ch : s.toCharArray()) {
			if (ch >= 32 && ch < 127) b.append(ch);
			else if (ch == '§') b.append("§");
			else b.append(String.format("\\u%04X", (int) ch));
		}
		return b.toString();
	}
}
