package dev.skyglass.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Where everything of a formatted answer goes (AI 14, 30.11.2026): the blocks of {@link Markdown} become lines of styled pieces, the
 * boxes behind them (code, table head, list dots) and the places a click opens (links) - all in pixels from the top left of the
 * answer, for one width. The window turns that into text and shapes once per answer and only draws it afterwards. Text is measured
 * through {@link Measure} (the game's font; the tests count letters), so this is pure Java and tested.
 */
public final class MdLayout {
	private MdLayout() {
	}

	/** The width of {@code text} in pixels, bold or not. */
	public interface Measure {
		int width(String text, boolean bold);
	}

	/** How a line is coloured. */
	public enum Role {
		BODY, HEADING, SUBHEADING, MUTED, CODE
	}

	public enum BoxKind {
		INLINE_CODE, DOT, QUOTE, RULE, TABLE_HEAD, TABLE_LINE, CODE
	}

	/** A piece of a line in one style: {@code x} from the line's start, {@code w} wide. */
	public record Seg(String text, boolean bold, boolean italic, boolean code, String link, int x, int w) {
	}

	public record Line(int x, int y, Role role, List<Seg> segs) {
		public int width() {
			return segs.isEmpty() ? 0 : segs.getLast().x() + segs.getLast().w();
		}
	}

	/** A shape behind the text; {@code w < 0}: as wide as the whole answer. */
	public record Box(BoxKind kind, int x, int y, int w, int h) {
	}

	/** A code block: its box from {@code y}, {@code h} high (the first {@link #CODE_HEAD} pixels are its head), and all of its text. */
	public record Code(int y, int h, String lang, String info, String code) {
	}

	public record Link(int x, int y, int w, int h, String url) {
	}

	public record Laid(int width, int height, List<Line> lines, List<Box> boxes, List<Code> codes, List<Link> links) {
	}

	public static final int LINE = 10, GAP = 5, INDENT = 10, CODE_HEAD = 17, CODE_PAD = 6, CELL_X = 5, CELL_Y = 3;
	public static final int MAX_CODE_LINES = 14, MAX_ROUTE_LINES = 3, MIN_CODE_WIDTH = 200, MIN_COLUMN = 28;

	public static Laid layout(List<Markdown.Block> blocks, int maxWidth, Measure m) {
		Out o = new Out(Math.max(60, maxWidth), m);
		for (int i = 0; i < blocks.size(); i++) {
			Markdown.Block b = blocks.get(i);
			if (i > 0) o.y += space(blocks.get(i - 1).kind(), b);
			switch (b.kind()) {
				case PARAGRAPH -> o.text(b.spans(), 0, Role.BODY);
				case HEADING -> {
					List<Markdown.Span> bold = new ArrayList<>();
					for (Markdown.Span s : b.spans()) bold.add(s.bolder());
					o.text(bold, 0, b.level() <= 2 ? Role.HEADING : Role.SUBHEADING);
					o.y += 2;
				}
				case BULLET -> {
					int x = INDENT * b.level();
					o.boxes.add(new Box(BoxKind.DOT, x + 1, o.y + 3, 3, 3));
					o.text(b.spans(), x + 9, Role.BODY);
				}
				case NUMBER -> {
					int x = INDENT * b.level(), mw = Math.max(11, m.width(b.marker() + " ", false));
					o.put(x, o.y, Role.MUTED, List.of(new Seg(b.marker(), false, false, false, null, 0, m.width(b.marker(), false))));
					o.text(b.spans(), x + mw, Role.BODY);
				}
				case QUOTE -> {
					int top = o.y;
					o.text(b.spans(), 8, Role.MUTED);
					o.boxes.add(new Box(BoxKind.QUOTE, 0, top - 1, 2, Math.max(LINE, o.y - top)));
				}
				case RULE -> {
					o.boxes.add(new Box(BoxKind.RULE, 0, o.y + 1, -1, 1));
					o.y += 3;
				}
				case CODE -> o.code(b);
				case TABLE -> o.table(b);
			}
		}
		return new Laid(o.width, o.y, List.copyOf(o.lines), List.copyOf(o.boxes), List.copyOf(o.codes), List.copyOf(o.links));
	}

	/** The room above a block. */
	private static int space(Markdown.Kind before, Markdown.Block b) {
		boolean boxBefore = before == Markdown.Kind.CODE || before == Markdown.Kind.TABLE;
		return switch (b.kind()) {
			case HEADING -> 7;
			case CODE, TABLE -> 5;
			case RULE -> 4;
			default -> b.gap() || boxBefore ? GAP : before == Markdown.Kind.RULE ? 3 : 0;
		};
	}

	private static final class Out {
		final int max;
		final Measure m;
		final List<Line> lines = new ArrayList<>();
		final List<Box> boxes = new ArrayList<>();
		final List<Code> codes = new ArrayList<>();
		final List<Link> links = new ArrayList<>();
		int y, width;

		Out(int max, Measure m) {
			this.max = max;
			this.m = m;
		}

		/** A wrapped text from {@code x} to the right edge, down from the current line. */
		void text(List<Markdown.Span> spans, int x, Role role) {
			List<List<Seg>> wrapped = wrap(spans, max - x, m);
			if (wrapped.isEmpty()) wrapped = List.of(List.of());
			for (List<Seg> segs : wrapped) {
				put(x, y, role, segs);
				y += LINE;
			}
		}

		/** One line at a place, with the boxes behind its code and the links in it. */
		void put(int x, int yy, Role role, List<Seg> segs) {
			if (segs.isEmpty()) return;
			Line l = new Line(x, yy, role, segs);
			lines.add(l);
			for (Seg s : segs) {
				if (s.code() && role != Role.CODE) boxes.add(new Box(BoxKind.INLINE_CODE, x + s.x() - 2, yy - 1, s.w() + 4, LINE));
				if (s.link() != null) links.add(new Link(x + s.x(), yy - 1, s.w(), LINE, s.link()));
			}
			width = Math.max(width, x + l.width());
		}

		void code(Markdown.Block b) {
			int top = y, inner = max - 2 * CODE_PAD, limit = b.lang().equals("route") ? MAX_ROUTE_LINES : MAX_CODE_LINES, shown = 0;
			y += CODE_HEAD;
			boolean more = false;
			List<Line> text = new ArrayList<>();
			outer:
			for (String raw : b.code().split("\n", -1)) {
				String rest = raw.stripTrailing();
				do {
					if (shown == limit) {
						more = true;
						break outer;
					}
					int k = m.width(rest, false) <= inner ? rest.length() : fit(rest, false, inner, m);
					String piece = rest.substring(0, k);
					if (!piece.isBlank()) text.add(new Line(CODE_PAD, y, Role.CODE, List.of(new Seg(piece, false, false, true, null, 0, m.width(piece, false)))));
					rest = rest.substring(k);
					y += LINE;
					shown++;
				} while (!rest.isEmpty());
			}
			if (more) {
				text.add(new Line(CODE_PAD, y, Role.MUTED, List.of(new Seg("…", false, false, false, null, 0, m.width("…", false)))));
				y += LINE;
			}
			y += CODE_PAD - 2;
			boxes.add(new Box(BoxKind.CODE, 0, top, -1, y - top));
			codes.add(new Code(top, y - top, b.lang(), b.marker(), b.code()));
			for (Line l : text) {
				lines.add(l);
				width = Math.max(width, l.x() + l.width() + CODE_PAD);
			}
			width = Math.max(width, Math.min(max, MIN_CODE_WIDTH));
		}

		void table(Markdown.Block b) {
			List<List<List<Markdown.Span>>> rows = b.rows();
			int cols = rows.isEmpty() ? 0 : rows.getFirst().size();
			if (cols == 0) return;
			// the head is bold
			List<List<List<Markdown.Span>>> styled = new ArrayList<>();
			for (int r = 0; r < rows.size(); r++) {
				List<List<Markdown.Span>> row = new ArrayList<>();
				for (List<Markdown.Span> cell : rows.get(r)) {
					if (r > 0) row.add(cell);
					else {
						List<Markdown.Span> bold = new ArrayList<>();
						for (Markdown.Span s : cell) bold.add(s.bolder());
						row.add(bold);
					}
				}
				styled.add(row);
			}
			int[] w = new int[cols];
			for (List<List<Markdown.Span>> row : styled)
				for (int c = 0; c < cols; c++) {
					int cw = 0;
					for (Markdown.Span s : row.get(c)) cw += m.width(s.text(), s.bold());
					w[c] = Math.max(w[c], cw);
				}
			int avail = Math.max(cols * MIN_COLUMN, max - cols * 2 * CELL_X), sum = 0;
			for (int x : w) sum += x;
			while (sum > avail) { // too wide: the widest column gives way first, down to a few letters
				int widest = 0, second = MIN_COLUMN;
				for (int c = 1; c < cols; c++) if (w[c] > w[widest]) widest = c;
				for (int c = 0; c < cols; c++) if (c != widest) second = Math.max(second, w[c]);
				if (w[widest] <= MIN_COLUMN) break;
				int target = Math.max(MIN_COLUMN, Math.max(second, w[widest] - (sum - avail)));
				if (target >= w[widest]) target = w[widest] - 1;
				sum -= w[widest] - target;
				w[widest] = target;
			}
			int tableW = 0;
			for (int x : w) tableW += x + 2 * CELL_X;
			for (int r = 0; r < styled.size(); r++) {
				List<List<List<Seg>>> cells = new ArrayList<>();
				int n = 1;
				for (int c = 0; c < cols; c++) {
					List<List<Seg>> wrapped = wrap(styled.get(r).get(c), w[c], m);
					cells.add(wrapped);
					n = Math.max(n, wrapped.size());
				}
				int rowH = n * LINE + 2 * CELL_Y - 1;
				boxes.add(r == 0 ? new Box(BoxKind.TABLE_HEAD, 0, y, tableW, rowH) : new Box(BoxKind.TABLE_LINE, 0, y, tableW, 1));
				int cx = 0;
				for (int c = 0; c < cols; c++) {
					for (int k = 0; k < cells.get(c).size(); k++) put(cx + CELL_X, y + CELL_Y + k * LINE, Role.BODY, cells.get(c).get(k));
					cx += w[c] + 2 * CELL_X;
				}
				y += rowH;
			}
			width = Math.max(width, tableW);
		}
	}

	// ------------------------------------------------------------------------------------------------ wrapping

	/**
	 * The lines of a styled text that fit {@code maxWidth}: broken at spaces, a word that is wider than a line is cut. Words in the
	 * same style that stand side by side are one piece.
	 */
	public static List<List<Seg>> wrap(List<Markdown.Span> spans, int maxWidth, Measure m) {
		Wrapper w = new Wrapper(Math.max(20, maxWidth), m);
		for (Markdown.Span sp : spans) {
			String t = sp.text();
			int i = 0, n = t.length();
			while (i < n) {
				if (t.charAt(i) == ' ') {
					w.space = true;
					i++;
					continue;
				}
				int j = i;
				while (j < n && t.charAt(j) != ' ') j++;
				w.word(t.substring(i, j), sp);
				i = j;
			}
		}
		return w.done();
	}

	/** How many letters of {@code s} fit {@code max} pixels (at least one). */
	private static int fit(String s, boolean bold, int max, Measure m) {
		int lo = 1, hi = s.length();
		while (lo < hi) {
			int mid = (lo + hi + 1) / 2;
			if (m.width(s.substring(0, mid), bold) <= max) lo = mid;
			else hi = mid - 1;
		}
		if (lo < s.length() && Character.isLowSurrogate(s.charAt(lo)) && lo > 1) lo--; // never between the halves of one sign
		return lo;
	}

	private static final class Wrapper {
		final int max;
		final Measure m;
		final List<List<Seg>> lines = new ArrayList<>();
		List<Seg> line = new ArrayList<>();
		/** Where the open piece starts; the open piece and its style. */
		int x;
		final StringBuilder open = new StringBuilder();
		Markdown.Span style;
		boolean space;

		Wrapper(int max, Measure m) {
			this.max = max;
			this.m = m;
		}

		void word(String word, Markdown.Span sp) {
			boolean has = x > 0 || open.length() > 0;
			String lead = space && has ? " " : "";
			space = false;
			boolean same = open.length() > 0 && same(style, sp);
			// the space between two styles belongs to the plain one (not into the box behind code, not under a link's line)
			boolean toOpen = open.length() > 0 && (!special(style) || special(sp));
			int wide = same ? x + m.width(open + lead + word, sp.bold())
					: x + (open.length() > 0 ? m.width(open + (toOpen ? lead : ""), style.bold()) : 0) + m.width((toOpen ? "" : lead) + word, sp.bold());
			if (has && wide > max) {
				newLine();
				lead = "";
				same = false;
				has = false;
			}
			if (!has) { // alone on its line: a word wider than the line is cut into pieces
				while (word.length() > 1 && m.width(word, sp.bold()) > max) {
					int k = fit(word, sp.bold(), max, m);
					style = sp;
					open.append(word, 0, k);
					newLine();
					word = word.substring(k);
				}
			}
			if (same) open.append(lead).append(word);
			else {
				if (open.length() > 0) {
					if (toOpen) {
						open.append(lead);
						lead = "";
					}
					close();
				} else lead = "";
				style = sp;
				open.append(lead).append(word);
			}
		}

		private static boolean special(Markdown.Span s) {
			return s.code() || s.link() != null;
		}

		private static boolean same(Markdown.Span a, Markdown.Span b) {
			return a != null && a.bold() == b.bold() && a.italic() == b.italic() && a.code() == b.code() && Objects.equals(a.link(), b.link());
		}

		void close() {
			if (open.length() == 0) return;
			int w = m.width(open.toString(), style.bold());
			line.add(new Seg(open.toString(), style.bold(), style.italic(), style.code(), style.link(), x, w));
			x += w;
			open.setLength(0);
		}

		void newLine() {
			close();
			if (!line.isEmpty()) {
				Seg last = line.getLast(); // no space at the end of a line (it would widen a box behind code)
				if (last.text().endsWith(" ")) {
					String t = last.text().stripTrailing();
					line.set(line.size() - 1, new Seg(t, last.bold(), last.italic(), last.code(), last.link(), last.x(), m.width(t, last.bold())));
				}
			}
			lines.add(List.copyOf(line));
			line = new ArrayList<>();
			x = 0;
			style = null;
		}

		List<List<Seg>> done() {
			close();
			if (!line.isEmpty()) newLine();
			return lines;
		}
	}
}
