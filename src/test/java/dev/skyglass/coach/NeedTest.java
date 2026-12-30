package dev.skyglass.coach;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 24.12.2026: the conditions of the coach's files - yes, no or unknown, never a guess. */
class NeedTest {
	private static Need.Answer ask(String need, CoachFacts f) {
		return Need.of(need).test(f).answer();
	}

	@Test
	void aNumberNobodyHasSeenIsUnknown() {
		CoachFacts f = new CoachFacts();
		assertEquals(Need.Answer.UNKNOWN, ask("skill.mining>=12", f));
		assertEquals("? / 12", Need.of("skill.mining>=12").test(f).label());
		f.put("skill.mining", 11.5);
		assertEquals(Need.Answer.NO, ask("skill.mining>=12", f));
		assertEquals(0.958, Need.of("skill.mining>=12").test(f).progress(), 0.01);
		f.put("skill.mining", 12);
		assertEquals(Need.Answer.YES, ask("skill.mining>=12", f));
		assertEquals(Need.Answer.NO, ask("skill.mining<12", f));
	}

	@Test
	void aLowerBoundCanOnlySayYes() {
		CoachFacts f = new CoachFacts().least("cata", 24);
		assertEquals(Need.Answer.YES, ask("cata>=20", f));
		assertEquals(Need.Answer.UNKNOWN, ask("cata>=30", f));
		assertEquals(Need.Answer.NO, ask("cata<10", f));
	}

	@Test
	void anItemIsOnlyMissingOnceTheStorageWasSeen() {
		CoachFacts f = new CoachFacts();
		assertEquals(Need.Answer.UNKNOWN, ask("item:HYPERION", f));
		f.itemsSeen = true;
		assertEquals(Need.Answer.NO, ask("item:HYPERION", f));
		f.items.put("STARRED_SHADOW_ASSASSIN_CHESTPLATE", 1L);
		assertEquals(Need.Answer.YES, ask("item:SHADOW_ASSASSIN_CHESTPLATE", f), "a starred one is one too");
		f.items.put("ENCHANTED_LAVA_BUCKET", 6L);
		assertEquals("6 / 24", Need.of("item:ENCHANTED_LAVA_BUCKET*24").test(f).label());
		f.items.put("DIVAN_HELMET", 1L);
		assertEquals(Need.Answer.YES, ask("line:DIVAN_", f));
	}

	@Test
	void aPetNeedsItsRarity() {
		CoachFacts f = new CoachFacts();
		f.petsSeen = true;
		f.pets.put("SCATHA", 2);
		assertEquals(Need.Answer.YES, ask("pet:SCATHA", f));
		assertEquals(Need.Answer.NO, ask("pet:SCATHA;LEGENDARY", f));
		assertEquals("Legendary Scatha pet", Need.of("pet:SCATHA;LEGENDARY").words());
	}

	@Test
	void oneOfSeveralIsEnough() {
		CoachFacts f = new CoachFacts();
		f.itemsSeen = true;
		f.put("hotm", 3);
		Need n = Need.of("item:ROYAL_PIGEON | tick:pigeon | hotm>=7");
		assertEquals(Need.Answer.UNKNOWN, n.test(f).answer(), "the tick is not known");
		f.ticks.put("pigeon", 1L);
		assertTrue(n.test(f).yes());
		assertEquals("pigeon", n.tick());
	}

	@Test
	void allOfThemMeansANoGoesFirst() {
		CoachFacts f = new CoachFacts().put("hotm", 3);
		List<Need> both = List.of(Need.of("hotm>=4"), Need.of("tick:x"));
		assertEquals(Need.Answer.NO, Need.all(both, f).answer());
		f.put("hotm", 5);
		assertEquals(Need.Answer.UNKNOWN, Need.all(both, f).answer());
		assertEquals("1 / 2", Need.all(both, f).label());
		assertTrue(Need.all(List.of(), f).yes());
	}

	@Test
	void eventsAndTheMayorAreSeason() {
		CoachFacts f = new CoachFacts();
		assertEquals(Need.Answer.UNKNOWN, ask("mayor:Paul", f));
		f.mayor = "Paul";
		assertEquals(Need.Answer.YES, ask("mayor:Paul", f));
		assertEquals(Need.Answer.NO, ask("mayor:Cole", f));
		assertEquals(Need.Answer.NO, ask("event:Spooky Festival", f));
		f.events.add("Spooky Festival");
		assertEquals(Need.Answer.YES, ask("event:Spooky Festival", f));
		assertTrue(Need.of("event:Jerry's Workshop").season());
	}

	@Test
	void aTypoIsAnError() {
		assertThrows(IllegalArgumentException.class, () -> Need.of("skill.mining>12"));
		assertThrows(IllegalArgumentException.class, () -> Need.of("itm:HYPERION"));
		assertThrows(IllegalArgumentException.class, () -> Need.of("pet:SCATHA;SHINY"));
	}
}
