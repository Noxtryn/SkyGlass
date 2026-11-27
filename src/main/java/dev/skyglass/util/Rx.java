package dev.skyglass.util;

import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/** Regular expressions compiled once and kept: code that runs every frame asks here instead of compiling the same pattern again. */
public final class Rx {
	private Rx() {
	}

	private static final ConcurrentHashMap<String, Pattern> CACHE = new ConcurrentHashMap<>();

	public static Pattern p(String regex) {
		Pattern p = CACHE.get(regex);
		if (p == null) {
			p = Pattern.compile(regex);
			if (CACHE.size() < 4096) CACHE.put(regex, p);
		}
		return p;
	}

	public static Pattern p(String regex, int flags) {
		String key = flags + "\u0000" + regex;
		Pattern p = CACHE.get(key);
		if (p == null) {
			p = Pattern.compile(regex, flags);
			if (CACHE.size() < 4096) CACHE.put(key, p);
		}
		return p;
	}

	/** The text without Minecraft's colour codes (§ and the character after it), without a regular expression. */
	public static String noCodes(String s) {
		if (s == null || s.indexOf('§') < 0) return s;
		StringBuilder b = new StringBuilder(s.length());
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '§') {
				i++;
				continue;
			}
			b.append(c);
		}
		return b.toString();
	}
}
