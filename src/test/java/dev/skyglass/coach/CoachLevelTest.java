package dev.skyglass.coach;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 24.12.2026: the sources of SkyBlock XP add up to what the wiki's table says. */
class CoachLevelTest {
	private static CoachLevel.Source source(CoachFacts f, String id) {
		return CoachLevel.sources(f, new int[] {0, 0}).stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow();
	}

	@Test
	void theLastLevelsAreAllOfIt() {
		CoachFacts f = new CoachFacts();
		for (Map.Entry<String, Integer> c : CoachPlan.CAPS.entrySet()) f.put("skill." + c.getKey(), c.getValue());
		for (int i = 0; i < 5; i++) f.put("slayer." + CoachFacts.SLAYERS[i], 9);
		f.put("hotm", 10).put("hotf", 8).put("cata", 50).put("dojo", 7000).put("timecharms", 8).put("trophies", 18).put("trophies.silver", 18).put("trophies.gold", 18).put("trophies.diamond", 18);
		for (String id : List.of("skills", "slayers", "hotm", "hotf", "cata", "dojo", "timecharms", "trophies")) {
			CoachLevel.Source s = source(f, id);
			assertEquals(s.all(), s.have(), 1e-9, id);
			assertEquals(0, s.left(), 1e-9, id);
		}
	}

	@Test
	void theBestiaryCountsItsTiers() {
		assertEquals(5635, CoachLevel.bestiary(512, 5), "5,125 tiers and 51 times ten milestones");
		assertEquals(287, CoachLevel.bestiary(26, 3), "260 and 7 tiers, twice ten");
		assertFalse(source(new CoachFacts(), "bestiary").known());
	}

	@Test
	void whatNobodySawIsNotKnown() {
		CoachFacts f = new CoachFacts().put("skill.mining", 30);
		CoachLevel.Source s = source(f, "skills");
		assertFalse(s.known());
		assertEquals("Open Your Skills once", s.hint());
		assertFalse(source(f, "minions").known());
		assertFalse(source(f, "museum").known());
	}

	@Test
	void minionsNeedEveryPage() {
		CoachFacts f = new CoachFacts().put("minions.pages", 3).put("minions.xp.1", 500).put("minions.xp.2", 300);
		assertFalse(source(f, "minions").known());
		assertEquals(900, source(f.put("minions.xp.3", 100), "minions").have());
	}

	@Test
	void theMostLeftComesFirstAndTheUnknownLast() {
		List<CoachLevel.Source> all = CoachLevel.sources(CoachPeople.late(), new int[] {1200, 3650});
		boolean unknown = false;
		double left = Double.MAX_VALUE;
		for (CoachLevel.Source s : all) {
			if (!s.known()) unknown = true;
			else {
				assertFalse(unknown, s.id() + " after an unknown one");
				assertTrue(s.left() <= left, s.id());
				left = s.left();
			}
		}
		assertTrue(unknown);
	}
}
