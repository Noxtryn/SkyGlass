package dev.skyglass.mining;

import dev.skyglass.util.Rx;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

final class PowderReward {
	private static final String KIND = "(Gemstone|Mithril|Glacite) Powder";
	private static final Pattern NAME_FIRST = Pattern.compile("^" + KIND + "\\s*[x×:]?\\s*([\\d,]+)$", Pattern.CASE_INSENSITIVE);
	private static final Pattern AMOUNT_FIRST = Pattern.compile("^(?:You (?:received|gained|earned)\\s+)?\\+?([\\d,]+)\\s*[x×]?\\s*(?:[^\\p{ASCII}\\s]+\\s*)?" + KIND + "[.!]?$", Pattern.CASE_INSENSITIVE);
	private static final Pattern BASE = Pattern.compile("(?i)\\bbase\\b");
	private static final Pattern DOUBLE = Pattern.compile("(?i)\\b2\\s*[x×]\\s*powder\\b");
	private static final Pattern DOUBLE_SUFFIX = Pattern.compile("(?i)\\s*(?:\\(|\\[)\\s*(?:2\\s*[x×]\\s*powder|2\\s*[x×]|doubled)\\s*(?:\\)|\\])\\s*$");
	private static final Pattern PERCENT = Pattern.compile("\\+?([0-9]+(?:\\.[0-9]+)?)\\s*%");

	record Credit(String name, long amount, boolean base, boolean doubled) {
		long credited(double hotmPercent, boolean doubleEvent) {
			long scaled = base && hotmPercent > 0 ? Math.round(amount * (1 + hotmPercent / 100)) : amount;
			return doubleEvent && !doubled ? 2 * scaled : scaled;
		}
	}

	private PowderReward() { }

	static Credit parse(String line) {
		String text = Rx.noCodes(line).strip().replaceFirst("^[^\\p{ASCII}\\s]+\\s*", "");
		var suffix = DOUBLE_SUFFIX.matcher(text);
		boolean doubled = suffix.find();
		if (doubled) text = text.substring(0, suffix.start()).strip();
		boolean base = BASE.matcher(text).find();
		if (base) text = text.replaceAll("(?i)\\s*\\(base\\)\\s*|\\bbase\\s+", " ").strip();
		var name = NAME_FIRST.matcher(text);
		var amount = AMOUNT_FIRST.matcher(text);
		if (name.matches()) return credit(name.group(1), name.group(2), base, doubled);
		if (amount.matches()) return credit(amount.group(2), amount.group(1), base, doubled);
		return null;
	}

	private static Credit credit(String kind, String count, boolean base, boolean doubled) {
		try {
			long amount = Long.parseLong(count.replace(",", ""));
			if (amount > Integer.MAX_VALUE) return null;
			return new Credit(kind.toLowerCase(Locale.ROOT) + " powder", amount, base, doubled);
		} catch (NumberFormatException ignored) {
			return null;
		}
	}

	static boolean mentionsDouble(String line) { return DOUBLE.matcher(Rx.noCodes(line)).find(); }

	static double hotmPercent(List<String> lore) {
		for (String raw : lore) {
			String line = Rx.noCodes(raw);
			if (!line.toLowerCase(Locale.ROOT).contains("powder")) continue;
			var match = PERCENT.matcher(line);
			if (match.find()) return Double.parseDouble(match.group(1));
		}
		return -1;
	}
}
