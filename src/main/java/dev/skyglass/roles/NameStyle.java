package dev.skyglass.roles;

import java.util.ArrayList;
import java.util.List;

/**
 * How someone's name looks (3.4, Chroma Light - docs/PARTY-ROLES-PLAN.md part C): its colours (one, or a gradient of up to four,
 * still or moving), bold and italic, a sign before and after it, and a text in place of the name. What of it is used depends on the
 * role ({@link #allowed}): a style from the server is cut down to what its owner's role may do, so nobody can show more than they have.
 * <p>
 * Everything that comes from outside goes through {@link #clean}: no formatting codes, no control or invisible characters, nothing
 * that looks like a rank. Pure, no Minecraft (tested).
 */
public final class NameStyle {
	/** How the colours move: not at all, running along the name, breathing between them, the rainbow. */
	public static final int STILL = 0, FLOW = 1, PULSE = 2, RAINBOW = 3;
	public static final int MAX_TEXT = 20, MAX_SIGN = 3, MAX_COLORS = 4;

	/** The text shown in place of the name ("" - the name itself). */
	public String text = "";
	public String prefix = "", suffix = "";
	/** 0xRRGGBB, one to four; empty: the role's own colours. */
	public List<Integer> colors = new ArrayList<>();
	public int motion = STILL;
	/** How fast it moves, 1 = one round in four seconds. */
	public float speed = 1f;
	public boolean bold, italic;

	public boolean isDefault() {
		return text.isEmpty() && prefix.isEmpty() && suffix.isEmpty() && colors.isEmpty() && !bold && !italic;
	}

	/** A text from outside made harmless: printable, no formatting sign, no brackets (a rank look-alike), at most {@code max} long. */
	public static String clean(String s, int max) {
		String f = filter(s).strip();
		return f.codePointCount(0, f.length()) <= max ? f : f.substring(0, f.offsetByCodePoints(0, max)).strip();
	}

	/**
	 * Only the characters a name may hold - letters, digits, signs and symbols of any script; no formatting sign, no control or
	 * invisible character, no brackets, no line break. Nothing is cut and spaces at the ends stay (for a field that is being typed in).
	 */
	public static String filter(String s) {
		if (s == null) return "";
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < s.length(); ) {
			int c = s.codePointAt(i);
			i += Character.charCount(c);
			if (c == '§') { // an old colour code goes with its letter
				if (i < s.length()) i += Character.charCount(s.codePointAt(i));
				continue;
			}
			if (c == '[' || c == ']' || c == '<' || c == '>' || c == '\\') continue;
			int type = Character.getType(c);
			if (type == Character.CONTROL || type == Character.FORMAT || type == Character.SURROGATE || type == Character.PRIVATE_USE || type == Character.UNASSIGNED
					|| type == Character.LINE_SEPARATOR || type == Character.PARAGRAPH_SEPARATOR) continue;
			if (Character.isWhitespace(c) && c != ' ') continue;
			b.appendCodePoint(c);
		}
		return b.toString();
	}

	/** What a text field holds after something was typed or pasted: {the text, where the caret stands}. */
	public record Edit(String text, int caret) {
	}

	/**
	 * Puts {@code add} into {@code text} at the caret (typed or pasted): filtered, and only as much as still fits into {@code max}
	 * characters. With {@code replaceAll} the text is replaced by it.
	 */
	public static Edit insert(String text, int caret, String add, int max, boolean replaceAll) {
		if (replaceAll) {
			text = "";
			caret = 0;
		}
		caret = Math.max(0, Math.min(text.length(), caret));
		String in = filter(add);
		int room = max - text.codePointCount(0, text.length());
		if (room <= 0 || in.isEmpty()) return new Edit(text, caret);
		if (in.codePointCount(0, in.length()) > room) in = in.substring(0, in.offsetByCodePoints(0, room));
		return new Edit(text.substring(0, caret) + in + text.substring(caret), caret + in.length());
	}

	/** This style with everything from outside cleaned and everything out of range put back in. */
	public NameStyle cleaned() {
		NameStyle s = new NameStyle();
		s.text = clean(text, MAX_TEXT);
		s.prefix = clean(prefix, MAX_SIGN);
		s.suffix = clean(suffix, MAX_SIGN);
		if (colors != null) for (Integer c : colors) if (c != null && s.colors.size() < MAX_COLORS) s.colors.add(c & 0xFFFFFF);
		s.motion = motion < STILL || motion > RAINBOW ? STILL : motion;
		s.speed = Float.isFinite(speed) ? Math.max(0.2f, Math.min(3f, speed)) : 1f;
		s.bold = bold;
		s.italic = italic;
		return s;
	}

	/** This style cut down to what a role may do (cleaned too). */
	public NameStyle allowed(Role role) {
		NameStyle s = cleaned();
		if (!role.may(Role.Right.COLOR)) s.colors.clear();
		else if (!role.may(Role.Right.TWO_COLORS)) while (s.colors.size() > 1) s.colors.remove(s.colors.size() - 1);
		else if (!role.may(Role.Right.GRADIENT)) while (s.colors.size() > 2) s.colors.remove(s.colors.size() - 1);
		if (!role.may(Role.Right.MOVING)) s.motion = STILL;
		if (!role.may(Role.Right.SYMBOLS)) s.prefix = s.suffix = "";
		if (!role.may(Role.Right.TEXT)) s.text = "";
		if (!role.may(Role.Right.BOLD)) s.bold = s.italic = false;
		return s;
	}

	/**
	 * The colour of the name at a place along it (0 its start, 1 its end) at a time - the style's colours, or the role's own when the
	 * style has none.
	 */
	public int colorAt(Role role, float t, long ms) {
		if (colors.isEmpty()) return role.colorAt(t, ms);
		float phase = (ms % (long) (4000 / speed)) / (4000f / speed);
		if (motion == RAINBOW) return hsv(t * 0.6f - phase);
		int n = colors.size();
		int[] c = new int[n];
		for (int i = 0; i < n; i++) c[i] = colors.get(i);
		if (n == 1) return motion == PULSE ? dim(c[0], 0.75f + 0.25f * (float) Math.cos(phase * Math.PI * 2)) : c[0];
		if (motion == FLOW) return Role.blend(c, t, phase, true);
		if (motion == PULSE) return Role.blend(c, 0.5f - 0.5f * (float) Math.cos(phase * Math.PI * 2), 0f, false); // the whole name between the colours
		return Role.blend(c, t, 0f, false);
	}

	/** Whether the colours change with time (the text has to be made anew then). */
	public boolean moves(Role role) {
		return colors.isEmpty() ? role.moving : motion != STILL;
	}

	private static int dim(int rgb, float f) {
		return Math.round((rgb >> 16 & 255) * f) << 16 | Math.round((rgb >> 8 & 255) * f) << 8 | Math.round((rgb & 255) * f);
	}

	private static int hsv(float h) {
		h -= (float) Math.floor(h);
		float x = h * 6;
		int i = (int) x;
		float f = x - i, q = 1 - f;
		float r, g, b;
		switch (i % 6) {
			case 0 -> { r = 1; g = f; b = 0; }
			case 1 -> { r = q; g = 1; b = 0; }
			case 2 -> { r = 0; g = 1; b = f; }
			case 3 -> { r = 0; g = q; b = 1; }
			case 4 -> { r = f; g = 0; b = 1; }
			default -> { r = 1; g = 0; b = q; }
		}
		return Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
	}
}
