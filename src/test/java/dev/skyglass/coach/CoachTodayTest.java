package dev.skyglass.coach;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 24.12.2026: today's list - only what is open to you, what is done last, and all of it anew with the next day. */
class CoachTodayTest {
	private static final String DAY = "2026-12-24";
	private final CoachData d = CoachData.get();
	private final CoachStore.Profile p = new CoachStore.Profile();

	private List<String> ids(CoachFacts f, String day, Object[]... auto) {
		return CoachToday.list(f, d, p, day, List.of(auto)).stream().map(CoachToday.Item::id).toList();
	}

	@Test
	void onlyWhatIsOpenToYou() {
		List<String> start = ids(CoachPeople.start(), DAY), early = ids(CoachPeople.early(), DAY), mid = ids(CoachPeople.mid(), DAY);
		assertEquals(List.of("day:minions"), start, "the first evening: minions and nothing else");
		assertTrue(early.containsAll(List.of("day:experiments", "day:fetchur", "day:puzzler", "day:visitors")), early.toString());
		assertFalse(early.contains("day:fossil"), "the Fossil Muncher comes with Heart of the Mountain 7");
		assertTrue(mid.contains("day:contests"), mid.toString());
		assertTrue(ids(CoachPeople.unknown(), DAY).isEmpty(), "nothing is known: nothing is guessed");
	}

	@Test
	void whatYouTickGoesDownAndComesBackTheNextDay() {
		CoachFacts f = CoachPeople.early();
		List<String> before = ids(f, DAY);
		p.day = DAY;
		p.daily.add("experiments");
		List<CoachToday.Item> now = CoachToday.list(f, d, p, DAY, List.of());
		assertEquals("day:experiments", now.get(now.size() - 1).id());
		assertArrayEquals(new int[] {1, before.size()}, CoachToday.count(now));
		assertEquals(before, ids(f, "2026-12-25"));
	}

	@Test
	void theGamesOwnLinesComeFirst() {
		Object[] commissions = {"Commissions  2 of 4 done", false, null}, forge = {"Forge  Refined Titanium is ready", true, "REFINED_TITANIUM"};
		List<CoachToday.Item> early = CoachToday.list(CoachPeople.early(), d, p, DAY, List.of(commissions, forge));
		assertEquals("Commissions · 2 of 4 done", early.get(0).title());
		assertEquals("warp:mines", early.get(0).go());
		assertFalse(early.get(0).own(), "the game says it, nobody ticks it");
		assertEquals("Forge · Refined Titanium is ready", early.get(early.size() - 1).title());
		assertTrue(ids(CoachPeople.start(), DAY, commissions).stream().noneMatch(i -> i.startsWith("auto:")), "no commissions before the Dwarven Mines");
	}
}
