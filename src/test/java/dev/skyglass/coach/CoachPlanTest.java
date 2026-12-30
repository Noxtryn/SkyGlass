package dev.skyglass.coach;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 24.12.2026: what the coach says to made-up players from the first evening to the endgame. */
class CoachPlanTest {
	private static final long NOW = 1_798_000_000_000L, DAY = 86_400_000L;
	private final CoachData d = CoachData.get();
	private final CoachStore.Profile p = new CoachStore.Profile();

	private List<CoachPlan.Advice> plan(CoachFacts f) {
		return CoachPlan.work(f, d, p, NOW);
	}

	private static CoachPlan.Advice find(List<CoachPlan.Advice> all, String id) {
		return all.stream().filter(a -> a.id().equals(id)).findFirst().orElse(null);
	}

	private static Map<String, CoachFacts> people() {
		Map<String, CoachFacts> m = new LinkedHashMap<>();
		m.put("unknown", CoachPeople.unknown());
		m.put("start", CoachPeople.start());
		m.put("early", CoachPeople.early());
		m.put("mid", CoachPeople.mid());
		m.put("late", CoachPeople.late());
		m.put("endgame", CoachPeople.endgame());
		return m;
	}

	@Test
	void everybodyGetsSomethingToDo() throws Exception {
		StringBuilder log = new StringBuilder();
		for (Map.Entry<String, CoachFacts> e : people().entrySet()) {
			List<CoachPlan.Advice> all = plan(e.getValue()), top = CoachPlan.pick(all, 3, 1);
			assertEquals(3, top.size(), e.getKey());
			assertTrue(all.size() >= 8, e.getKey() + ": " + all.size());
			Set<String> ids = new HashSet<>();
			double last = Double.MAX_VALUE;
			for (CoachPlan.Advice a : all) {
				assertTrue(ids.add(a.id()), e.getKey() + ": " + a.id() + " twice");
				assertTrue(a.score() <= last && a.score() > 0, a.id());
				last = a.score();
				assertTrue(a.guide().isEmpty() || d.guides.containsKey(a.guide()), a.id() + ": guide " + a.guide());
				assertNotNull(a.area(), a.id());
				assertFalse(a.title().isBlank() || a.why().isBlank(), a.id());
				assertFalse(a.why().contains("NaN") || a.title().contains("NaN") || a.gain().contains("NaN"), a.id() + ": " + a.why());
			}
			log.append("\n=== ").append(e.getKey()).append(" (").append(Stage.of(e.getValue()).title).append(", ").append(all.size()).append(")\n");
			for (CoachPlan.Advice a : all.subList(0, Math.min(26, all.size()))) {
				log.append(String.format(java.util.Locale.ROOT, "%5.2f  %-11s %-34s | %s | %s | %s | %s%s%n", a.score(), a.area().title, a.title(), a.why(), a.time().title, a.gain(), a.go(),
						a.note().isEmpty() ? "" : "[" + a.note() + "] ", Double.isNaN(a.progress()) ? "" : Math.round(a.progress() * 100) + " %"));
			}
		}
		Files.createDirectories(Path.of("build"));
		Files.writeString(Path.of("build/coach-plan.txt"), log);
	}

	@Test
	void theSameFactsGiveTheSamePlan() {
		assertEquals(plan(CoachPeople.mid()), plan(CoachPeople.mid()));
	}

	@Test
	void theFirstEveningStartsWithTheFirstThings() {
		List<CoachPlan.Advice> top = plan(CoachPeople.start()).subList(0, 6);
		assertNotNull(find(top, "bartender"), top.toString());
		assertNotNull(find(top, "first-minions"), top.toString());
		assertNull(find(plan(CoachPeople.start()), "mineshaft"), "that comes much later");
	}

	@Test
	void whatIsDoneIsGone() {
		CoachFacts f = CoachPeople.start();
		f.items.put("UNDEAD_SWORD", 1L);
		assertNull(find(plan(f), "bartender"));
		CoachPlan.Advice first = find(plan(f), "first-minions");
		assertEquals("first-minions", first.tick());
		f.ticks.put(first.tick(), NOW);
		assertNull(find(plan(f), "first-minions"));
	}

	@Test
	void whatLiesFarBehindIsTakenAsDone() {
		List<CoachPlan.Advice> late = plan(CoachPeople.late());
		for (String id : List.of("bartender", "first-armor", "maxwell", "golemforge", "deep", "commissions", "combat-12", "garden", "mort")) assertNull(find(late, id), id);
		assertNotNull(find(late, "greenhouse"), "worth catching up at any time");
	}

	@Test
	void aWeeklyStepComesBack() {
		CoachFacts f = CoachPeople.late();
		assertNotNull(find(plan(f), "fossils"));
		f.ticks.put("fossils", NOW - 2 * DAY);
		assertNull(find(plan(f), "fossils"));
		f.ticks.put("fossils", NOW - 8 * DAY);
		assertNotNull(find(plan(f), "fossils"));
		assertEquals(NOW - 8 * DAY, f.ticks.get("fossils"), "the facts stay as they are");
	}

	@Test
	void notNowPutsItOutOfSight() {
		CoachFacts f = CoachPeople.mid();
		String first = plan(f).get(0).id();
		p.hidden.put(first, NOW + DAY);
		assertNull(find(plan(f), first));
		p.hidden.put(first, NOW - 1);
		assertNotNull(find(plan(f), first));
	}

