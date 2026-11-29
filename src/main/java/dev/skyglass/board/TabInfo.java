package dev.skyglass.board;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The SkyBlock tab list is a set of widgets: a title line ("Pickaxe Ability:", "Area: Hub", "Powders:") followed by indented lines
 * (" Mithril: 99,918"). This keeps three views: every "key: value" pair, each widget with its value and indented lines, and a
 * legacy "section" view. A title is a line that is not indented (or that the reader marked as bold / underlined).
 */
public final class TabInfo {
	/** Lines the reader marked as headings (bold / underlined in the tab list) start with this. */
	public static final char HEADING = '\u0001';
	private static final Pattern KV = Pattern.compile("^([^:]{1,32}):\\s*(.*)$");
	/** A player line of the list: SkyBlock level in brackets, then the name ("[441] _hakimi ✯"). */
	private static final Pattern PLAYER = Pattern.compile("^\\[\\d{1,4}] [A-Za-z0-9_]{2,16}\\b");

	/** One tab widget: lower-case title without the colon, the text behind the colon on the title line, and its indented lines. */
	public record Widget(String name, String value, List<String> lines) {
	}

	/** Lower-case key -> value; the first line with a key wins. */
	public final Map<String, String> kv = new LinkedHashMap<>();
	/** Lower-case title -> (title value, then the lines below). */
	public final Map<String, List<String>> sections = new LinkedHashMap<>();
	public final Map<String, Widget> widgets = new LinkedHashMap<>();
	/** Every key / widget title a module has asked for: what no module wanted is shown by the board as a card of its own. */
	public final java.util.Set<String> touched = new java.util.HashSet<>();

	public String get(String key) {
		touched.add(key.toLowerCase(Locale.ROOT));
		String v = kv.get(key.toLowerCase(Locale.ROOT));
		return v == null || v.isBlank() ? null : v;
	}

	public List<String> section(String name) {
		touched.add(name.toLowerCase(Locale.ROOT));
		List<String> l = sections.get(name.toLowerCase(Locale.ROOT));
		return l == null ? List.of() : l;
	}

	/** The value of a widget that is either "Key: value" or a title with the value on the next line. */
	public String widget(String name) {
		String v = get(name);
		if (v != null) return v;
		List<String> s = section(name);
		return s.isEmpty() ? null : s.get(0);
	}

	public Widget w(String name) {
		touched.add(name.toLowerCase(Locale.ROOT));
		return widgets.get(name.toLowerCase(Locale.ROOT));
	}

	private static final Pattern COUNT = Pattern.compile("\\((\\d+)\\)");

	/** The widget whose title is {@code name} or {@code name (n)}; null when there is none. */
	public Widget wPrefix(String name) {
		String p = name.toLowerCase(Locale.ROOT);
		touched.add(p);
		Widget w = widgets.get(p);
		if (w != null) return w;
		for (Map.Entry<String, Widget> e : widgets.entrySet()) {
			if (e.getKey().startsWith(p + " (")) {
				touched.add(e.getKey());
				return e.getValue();
			}
		}
		return null;
	}

	/** The n of a title like "Players (24)" or "Party (3)" (also "Visitors: (4)"); -1 when the widget or the number is missing. */
	public int count(String name) {
		Widget w = wPrefix(name);
		if (w == null) return -1;
		Matcher m = COUNT.matcher(w.name() + " " + w.value());
		return m.find() ? Integer.parseInt(m.group(1)) : -1;
	}

	public boolean has(String name) {
		touched.add(name.toLowerCase(Locale.ROOT));
		return widgets.containsKey(name.toLowerCase(Locale.ROOT));
	}

	/** The indented lines of a widget (empty when it is missing). */
	public List<String> lines(String name) {
		Widget w = w(name);
		return w == null ? List.of() : w.lines();
	}

	/** The "Key: value" lines of a widget, keys as written (in order). */
	public Map<String, String> pairs(String name) {
		Map<String, String> out = new LinkedHashMap<>();
		for (String l : lines(name)) {
			Matcher m = KV.matcher(l);
			if (m.matches()) out.putIfAbsent(m.group(1).trim(), m.group(2).trim());
		}
		return out;
	}

	private static int indentOf(String s) {
		int n = 0;
		while (n < s.length() && (s.charAt(n) == ' ' || s.charAt(n) == ' ' || s.charAt(n) == '\t')) n++;
		return n;
	}

	/**
	 * Marked lines (bold / underlined) and unindented lines are titles when the list has such hints; a plain list without any
	 * hint falls back to "a short line without a colon that follows an empty line".
	 */
	public static TabInfo parse(List<String> lines) {
		TabInfo t = new TabInfo();
		boolean marked = false;
		boolean indented = false;
		for (String raw : lines) {
			if (raw == null || raw.isEmpty()) continue;
			if (raw.charAt(0) == HEADING) marked = true;
			else if (indentOf(raw) > 0 && !BoardParser.clean(raw).isEmpty()) indented = true;
		}
		List<String> cur = null;
		Widget curW = null;
		boolean prevBlank = true;
		for (String raw : lines) {
			boolean mark = raw != null && !raw.isEmpty() && raw.charAt(0) == HEADING;
			String body = raw == null ? "" : mark ? raw.substring(1) : raw;
			int indent = indentOf(body);
			String line = BoardParser.clean(body);
			if (line.isEmpty()) {
				cur = null;
				curW = null;
				prevBlank = true;
				continue;
			}
			if (line.startsWith("[")) { // "[Lvl 100] Golden Dragon", "[MVP+] Steve": a value line, never a title or a pair
				// "[441] _hakimi": a player of the list's next column - the widget above has ended (1.57.0: Hypixel's second column of
				// players was read as lines of the last widget, "Active Effects", in the board dump of 28.11.)
				if (curW != null && PLAYER.matcher(line).find() && !curW.name().startsWith("players") && !curW.name().startsWith("party")) {
					cur = null;
					curW = null;
					prevBlank = false;
					continue;
				}
				if (cur != null) cur.add(line);
				if (curW != null) curW.lines().add(line);
				prevBlank = false;
				continue;
			}
			Matcher m = KV.matcher(line);
			boolean pair = m.matches();
			boolean heading;
			if (marked || indented) heading = mark || (indented && indent == 0);
			else heading = prevBlank && !pair && line.length() <= 26;
			prevBlank = false;
			if (heading) {
				String name = pair ? m.group(1).trim() : (line.endsWith(":") ? line.substring(0, line.length() - 1) : line);
				String value = pair ? m.group(2).trim() : "";
				String key = name.toLowerCase(Locale.ROOT);
				cur = t.sections.computeIfAbsent(key, k -> new ArrayList<>());
				if (!value.isEmpty()) cur.add(value);
				curW = new Widget(key, value, new ArrayList<>());
				t.widgets.putIfAbsent(key, curW);
				if (t.widgets.get(key) != curW) curW = t.widgets.get(key); // duplicate title: keep adding to the first
				if (pair) t.kv.putIfAbsent(key, value);
				continue;
			}
			if (pair) t.kv.putIfAbsent(m.group(1).trim().toLowerCase(Locale.ROOT), m.group(2).trim());
			if (cur != null) cur.add(line);
			if (curW != null) curW.lines().add(line);
		}
		return t;
	}
}
