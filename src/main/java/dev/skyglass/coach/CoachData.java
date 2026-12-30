package dev.skyglass.coach;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the coach knows about the game, as the jar carries it in {@code assets/skyglass/coach}: the guides (one text file each, own words,
 * with the day they were checked and their sources), the gear ladders, the goals and the steps. Read once, the first time the window
 * opens. An entry nobody can read is an error of the file - the test CoachDataTest reads them all.
 */
public final class CoachData {
	/** How long a step takes: what the window says, and its weight in the plan. */
	enum Time {
		QUICK("15 min", 1), HOUR("1 hour", 2), EVENING("an evening", 3.5), LONG("some days", 6);

		final String title;
		final double weight;

		Time(String title, double weight) {
			this.title = title;
			this.weight = weight;
		}
	}

	/** One guide: {@code body} is Markdown. */
	record Guide(String id, String title, Area area, Stage from, Stage to, String tags, LocalDate checked, String game, List<String> sources, String body, String search) {
		/** Checked more than two months ago: the window says so. */
		boolean old(LocalDate today) {
			return checked.plusMonths(2).isBefore(today);
		}
	}

	/** One rung of a gear ladder: the item, what it needs, the way to it and other ids that count as it. */
	record Tier(String id, String name, Need need, String how, List<String> also) {
		/** A pet: "PET:SCATHA" (its type), else null. */
		String pet() {
			return id.startsWith("PET:") ? id.substring(4) : null;
		}
	}

	/** One line of gear ("Mining - Tool"), the weakest first; {@code set}: a list to collect instead of a ladder to climb. */
	record Line(Area area, String name, boolean set, String guide, List<Tier> tiers) {
		/** "Mining tool", "Combat sword". */
		String title() {
			return area.title + " " + name.toLowerCase(java.util.Locale.ROOT);
		}
	}

	/** One part of a goal. */
	record Part(String text, List<Need> need, String how, String guide) {
	}

	record Goal(String id, String title, Area area, String icon, Stage from, Stage to, String why, List<Need> done, String guide, List<Part> parts) {
	}

	/** One thing to do, written by hand: when it can be done, when it is done, and how the button "Go" gets you there. */
	record Step(String id, Area area, Stage from, Stage to, String title, String why, Time time, int value, String gain, int xp, List<Need> when,
			List<Need> done, String go, String guide, int again, boolean catchup) {
	}

	/** One thing of every day. */
	record Daily(String id, Area area, String title, String why, List<Need> when, String go, String guide) {
	}

	final Map<String, Guide> guides = new LinkedHashMap<>();
	final List<Line> gear = new ArrayList<>();
	final Map<String, Goal> goals = new LinkedHashMap<>();
	final List<Step> steps = new ArrayList<>();
	final List<Daily> daily = new ArrayList<>();

	private static CoachData data;

	/** Everything, read the first time. */
	static synchronized CoachData get() {
		if (data == null) data = read();
		return data;
	}

	private static CoachData read() {
		CoachData d = new CoachData();
		for (JsonElement e : array("index.json")) {
			String id = e.getAsString();
			try {
				d.guides.put(id, guide(id, text("guides/" + id + ".md")));
			} catch (RuntimeException x) {
				dev.skyglass.debug.DebugLog.error("coach.CoachData:guide " + id, x);
			}
		}
		for (JsonElement e : array("gear.json")) {
			JsonObject o = e.getAsJsonObject();
			List<Tier> tiers = new ArrayList<>();
			for (JsonElement t : o.getAsJsonArray("tiers")) {
				JsonObject x = t.getAsJsonObject();
				tiers.add(new Tier(str(x, "id"), str(x, "name"), x.has("need") ? Need.of(str(x, "need")) : null, str(x, "how"), strings(x.get("also"))));
			}
			d.gear.add(new Line(Area.named(str(o, "area")), str(o, "line"), "set".equals(str(o, "kind")), str(o, "guide"), List.copyOf(tiers)));
		}
		for (JsonElement e : array("goals.json")) {
			JsonObject o = e.getAsJsonObject();
			List<Part> parts = new ArrayList<>();
			for (JsonElement p : o.getAsJsonArray("parts")) {
				JsonObject x = p.getAsJsonObject();
				parts.add(new Part(str(x, "text"), needs(x.get("need")), str(x, "how"), str(x, "guide")));
			}
			Stage[] s = stages(str(o, "stage"));
			d.goals.put(str(o, "id"), new Goal(str(o, "id"), str(o, "title"), Area.named(str(o, "area")), str(o, "icon"), s[0], s[1], str(o, "why"),
					needs(o.get("done")), str(o, "guide"), List.copyOf(parts)));
		}
		for (JsonElement e : array("steps.json")) {
			JsonObject o = e.getAsJsonObject();
			Stage[] s = stages(str(o, "stage"));
			d.steps.add(new Step(str(o, "id"), Area.named(str(o, "area")), s[0], s[1], str(o, "title"), str(o, "why"), Time.valueOf(str(o, "time").toUpperCase(java.util.Locale.ROOT)),
					num(o, "value"), str(o, "gain"), num(o, "xp"), needs(o.get("when")), needs(o.get("done")), str(o, "go"), str(o, "guide"), num(o, "again"),
					o.has("catchup") && o.get("catchup").getAsBoolean()));
		}
		for (JsonElement e : array("daily.json")) {
			JsonObject o = e.getAsJsonObject();
			d.daily.add(new Daily(str(o, "id"), Area.named(str(o, "area")), str(o, "title"), str(o, "why"), needs(o.get("when")), str(o, "go"), str(o, "guide")));
		}
		return d;
	}

