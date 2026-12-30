package dev.skyglass.coach;

import dev.skyglass.coach.CoachData.Time;
import dev.skyglass.planner.ForgeData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Works out what to do next (docs/COACH-PLAN.md, part 3): the steps written by hand that fit now, and steps worked out from your numbers -
 * the next skill level, slayer level, tier, accessory, piece of gear, minion slot. Each gets a score: how much it is worth for this stage,
 * by the square root of the time it takes; the goals you follow, your focus, an event or the mayor lift it. The same facts always give the
 * same list. Plain code without the game, so the tests can ask it.
 */
final class CoachPlan {
	/**
	 * One thing to do. {@code note}: why it stands where it stands ("Goal: Hyperion", "Now: Spooky Festival", "Check: Combat 12"),
	 * {@code progress} 0..1 or NaN, {@code tick} the name its tick is kept under (null: it is done when the number says so).
	 */
	record Advice(String id, Area area, String title, String why, Time time, String gain, String go, String guide, String note, double progress, String tick,
			double score) {
	}

	private static final long DAY = 86_400_000L;
	/** The last level a skill can have; the SkyBlock XP of a level (1-10, 11-25, 26-50, from 51). */
	static final Map<String, Integer> CAPS = Map.of("farming", 60, "mining", 60, "combat", 60, "enchanting", 60, "taming", 60, "foraging", 57, "fishing", 50,
			"alchemy", 50, "carpentry", 50, "hunting", 50);
	/** What a skill level opens - the doors of the game. */
	private static final Map<String, Map<Integer, String>> DOORS = Map.of("combat", Map.of(5, "Tier 2 slayers", 12, "The End", 15, "the Catacombs", 22, "the Crimson Isle", 24, "the Dojo", 25, "Tier 5 slayers"),
			"foraging", Map.of(12, "Galatea"), "farming", Map.of(10, "Jacob's contests"), "fishing", Map.of(10, "trophy fishing", 24, "Great White Sharks", 25, "Yetis", 28, "Nutcrackers"),
			"enchanting", Map.of(10, "the Experimentation Table"), "hunting", Map.of(15, "the Critter Safari"), "taming", Map.of(50, "George's higher cap"));
	private static final Map<String, Area> SKILL_AREA = Map.of("farming", Area.FARMING, "mining", Area.MINING, "combat", Area.COMBAT, "foraging", Area.FORAGING,
			"fishing", Area.FISHING, "hunting", Area.HUNTING);
	private static final Map<String, String> SKILL_GUIDE = Map.of("farming", "garden", "mining", "mining-gear", "combat", "combat-gear", "foraging", "foraging",
			"fishing", "fishing", "enchanting", "enchanting", "alchemy", "alchemy", "carpentry", "other-skills", "taming", "other-skills", "hunting", "hunting");
	/** A usual amount of XP in an hour at the middle of the game - only to tell a short step from a long one. */
	private static final Map<String, Integer> SKILL_HOUR = Map.of("farming", 400_000, "mining", 400_000, "combat", 400_000, "foraging", 300_000, "fishing", 200_000,
			"enchanting", 250_000, "alchemy", 600_000, "carpentry", 250_000, "taming", 300_000, "hunting", 120_000);
	static final int[] SLAYER_XP = {15, 25, 35, 50, 70, 100, 125, 150, 150};
	private static final int[] SLAYER_COMBAT = {0, 5, 10, 15, 25};
	static final int[] TREE_XP = {35, 45, 60, 75, 90, 110, 130, 180, 210, 240};
	private static final int[] POWER = {50, 100, 200, 300, 400, 500, 600, 700, 800, 950, 1100, 1200, 1350, 1500, 1700, 2000};

	private final CoachFacts f;
	private final CoachData d;
	private final CoachStore.Profile p;
	private final long now;
	private final Stage stage;
	private final List<Advice> out = new ArrayList<>();
	/** The skills and items a step written by hand is about: no second step for them. */
	private final Set<String> covered = new HashSet<>();

	private CoachPlan(CoachFacts f, CoachData d, CoachStore.Profile p, long now) {
		this.f = f;
		this.d = d;
		this.p = p;
		this.now = now;
		this.stage = Stage.of(f);
	}

