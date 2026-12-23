package dev.skyglass.board;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 6.4: slayer things show only while you clearly do slayer - an open quest alone, days old and back with every warp, is no sign of it. */
class SlayerDoingTest {
	private long t = 1_000_000;
	private final SlayerCalc.Tracker tr = new SlayerCalc.Tracker();

	@BeforeEach void clock() {
		Rates.clock = () -> t;
	}

	@AfterEach void back() {
		Rates.clock = System::currentTimeMillis;
	}

	private static BoardState board(String status, double cur, double need) {
		BoardState st = new BoardState();
		st.slayerBoss = "Revenant Horror IV";
		st.slayerStatus = status;
		st.slayerCurrent = cur;
		st.slayerNeeded = need;
		return st;
	}

	private void quest(double cur) {
		tr.update(board("Combat XP", cur, 2400));
	}

	private void after(int seconds) {
		t += seconds * 1000L;
	}

	@Test void anOldQuestIsNoSign() {
		quest(900);
		assertFalse(tr.doing(), "just joined, the quest is from yesterday");
		after(30);
		quest(960);
		after(20);
		quest(1020);
		assertFalse(tr.doing(), "two mobs on the way say nothing");
		after(20);
		quest(1080);
		assertTrue(tr.doing(), "the third kill does");
	}

	@Test void twoMinutesAfterTheLastKillItIsOver() {
		quest(100);
		for (int i = 1; i <= 5; i++) {
			after(10);
			quest(100 + i * 60);
		}
		after(119);
		quest(400);
		assertTrue(tr.doing());
		after(2);
		assertFalse(tr.doing());
		assertFalse(tr.doing(60_000), "the profit tracker asks for a kill in the last minute");
		quest(460);
		assertTrue(tr.doing(), "back at it");
	}

	@Test void killsFarApartAreNoSlayer() {
		quest(100);
		for (int i = 1; i <= 6; i++) {
			after(100);
			quest(100 + i * 60);
			assertFalse(tr.doing());
		}
	}

	@Test void theQuestYouJustTook() {
		tr.onChat("  SLAYER QUEST STARTED!");
		quest(0);
		assertTrue(tr.doing(), "on the way from Maddox");
		tr.update(new BoardState()); // a warp: the board is gone for a moment
		assertFalse(tr.doing());
		after(60);
		quest(0);
		assertTrue(tr.doing());
		after(61);
		assertFalse(tr.doing(), "two minutes and not one kill");
	}

	@Test void aWarpWithAnOldQuestStartsFromNothing() {
		quest(100);
		for (int i = 1; i <= 4; i++) {
			after(5);
			quest(100 + i * 60);
		}
		assertTrue(tr.doing());
		tr.update(new BoardState());
		after(3);
		quest(340);
		assertFalse(tr.doing());
	}

	@Test void theBossAndAMinuteAfter() {
		quest(2300);
		tr.update(board("Slay the boss!", -1, -1));
		assertTrue(tr.doing());
		after(5 * 60);
		assertTrue(tr.doing(), "a long fight");
		tr.update(board("Boss slain!", -1, -1));
		assertTrue(tr.doing());
		after(61);
		tr.update(board("Boss slain!", -1, -1));
		assertFalse(tr.doing(), "slain, and nothing after it");
	}

	@Test void aBossLeftStandingAndAFailedQuest() {
		tr.update(board("Slay the boss!", -1, -1));
		after(7 * 60);
		assertFalse(tr.doing());
		tr.onChat("  SLAYER QUEST STARTED!");
		quest(0);
		tr.onChat("  SLAYER QUEST FAILED!");
		quest(0);
		assertFalse(tr.doing());
	}
}
