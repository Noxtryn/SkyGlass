package dev.skyglass.board;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** 5.2: a slayer quest left alone for five minutes is not shown; a kill brings it back. */
class SlayerIdleTest {
	private long t = 1_000_000;

	@AfterEach void clock() {
		Rates.clock = System::currentTimeMillis;
	}

	private static BoardState quest(double cur) {
		BoardState st = new BoardState();
		st.slayerBoss = "Revenant Horror IV";
		st.slayerStatus = "Combat XP";
		st.slayerCurrent = cur;
		st.slayerNeeded = 2400;
		return st;
	}

	@Test void fiveMinutesWithoutAKill() {
		Rates.clock = () -> t;
		SlayerCalc.Tracker tr = new SlayerCalc.Tracker();
		tr.update(quest(100));
		assertTrue(tr.recent(SlayerCalc.IDLE_MS), "a new quest is shown");
		t += 4 * 60_000;
		tr.update(quest(100));
		assertTrue(tr.recent(SlayerCalc.IDLE_MS));
		t += 2 * 60_000;
		tr.update(quest(100));
		assertFalse(tr.recent(SlayerCalc.IDLE_MS), "six minutes without moving: gone");
		tr.update(quest(160));
		assertTrue(tr.recent(SlayerCalc.IDLE_MS), "a kill brings it back");
	}

	@Test void theBossStaysShown() {
		Rates.clock = () -> t;
		SlayerCalc.Tracker tr = new SlayerCalc.Tracker();
		tr.update(quest(100));
		BoardState boss = quest(0);
		boss.slayerNeeded = -1;
		boss.slayerStatus = "Slay the boss!";
		tr.update(boss);
		t += 10 * 60_000;
		assertTrue(tr.recent(SlayerCalc.IDLE_MS));
	}
}