	/** Everything that can be done now, the best first; what you put out of sight is left out. */
	static List<Advice> work(CoachFacts f, CoachData d, CoachStore.Profile p, long now) {
		CoachPlan c = new CoachPlan(f, d, p, now);
		for (CoachData.Step s : d.steps) c.step(s);
		c.skills();
		c.slayers();
		c.trees();
		c.power();
		c.goals(); // they take over the step of a number they are about
		c.gear();
		c.home();
		Map<String, Long> hidden = CoachStore.hidden(p, now);
		c.out.removeIf(a -> hidden.containsKey(a.id()));
		c.out.sort(Comparator.comparingDouble(Advice::score).reversed()); // stable: equal scores keep their order
		return c.out;
	}

	/** The first {@code n}, at most {@code perArea} of one area, and no title twice. */
	static List<Advice> pick(List<Advice> all, int n, int perArea) {
		List<Advice> picked = new ArrayList<>();
		int[] used = new int[Area.values().length];
		Set<String> titles = new HashSet<>();
		for (Advice a : all) {
			if (picked.size() >= n) break;
			if (used[a.area().ordinal()] >= perArea || !titles.add(a.title())) continue;
			used[a.area().ordinal()]++;
			picked.add(a);
		}
		return picked;
	}

	// ------------------------------------------------------------------------------------------------ the score

	private void add(String id, Area area, String title, String why, Time time, String gain, String go, String guide, String note, double progress, String tick,
			double value) {
		double score = value * (p.focus.equals(area.key()) ? 1.7 : 1) * (progress >= 0.7 ? 1.25 : 1) / Math.sqrt(time.weight);
		out.add(new Advice(id, area, title, why, time, gain, go == null ? "" : go, guide == null ? "" : guide, note, progress, tick, score));
	}

	private static Time time(double hours) {
		return hours <= 0.4 ? Time.QUICK : hours <= 1.5 ? Time.HOUR : hours <= 5 ? Time.EVENING : Time.LONG;
	}

	// ------------------------------------------------------------------------------------------------ written by hand

	/** The name a step's tick is kept under. */
	static String tick(CoachData.Step s) {
		for (Need n : s.done()) if (n.tick() != null) return n.tick();
		return "step:" + s.id();
	}

	private void step(CoachData.Step s) {
		int beyond = stage.outside(s.from(), s.to());
		if (beyond < 0) return; // too early
		String tick = tick(s);
		Long at = f.ticks.get(tick);
		boolean back = s.again() > 0 && at != null && now - at >= s.again() * DAY; // a step that comes back: its old tick no longer counts
		if (back) f.ticks.remove(tick);
		Need.State done;
		try {
			done = s.done().isEmpty() ? new Need.State(Need.Answer.UNKNOWN, Double.NaN, "") : Need.all(s.done(), f);
		} finally {
			if (back) f.ticks.put(tick, at);
		}
		if (done.yes() || (at != null && !back)) return;
		boolean season = s.when().stream().anyMatch(Need::season);
		if (beyond > 0 && !season) {
			// what lies behind you is taken as done, unless a number says it is not (or it is worth catching up at any time)
			if (!s.catchup() && (done.answer() == Need.Answer.UNKNOWN || beyond > 1)) return;
		}
		Need.State when = Need.all(s.when(), f);
		if (when.answer() == Need.Answer.NO || (season && !when.yes())) return; // a mayor nobody knows yet is not in office
		String note = "";
		if (season) {
			for (Need n : s.when()) if (n.season()) note = "Now: " + n.words();
		} else if (when.answer() == Need.Answer.UNKNOWN) {
			for (Need n : s.when()) if (!n.test(f).yes() && !n.words().isEmpty()) note = "Needs " + n.words();
		}
		for (Need n : s.done()) for (String r : n.refs()) {
			if (r.startsWith("num skill.") && s.title().toLowerCase(java.util.Locale.ROOT).startsWith(r.substring(10))) covered.add(r.substring(10)); // "Combat 12 for The End"
			else if (r.startsWith("item ")) covered.add(r.substring(5));
		}
		double value = (s.value() + Math.min(6, s.xp() / 12.0)) * (beyond > 0 && !season ? 0.6 : 1) * (season ? 1.6 : 1) * (when.answer() == Need.Answer.UNKNOWN ? 0.7 : 1);
		add(s.id(), s.area(), s.title(), s.why(), s.time(), s.gain(), s.go(), s.guide(), note, done.progress(), tick, value);
	}

	// ------------------------------------------------------------------------------------------------ the goals you follow

