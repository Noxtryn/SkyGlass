package dev.skyglass.tooltip;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;

/** One line of a tooltip, letter by letter: its text and the style each letter came in (colour codes in the text are worked out already). */
final class TipLine {
	static final TipLine EMPTY = new TipLine("", new Style[0]);

	final String text;
	private final Style[] styles;

	private TipLine(String text, Style[] styles) {
		this.text = text;
		this.styles = styles;
	}

	static TipLine of(FormattedCharSequence line) {
		StringBuilder b = new StringBuilder();
		List<Style> st = new ArrayList<>();
		line.accept((at, style, letter) -> {
			b.appendCodePoint(letter);
			for (int i = Character.charCount(letter); i > 0; i--) st.add(style);
			return true;
		});
		return new TipLine(b.toString(), st.toArray(new Style[0]));
	}

	static TipLine of(Component line) {
		return of(line.getVisualOrderText());
	}

	static TipLine of(String text, int rgb) {
		Style[] st = new Style[text.length()];
		java.util.Arrays.fill(st, Style.EMPTY.withColor(rgb & 0xFFFFFF));
		return new TipLine(text, st);
	}

	int length() {
		return text.length();
	}

	boolean blank() {
		return text.isBlank();
	}

	Style style(int at) {
		return styles[at];
	}

	/** The colour of a letter, -1 for none. */
	int color(int at) {
		TextColor c = at < 0 || at >= styles.length ? null : styles[at].getColor();
		return c == null ? -1 : c.getValue();
	}

	/** The colour of the first letter that is not a space, -1 for none. */
	int color() {
		for (int i = 0; i < text.length(); i++) if (!Character.isWhitespace(text.charAt(i))) return color(i);
		return -1;
	}

	TipLine sub(int from, int to) {
		if (from <= 0 && to >= text.length()) return this;
		from = Math.max(0, from);
		to = Math.min(text.length(), to);
		return from >= to ? EMPTY : new TipLine(text.substring(from, to), java.util.Arrays.copyOfRange(styles, from, to));
	}

	TipLine sub(int from) {
		return sub(from, text.length());
	}

	TipLine strip() {
		int a = 0, b = text.length();
		while (a < b && Character.isWhitespace(text.charAt(a))) a++;
		while (b > a && Character.isWhitespace(text.charAt(b - 1))) b--;
		return sub(a, b);
	}

	/** This line and the next one as one sentence. */
	TipLine join(TipLine next) {
		if (text.isEmpty()) return next;
		if (next.text.isEmpty()) return this;
		boolean space = !text.endsWith(" ") && !next.text.startsWith(" ");
		Style[] st = java.util.Arrays.copyOf(styles, styles.length + next.styles.length + (space ? 1 : 0));
		if (space) st[styles.length] = styles[styles.length - 1];
		System.arraycopy(next.styles, 0, st, styles.length + (space ? 1 : 0), next.styles.length);
		return new TipLine(text + (space ? " " : "") + next.text, st);
	}

	/** The line without the letters {@code gone} names (1 = goes). */
	TipLine without(boolean[] gone) {
		StringBuilder b = new StringBuilder();
		List<Style> st = new ArrayList<>();
		for (int i = 0; i < text.length(); i++) {
			if (gone[i]) continue;
			b.append(text.charAt(i));
			st.add(styles[i]);
		}
		return new TipLine(b.toString(), st.toArray(new Style[0]));
	}

	/** The line as the game writes it, one piece per style; {@code look} changes each style on the way. */
	Component component(UnaryOperator<Style> look) {
		MutableComponent out = Component.empty();
		int from = 0;
		for (int i = 1; i <= text.length(); i++) {
			if (i < text.length() && styles[i].equals(styles[from])) continue;
			out.append(Component.literal(text.substring(from, i)).withStyle(look.apply(styles[from])));
			from = i;
		}
		return out;
	}

	@Override
	public String toString() {
		return text;
	}
}
