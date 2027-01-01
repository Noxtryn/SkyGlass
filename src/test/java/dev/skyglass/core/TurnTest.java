package dev.skyglass.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.core.Turn.Call;
import dev.skyglass.core.Turn.Rank;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** SkyGlass 7: one title at a time. */
class TurnTest {
	/** The one place there is, as the titles have it. */
	private String stage = "";
	private final Turn turn = new Turn();

	private Call call(String title, Rank rank, long life) {
		return new Call(title, "", 0xFFFFFF, rank, life, () -> stage = title, () -> stage = "");
	}

	private String at(long now) {
		Call c = turn.current(now);
		return c == null ? "" : c.title;
	}

	@Test void theMostImportantOneWinsAndNothingIsCutBeforeItCouldBeRead() {
		turn.ask(call("DONE", Rank.NEWS, 2200), 1000);
		turn.ask(call("BOSS", Rank.ACT, 3200), 1300);
		assertEquals("BOSS", at(1300));
		turn.ask(call("READY", Rank.NEWS, 2200), 1400);
		turn.ask(call("PEST", Rank.EVENT, 2200), 1500);
		assertEquals("BOSS", at(4400));
		assertEquals("PEST", at(4501), "events before news");
		assertEquals("", at(9000), "old news is not told any more");
	}

	@Test void whatWasCutOffTooSoonComesBack() {
		turn.ask(call("DONE", Rank.NEWS, 2200), 1000);
		turn.ask(call("PEST", Rank.EVENT, 1000), 1200);
		assertEquals("PEST", at(1200));
		assertEquals("DONE", at(2300));
	}

	@Test void oneOfTheSameRankWaitsUntilTheFirstWasRead() {
		turn.ask(call("A", Rank.EVENT, 2200), 1000);
		turn.ask(call("B", Rank.EVENT, 2200), 1100);
		assertEquals("A", at(1500));
		assertEquals("B", at(1000 + Turn.READ));
		Call now = call("PUFF", Rank.EVENT, 2200);
		now.now = true;
		turn.ask(now, 1950);
		assertEquals("PUFF", at(1950), "\"attack now\" does not wait");
	}

	@Test void neverTwoOnTheStage() {
		java.util.Random r = new java.util.Random(7);
		long t = 1000;
		for (int i = 0; i < 20_000; i++) {
			t += r.nextInt(400);
			if (r.nextInt(3) == 0) {
				Call c = call("T" + r.nextInt(12), Rank.values()[r.nextInt(3)], 500 + r.nextInt(3000));
				c.now = r.nextInt(5) == 0;
				turn.ask(c, t);
			}
			if (r.nextInt(40) == 0) turn.pause(r.nextBoolean(), t);
			String cur = at(t);
			assertTrue(cur.isEmpty() || stage.equals(cur), "what stands is what is shown: " + cur + ", " + stage);
			assertTrue(turn.waiting() <= 8);
		}
	}

	@Test void anImportantTitleIsNeverLostWhileAWarningStands() {
		turn.pause(true, 1000);
		turn.ask(call("BOSS", Rank.ACT, 3200), 1100);
		assertEquals("", at(30_000));
		turn.pause(false, 40_000);
		assertEquals("BOSS", at(40_000));
	}

	@Test void severalLevelsEachHaveTheirTurn() {
		for (int i = 0; i < 4; i++) {
			Call c = call("LEVEL " + i, Rank.NEWS, 2200);
			c.patient = true;
			turn.ask(c, 1000);
		}
		List<String> seen = new ArrayList<>();
		for (long t = 1000; t < 12_000; t += 50) if (!at(t).isEmpty() && !seen.contains(at(t))) seen.add(at(t));
		assertEquals(4, seen.size());
	}

	@Test void aLineOfAWaitingTitleIsKeptUpToDate() {
		turn.ask(call("BOSS", Rank.ACT, 3200), 1000);
		turn.ask(call("SECOND", Rank.EVENT, 2200), 1000);
		assertTrue(turn.sub("SECOND", "4m", 1100));
		assertFalse(turn.sub("THIRD", "4m", 1100));
		assertEquals("4m", turn.current(4300).sub);
	}

	@Test void aloneWhileAMineshaftNamesItself() {
		turn.ask(call("READY", Rank.EVENT, 2200), 1000);
		turn.only(c -> c.title.equals("ONYX 2"), 9000, 1100);
		assertEquals("", at(1100), "what stood is gone");
		turn.ask(call("DONE", Rank.ACT, 2200), 1200);
		Call pet = call("PET", Rank.NEWS, 2200);
		pet.patient = true;
		turn.ask(pet, 1300);
		turn.ask(call("ONYX 2", Rank.ACT, 4200), 2000);
		assertEquals("ONYX 2", at(2000));
		assertEquals("", at(8000), "nothing else until it is over");
		assertEquals("PET", at(9000), "a show of luck waited, the rest is gone");
	}
}
