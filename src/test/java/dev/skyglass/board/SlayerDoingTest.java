package dev.skyglass.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

	/** 26.12.2026 in a mineshaft, 27.12. in a dungeon: mobs of the same kind filled an old quest, and the slayer card stood there. */
	@Test void onlyWhereTheQuestIsDone() {
		quest(100);
		for (int i = 1; i <= 5; i++) {
			after(10);
			quest(100 + i * 60);
		}
		var here = java.util.EnumSet.of(Island.HUB, Island.PRIVATE, Island.UNKNOWN);
		for (Island is : Island.values()) {
			assertEquals(here.contains(is), tr.doing(is), is.name());
			assertEquals(here.contains(is), tr.doing(is, 60_000), is.name());
		}
	}

	@Test void everySlayerHasItsIslands() {
		var in = new java.util.EnumMap<SlayerCalc.Type, java.util.EnumSet<Island>>(SlayerCalc.Type.class);
		in.put(SlayerCalc.Type.REVENANT, java.util.EnumSet.noneOf(Island.class));
		in.put(SlayerCalc.Type.TARANTULA, java.util.EnumSet.of(Island.SPIDER, Island.CRIMSON));
		in.put(SlayerCalc.Type.SVEN, java.util.EnumSet.of(Island.PARK));
		in.put(SlayerCalc.Type.VOID, java.util.EnumSet.of(Island.END));
		in.put(SlayerCalc.Type.INFERNO, java.util.EnumSet.of(Island.CRIMSON));
		in.put(SlayerCalc.Type.VAMPIRE, java.util.EnumSet.of(Island.RIFT));
		for (SlayerCalc.Type type : SlayerCalc.Type.values()) {
			var here = in.get(type); // a new slayer needs its islands here
			here.addAll(java.util.List.of(Island.HUB, Island.PRIVATE, Island.UNKNOWN)); // you take it in the Hub
			for (Island is : Island.values()) assertEquals(here.contains(is), is.supportsSlayer(type.boss + " IV"), type + ", " + is);
		}
		for (Island is : Island.values()) // a boss SkyGlass does not know yet: nowhere a slayer never was
			if (is.supportsSlayer("Somebody New III")) assertTrue(!is.run() && !is.mining() && !is.farming(), is.name());
	}

	@Test void whatTheMineshaftGaveIsNoSignInTheHub() {
		quest(100);
		for (int i = 1; i <= 5; i++) {
			after(10);
			tr.update(board("Combat XP", 100 + i * 60, 2400), Island.MINESHAFT);
		}
		assertFalse(tr.doing(Island.HUB));
		quest(400); // the same as before: back in the Hub, and nothing was killed there
		assertFalse(tr.doing(Island.HUB));
		for (int i = 1; i <= 3; i++) {
			after(10);
			quest(400 + i * 60);
		}
		assertTrue(tr.doing(Island.HUB), "but three kills there are one");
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
