package dev.skyglass.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Markdown the SkyGlass service's answers are written in (AI 14, 30.11.2026, the owner: "besser schreibt, formativer schreibt"):
 * headings, lists, numbered steps, tables, code blocks (routes), quotes, and inside a line bold, italic, {@code code} and links. Read
 * into blocks the window draws ({@link MdLayout}); {@link #plain} gives the same answer as plain words (the pet's bubble, the voice).
 * Not all of Markdown - what a chat answer uses, and anything else stays readable text. Pure Java (no Minecraft), so the tests check
 * it.
 */
public final class Markdown {
	private Markdown() {
	}

	public enum Kind {
		PARAGRAPH, HEADING, BULLET, NUMBER, QUOTE, CODE, TABLE, RULE
	}

	/** A run of text in one style; {@code link} is the address a link opens, or null. */
	public record Span(String text, boolean bold, boolean italic, boolean code, String link) {
		public static Span of(String text) {
			return new Span(text, false, false, false, null);
		}

		Span bolder() {
			return new Span(text, true, italic, code, link);
		}
	}

	/**
	 * One block. {@code level}: 1-3 for a heading, the depth (0-2) for a list item. {@code marker}: "1." of a numbered step, and for a
	 * code block what follows the language ("crystal_hollows" in {@code ```route crystal_hollows}). {@code lang} and {@code code}: a
	 * code block's language (lower case, "" without one) and its text. {@code rows}: a table, the first row is its head. {@code gap}: an
	 * empty line stood before it.
	 */
	public record Block(Kind kind, int level, String marker, List<Span> spans, String lang, String code, List<List<List<Span>>> rows, boolean gap) {
		static Block text(Kind kind, int level, String marker, List<Span> spans, boolean gap) {
			return new Block(kind, level, marker, spans, "", "", List.of(), gap);
		}
	}

	private static final char BACKSLASH = 92, BAR = 124, TICK = 96;
	private static final Pattern FENCE = Pattern.compile("^\\s{0,3}(```+|~~~+)\\s*([^`\\s]*)\\s*([^`]*)$");
	private static final Pattern HEADING = Pattern.compile("^\\s{0,3}(#{1,6})\\s+(.*?)\\s*#*\\s*$");
	private static final Pattern RULE = Pattern.compile("^\\s{0,3}([-*_])(?:\\s*\\1){2,}\\s*$");
	private static final Pattern BULLET = Pattern.compile("^(\\s*)[-*+•]\\s+(.*)$");
	private static final Pattern NUMBER = Pattern.compile("^(\\s*)(\\d{1,3})[.)]\\s+(.*)$");
	private static final Pattern QUOTE = Pattern.compile("^\\s{0,3}>\\s?(.*)$");
	private static final Pattern TABLE_RULE = Pattern.compile("^\\s*\\|?\\s*:?-+:?\\s*(?:\\|\\s*:?-+:?\\s*)*\\|?\\s*$");
	public static final int MAX_COLUMNS = 6;

	/** The blocks of {@code text}, in order. Never fails: what is no Markdown is a paragraph. */
	public static List<Block> parse(String text) {
		List<Block> out = new ArrayList<>();
		if (text == null || text.isBlank()) return out;
		String[] lines = text.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "    ").split("\n", -1);
		boolean gap = false;
		for (int i = 0; i < lines.length; i++) {
			String line = lines[i];
			if (line.isBlank()) {
				gap = !out.isEmpty();
				continue;
			}
			Matcher m = FENCE.matcher(line);
			if (m.matches()) { // a code block, up to its closing fence (or the end: an answer that was cut)
				String fence = m.group(1).substring(0, 3);
				StringBuilder code = new StringBuilder();
				int j = i + 1;
				for (; j < lines.length; j++) {
					String s = lines[j].strip();
					if (s.startsWith(fence) && s.replace(fence.charAt(0), ' ').isBlank()) break;
					if (code.length() > 0) code.append('\n');
					code.append(lines[j]);
				}
				out.add(new Block(Kind.CODE, 0, m.group(3).strip(), List.of(), m.group(2).toLowerCase(java.util.Locale.ROOT), strip(code.toString()), List.of(), gap));
				gap = false;
				i = j;
				continue;
			}
			m = HEADING.matcher(line);
			if (m.matches() && !m.group(2).isBlank()) {
				out.add(Block.text(Kind.HEADING, Math.min(3, m.group(1).length()), "", inline(m.group(2)), gap));
				gap = false;
				continue;
			}
			if (RULE.matcher(line).matches()) {
				out.add(Block.text(Kind.RULE, 0, "", List.of(), gap));
				gap = false;
				continue;
			}
			if (line.indexOf(BAR) >= 0 && i + 1 < lines.length && lines[i + 1].indexOf('-') >= 0 && lines[i + 1].indexOf(BAR) >= 0
					&& TABLE_RULE.matcher(lines[i + 1]).matches()) {
				List<List<List<Span>>> rows = new ArrayList<>();
				rows.add(cells(line));
				int j = i + 2;
				for (; j < lines.length && !lines[j].isBlank() && lines[j].indexOf(BAR) >= 0; j++) rows.add(cells(lines[j]));
				int cols = 0;
				for (List<List<Span>> r : rows) cols = Math.max(cols, r.size());
				cols = Math.min(cols, MAX_COLUMNS);
				List<List<List<Span>>> even = new ArrayList<>();
				for (List<List<Span>> r : rows) { // every row as wide as the widest
					List<List<Span>> row = new ArrayList<>(r.size() > cols ? r.subList(0, cols) : r);
					while (row.size() < cols) row.add(List.of());
					even.add(List.copyOf(row));
				}
				out.add(new Block(Kind.TABLE, 0, "", List.of(), "", "", List.copyOf(even), gap));
				gap = false;
				i = j - 1;
				continue;
			}
			m = QUOTE.matcher(line);
			if (m.matches()) {
				out.add(Block.text(Kind.QUOTE, 0, "", inline(m.group(1)), gap));
				gap = false;
				continue;
			}
			m = BULLET.matcher(line);
			if (m.matches()) {
				out.add(Block.text(Kind.BULLET, depth(m.group(1)), "•", inline(m.group(2)), gap));
				gap = false;
				continue;
			}
			m = NUMBER.matcher(line);
			if (m.matches()) {
				out.add(Block.text(Kind.NUMBER, depth(m.group(1)), m.group(2) + ".", inline(m.group(3)), gap));
				gap = false;
				continue;
			}
			// an indented line right under a list item goes on with it
			if (!gap && !out.isEmpty() && line.startsWith("  ") && (out.getLast().kind() == Kind.BULLET || out.getLast().kind() == Kind.NUMBER)) {
				Block last = out.removeLast();
				List<Span> more = new ArrayList<>(last.spans());
				more.add(Span.of(" "));
				more.addAll(inline(line.strip()));
				out.add(Block.text(last.kind(), last.level(), last.marker(), merge(more), last.gap()));
				continue;
			}
			out.add(Block.text(Kind.PARAGRAPH, 0, "", inline(line.strip()), gap));
			gap = false;
		}
		return out;
	}

	/** Plain text as blocks, a line each - a question of the player is never read as Markdown. */
	public static List<Block> literal(String text) {
		List<Block> out = new ArrayList<>();
		boolean gap = false;
		for (String line : (text == null ? "" : text).replace("\r", "").split("\n", -1)) {
			if (line.isBlank()) {
				gap = !out.isEmpty();
				continue;
			}
			out.add(Block.text(Kind.PARAGRAPH, 0, "", List.of(Span.of(line.strip())), gap));
			gap = false;
		}
		return out;
	}

	private static int depth(String indent) {
		return indent.length() < 2 ? 0 : indent.length() < 6 ? 1 : 2;
	}

	/** Leading and trailing empty lines away, the indentation of the first line kept. */
	private static String strip(String code) {
		return code.replaceAll("^(?:[ \\t]*\\n)+", "").stripTrailing();
	}

	/** The cells of a table row: split at the bars (not inside code, not after a backslash), the outer bars dropped. */
	private static List<List<Span>> cells(String line) {
		String s = line.strip();
		List<String> parts = new ArrayList<>();
		StringBuilder cur = new StringBuilder();
		boolean code = false;
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == BACKSLASH && i + 1 < s.length() && s.charAt(i + 1) == BAR) {
				cur.append(BAR);
				i++;
			} else if (c == TICK) {
				code = !code;
				cur.append(c);
			} else if (c == BAR && !code) {
				parts.add(cur.toString());
				cur.setLength(0);
			} else cur.append(c);
		}
		parts.add(cur.toString());
		if (!parts.isEmpty() && parts.getFirst().isBlank()) parts.removeFirst();
		if (!parts.isEmpty() && parts.getLast().isBlank()) parts.removeLast();
		List<List<Span>> out = new ArrayList<>();
		for (String p : parts) out.add(inline(p.strip()));
		return out;
	}

	// ------------------------------------------------------------------------------------------------ inside a line

	/** The styled runs of one line: **bold**, *italic*, `code`, [text](https://…), a bare address; a backslash keeps a sign as it is. */
	public static List<Span> inline(String s) {
		List<Span> out = new ArrayList<>();
		if (s != null) inline(s, false, false, null, out, 0);
		return merge(out);
	}

	private static final String ESCAPABLE = "\\`*_[]()#+-.!|>~{}";

	private static void inline(String s, boolean bold, boolean italic, String link, List<Span> out, int deep) {
		StringBuilder cur = new StringBuilder();
		int n = s.length();
		for (int i = 0; i < n; ) {
			char c = s.charAt(i);
			if (c == BACKSLASH && i + 1 < n && ESCAPABLE.indexOf(s.charAt(i + 1)) >= 0) {
				cur.append(s.charAt(i + 1));
				i += 2;
				continue;
			}
			if (c == TICK) {
				int run = run(s, i, TICK);
				int end = s.indexOf(s.substring(i, i + run), i + run);
				if (end >= 0) {
					flush(cur, bold, italic, link, out);
					String code = s.substring(i + run, end).strip();
					if (!code.isEmpty()) out.add(new Span(code, bold, italic, true, link));
					i = end + run;
					continue;
				}
			}
			if ((c == '*' || c == '_') && deep < 6) {
				int run = Math.min(3, run(s, i, c));
				boolean opens = i + run < n && !Character.isWhitespace(s.charAt(i + run)) && (c == '*' || i == 0 || !Character.isLetterOrDigit(s.charAt(i - 1)));
				int end = opens ? closing(s, i + run, run, c) : -1;
				if (end < 0 && opens && run > 1) { // "**" without its end may still be "*" + "*italic*"
					run = 1;
					end = closing(s, i + 1, 1, c);
				}
				if (end >= 0) {
					flush(cur, bold, italic, link, out);
					inline(s.substring(i + run, end), bold || run >= 2, italic || run != 2, link, out, deep + 1);
					i = end + run;
					continue;
				}
				cur.append(s, i, i + run);
				i += run;
				continue;
			}
			if (c == '~' && i + 1 < n && s.charAt(i + 1) == '~') { // struck through: the words stay, the signs go
				int end = s.indexOf("~~", i + 2);
				if (end > i + 2) {
					flush(cur, bold, italic, link, out);
					inline(s.substring(i + 2, end), bold, italic, link, out, deep + 1);
					i = end + 2;
					continue;
				}
			}
			if (c == '[' && link == null) {
				int close = bracket(s, i);
				if (close > i && close + 1 < n && s.charAt(close + 1) == '(') {
					int endUrl = s.indexOf(')', close + 2);
					if (endUrl > 0) {
						String url = s.substring(close + 2, endUrl).strip();
						int sp = url.indexOf(' ');
						if (sp > 0) url = url.substring(0, sp); // [text](address "title")
						if (isUrl(url)) {
							flush(cur, bold, italic, link, out);
							inline(s.substring(i + 1, close), bold, italic, url, out, deep + 1);
							i = endUrl + 1;
							continue;
						}
					}
				}
			}
			if (c == 'h' && link == null && (s.startsWith("https://", i) || s.startsWith("http://", i)) && (i == 0 || !Character.isLetterOrDigit(s.charAt(i - 1)))) {
				int e = i;
				while (e < n && !Character.isWhitespace(s.charAt(e)) && "<>\"`|".indexOf(s.charAt(e)) < 0) e++;
				while (e > i && ".,;:!?)]*_'".indexOf(s.charAt(e - 1)) >= 0) e--;
				String url = s.substring(i, e);
				if (isUrl(url)) {
					flush(cur, bold, italic, link, out);
					out.add(new Span(url, bold, italic, false, url));
					i = e;
					continue;
				}
			}
			cur.append(c);
			i++;
		}
		flush(cur, bold, italic, link, out);
	}

	private static boolean isUrl(String url) {
		return (url.startsWith("https://") || url.startsWith("http://")) && url.length() > 10 && url.length() <= 300 && url.indexOf(' ') < 0;
	}

	private static int run(String s, int i, char c) {
		int n = 0;
		while (i + n < s.length() && s.charAt(i + n) == c) n++;
		return n;
	}

	/** Where the {@code run} signs {@code c} that end an emphasis begun before {@code from} stand, or -1. Code and escapes are skipped. */
	private static int closing(String s, int from, int run, char c) {
		boolean inner = false; // inside a "**…**" while the end of a "*…*" is looked for
		for (int j = from; j < s.length(); j++) {
			char x = s.charAt(j);
			if (x == BACKSLASH) {
				j++;
				continue;
			}
			if (x == TICK) {
				int r = run(s, j, TICK);
				int end = s.indexOf(s.substring(j, j + r), j + r);
				if (end >= 0) {
					j = end + r - 1;
					continue;
				}
			}
			if (x != c) continue;
			int r = run(s, j, c);
			if (run == 1 && r == 2) { // a bold part inside the italic one
				inner = !inner;
				j++;
				continue;
			}
			if (r < run || inner && run == 1) {
				j += r - 1;
				continue;
			}
			boolean closes = j > from && !Character.isWhitespace(s.charAt(j - 1));
			int at = j + (r - run); // "**bold *it***": the last signs of the row end the outer one
			boolean wordEnd = c == '*' || at + run >= s.length() || !Character.isLetterOrDigit(s.charAt(at + run));
			if (closes && wordEnd) return run == 1 && r == 3 ? j : at;
			j += r - 1;
		}
		return -1;
	}

	/** The "]" that closes the "[" at {@code open} (brackets inside count), or -1. */
	private static int bracket(String s, int open) {
		int depth = 0;
		for (int j = open; j < s.length(); j++) {
			char x = s.charAt(j);
			if (x == BACKSLASH) j++;
			else if (x == '[') depth++;
			else if (x == ']' && --depth == 0) return j;
		}
		return -1;
	}

	private static void flush(StringBuilder cur, boolean bold, boolean italic, String link, List<Span> out) {
		if (cur.length() == 0) return;
		out.add(new Span(cur.toString(), bold, italic, false, link));
		cur.setLength(0);
	}

	/** Neighbours in the same style become one run; empty runs go. */
	static List<Span> merge(List<Span> in) {
		List<Span> out = new ArrayList<>();
		for (Span s : in) {
			if (s.text().isEmpty()) continue;
			if (!out.isEmpty()) {
				Span p = out.getLast();
				if (p.bold() == s.bold() && p.italic() == s.italic() && !p.code() && !s.code() && java.util.Objects.equals(p.link(), s.link())) {
					out.set(out.size() - 1, new Span(p.text() + s.text(), p.bold(), p.italic(), false, p.link()));
					continue;
				}
			}
			out.add(s);
		}
		return List.copyOf(out);
	}

	// ------------------------------------------------------------------------------------------------ as plain words

	public static String plain(List<Span> spans) {
		StringBuilder b = new StringBuilder();
		for (Span s : spans) b.append(s.text());
		return b.toString();
	}

	/**
	 * The answer without any Markdown: the words of headings, lists and tables, a line each; a route is only named (nobody reads
	 * coordinates aloud), other code stays. For the pet's bubble, its voice and the mods that show plain text.
	 */
	public static String plain(String text) {
		StringBuilder b = new StringBuilder();
		for (Block k : parse(text)) {
			if (k.gap() && b.length() > 0) b.append('\n');
			switch (k.kind()) {
				case PARAGRAPH, QUOTE -> b.append(plain(k.spans())).append('\n');
				case HEADING -> b.append(plain(k.spans())).append(endsLikeSentence(plain(k.spans())) ? "" : ":").append('\n');
				case BULLET -> b.append("  ".repeat(k.level())).append("- ").append(plain(k.spans())).append('\n');
				case NUMBER -> b.append("  ".repeat(k.level())).append(k.marker()).append(' ').append(plain(k.spans())).append('\n');
				case CODE -> b.append(k.lang().equals("route") ? "(route)" : k.code()).append('\n');
				case TABLE -> {
					for (int r = 0; r < k.rows().size(); r++) {
						List<String> cells = new ArrayList<>();
						for (List<Span> c : k.rows().get(r)) cells.add(plain(c));
						b.append(r == 0 ? String.join(" - ", cells) : String.join(": ", firstAndRest(cells))).append('\n');
					}
				}
				case RULE -> {
				}
			}
		}
		return b.toString().strip();
	}

	private static boolean endsLikeSentence(String s) {
		return s.isEmpty() || ":.!?".indexOf(s.charAt(s.length() - 1)) >= 0;
	}

	/** "Ruby: 1,200, fast" from the cells of a table row. */
	private static List<String> firstAndRest(List<String> cells) {
		if (cells.size() < 2) return cells;
		return List.of(cells.getFirst(), String.join(", ", cells.subList(1, cells.size())));
	}

	/**
	 * The answer as it goes back to the model with the next question: routes out (hundreds of coordinates the model does not need
	 * again), everything else as written.
	 */
	public static String forHistory(String text) {
		if (text == null) return "";
		if (!text.contains("```route")) return text;
		StringBuilder b = new StringBuilder();
		boolean route = false;
		for (String line : text.split("\n", -1)) {
			String s = line.strip();
			if (!route && s.startsWith("```route")) {
				route = true;
				b.append("(a route was attached here)\n");
				continue;
			}
			if (route) {
				if (s.startsWith("```")) route = false;
				continue;
			}
			b.append(line).append('\n');
		}
		return b.toString().strip();
	}
}