	/** A guide's file: "key: value" lines, a line "---", then the text. */
	static Guide guide(String id, String file) {
		int cut = file.indexOf("\n---\n");
		if (cut < 0) throw new IllegalArgumentException("no head in guide " + id);
		Map<String, String> head = new LinkedHashMap<>();
		for (String l : file.substring(0, cut).split("\n")) {
			int c = l.indexOf(": ");
			if (c > 0) head.put(l.substring(0, c), l.substring(c + 2).strip());
		}
		String body = file.substring(cut + 5).strip();
		Stage[] s = stages(head.get("stage"));
		List<String> sources = new ArrayList<>();
		for (String u : head.getOrDefault("sources", "").split("\\s*\\|\\s*")) if (!u.isBlank()) sources.add(u.strip());
		String title = head.get("title"), tags = head.getOrDefault("tags", "");
		return new Guide(id, title, Area.named(head.get("area")), s[0], s[1], tags, LocalDate.parse(head.get("checked")), head.get("game"), List.copyOf(sources), body,
				(title + " " + tags + " " + body).toLowerCase(java.util.Locale.ROOT));
	}

	/** "mid-late" -> {MID, LATE}; "start" -> {START, START}. */
	private static Stage[] stages(String s) {
		int c = s.indexOf('-');
		return new Stage[] {Stage.named(c < 0 ? s : s.substring(0, c)), Stage.named(s.substring(c + 1))};
	}

	private static List<Need> needs(JsonElement e) {
		List<Need> out = new ArrayList<>();
		for (String s : strings(e)) out.add(Need.of(s));
		return List.copyOf(out);
	}

	/** A text or a list of texts; nothing: an empty list. */
	private static List<String> strings(JsonElement e) {
		List<String> out = new ArrayList<>();
		if (e == null || e.isJsonNull()) return out;
		if (e.isJsonArray()) for (JsonElement x : e.getAsJsonArray()) out.add(x.getAsString());
		else out.add(e.getAsString());
		return out;
	}

	private static String str(JsonObject o, String key) {
		return o.has(key) ? o.get(key).getAsString() : "";
	}

	private static int num(JsonObject o, String key) {
		return o.has(key) ? o.get(key).getAsInt() : 0;
	}

	private static JsonArray array(String file) {
		return JsonParser.parseString(text(file)).getAsJsonArray();
	}

	static String text(String file) {
		try (InputStream in = CoachData.class.getResourceAsStream("/assets/skyglass/coach/" + file)) {
			if (in == null) throw new IllegalStateException("missing: coach/" + file);
			return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r", "");
		} catch (IOException e) {
			throw new IllegalStateException("coach/" + file, e);
		}
	}

	// ------------------------------------------------------------------------------------------------ looking things up

	/** The guides of an area, the ones for this stage first, else in the order of the index. */
	List<Guide> guides(Area area, Stage stage) {
		List<Guide> out = new ArrayList<>();
		for (Guide g : guides.values()) if (g.area() == area) out.add(g);
		out.sort(java.util.Comparator.comparingInt(g -> Math.abs(stage.outside(g.from(), g.to()))));
		return out;
	}

	/**
	 * The guides that answer these words, the best first: every word has to be in it; the title counts most, then the tags, then how often
	 * the text says it.
	 */
	List<Guide> search(String words) {
		String[] w = words.toLowerCase(java.util.Locale.ROOT).strip().split("\\s+");
		List<Guide> out = new ArrayList<>();
		Map<Guide, Integer> score = new java.util.HashMap<>();
		for (Guide g : guides.values()) {
			int s = score(g, w, true);
			if (s <= 0) continue;
			score.put(g, s);
			out.add(g);
		}
		out.sort((a, b) -> score.get(b) - score.get(a));
		return out;
	}

	/** How well a guide fits these words; {@code all}: 0 when one of them is missing. */
	static int score(Guide g, String[] words, boolean all) {
		int sum = 0;
		String title = g.title().toLowerCase(java.util.Locale.ROOT);
		for (String w : words) {
			if (w.isEmpty()) continue;
			int s = (title.contains(w) ? 40 : 0) + ((" " + g.tags() + " ").contains(" " + w + " ") ? 20 : g.tags().contains(w) ? 8 : 0);
			int at = -1, n = 0;
			while (n < 8 && (at = g.search().indexOf(w, at + 1)) >= 0) n++;
			s += n;
			if (s == 0 && all) return 0;
			sum += s;
		}
		return sum;
	}
}