	/** Of every goal you follow, the first part that is still open: it goes to the front. */
	private void goals() {
		int n = 0;
		for (String id : p.goals) {
			CoachData.Goal g = d.goals.get(id);
			if (g == null || goalDone(g, f)) continue;
			for (int i = 0; i < g.parts().size(); i++) {
				CoachData.Part part = g.parts().get(i);
				Need.State s = part(part, id, i, f);
				if (s.yes()) continue;
				Advice next = level(part.need());
				if (next != null) out.remove(next); // the next level on the way is this step, not a second one
				String why = next != null ? (next.title().equals(part.text()) ? "" : "First " + next.title() + ": ") + next.why() : part.how().isEmpty() ? g.why() : part.how() + ".";
				for (Need k : part.need()) for (String r : k.refs()) if (r.startsWith("item ")) covered.add(r.substring(5));
				add("goal:" + id + ":" + i, g.area(), part.text(), why, next != null ? next.time() : Time.EVENING, next != null ? next.gain() : "", way(part.need(), next),
						part.guide().isEmpty() ? g.guide() : part.guide(), "Goal: " + g.title(), s.progress(), s.answer() == Need.Answer.UNKNOWN ? goalTick(id, i) : null, 17 - n * 2);
				break;
			}
			if (++n >= 3) return;
		}
	}

	/** The step to the next level of the number a part of a goal asks for ("slayer.enderman>=7": Enderman Slayer 6), or null. */
	private Advice level(List<Need> needs) {
		for (Need n : needs) {
			if (n.test(f).yes()) continue;
			for (String r : n.refs()) {
				if (!r.startsWith("num ")) continue;
				String id = r.substring(4).replace('.', ':');
				for (Advice a : out) if (a.id().equals(id) || a.id().startsWith(id + ":") && !id.contains(":")) return a;
			}
		}
		return null;
	}

	/** Where a part of a goal is done: the plan of an item that can be made, the way of the next level, else where the number grows. */
	private String way(List<Need> needs, Advice next) {
		String item = item(needs);
		if (item != null) return "plan:" + item;
		if (next != null) return next.go();
		for (Need n : needs) {
			if (n.test(f).yes()) continue;
			for (String r : n.refs()) {
				String key = r.startsWith("num ") ? r.substring(4) : "";
				String go = key.startsWith("slayer.") ? "npc:Maddox the Slayer" : switch (key) {
					case "hotm" -> f.atLeast("hotm") >= 7 ? "warp:base" : "warp:mines";
					case "hotf" -> "warp:galatea";
					case "cata" -> "npc:Mort";
					case "garden" -> "warp:garden";
					case "dojo", "rep" -> "warp:crimson";
					case "trophies", "trophies.silver", "trophies.gold", "trophies.diamond" -> "npc:Odger";
					case "timecharms" -> "npc:Wizard";
					default -> "";
				};
				if (!go.isEmpty()) return go;
			}
		}
		return "";
	}

	/** The tick of a part nobody can see from the outside. */
	static String goalTick(String goal, int part) {
		return "goal:" + goal + ":" + part;
	}

	/** A part of a goal: what its condition says, or your own tick. */
	static Need.State part(CoachData.Part part, String goal, int i, CoachFacts f) {
		if (f.ticks.containsKey(goalTick(goal, i))) return Need.YES;
		return part.need().isEmpty() ? new Need.State(Need.Answer.UNKNOWN, Double.NaN, "") : Need.all(part.need(), f);
	}

	static boolean goalDone(CoachData.Goal g, CoachFacts f) {
		if (!g.done().isEmpty() && Need.all(g.done(), f).yes()) return true;
		for (int i = 0; i < g.parts().size(); i++) if (!part(g.parts().get(i), g.id(), i, f).yes()) return false;
		return true;
	}

	/** How far a goal is, 0..1: the average of its parts (what nobody knows counts as open). */
	static double goalProgress(CoachData.Goal g, CoachFacts f) {
		if (goalDone(g, f)) return 1;
		double sum = 0;
		for (int i = 0; i < g.parts().size(); i++) {
			Need.State s = part(g.parts().get(i), g.id(), i, f);
			sum += s.yes() ? 1 : Double.isNaN(s.progress()) ? 0 : Math.min(0.99, s.progress());
		}
		return g.parts().isEmpty() ? 0 : sum / g.parts().size();
	}

