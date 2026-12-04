package dev.skyglass.settings;

import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The settings as SkyGlass AI may use them (4.25, docs/PHASES-4X.md Phase 13): finding them, changing switches, choices and numbers
 * with a way back, and naming one for the settings app to show. What the AI can never do is fixed here, not in a prompt: no soft
 * cheats (also not through a page's main switch), nothing of the pages that decide about privacy, accounts, updates and debugging,
 * nothing that lets the game write to others by itself, no buttons, no keys, and no page of an extra part. Works on the real catalog
 * (tested); saving is the caller's.
 */
public final class AiSettings {
	private AiSettings() {
	}

	/** Pages (and everything under them) only the player sets: privacy, accounts, what others see, updates, mass switches. */
	private static final Set<String> PLAYERS_PAGES = Set.of("SkyGlass AI", "Roles", "Chroma", "Debug", "About", "General", "Keys",
			// the tools' own pages hold their consent to ask online - and the AI has their bridge for their goals
			"SkyAttribute", "SkyForge");
	static final int MAX_CHANGES = 12, MAX_FOUND = 14;

	/** One wish: the id as {@link #find} names it, and the value as words. */
	public record Wish(String id, String value) {
	}

	/** What came of a set of wishes: the report for the model, the line under the answer ("" = nothing changed) and the way back. */
	public record Done(String report, String summary, Runnable undo) {
	}

	/** Every setting by its id "Page / Title" (a second one of the same name on a page gets " #2"). */
	static Map<String, Opt> ids() {
		Map<String, Opt> out = new LinkedHashMap<>();
		for (Opt o : Catalog.all()) {
			if (o.owner() == null || o.title == null || o.title.isBlank()) continue;
			String base = o.owner().title + " / " + o.title, id = base;
			for (int n = 2; out.containsKey(id); n++) id = base + " #" + n;
			out.put(id, o);
		}
		return out;
	}

	private static boolean value(Opt o) {
		return switch (o.kind) {
			case SWITCH, SEGMENTED, MENU, SLIDER, STEPPER, SWATCHES -> true;
			default -> false;
		};
	}

	/** Why the AI may not set this one, or null when it may. */
	static String refusal(Opt o) {
		if (!value(o)) return "it is a button, key or screen - the player does that themselves";
		if (o.soft) return "it is a soft cheat - SkyGlass AI never touches those";
		if (o.playersOwn) return "it writes to other players by itself - only the player switches that";
		if (foreign(o)) return "this page is not one SkyGlass AI works with";
		for (Page p = o.owner(); p != null; p = p.parent()) if (PLAYERS_PAGES.contains(p.title)) return "the page " + p.title + " is set by the player only";
		if (o.confirm() != null) return "it asks the player first";
		return null;
	}

	/** On a page of an extra part (a build of its own): never the AI's. */
	private static boolean foreign(Opt o) {
		for (Page p = o.owner(); p != null; p = p.parent()) if (p.foreign) return true;
		return false;
	}

	/** Settings the AI may see at all: soft cheats and extra parts stay unnamed. */
	private static boolean named(Opt o) {
		if (o.soft || foreign(o)) return false;
		return value(o) || o.kind == Opt.Kind.SCREEN || o.kind == Opt.Kind.LINK || o.kind == Opt.Kind.KEY;
	}

	/** The value as words a wish can give back. */
	static String now(Opt o) {
		return switch (o.kind) {
			case SWITCH -> o.on() ? "on" : "off";
			case SEGMENTED, MENU, SLIDER, STEPPER -> o.valueText();
			case SWATCHES -> "colour " + (o.index() + 1) + " (" + hex(o.colors()[Math.max(0, Math.min(o.colors().length - 1, o.index()))]) + ")";
			default -> "";
		};
	}

	private static String hex(int rgb) {
		return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
	}

	private static String choices(Opt o) {
		return switch (o.kind) {
			case SWITCH -> "on / off";
			case SEGMENTED, MENU -> String.join(" / ", o.options());
			case SLIDER, STEPPER -> "number " + plain(o.min) + " to " + plain(o.max) + " in steps of " + plain(o.step) + " (shown as " + o.format.apply(o.min) + " to " + o.format.apply(o.max) + ")";
			case SWATCHES -> {
				List<String> c = new ArrayList<>();
				for (int i = 0; i < o.colors().length; i++) c.add((i + 1) + " " + hex(o.colors()[i]));
				yield String.join(", ", c);
			}
			default -> "";
		};
	}

	private static String plain(double v) {
		return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
	}

	/** The settings that fit the words, best first, as lines for the model. */
	public static String find(String query) {
		String[] words = (query == null ? "" : query.toLowerCase(Locale.ROOT)).split("[^\\p{L}\\p{N}]+");
		record Hit(String id, Opt o, int score) {
		}
		List<Hit> hits = new ArrayList<>();
		for (Map.Entry<String, Opt> e : ids().entrySet()) {
			Opt o = e.getValue();
			if (!named(o)) continue;
			String title = o.title.toLowerCase(Locale.ROOT);
			String rest = (o.note() + " " + o.keywords + " " + (o.group() == null ? "" : o.group().header()) + " " + o.owner().title).toLowerCase(Locale.ROOT);
			int score = 0;
			for (String w : words) {
				if (w.length() < 2) continue;
				if (title.contains(w)) score += 5;
				else if (rest.contains(w)) score += 2;
			}
			if (score > 0) hits.add(new Hit(e.getKey(), o, score));
		}
		hits.sort((a, b) -> b.score() - a.score());
		if (hits.isEmpty()) return "No setting fits \"" + query + "\". Try other English words (the settings are in English).";
		StringBuilder b = new StringBuilder("Settings that fit (id | now | choices | note):");
		for (Hit h : hits.subList(0, Math.min(MAX_FOUND, hits.size()))) {
			Opt o = h.o();
			b.append('\n').append(h.id());
			if (value(o)) b.append(" | now ").append(now(o)).append(" | ").append(choices(o));
			else b.append(" | opens something (cannot be set)");
			String why = refusal(o);
			if (why != null && value(o)) b.append(" | ONLY THE PLAYER: ").append(why);
			Opt master = o.owner().master();
			if (master != null && master != o && !master.on()) b.append(" | its page is off: also set \"").append(master.owner().title).append(" / ").append(master.title).append("\" on");
			else if (value(o) && o.when != null && !o.when.test(GlassConfig.get())) b.append(" | shows only while the setting it belongs to is on");
			if (!o.note().isEmpty()) b.append(" | ").append(o.note().length() > 110 ? o.note().substring(0, 109) + "…" : o.note());
		}
		if (hits.size() > MAX_FOUND) b.append("\n(").append(hits.size() - MAX_FOUND).append(" more - search with more words)");
		return b.toString();
	}

	/** The setting an id means: exact, then without case, then the only one with this title. */
	static Map.Entry<String, Opt> lookup(String id) {
		if (id == null || id.isBlank()) return null;
		Map<String, Opt> all = ids();
		String want = id.strip();
		if (all.containsKey(want)) return Map.entry(want, all.get(want));
		for (Map.Entry<String, Opt> e : all.entrySet()) if (e.getKey().equalsIgnoreCase(want)) return e;
		List<Map.Entry<String, Opt>> titled = new ArrayList<>();
		for (Map.Entry<String, Opt> e : all.entrySet()) if (e.getValue().title.equalsIgnoreCase(want)) titled.add(e);
		return titled.size() == 1 ? titled.get(0) : null;
	}

	/** The wish as the option's own number: a choice's index, a switch's 0/1, a number - or NaN when the words fit nothing. */
	static double parse(Opt o, String words) {
		String w = words == null ? "" : words.strip().toLowerCase(Locale.ROOT);
		if (w.isEmpty()) return Double.NaN;
		switch (o.kind) {
			case SWITCH:
				if (Set.of("on", "true", "yes", "an", "ein", "1").contains(w)) return 1;
				if (Set.of("off", "false", "no", "aus", "0").contains(w)) return 0;
				return Double.NaN;
			case SEGMENTED, MENU: {
				String[] opts = o.options();
				for (int i = 0; i < opts.length; i++) if (opts[i].toLowerCase(Locale.ROOT).equals(w)) return i;
				return Double.NaN;
			}
			case SWATCHES: {
				for (int i = 0; i < o.colors().length; i++) if (hex(o.colors()[i]).toLowerCase(Locale.ROOT).equals(w)) return i;
				try {
					int n = Integer.parseInt(w);
					return n >= 1 && n <= o.colors().length ? n - 1 : Double.NaN;
				} catch (NumberFormatException e) {
					return Double.NaN;
				}
			}
			default: {
				// a number; "85%" for a slider that is shown in percent
				for (double v = o.min; v <= o.max + o.step / 2; v += Math.max(o.step, (o.max - o.min) / 1000)) {
					if (o.format.apply(v).toLowerCase(Locale.ROOT).equals(w)) return v;
				}
				String digits = w.replace(",", ".").replaceAll("[^0-9.\\-]", "");
				try {
					double v = Double.parseDouble(digits);
					if (w.endsWith("%") && o.max <= 10) v /= 100;
					return v < o.min - 1e-9 || v > o.max + 1e-9 ? Double.NaN : v;
				} catch (NumberFormatException e) {
					return Double.NaN;
				}
			}
		}
	}

	private static double read(Opt o) {
		return switch (o.kind) {
			case SWITCH -> o.on() ? 1 : 0;
			case SEGMENTED, MENU, SWATCHES -> o.index();
			default -> o.number();
		};
	}

	private static void write(Opt o, double v) {
		GlassConfig c = GlassConfig.get();
		switch (o.kind) {
			case SWITCH -> {
				if (o.on() == v > 0.5) return;
				o.setOn.accept(c, v > 0.5);
			}
			case SEGMENTED, MENU, SWATCHES -> {
				if (o.index() == (int) v) return;
				o.setIndex.accept(c, (int) v);
			}
			default -> {
				if (o.number() == v) return;
				o.setNumber.accept(c, v);
			}
		}
		o.changed();
	}

	/**
	 * Every setting's value now (unreadable ones left out). Switches that stand for others (a page's main switch, Debug's parts) are
	 * not among them: their state follows the switches they stand for, and writing one back would switch a whole page.
	 */
	private static Map<Opt, Double> snapshot() {
		Map<Opt, Double> out = new IdentityHashMap<>();
		for (Opt o : Catalog.all()) {
			if (!value(o) || o.aggregate) continue;
			try {
				out.put(o, read(o));
			} catch (RuntimeException ignored) {
				// a list that is not there yet: it is not touched either
			}
		}
		return out;
	}

	/**
	 * Carries out the wishes. A page's main switch brings back what was on before - but nothing the AI may not touch: whatever such a
	 * change did to one of those is put back at once.
	 */
	public static Done set(List<Wish> wishes) {
		if (wishes == null || wishes.isEmpty()) return new Done("No changes given.", "", null);
		Map<Opt, Double> before = snapshot();
		StringBuilder report = new StringBuilder();
		Map<Opt, Double> asked = new LinkedHashMap<>(); // what was wished for, with its value before
		int n = 0;
		for (Wish w : wishes) {
			if (++n > MAX_CHANGES) {
				report.append("\nOnly ").append(MAX_CHANGES).append(" changes at once - the rest was not done.");
				break;
			}
			Map.Entry<String, Opt> found = lookup(w.id());
			if (found == null || !named(found.getValue())) {
				report.append("\n- ").append(w.id()).append(": no such setting (use the id exactly as find gives it)");
				continue;
			}
			Opt o = found.getValue();
			String why = refusal(o);
			if (why != null) {
				report.append("\n- ").append(found.getKey()).append(": not changed, ").append(why);
				continue;
			}
			double v = parse(o, w.value());
			if (Double.isNaN(v)) {
				report.append("\n- ").append(found.getKey()).append(": \"").append(w.value()).append("\" fits nothing; ").append(choices(o));
				continue;
			}
			asked.putIfAbsent(o, read(o));
			if (o.kind == Opt.Kind.SLIDER || o.kind == Opt.Kind.STEPPER) o.set(v);
			else write(o, v);
			report.append("\n- ").append(found.getKey()).append(": now ").append(now(o));
		}
		// what else moved (a main switch takes its page along): the protected go back, the rest is part of the way back
		Map<Opt, Double> changed = new HashMap<>();
		Map<Opt, Double> after = snapshot();
		for (Map.Entry<Opt, Double> e : before.entrySet()) {
			Double v = after.get(e.getKey());
			if (v == null || v.equals(e.getValue())) continue;
			if (refusal(e.getKey()) != null) write(e.getKey(), e.getValue());
			else changed.put(e.getKey(), e.getValue());
		}
		if (changed.isEmpty()) return new Done("Nothing changed." + report, "", null);
		Map<Opt, Double> made = new HashMap<>();
		for (Opt o : changed.keySet()) made.put(o, read(o));
		List<String> lines = new ArrayList<>();
		int direct = 0;
		for (Map.Entry<Opt, Double> e : asked.entrySet()) {
			if (e.getValue().equals(read(e.getKey()))) continue;
			lines.add(e.getKey().title + ": " + now(e.getKey()));
			if (changed.containsKey(e.getKey())) direct++;
		}
		int others = changed.size() - direct;
		String summary = String.join(", ", lines) + (others > 0 ? (lines.isEmpty() ? "" : " ") + "(+" + others + " that went with it)" : "");
		Runnable undo = () -> {
			// only what still stands as the AI left it: what the player changed since stays; protected settings stay as they are
			Map<Opt, Double> held = snapshot();
			for (Map.Entry<Opt, Double> e : changed.entrySet()) if (made.get(e.getKey()).equals(read(e.getKey()))) write(e.getKey(), e.getValue());
			Map<Opt, Double> now = snapshot();
			for (Map.Entry<Opt, Double> e : held.entrySet()) if (refusal(e.getKey()) != null && !e.getValue().equals(now.get(e.getKey()))) write(e.getKey(), e.getValue());
		};
		return new Done("Done (the player sees an Undo button under your answer):" + report + (others > 0 ? "\n(" + others + " more settings of the page went with it)" : ""), summary, undo);
	}

	/** What the settings app can be opened on for these words: the id as it is, or null. */
	public static String target(String id) {
		Map.Entry<String, Opt> found = lookup(id);
		return found != null && named(found.getValue()) ? found.getKey() : null;
	}

	/** The settings app on this setting (id from {@link #target}); the player's click opens it. */
	public static net.minecraft.client.gui.screens.Screen show(net.minecraft.client.gui.screens.Screen parent, String id) {
		Map.Entry<String, Opt> found = lookup(id);
		return found == null ? new SettingsScreen(parent) : SettingsScreen.at(parent, found.getValue());
	}
}
