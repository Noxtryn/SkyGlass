package dev.skyglass.party;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.board.Rates;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * SBO's public party list (6.4, asked for), read into what {@link PartyScreen} shows: the kinds of parties, the parties, what they ask for and whether you
 * have it. Pure, tested. Whatever is missing or unknown in an answer is left out - the list is SBO's and may change any day.
 */
final class PartyList {
	private PartyList() {
	}

	static final Pattern NAME = Pattern.compile("\\w{2,16}");

	/** Something a party can ask for: its name, and names for its values where they are no plain numbers. */
	record Stat(String label, List<String> words) {
	}

	/** How it is asked for: {@code min}, {@code flag}, {@code rarity} or {@code anyOf} (then what one can choose from). */
	record Rule(String stat, String how, Map<String, String> choices) {
	}

	/** A setting of a party (who may join, where, which tier): its name, the usual value, the names of the values. */
	record Setting(String label, String usual, Map<String, String> values) {
	}

	/** A kind of party, or one of its parts (Fishing: Lava). A part knows the rules of its kind, too. */
	record Kind(String id, String label, List<Rule> rules, List<String> main, Map<String, String> roles, Map<String, Setting> settings, List<Kind> parts, boolean open) {
		Kind part(String sub) {
			for (Kind k : parts) if (k.id.equalsIgnoreCase(sub)) return k;
			return parts.isEmpty() ? this : parts.getFirst();
		}
	}

	record Defs(Map<String, Stat> stats, Map<String, Kind> kinds) {
		/** The rules a party is built after, or null for a kind nobody told us about. */
		Kind of(Party p) {
			Kind k = kinds.get(p.type);
			return k == null ? null : k.part(p.sub);
		}

		String label(Party p) {
			Kind k = kinds.get(p.type);
			return k == null ? p.type : k.parts.isEmpty() ? k.label : k.label + ": " + k.part(p.sub).label;
		}
	}

	record Member(String name, String role, boolean leader, Map<String, JsonElement> stats) {
	}

	record Party(String id, String type, String sub, int size, int count, String note, long since, Map<String, JsonElement> asks, Map<String, String> settings, List<String> openRoles, boolean wantsRoles,
			List<Member> members) {
		/** Whose party it is - the one a request goes to. Empty when the name is no player's name. */
		String leader() {
			for (Member m : members) if (m.leader) return NAME.matcher(m.name).matches() ? m.name : "";
			return "";
		}

		boolean full() {
			return count >= size || wantsRoles && openRoles.isEmpty();
		}
	}

	/** Something a party asks for, in a few words; {@code have}: 1 you have it, -1 you do not, 0 not known. {@code yours}: what you have instead. */
	record Need(String text, int have, String yours) {
	}

	// ------------------------------------------------------------------------------------------------ reading

