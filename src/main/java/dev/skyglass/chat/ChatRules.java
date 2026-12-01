package dev.skyglass.chat;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Your own chat rules (3.2, phase A of docs/PHASES-3X.md): a text to look for and what happens to a line that has it -
 * <b>hide</b> it, show a <b>title</b>, play a <b>sound</b>, or <b>replace</b> the found text. Made with
 * {@code /skyglass rule hide <text>}, {@code title <text>}, {@code sound <text>}, {@code replace <text> => <new text>}; listed with
 * {@code /skyglass rule list}, removed with {@code /skyglass rule del <number>}. The text is looked for anywhere in the line, upper or
 * lower case; written between slashes ({@code /^Bal .* died/}) it is a regular expression. Kept in config/skyglass/chat_rules.json.
 * Every rule is compiled once; a line that matches no rule costs one pass over the rules. Nothing here sends anything: rules only
 * change what you see and hear. No Minecraft, tested.
 */
public final class ChatRules {
	private ChatRules() {
	}

	public enum Action {
		HIDE, TITLE, SOUND, REPLACE
	}

	/** One rule as saved: what to look for, what to do, and for REPLACE the new text. */
	public record Rule(String match, Action action, String text) {
	}

	/** What a line gets: null = nothing. {@code line}: the line to show instead (REPLACE). */
	public record Hit(Rule rule, String line) {
	}

	public static final int MAX_RULES = 60;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static List<Rule> rules = new ArrayList<>();
	private static List<Pattern> compiled = new ArrayList<>();
	private static Path file;

	public static void init(Path dir) {
		file = dir.resolve("chat_rules.json");
		if (!Files.exists(file)) return;
		try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			List<Rule> l = GSON.fromJson(r, new TypeToken<List<Rule>>() { }.getType());
			if (l != null) set(l);
		} catch (Exception e) {
			rules = new ArrayList<>(); // an unreadable file: no rules, the file stays for the player to look at
			compiled = new ArrayList<>();
		}
	}

	/** The pattern of a rule's text, or null when it is not usable ("/…/" = a regular expression, else the text itself, any case). */
	static Pattern compile(String match) {
		if (match == null) return null;
		String m = match.strip();
		if (m.length() < 2) return null;
		try {
			if (m.length() > 2 && m.startsWith("/") && m.endsWith("/")) return Pattern.compile(m.substring(1, m.length() - 1));
			return Pattern.compile(Pattern.quote(m), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
		} catch (PatternSyntaxException e) {
			return null;
		}
	}

	static void set(List<Rule> l) {
		List<Rule> ok = new ArrayList<>();
		List<Pattern> pats = new ArrayList<>();
		for (Rule r : l) {
			Pattern p = r == null || r.action() == null ? null : compile(r.match());
			if (p == null || ok.size() >= MAX_RULES) continue;
			ok.add(new Rule(r.match().strip(), r.action(), r.text() == null ? "" : r.text()));
			pats.add(p);
		}
		rules = ok;
		compiled = pats;
	}

	public static List<Rule> rules() {
		return List.copyOf(rules);
	}

	public static boolean isEmpty() {
		return rules.isEmpty();
	}

	/** The first rule a line (plain text, no colour codes) matches, or null. Lines of SkyGlass itself are never touched. */
	public static Hit match(String plain) {
		if (rules.isEmpty() || plain == null || plain.isEmpty() || plain.startsWith("[SkyGlass]")) return null;
		for (int i = 0; i < rules.size(); i++) {
			java.util.regex.Matcher m = compiled.get(i).matcher(plain);
			if (!m.find()) continue;
			Rule r = rules.get(i);
			if (r.action() != Action.REPLACE) return new Hit(r, null);
			try {
				return new Hit(r, m.replaceAll(java.util.regex.Matcher.quoteReplacement(r.text())));
			} catch (RuntimeException e) {
				return null;
			}
		}
		return null;
	}

	/**
	 * Adds a rule from a command: {@code what} is hide, title, sound or replace; {@code rest} the text ("old => new" for replace).
	 * Returns the sentence for the player.
	 */
	public static String add(String what, String rest) {
		Action a;
		try {
			a = Action.valueOf(what.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return "Rules are: hide, title, sound, replace.";
		}
		String match = rest == null ? "" : rest.strip(), text = "";
		if (a == Action.REPLACE) {
			int i = match.indexOf("=>");
			if (i < 0) return "Write it as: /sg rule replace <text> => <new text>";
			text = match.substring(i + 2).strip();
			match = match.substring(0, i).strip();
		}
		if (compile(match) == null) return match.startsWith("/") ? "That is no valid regular expression." : "The text needs at least two letters.";
		if (rules.size() >= MAX_RULES) return "That is the most rules there can be (" + MAX_RULES + ").";
		List<Rule> l = new ArrayList<>(rules);
		l.add(new Rule(match, a, text));
		set(l);
		save();
		return "Rule " + rules.size() + " added: " + describe(rules.get(rules.size() - 1));
	}

	/** Removes rule {@code n} (1 = the first). */
	public static String remove(int n) {
		if (n < 1 || n > rules.size()) return rules.isEmpty() ? "There are no rules." : "There are rules 1 to " + rules.size() + ".";
		List<Rule> l = new ArrayList<>(rules);
		Rule gone = l.remove(n - 1);
		set(l);
		save();
		return "Removed: " + describe(gone);
	}

	public static String describe(Rule r) {
		return switch (r.action()) {
			case HIDE -> "hide lines with \"" + r.match() + "\"";
			case TITLE -> "title for lines with \"" + r.match() + "\"";
			case SOUND -> "sound for lines with \"" + r.match() + "\"";
			case REPLACE -> "\"" + r.match() + "\" becomes \"" + r.text() + "\"";
		};
	}

	private static void save() {
		if (file == null) return;
		try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			GSON.toJson(rules, w);
		} catch (Exception e) {
			// the rules still work this session
		}
	}
}