	/** The first item a condition asks for that can be planned (it has a recipe), or null. */
	static String item(List<Need> needs) {
		for (Need n : needs) for (String r : n.refs()) if (r.startsWith("item ") && ForgeData.recipe(r.substring(5)) != null) return r.substring(5);
		return null;
	}

	// ------------------------------------------------------------------------------------------------ worked out from your numbers

	/** What a number opens between two values, from the gear ladders ("hotm" 4 -> 5: "Titanium Drill DR-X355"); at most two names. */
	String opens(String key, double from, double to) {
		Set<String> names = new LinkedHashSet<>();
		for (CoachData.Line l : d.gear) {
			for (CoachData.Tier t : l.tiers()) {
				if (t.need() == null) continue;
				double n = t.need().asks(key);
				if (n > from && n <= to && !owned(t)) names.add(t.name());
			}
		}
		StringBuilder b = new StringBuilder();
		int i = 0;
		for (String s : names) {
			if (i++ == 2) break;
			b.append(b.length() == 0 ? "" : " and ").append(s);
		}
		return b.toString();
	}

	static int skillXp(int level) {
		return level <= 10 ? 5 : level <= 25 ? 10 : level <= 50 ? 20 : 30;
	}

	private void skills() {
		String lowest = null;
		double least = 99;
		for (String s : CoachFacts.SKILLS) {
			double have = f.num("skill." + s);
			if (Double.isNaN(have) || have >= CAPS.get(s) || (s.equals("hunting") && have < 1)) continue;
			if (have < least) {
				least = have;
				lowest = s;
			}
		}
		for (String s : CoachFacts.SKILLS) {
			CoachFacts.Next n = f.next.get("skill." + s);
			double have = f.num("skill." + s);
			if (n == null || Double.isNaN(have) || n.to() > CAPS.get(s) || covered.contains(s)) continue;
			if (s.equals("hunting") && have < 1 && f.atLeast("hotf") < 1 && !f.been.contains("galatea")) continue; // it starts on Galatea
			int from = (int) have, xp = 0;
			for (int l = from + 1; l <= n.to(); l++) xp += skillXp(l);
			String door = "";
			int doorAt = 0;
			for (Map.Entry<Integer, String> e : DOORS.getOrDefault(s, Map.of()).entrySet()) if (e.getKey() > from && e.getKey() <= n.to() && e.getKey() > doorAt) {
				door = e.getValue();
				doorAt = e.getKey();
			}
			String opens = door.isEmpty() ? opens("skill." + s, from, n.to()) : door;
			String why = amount(n.left()) + " XP missing. " + (!opens.isEmpty() ? "Opens " + opens + "." : s.equals(lowest) ? "Your lowest skill: the levels are cheap." : "");
			double value = 2.5 + xp / 12.0 + (door.isEmpty() ? 0 : 3) + (opens.isEmpty() ? 0 : 1) + (s.equals(lowest) && stage.ordinal() >= Stage.EARLY.ordinal() ? 2.5 : 0);
			add("skill:" + s, SKILL_AREA.getOrDefault(s, Area.SKILLS), CoachKeys.title(s) + " " + n.to(), why.strip(), time(n.left() / (SKILL_HOUR.get(s) * pace())),
					"+" + xp + " SkyBlock XP", "", SKILL_GUIDE.get(s), "", within(have, from, n.to()), null, value);
		}
	}

	/** How fast you are next to the middle of the game - only to tell short from long. */
	private double pace() {
		return switch (stage) {
			case START -> 0.1;
			case EARLY -> 0.35;
			case MID -> 1;
			case LATE -> 2;
			case ENDGAME -> 3;
		};
	}

	/** How far the way from a level to the target is done: only for the next level alone it can be told from the number. */
	private static double within(double have, int from, int to) {
		return to == from + 1 ? have - from : Double.NaN;
	}