	/** The {@code data} of an answer, or null when it is not one. */
	static JsonObject data(String json) {
		try {
			JsonObject o = JsonParser.parseString(json).getAsJsonObject();
			return o.has("success") && o.get("success").getAsBoolean() && o.get("data").isJsonObject() ? o.getAsJsonObject("data") : null;
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static String str(JsonObject o, String key) {
		JsonElement e = o.get(key);
		return e != null && e.isJsonPrimitive() ? e.getAsString() : "";
	}

	private static long num(JsonObject o, String key, long none) {
		try {
			return o.get(key).getAsLong();
		} catch (RuntimeException e) {
			return none;
		}
	}

	/** Every entry of a list that can be read; one that cannot is left out. */
	private static <T> List<T> each(JsonObject o, String key, Function<JsonObject, T> read) {
		List<T> out = new ArrayList<>();
		if (!(o.get(key) instanceof JsonArray a)) return out;
		for (JsonElement e : a) {
			try {
				T t = read.apply(e.getAsJsonObject());
				if (t != null) out.add(t);
			} catch (RuntimeException ignored) {
				// this one is of a kind we do not know
			}
		}
		return out;
	}

	private static List<String> strings(JsonObject o, String key) {
		List<String> out = new ArrayList<>();
		if (o.get(key) instanceof JsonArray a) for (JsonElement e : a) if (e.isJsonPrimitive()) out.add(e.getAsString());
		return out;
	}

	private static Map<String, String> labels(JsonObject o, String key) {
		Map<String, String> out = new LinkedHashMap<>();
		for (String[] s : each(o, key, x -> new String[] {str(x, "id"), str(x, "label")})) if (!s[0].isEmpty()) out.put(s[0], s[1].isEmpty() ? s[0] : s[1]);
		return out;
	}

	private static Map<String, JsonElement> values(JsonObject o, String key) {
		Map<String, JsonElement> out = new LinkedHashMap<>();
		if (o.get(key) instanceof JsonObject m) for (var e : m.entrySet()) if (!e.getValue().isJsonNull()) out.put(e.getKey(), e.getValue());
		return out;
	}

	static Defs defs(JsonObject data) {
		Map<String, Stat> stats = new LinkedHashMap<>();
		each(data, "stats", s -> stats.put(str(s, "id"), new Stat(str(s, "label"), strings(s, "valueLabels"))));
		Map<String, Kind> kinds = new LinkedHashMap<>();
		for (Kind k : each(data, "categories", c -> kind(c, null))) kinds.put(k.id, k);
		return new Defs(stats, kinds);
	}

	private static Kind kind(JsonObject o, Kind of) {
		String id = str(o, "id");
		if (id.isEmpty()) return null;
		Map<String, Rule> rules = new LinkedHashMap<>();
		Map<String, Setting> settings = new LinkedHashMap<>();
		List<String> main = new ArrayList<>();
		if (of != null) {
			for (Rule r : of.rules) rules.put(r.stat, r);
			settings.putAll(of.settings);
			main.addAll(of.main);
		}
		for (Rule r : each(o, "reqs", r -> new Rule(str(r, "stat"), str(r, "type"), labels(r, "choices")))) rules.put(r.stat, r);
		each(o, "options", s -> settings.put(str(s, "id"), new Setting(str(s, "label"), str(s, "default"), labels(s, "values"))));
		for (String s : strings(o, "display")) if (!main.contains(s)) main.add(s);
		Map<String, String> roles = o.get("roles") instanceof JsonArray || of == null ? labels(o, "roles") : of.roles;
		boolean open = !o.has("open") || o.get("open").isJsonNull() || o.get("open").getAsBoolean();
		Kind k = new Kind(id, str(o, "label").isEmpty() ? id : str(o, "label"), List.copyOf(rules.values()), main, roles, settings, new ArrayList<>(), open);
		if (of == null) k.parts.addAll(each(o, "subcategories", s -> kind(s, k)));
		return k;
	}

	/** The parties one can still join, the newest first. */
	static List<Party> parties(JsonObject data) {
		List<Party> out = each(data, "parties", PartyList::party);
		out.removeIf(p -> p.full() || p.leader().isEmpty());
		out.sort(java.util.Comparator.comparingLong(Party::since).reversed());
		return out;
	}

	private static Party party(JsonObject o) {
		String id = str(o, "id");
		List<Member> members = each(o, "members", m -> new Member(clean(str(m, "name"), 16), str(m, "role"), str(m, "uuid").equals(id), values(m, "stats")));
		if (members.isEmpty()) return null;
		if (members.stream().noneMatch(Member::leader)) members.set(0, new Member(members.getFirst().name, members.getFirst().role, true, members.getFirst().stats));
		members.sort(java.util.Comparator.comparing(m -> !m.leader));
		Map<String, String> settings = new LinkedHashMap<>();
		values(o, "options").forEach((k, v) -> {
			if (v.isJsonPrimitive()) settings.put(k, v.getAsString());
		});
		List<String> wanted = o.get("roles") instanceof JsonObject r ? strings(r, "wanted") : List.of(), open = new ArrayList<>(wanted);
		for (Member m : members) open.remove(m.role); // a role wanted twice and taken once is open once
		int size = (int) num(o, "partySize", 6), count = (int) num(o, "memberCount", members.size());
		return new Party(id, str(o, "partyType"), str(o, "subType"), Math.clamp(size, 2, 10), Math.max(1, count), clean(str(o, "note"), 160), num(o, "createdAt", 0), values(o, "reqs"), settings, open, !wanted.isEmpty(),
				members);
	}

	/** Words of other people: no colour codes, no line breaks, no more than so many letters. */
	static String clean(String s, int most) {
		String t = s.replaceAll("§.?", "").replaceAll("\\p{C}+", " ").replaceAll("\\s+", " ").strip();
		return t.length() > most ? t.substring(0, most) : t;
	}

	// ------------------------------------------------------------------------------------------------ what you have

	/**
	 * Your own numbers from SBO's answer about you, for one party: they are kept by kind and part, and some depend on a setting of the party (the kills of a
	 * slayer tier). Null: nothing is known about you.
	 */
	static Map<String, JsonElement> mine(JsonObject me, Party p) {
		if (me == null || !(me.get("stats") instanceof JsonObject all) || !(all.get(p.type) instanceof JsonObject kind)) return null;
		JsonElement part = kind.has(p.sub) ? kind.get(p.sub) : kind.get("");
		if (!(part instanceof JsonObject own)) return null;
		Map<String, JsonElement> out = new LinkedHashMap<>(own.asMap());
		try {
			JsonObject by = me.getAsJsonObject("byOption").getAsJsonObject(p.type).getAsJsonObject(p.sub);
			for (var s : p.settings.entrySet()) if (by.get(s.getKey()) instanceof JsonObject o && o.get(s.getValue()) instanceof JsonObject v) out.putAll(v.asMap());
		} catch (RuntimeException none) {
			// nothing here depends on a setting
		}
		return out;
	}

	private static final List<String> RARITIES = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC"), TIERS = List.of("BASIC", "HOT", "BURNING", "FIERY", "INFERNAL");

	private static double number(JsonElement e) {
		try {
			return e.getAsDouble();
		} catch (RuntimeException none) {
			return Double.NaN;
		}
	}

	private static String field(JsonElement e, String key) {
		return e instanceof JsonObject o ? str(o, key) : key.equals("id") && e.isJsonPrimitive() ? e.getAsString() : "";
	}

	private static List<JsonElement> picks(JsonElement asked) {
		JsonElement list = asked instanceof JsonObject o ? o.get("picks") : asked;
		return list instanceof JsonArray a ? a.asList() : List.of();
	}

	private static boolean all(JsonElement asked) {
		return field(asked, "match").equals("all");
	}

	private static int rank(List<String> order, String s) {
		return order.indexOf(s.toUpperCase(Locale.ROOT));
	}

	private static boolean owns(JsonElement have, JsonElement pick) {
		if (!(have instanceof JsonArray mine)) return false;
		String id = field(pick, "id"), tier = field(pick, "minTier"), rarity = field(pick, "minRarity");
		for (JsonElement m : mine) {
			if (!field(m, "id").equals(id)) continue;
			if (!tier.isEmpty() && Math.max(0, rank(TIERS, field(m, "tier"))) < rank(TIERS, tier)) continue;
			if (!rarity.isEmpty() && rank(RARITIES, field(m, "rarity")) < rank(RARITIES, rarity)) continue;
			return true;
		}
		return false;
	}

	/** Whether what you have is what is asked for. A rarity is meant exactly: who asks for a Legendary Griffin does not want a Mythic one. */
	static boolean meets(String how, JsonElement have, JsonElement asked) {
		return switch (how) {
			case "min" -> have != null && number(have) >= number(asked);
			case "flag" -> have != null && have.isJsonPrimitive() && have.getAsBoolean();
			case "rarity" -> have != null && have.isJsonPrimitive() && rank(RARITIES, have.getAsString()) >= 0 && have.getAsString().equalsIgnoreCase(asked.getAsString());
			case "anyOf" -> {
				List<JsonElement> p = picks(asked);
				yield !p.isEmpty() && (all(asked) ? p.stream().allMatch(x -> owns(have, x)) : p.stream().anyMatch(x -> owns(have, x)));
			}
			default -> true; // a new kind of rule: the leader's SBO checks it
		};
	}

	/** What a party asks for, the settings that say who may join first. {@code mine}: your numbers for it, or null. */
	static List<Need> needs(Defs defs, Party p, Map<String, JsonElement> mine) {
		List<Need> out = new ArrayList<>();
		Kind k = defs.of(p);
		if (k == null) return out;
		for (var s : p.settings.entrySet()) {
			Setting set = k.settings.get(s.getKey());
			if (set == null || s.getValue().isEmpty() || s.getValue().equals("any") || s.getValue().equals(set.usual) && !s.getKey().equals("tier")) continue;
			if (s.getKey().equals("ironman")) {
				boolean only = s.getValue().equals("only");
				JsonElement iron = mine == null ? null : mine.get("ironman");
				out.add(new Need(only ? "Ironman only" : "No Ironman", iron == null || !iron.isJsonPrimitive() ? 0 : iron.getAsBoolean() == only ? 1 : -1, ""));
				continue;
			}
			List<String> v = new ArrayList<>();
			for (String one : s.getValue().split(",")) v.add(set.values.getOrDefault(one, one));
			String said = String.join(", ", v);
			out.add(new Need(s.getKey().equals("tier") ? said : set.label + ": " + said, 0, ""));
		}
		for (Rule r : k.rules) {
			JsonElement asked = p.asks.get(r.stat);
			if (asked == null || r.how.equals("flag") && asked.isJsonPrimitive() && !asked.getAsBoolean()) continue;
			JsonElement have = mine == null ? null : mine.get(r.stat);
			boolean ok = mine != null && meets(r.how, have, asked);
			out.add(new Need(ask(defs, r, asked), mine == null ? 0 : ok ? 1 : -1, mine == null || ok ? "" : r.how.equals("min") || r.how.equals("rarity") ? value(defs, r.stat, have) : ""));
		}
		return out;
	}

	/** Shorter than SBO's own words, where they are long. */
	private static final Map<String, String> SHORT = Map.of("sbLevel", "Level", "griffin", "Griffin", "looting5Blade", "Looting 7 Blade", "dianaKills", "Kills", "bph", "Burrows/h", "magicalPower", "Power",
			"bestiaryMilestone", "Bestiary", "seaCreatureKills", "Creature Kills", "kuudraCompletions", "Completions", "slayerTierKills", "Boss Kills");

	private static String name(Defs defs, String stat) {
		Stat s = defs.stats.get(stat);
		return SHORT.getOrDefault(stat, s == null || s.label.isEmpty() ? stat : s.label);
	}

	private static String ask(Defs defs, Rule r, JsonElement asked) {
		String n = name(defs, r.stat);
		return switch (r.how) {
			case "min" -> n + " " + value(defs, r.stat, asked);
			case "rarity" -> value(defs, r.stat, asked) + " " + n;
			case "anyOf" -> {
				List<String> l = new ArrayList<>();
				for (JsonElement p : picks(asked)) {
					String id = field(p, "id"), more = field(p, "minTier") + field(p, "minRarity");
					l.add((more.isEmpty() ? "" : title(more) + " ") + r.choices.getOrDefault(id, title(id)));
				}
				yield String.join(all(asked) ? " + " : " or ", l);
			}
			default -> n;
		};
	}

	/** A number as one reads it (49.5, 1,422, 30k), a rarity or a flag in words; "none" when there is nothing. */
	static String value(Defs defs, String stat, JsonElement v) {
		if (v == null || !v.isJsonPrimitive()) return "none";
		if (v.getAsJsonPrimitive().isBoolean()) return v.getAsBoolean() ? "yes" : "no";
		double n = number(v);
		if (Double.isNaN(n)) return title(v.getAsString());
		Stat s = defs.stats.get(stat);
		if (s != null && n >= 0 && n < s.words.size()) return s.words.get((int) n);
		return n >= 10_000 ? Rates.compact(n) : n == Math.rint(n) ? String.format(Locale.ROOT, "%,d", (long) n) : String.format(Locale.ROOT, "%.1f", n);
	}

	static String title(String id) {
		StringBuilder b = new StringBuilder();
		for (String w : id.toLowerCase(Locale.ROOT).split("[_ ]+")) if (!w.isEmpty()) b.append(b.isEmpty() ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		return b.toString();
	}

	/** A member in one line: the numbers the party asks for, then the ones SBO shows for this kind. */
	static String about(Defs defs, Party p, Member m) {
		Kind k = defs.of(p);
		if (k == null) return "";
		List<String> of = new ArrayList<>(), l = new ArrayList<>();
		for (Rule r : k.rules) if (!r.how.equals("anyOf") && !r.how.equals("flag") && p.asks.containsKey(r.stat)) of.add(r.stat);
		for (Rule r : k.rules) if (!r.how.equals("anyOf") && !r.how.equals("flag") && !of.contains(r.stat)) of.add(r.stat);
		for (String s : k.main) if (!of.contains(s)) of.add(s);
		for (String s : of) {
			JsonElement v = m.stats.get(s);
			if (v == null || !v.isJsonPrimitive() || v.getAsJsonPrimitive().isBoolean()) continue;
			l.add(Double.isNaN(number(v)) ? value(defs, s, v) + " " + name(defs, s) : name(defs, s) + " " + value(defs, s, v));
			if (l.size() == 5) break;
		}
		return String.join("  ·  ", l);
	}

	/** "3 min", "2 h". */
	static String ago(long ms) {
		long m = Math.max(0, ms) / 60_000;
		return m < 1 ? "new" : m < 60 ? m + " min" : m / 60 + " h";
	}
}
