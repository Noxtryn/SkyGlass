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

	/** The island the player is on right now ({@link Island#UNKNOWN} without a board). */
	private static BoardState islandState;
	private static TabInfo islandTab;
	private static Island islandCache = Island.UNKNOWN;

	public static Island island() {
		BoardState st = state();
		if (st == null) return Island.UNKNOWN;
		if (st != islandState || tab != islandTab) { // worked out again only when the board or the tab list changed
			islandState = st;
			islandTab = tab;
			islandCache = BoardModules.island(st, tab);
		}
		return islandCache;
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
		if (now - tabAt < 250) return;
		tabAt = now;
		List<String> lines = d != null ? d.tab() : readTab(mc);
		if (!lines.equals(lastTab)) {
			lastTab = lines;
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