	private void slayers() {
		double combat = f.atLeast("skill.combat");
		for (int k = 0; k < 5; k++) {
			String s = CoachFacts.SLAYERS[k], key = "slayer." + s;
			double have = f.num(key);
			CoachFacts.Next n = f.next.get(key);
			if (Double.isNaN(have) || n == null) continue;
			// each boss opens with the one before it: Tier 2 zombie and spider, Tier 4 wolf, Tier 3 enderman
			if (k > 0 && f.atLeast("slayer." + CoachFacts.SLAYERS[k - 1]) < (k == 3 ? 3 : 2)) continue;
			int level = (int) have;
			int tier = level < 1 ? 1 : level < 2 ? 2 : level < 4 ? 3 : level < 7 || dev.skyglass.board.ProfileNumbers.boss(s, 5)[0] <= 0 ? 4 : 5;
			while (tier > 1 && combat < SLAYER_COMBAT[tier - 1]) tier--;
			long[] boss = dev.skyglass.board.ProfileNumbers.boss(s, tier);
			if (boss[0] <= 0) continue;
			int bosses = (int) Math.ceil(n.left() / boss[0]);
			String opens = opens(key, level, n.to());
			String why = bosses + (bosses == 1 ? " more Tier " : " more Tier ") + tier + (bosses == 1 ? " boss" : " bosses") + ", " + amount(bosses * boss[1]) + " coins." + (opens.isEmpty() ? "" : " Opens " + opens + ".");
			int xp = SLAYER_XP[Math.min(SLAYER_XP.length, n.to()) - 1];
			double value = 3.5 + xp / 20.0 + (opens.isEmpty() ? 0 : 1.5);
			add("slayer:" + s, Area.SLAYER, CoachKeys.title(s) + " Slayer " + n.to(), why, time(bosses * (tier + 1.5) / 60), "+" + xp + " SkyBlock XP", "npc:Maddox the Slayer",
					"slayer-bosses", "", have - level, null, value);
		}
	}

	/** 1.2M - 45k - 850: what is missing, rounded up. */
	static String amount(double n) {
		double up = Math.ceil(n - 0.01); // 5,400.000001 is 5,400
		return up >= 999_001 ? Need.number(Math.ceil(up / 100_000.0) / 10.0) + "M" : up >= 10_000 ? Need.number(Math.ceil(up / 1000.0)) + "k" : Need.number(up);
	}

	/** Heart of the Mountain and Heart of the Forest: the next tier. */
	private void trees() {
		for (boolean forest : new boolean[] {false, true}) {
			String key = forest ? "hotf" : "hotm";
			CoachFacts.Next n = f.next.get(key);
			double have = f.num(key);
			if (n == null || Double.isNaN(have)) continue;
			String opens = opens(key, (int) have, n.to());
			int xp = TREE_XP[Math.min(TREE_XP.length, n.to()) - 1];
			double hours = n.left() / (stage.ordinal() >= Stage.LATE.ordinal() ? 6000 : 3000);
			add(key + ":" + n.to(), forest ? Area.FORAGING : Area.MINING, CoachKeys.name(key) + " " + n.to(),
					amount(n.left()) + " XP missing" + (!forest && n.left() <= 60_000 ? ", about " + dev.skyglass.board.ProfileNumbers.commissions(n.left()) + " commissions." : ".")
							+ (opens.isEmpty() ? "" : " Opens " + opens + "."),
					time(hours), "+" + xp + " SkyBlock XP", forest ? "warp:galatea" : (int) have >= 7 ? "warp:base" : "warp:mines", forest ? "heart-of-the-forest" : "hotm", "",
					have - (int) have, null, 5 + xp / 40.0 + (opens.isEmpty() ? 0 : 1));
		}
	}

	private void power() {
		double have = f.num("ap");
		if (Double.isNaN(have)) return;
		// an accessory you could make right now
		for (CoachFacts.Accessory a : f.accessories) {
			if (!f.makeable.contains(a.id())) continue;
			add("accessory:" + a.id(), Area.ACCESSORIES, a.name(), "You have everything for it.", Time.QUICK, "+" + a.power() + " Accessory Power", "plan:" + a.id(), "accessories", "Ready to craft",
					Double.NaN, null, 5 + Math.min(4, a.power() / 4.0));
			break;
		}
		int to = 0;
		for (int t : POWER) if (t > have) {
			to = t;
			break;
		}
		if (to == 0) return;
		CoachFacts.Accessory a = f.accessories.isEmpty() ? null : f.accessories.get(0);
		String opens = opens("ap", have, to);
		add("ap:" + to, Area.ACCESSORIES, Need.number(to) + " Accessory Power", Need.number(to - have) + " missing." + (a == null ? " Open your Accessory Bag to see what is next." : " Next: " + a.name() + ", +" + a.power() + "."),
				time((to - have) / (have < 300 ? 60 : 20)), "+" + (int) (to - have) + " SkyBlock XP", "", have < 300 ? "accessories-early" : "accessories", "", have / to, null,
				4 + (to - have) / 40 + (opens.isEmpty() ? 0 : 1));
	}