	@Test
	void aMayorAndAnEventGoUp() {
		CoachFacts f = CoachPeople.mid();
		CoachPlan.Advice paul = find(plan(f), "paul");
		assertEquals("Now: Mayor Paul", paul.note());
		assertTrue(plan(f).indexOf(paul) < 4, "place " + plan(f).indexOf(paul));
		assertNull(find(plan(f), "spooky"));
		f.events.add("Spooky Festival");
		assertTrue(plan(f).indexOf(find(plan(f), "spooky")) < 3);
	}

	@Test
	void aGoalYouFollowGoesFirst() {
		CoachFacts f = CoachPeople.mid();
		String id = d.goals.keySet().stream().filter(g -> !CoachPlan.goalDone(d.goals.get(g), f)).findFirst().orElseThrow();
		p.goals.add(id);
		CoachPlan.Advice first = plan(f).get(0);
		assertTrue(first.id().startsWith("goal:" + id + ":"), first.toString());
		assertEquals("Goal: " + d.goals.get(id).title(), first.note());
	}

	/** "Enderman Slayer 7" of the goal is the step to level 6: with its bosses, its coins and the way - and not there a second time. */
	@Test
	void aGoalTakesOverTheStepOfItsNumber() {
		CoachFacts f = CoachPeople.late();
		assertTrue(plan(f).stream().anyMatch(a -> a.id().equals("slayer:enderman")));
		p.goals.add("terminator");
		List<CoachPlan.Advice> all = plan(f);
		CoachPlan.Advice first = all.get(0);
		assertEquals("goal:terminator:0", first.id());
		assertTrue(first.why().startsWith("First Enderman Slayer 6: ") && first.why().contains(" more Tier 4 boss"), first.why());
		assertEquals("npc:Maddox the Slayer", first.go());
		assertEquals("+100 SkyBlock XP", first.gain());
		assertTrue(all.stream().noneMatch(a -> a.id().equals("slayer:enderman")));
	}

	/** Nobody is sent looking: a part of a goal that is a number has a way, whenever there is one place for it. */
	@Test
	void theFirstPartOfAGoalHasAWay() {
		for (String[] one : new String[][] {{"hero", "warp:crimson"}, {"floor-7", "npc:Mort"}, {"hotf-8", "warp:galatea"}, {"hotm-10", "warp:base"}, {"garden-15", "warp:garden"}}) {
			CoachFacts f = CoachPeople.mid();
			p.goals.clear();
			p.goals.add(one[0]);
			CoachPlan.Advice a = plan(f).stream().filter(x -> x.id().startsWith("goal:" + one[0])).findFirst().orElseThrow();
			assertTrue(a.go().equals(one[1]) || one[0].equals("hotm-10") && a.go().equals("warp:mines"), one[0] + ": " + a);
		}
	}

	@Test
	void theFocusLiftsAnArea() {
		CoachFacts f = CoachPeople.mid();
		p.focus = "fishing";
		long fishing = plan(f).subList(0, 5).stream().filter(a -> a.area() == Area.FISHING).count();
		assertTrue(fishing >= 2, fishing + " of the first five");
	}

	@Test
	void slayerLevelsAreCountedInBosses() {
		CoachFacts f = CoachPeople.mid();
		CoachPlan.Advice wolf = find(plan(f), "slayer:wolf");
		assertEquals("Wolf Slayer 5", wolf.title());
		// level 4 starts at 1,500 XP, level 5 at 5,000: nine tenths of 3,500 are missing, a Tier 4 boss gives 500
		assertTrue(wolf.why().startsWith("7 more Tier 4 bosses"), wolf.why());
		assertNull(find(plan(f), "slayer:blaze"), "Voidgloom Tier 3 comes first");
		f.put("skill.combat", 11);
		assertTrue(find(plan(f), "slayer:wolf").why().contains("Tier 3"), "Tier 4 asks for Combat 15");
	}

	@Test
	void whatIsNotOpenYetIsNoStep() {
		assertNull(find(plan(CoachPeople.early()), "skill:hunting"), "Hunting starts on Galatea");
		assertNotNull(find(plan(CoachPeople.mid()), "skill:hunting"));
		for (CoachPlan.Advice a : plan(CoachPeople.unknown())) assertFalse(a.note().startsWith("Now:"), "nobody knows the mayor: " + a.id());
	}

	@Test
	void amountsAreShortAndRoundedUp() {
		assertEquals("5,400", CoachPlan.amount(5400.0000001));
		assertEquals("29k", CoachPlan.amount(28_100));
		assertEquals("1M", CoachPlan.amount(999_500));
		assertEquals("1.3M", CoachPlan.amount(1_210_000));
	}

	@Test
	void aLadderNamesTheNextRung() {
		CoachFacts f = CoachPeople.mid();
		CoachData.Line tool = d.gear.stream().filter(l -> l.area() == Area.MINING && l.name().equals("Tool")).findFirst().orElseThrow();
		int next = CoachPlan.next(tool, f);
		assertTrue(CoachPlan.owned(tool.tiers().get(next - 1), f) && !CoachPlan.owned(tool.tiers().get(next), f));
		assertEquals(-1, CoachPlan.next(new CoachData.Line(Area.MINING, "x", false, "", List.of(tool.tiers().get(next - 1))), f), "the last one is owned");
	}

	@Test
	void whatNeedsMoreIsNotOffered() {
		CoachFacts f = CoachPeople.early();
		assertNull(find(plan(f), "nucleus"), "Heart of the Mountain 2");
		f.nums.remove("hotm");
		CoachPlan.Advice perks = find(plan(CoachPeople.unknown()), "pigeon");
		assertNull(perks, "not at this stage");
	}
}
