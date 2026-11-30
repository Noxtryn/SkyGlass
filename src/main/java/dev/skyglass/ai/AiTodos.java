package dev.skyglass.ai;

import dev.skyglass.planner.PlannerStore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Todos with SkyGlass AI (AI 6, 30.11.2026): Claude ends a plan with a block "TODOS:" and "- task" lines ({@link #split}); the window
 * shows the answer without it and a button "Add to my todos" that puts them into SkyGlass's own todos (planner, "Today" card), once,
 * without doubles, with Undo. The open todos go with each question (context), so they can be talked about.
 */
public final class AiTodos {
	public static final int MAX = 8, MAX_TEXT = 80;
	private static final Pattern DAILY = Pattern.compile("\\s*\\((?:daily|täglich|taeglich|jeden tag|every day)\\)\\s*$", Pattern.CASE_INSENSITIVE);
	private static final Pattern BULLET = Pattern.compile("^\\s*(?:[-*•]|\\d{1,2}[.)])\\s+(.+)$");
	/** What one answer added (key: chat id + time of the answer), for Undo; while the game runs. */
	private static final Map<String, List<PlannerStore.Todo>> ADDED = new HashMap<>();

	private AiTodos() {
	}

	/** A proposed todo. */
	public record Proposed(String text, boolean daily) {
	}

	/** An answer split: the words to show, and the proposed todos (maybe none). */
	public record Split(String text, List<Proposed> todos) {
	}

	/** Takes the last "TODOS:" block off an answer. Pure, so the tests check it. */
	public static Split split(String answer) {
		if (answer == null) return new Split("", List.of());
		String[] lines = answer.split("\n", -1);
		int at = -1;
		for (int i = lines.length - 1; i >= 0; i--) {
			String l = lines[i].strip().replace("*", "");
			if (l.equalsIgnoreCase("TODOS:") || l.equalsIgnoreCase("TODOS")) {
				at = i;
				break;
			}
		}
		if (at < 0) return new Split(answer, List.of());
		List<Proposed> out = new ArrayList<>();
		for (int i = at + 1; i < lines.length && out.size() < MAX; i++) {
			var m = BULLET.matcher(lines[i]);
			if (!m.matches()) continue;
			String t = m.group(1).strip();
			boolean daily = DAILY.matcher(t).find();
			t = DAILY.matcher(t).replaceAll("").strip();
			if (t.length() > MAX_TEXT) t = t.substring(0, MAX_TEXT - 1).stripTrailing() + "…";
			if (!t.isEmpty()) out.add(new Proposed(t, daily));
		}
		StringBuilder text = new StringBuilder();
		for (int i = 0; i < at; i++) text.append(lines[i]).append('\n');
		return new Split(text.toString().strip(), out);
	}

	public static boolean added(String key) {
		return ADDED.containsKey(key);
	}

	/** Puts the todos into SkyGlass (not those it already has open); returns how many were new. */
	public static int add(String key, List<Proposed> todos) {
		if (ADDED.containsKey(key)) return 0;
		var store = PlannerStore.get().todos;
		List<PlannerStore.Todo> made = new ArrayList<>();
		for (Proposed p : todos) {
			boolean have = store.stream().anyMatch(t -> !t.done && t.text.strip().equalsIgnoreCase(p.text()));
			if (have) continue;
			PlannerStore.Todo t = new PlannerStore.Todo(p.text(), p.daily(), 0);
			store.add(t);
			made.add(t);
		}
		ADDED.put(key, made);
		if (!made.isEmpty()) PlannerStore.changed();
		return made.size();
	}

	/** Takes the todos of that answer out again (only those it added). */
	public static void undo(String key) {
		List<PlannerStore.Todo> made = ADDED.remove(key);
		if (made == null || made.isEmpty()) return;
		PlannerStore.get().todos.removeIf(t -> made.stream().anyMatch(m -> m == t));
		PlannerStore.changed();
	}

	/** The open todos for the context, short: "Open todos in SkyGlass: a; b; c". Empty when there are none. */
	public static String context() {
		List<String> open = new ArrayList<>();
		for (PlannerStore.Todo t : PlannerStore.get().todos) {
			if (t.done || t.text == null || t.text.isBlank()) continue;
			open.add(t.text.strip() + (t.daily ? " (daily)" : ""));
			if (open.size() >= 12) break;
		}
		if (open.isEmpty()) return "";
		String s = "Open todos in SkyGlass: " + String.join("; ", open) + ".";
		return s.length() > 400 ? s.substring(0, 399) + "…" : s;
	}

	/** Lower case without spaces at the ends (for comparing). */
	static String norm(String s) {
		return s == null ? "" : s.strip().toLowerCase(Locale.ROOT);
	}
}
