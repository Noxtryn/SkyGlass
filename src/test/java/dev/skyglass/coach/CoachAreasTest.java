package dev.skyglass.coach;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CoachAreasTest {
	@Test
	void everyAreaHasNumbersTheCoachKnows() {
		for (Area a : Area.values()) {
			assertFalse(CoachAreas.numbers(a).isEmpty(), a.title);
			for (String k : CoachAreas.numbers(a)) assertTrue(CoachKeys.known(k), k);
		}
	}

	@Test
	void theBestKnownNumberSpeaks() {
		CoachFacts f = new CoachFacts();
		assertFalse(CoachAreas.of(Area.MINING, f).known());
		f.put("skill.mining", 41.7);
		assertEquals("Level 41", CoachAreas.of(Area.MINING, f).text());
		f.put("hotm", 7.25);
		assertEquals("HotM 7", CoachAreas.of(Area.MINING, f).text());
		assertEquals(0.725, CoachAreas.of(Area.MINING, f).progress(), 1e-9);
	}

	@Test
	void slayersCountTogether() {
		CoachFacts f = new CoachFacts().put("slayer.zombie", 5.4).put("slayer.spider", 3);
		assertEquals("8 / 45", CoachAreas.of(Area.SLAYER, f).text());
	}

	@Test
	void aNumberNobodyKnowsSaysSo() {
		CoachFacts f = new CoachFacts().least("cata", 24);
		assertEquals("24 or more", CoachAreas.value("cata", f));
		assertEquals("?", CoachAreas.value("ap", f));
		assertEquals("1,124", CoachAreas.value("ap", f.put("ap", 1124)));
		assertEquals("Open your Accessory Bag once", CoachAreas.hint(Area.ACCESSORIES, new CoachFacts()));
		assertEquals("", CoachAreas.hint(Area.ACCESSORIES, f));
	}

	@Test
	void allTilesStayInsideTheirBar() {
		for (CoachFacts f : new CoachFacts[] {CoachPeople.start(), CoachPeople.early(), CoachPeople.mid(), CoachPeople.late(), CoachPeople.endgame()})
			for (Area a : Area.values()) {
				CoachAreas.Status s = CoachAreas.of(a, f);
				assertTrue(s.progress() >= 0 && s.progress() <= 1, a.title);
				assertTrue(s.text().length() <= 14, s.text());
			}
	}
}