	boolean owned(CoachData.Tier t) {
		return owned(t, f);
	}

	static boolean owned(CoachData.Tier t, CoachFacts f) {
		return mine(t, f) != null;
	}

	/** What you have of a rung: the piece itself or one that is as good ("Hyperion" for the Giant Cleaver); ticked by hand it is the piece. Null: nothing. */
	static String mine(CoachData.Tier t, CoachFacts f) {
		if (t.pet() != null) return f.pets.containsKey(t.pet()) || f.ticks.containsKey("gear:" + t.id()) ? t.id() : null;
		if (f.owns(t.id()) > 0) return t.id();
		for (String id : t.also()) if (id.startsWith("PET:") ? f.pets.containsKey(id.substring(4)) : f.owns(id) > 0) return id;
		return f.ticks.containsKey("gear:" + t.id()) ? t.id() : null;
	}

	/** The rung after the best one you own; -1 when you own the last. */
	static int next(CoachData.Line l, CoachFacts f) {
		int best = -1;
		for (int i = 0; i < l.tiers().size(); i++) if (owned(l.tiers().get(i), f)) best = i;
		return best + 1 < l.tiers().size() ? best + 1 : -1;
	}

	/** The next piece of every ladder you are on: only where something is known about what you own. */
	private void gear() {
		if (!f.itemsSeen) return;
		for (CoachData.Line l : d.gear) {
			if (l.set()) continue;
			int i = next(l, f);
			if (i < 0 || (i == 0 && stage.ordinal() > Stage.EARLY.ordinal())) continue; // nothing of it at a late stage: a way you do not play
			CoachData.Tier t = l.tiers().get(i);
			if (covered.contains(t.id())) continue;
			Need.State s = t.need() == null ? Need.YES : t.need().test(f);
			if (!s.yes()) continue;
			boolean ready = f.makeable.contains(t.id());
			boolean first = l.name().equals("Tool") || l.name().contains("rmor") || l.name().equals("Sword") || l.name().equals("Bow") || l.name().contains("rod") || l.name().equals("Axe") || l.name().contains("weapon");
			add("gear:" + t.id(), l.area(), t.name(), i == 0 ? t.how() : t.how() + ". The next step after your " + l.tiers().get(i - 1).name() + ".", ready ? Time.QUICK : Time.EVENING,
					l.title(), ForgeData.recipe(t.id()) != null ? "plan:" + t.id() : "", l.guide(), ready ? "Ready to craft" : "", Double.NaN, "gear:" + t.id(),
					(first ? 6.5 : 4.5) + (ready ? 2 : 0));
		}
	}

	/** Minion slots, the Museum and the Bestiary. */
	private void home() {
		double more = f.num("minions.more"), slots = f.num("minionslots");
		if (more > 0 && !Double.isNaN(slots)) {
			add("minionslot", Area.ECONOMY, "Minion slot " + (int) (slots + 1), (int) more + (more == 1 ? " more unique minion." : " more unique minions.") + " New kinds and low tiers are the cheapest.", more <= 5 ? Time.HOUR : Time.EVENING,
					"one more minion", "", "minions", "", Double.NaN, null, slots < 20 ? 6.5 : 4.5);
		}
		if (f.museumItems >= 3) {
			add("museum:donate", Area.LEVEL, "Donate " + f.museumItems + " things you own", "SkyGlass did not see them in your Museum. You can take them out again.", Time.QUICK, "+" + f.museumXp + " SkyBlock XP",
					"npc:Madame Eleanor Q. Goldsworth III", "museum", "", Double.NaN, null, 4 + Math.min(6, f.museumXp / 25.0));
		}
		double tiers = f.num("bestiary.more");
		if (tiers > 0 && tiers <= 4 && stage.ordinal() >= Stage.MID.ordinal()) {
			add("bestiary:next", Area.COMBAT, "Bestiary Milestone " + (int) (f.num("bestiary") + 1), (int) tiers + (tiers == 1 ? " family tier" : " family tiers") + " missing.", Time.HOUR, "Health and SkyBlock XP", "", "bestiary", "",
					1 - tiers / 10, null, 4.5);
		}
	}
}
