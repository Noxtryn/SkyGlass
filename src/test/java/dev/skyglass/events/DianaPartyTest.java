package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Whose mob a line means, and how often a player gets an answer (the reading of the lines: PartyTalkTest). */
class DianaPartyTest {
	@Test
	void answersEachCommandOnceInTenSecondsAndFiveAtMost() {
		long t = 1_000_000;
		assertTrue(DianaParty.mayAnswer("Alex", "burrows null", t));
		assertFalse(DianaParty.mayAnswer("alex", "burrows null", t + 5_000), "the same one again too soon");
		assertTrue(DianaParty.mayAnswer("Alex", "chim null", t + 5_000), "another command");
		assertTrue(DianaParty.mayAnswer("Mira", "burrows null", t + 5_000), "another player");
		assertTrue(DianaParty.mayAnswer("Alex", "burrows null", t + 10_000));
		for (int i = 0; i < 3; i++) assertTrue(DianaParty.mayAnswer("Alex", "since " + i, t + 10_000));
		assertFalse(DianaParty.mayAnswer("Alex", "since 4", t + 10_000), "five at once are enough");
		assertTrue(DianaParty.mayAnswer("Alex", "since 4", t + 30_000));
	}

	@Test
	void aDeathLineMeansTheMobThatWasToldOf() {
		var anchor = PartyTalk.share("x: 10, y: 70, z: -4 | Sphinx | server: mini12A");
		var moved = PartyTalk.share("Sphinx 10% | x: 25, y: 70, z: -4");
		var death = PartyTalk.share("Sphinx down | x: 10, y: 70, z: -4 | owner: InquisKing | server: mini12A");
		assertTrue(DianaParty.deathMatches("InquisKing", anchor, moved, "mini12A", "inquisking", death, "mini12A", true));
		assertFalse(DianaParty.deathMatches("Another", anchor, moved, "mini12A", "InquisKing", death, "mini12A", true));
		assertFalse(DianaParty.deathMatches("InquisKing", anchor, moved, "mini12B", "InquisKing", death, "mini12A", true));
		assertFalse(DianaParty.deathMatches("InquisKing", moved, moved, "mini12A", "InquisKing", death, "mini12A", true));
		assertTrue(DianaParty.deathMatches("InquisKing", anchor, moved, "mini12A", "InquisKing", moved, "", false));
		assertFalse(DianaParty.deathMatches("InquisKing", anchor, moved, "mini12A", "InquisKing", PartyTalk.share("Minos Inquisitor down | x: 10, y: 70, z: -4"), "", false));
	}
}
