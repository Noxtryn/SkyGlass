package dev.skyglass.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 6.12.2026 (the owner: "Spider's Den features"): Arachne from her chat lines - the sequences are the owner's game logs of 5.12.2026,
 * with their seconds.
 */
class ArachneTest {
	@BeforeEach
	void clean() {
		Arachne.reset();
	}

	private static long at(int minute, int second) {
		return (minute * 60L + second) * 1000L;
	}

	@Test
	void fourCallingsHerLinesAndTheKill() {
		Arachne.onChat("☄ god_lion placed an Arachne's Calling! (1/4)", at(55, 59));
		assertEquals("Callings 1/4", Arachne.board(at(55, 59)));
		Arachne.onChat("☄ god_lion placed an Arachne's Calling! (3/4)", at(56, 3));
		assertEquals("Callings 3/4", Arachne.board(at(56, 3)));
		Arachne.onChat("☄ god_lion placed an Arachne's Calling! Something is awakening! (4/4)", at(56, 6));
		assertEquals("in 18s", Arachne.board(at(56, 6)), "four lines six seconds apart, the first with the fourth calling");
		Arachne.onChat("[BOSS] Arachne: Ahhhh...A Calling...", at(56, 6));
		Arachne.onChat("[BOSS] Arachne: For me...", at(56, 12));
		assertEquals("in 12s", Arachne.board(at(56, 12)));
		Arachne.onChat("[BOSS] Arachne: That smell...human flesh...and blood.", at(56, 18));
		Arachne.onChat("[BOSS] Arachne: A befitting welcome!", at(56, 24));
		assertEquals(Arachne.Phase.FIGHT, Arachne.phase, "she comes with the fourth line");
		Arachne.onChat("[BOSS] Arachne: Spiders in my Den, can you count to ten?", at(56, 28));
		assertEquals("fighting 0:10", Arachne.board(at(56, 34)));
		Arachne.onChat("                              ARACHNE DOWN!", at(56, 43));
		assertEquals("down in 0:19", Arachne.board(at(56, 44)));
		Arachne.onChat("[BOSS] Arachne: No, this is impossible...", at(56, 45));
		assertEquals(Arachne.Phase.DOWN, Arachne.phase, "her last words change nothing");
		Arachne.advance(at(56, 43) + Arachne.SHOW_DOWN + 1000);
		assertNull(Arachne.board(at(57, 50)), "the kill's time goes after a minute");
	}

	@Test
	void aCrystalRightAfterTheLastKill() {
		// 10:12:28 ARACHNE DOWN!, a crystal two seconds later while the last one's death lines still run
		Arachne.onChat("☄ You placed an Arachne Crystal! Something is awakening!", at(12, 30));
		assertEquals("in 24s", Arachne.board(at(12, 30)));
		Arachne.onChat("[BOSS] Arachne: Stop resisting.", at(12, 30));
		Arachne.onChat("[BOSS] Arachne: How can this be...what a humiliation.", at(12, 33));
		Arachne.onChat("[BOSS] Arachne: This isn't the end. You will learn how resourceful spiders are.", at(12, 36));
		assertEquals(Arachne.Phase.SUMMONING, Arachne.phase, "the last one's death lines do not bring her");
		Arachne.onChat("[BOSS] Arachne: So it is time.", at(12, 39));
		assertEquals("in 18s", Arachne.board(at(12, 39)), "her lines came three seconds late: the countdown follows them");
		Arachne.onChat("[BOSS] Arachne: I have been waiting.", at(12, 45));
		Arachne.onChat("[BOSS] Arachne: The Era of Spiders begins now.", at(12, 52));
		Arachne.advance(at(12, 57));
		assertEquals(Arachne.Phase.SUMMONING, Arachne.phase, "a line a second late is no reason yet");
		Arachne.onChat("[BOSS] Arachne: Let us complete the ritual.", at(12, 58));
		assertEquals(Arachne.Phase.FIGHT, Arachne.phase);
		Arachne.onChat("[BOSS] Arachne: With your sacrifice.", at(13, 10));
		Arachne.onChat("ARACHNE DOWN!", at(13, 24));
		assertEquals("down in 0:26", Arachne.board(at(13, 25)));
	}

	@Test
	void herLinesDidNotReachYou() {
		// 10:10:50 the fourth calling, then nothing of hers until "A tough fight!" at 10:11:18
		Arachne.onChat("☄ WAZOWZSKI placed an Arachne's Calling! Something is awakening! (4/4)", at(10, 50));
		Arachne.advance(at(11, 10));
		assertEquals(Arachne.Phase.SUMMONING, Arachne.phase);
		Arachne.advance(at(11, 12));
		assertEquals(Arachne.Phase.FIGHT, Arachne.phase, "her lines are four seconds overdue: she is there");
		assertEquals("fighting 0:10", Arachne.board(at(11, 18)), "counted from when her lines would have ended");
		Arachne.onChat("[BOSS] Arachne: A tough fight!", at(11, 18));
		Arachne.onChat("ARACHNE DOWN!", at(11, 26));
		assertEquals("down in 0:18", Arachne.board(at(11, 27)));
	}

	@Test
	void youCameWhileSheFought() {
		Arachne.onChat("[BOSS] Arachne: A tough fight!", at(54, 50));
		assertEquals("fighting", Arachne.board(at(54, 55)), "her start is not known");
		Arachne.onChat("ARACHNE DOWN!", at(55, 25));
		assertEquals("down", Arachne.board(at(55, 26)));
	}

	@Test
	void aRepeatedLineAndOtherPlayersLines() {
		Arachne.onChat("☄ god_lion placed an Arachne's Calling! (2/4) (2)", at(1, 0));
		assertEquals("Callings 2/4", Arachne.board(at(1, 0)));
		Arachne.onChat("Arachne's Brood used Venom Shot on you hitting you for 120.6 damage and infecting you with venom.", at(1, 1));
		Arachne.onChat("[NPC] Spider Tamer: I like staying here with my spiders, but Arachne started capturing some of them.", at(1, 2));
		assertEquals("Callings 2/4", Arachne.board(at(1, 2)));
	}

	@Test
	void whoGlows() {
		assertEquals(0xFF3B3B, Arachne.glow("[Lv500] Arachne 18M/20M❤"));
		assertEquals(0xFF9A3D, Arachne.glow("[Lv100] Arachne's Brood 3,000/3,000❤"));
		assertEquals(0xB57BFF, Arachne.glow("[Lv100] Arachne's Keeper 3,000/3,000❤"));
		assertEquals(-1, Arachne.glow("Arachne's Altar"), "a sign");
		assertEquals(-1, Arachne.glow("Arachne Crystal"));
		assertEquals(-1, Arachne.glow("[Lv60] Dasher Spider 160/160❤"));
	}

	@Test
	void theClock() {
		assertEquals("0:07", Arachne.clock(7_400));
		assertEquals("2:05", Arachne.clock(125_000));
	}
}
