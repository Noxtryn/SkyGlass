package dev.skyglass.seal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.events.SbEvents;
import dev.skyglass.events.SbTime;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The lines Hypixel writes about the beach balls, what a game is worth, and when the Year of the Seal is. */
class BeachTextTest {
	@BeforeAll
	static void game() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	@Test
	void theStart() {
		assertEquals(1, BeachText.start("BOUNCE BONANZA! Keep the Bouncy Beach Ball in the air for as long as you can by bouncing it on your head!"));
		assertEquals(2, BeachText.start("BOUNCE BONANZA EX! Keep the Giant Bouncy Beach Ball in the air for 60 seconds by bouncing it on your and other players heads!"));
		assertEquals(0, BeachText.start("[MVP+] Somebody: BOUNCE BONANZA! Keep the Bouncy Beach Ball in the air for as long as you can!"));
	}

	@Test
	void theEnd() {
		assertEquals(new BeachText.End(false, 0, 1, -1), BeachText.end("AW MAN! You kept the Bouncy Beach Ball in the air for 0 bounces and earned 1 Fishy Treat!"));
		assertEquals(new BeachText.End(false, 12, 8, -1), BeachText.end("GOOD! You kept the Bouncy Beach Ball in the air for 12 bounces and earned 8 Fishy Treats!"));
		assertEquals(new BeachText.End(false, 1131, 20, -1), BeachText.end("INSANE! You kept the Bouncy Beach Ball in the air for 1,131 bounces and earned 20 Fishy Treats!"));
		assertEquals(new BeachText.End(false, 7, 5, -1), BeachText.end("Oops! Your Bouncy Beach Ball hit the wall after 7 bounces, still earning you 5 Fishy Treats!"));
		assertEquals(new BeachText.End(false, 1, 1, -1), BeachText.end("Oops! Your Bouncy Beach Ball hit the ceiling after 1 bounce, still earning you 1 Fishy Treat!"));
		assertEquals(new BeachText.End(true, 44, 9, 3),
				BeachText.end("DECENT! The Giant Bouncy Beach Ball was kept in the air for 44 bounces and 3 unique players have participated, rewarding you with 9 extra Fishy Treats!"));
		assertNull(BeachText.end("BOUNCE BONANZA! Keep the Bouncy Beach Ball in the air for as long as you can by bouncing it on your head!"));
		assertNull(BeachText.end("BOUNCE BONANZA EX! Keep the Giant Bouncy Beach Ball in the air for 60 seconds by bouncing it on your and other players heads!"));
		assertNull(BeachText.end("Somebody: GOOD! You kept the Bouncy Beach Ball in the air for 12 bounces and earned 8 Fishy Treats!"));
		assertNull(BeachText.end("GOOD CATCH! You caught a Bouncy Beach Ball!"));
	}

	@Test
	void theCatchAndTheActionBar() {
		assertEquals(1, BeachText.caught("⛃ GOOD CATCH! You caught a Bouncy Beach Ball!"));
		assertEquals(1, BeachText.caught("GOOD JUNK CATCH! You found a Bouncy Beach Ball!"));
		assertEquals(2, BeachText.caught("⛃ GREAT CATCH! You caught a Giant Bouncy Beach Ball!"));
		assertEquals(0, BeachText.caught("⛃ GOOD CATCH! You caught 8,000 Coins!"));
		assertEquals(0, BeachText.caught("Somebody: GOOD CATCH! You caught a Bouncy Beach Ball!"));
		assertEquals(131, BeachText.bounces("4,000/4,000❤     Bounces: 131     2,000/2,000✎ Mana"));
		assertEquals(-1, BeachText.bounces("4,000/4,000❤     2,000/2,000✎ Mana"));
	}

	@Test
	void whatTheBouncesBring() {
		int[][] known = {{0, 1}, {1, 1}, {2, 2}, {3, 3}, {4, 4}, {5, 4}, {6, 5}, {26, 15}, {27, 15}, {28, 16}, {30, 16}, {31, 17}, {39, 19}, {40, 20}, {187, 20}};
		for (int[] k : known) assertEquals(k[1], BeachText.treats(k[0]), k[0] + " bounces");
		for (int n = 0; n < 40; n++) {
			int more = BeachText.toNext(n);
			assertTrue(more > 0 && BeachText.treats(n + more) > BeachText.treats(n) && BeachText.treats(n + more - 1) == BeachText.treats(n), n + " bounces");
		}
		assertEquals(0, BeachText.toNext(40));
	}

	@Test
	void whatACrowdBrings() {
		int[][] known = {{0, 5}, {1, 5}, {2, 9}, {4, 9}, {5, 12}, {7, 12}, {8, 15}, {14, 15}};
		for (int[] k : known) assertEquals(k[1], BeachText.crowdTreats(k[0]), k[0] + " players");
		assertEquals(2, BeachText.nextCrowd(1));
		assertEquals(5, BeachText.nextCrowd(2));
		assertEquals(0, BeachText.nextCrowd(8));
	}

	/** Year 402 was one, 534 is the next that is known: every twelfth. */
	@Test
	void theYear() {
		for (int year : new int[] {402, 534, 546}) {
			long start = SbTime.EPOCH_MS + (year - 1) * SbTime.YEAR_MS;
			SbEvents.Slot s = SbEvents.YEAR_OF_THE_SEAL.rule().next(start + 5, 1).get(0);
			assertEquals(start, s.start());
			assertEquals(start + SbTime.YEAR_MS, s.end());
			assertTrue(s.running(start + SbTime.YEAR_MS - 1));
			assertEquals(year, SealYear.year(start + 5));
			assertFalse(SbEvents.YEAR_OF_THE_SEAL.rule().next(s.end() + 5, 1).get(0).running(s.end() + 5));
		}
	}

	@Test
	void theTimeThatIsLeft() {
		assertEquals("4d 3h", BeachView.time(99 * 3_600_000L + 5));
		assertEquals("3h 20m", BeachView.time(200 * 60_000L));
		assertEquals("12m", BeachView.time(12 * 60_000L + 30_000));
		assertEquals("1m", BeachView.time(5));
	}
}
