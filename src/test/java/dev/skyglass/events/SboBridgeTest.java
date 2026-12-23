package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** SkyGlass answers an SBO command in SBO's exact words and maths, from SkyGlass's own numbers (23.12.2026). */
class SboBridgeTest {
	private static SboBridge.Data data() {
		SboBridge.Data d = new SboBridge.Data();
		d.burrows = 5000;
		d.mobs = 1000;
		d.coins = 1_234_567;
		d.playtimeMs = (2 * 3600 + 30 * 60) * 1000L; // 2h 30m
		d.hours = d.playtimeMs / 3_600_000.0; // 2.5
		d.profit = 12_340_000;
		d.mob.put("Minos Inquisitor", 50L);
		d.mob.put("Sphinx", 20L);
		d.mob.put("King Minos", 10L);
		d.mob.put("Manticore", 40L);
		d.mob.put("Minos Champion", 200L);
		d.mob.put("Minotaur", 300L);
		d.mob.put("Cretan Bull", 80L);
		d.mob.put("Harpy", 15L);
		d.mob.put("Minos Hunter", 5L);
		d.drop.put(DianaRewards.CHIMERA, 3L);
		d.drop.put("MINOS_RELIC", 7L);
		d.drop.put("DAEDALUS_STICK", 9L);
		d.drop.put("ANCIENT_CLAW", 12L);
		d.drop.put("ENCHANTED_ANCIENT_CLAW", 4L);
		d.drop.put(DianaRewards.FEATHER, 25L);
		d.dropLs.put(DianaRewards.CHIMERA, 2L);
		d.dropLs.put(DianaRewards.FEATHER, 5L);
		d.mobLs.put("Minos Inquisitor", 40L);
		d.mobLs.put("King Minos", 4L);
		d.sinceDrop.put(DianaRewards.CHIMERA, 17L);
		d.sinceDrop.put(DianaRewards.LOOTING, 8L);
		d.sinceLs.put(DianaRewards.CHIMERA, 9L);
		d.since.put("Minos Inquisitor", 6L);
		d.bestMf.put("SHIMMERING_WOOL", 320L);
		d.killBest.put("Minos Inquisitor", 12_340L);
		d.killAverage.put("Minos Inquisitor", 75_000L);
		return d;
	}

	private static String say(String command, String arg) {
		return SboBridge.answer(command, arg, span -> data());
	}

	@Test void countAndPercentMatchSbo() {
		assertEquals("[SBO] Inquisitor: 50 (5.00%)", say("inq", null));
		assertEquals("[SBO] Chimera: 3 (6.00%) +2 LS", say("!chim", null));
		assertEquals("[SBO] Relics: 7 (3.50%)", say("relic", null));
		assertEquals("[SBO] Sticks: 9 (3.00%)", say("!sticks", null));
	}

	@Test void plainCountsMatchSbo() {
		assertEquals("[SBO] Feathers: 30", say("!feathers", null), "SBO counts these with their loot shares");
		assertEquals("[SBO] Ancient Claws: 12 | Enchanted: 4", say("!claws", null));
		assertEquals("[SBO] Coins: 1,234,567", say("!coins", null));
	}

	@Test void ratesAndProfitMatchSbo() {
		assertEquals("[SBO] Burrows: 5,000 (2000.0/h)", say("!burrows", null));
		assertEquals("[SBO] Mobs: 1000 (400.0/h)", say("!mobs", null));
		assertEquals("[SBO] Profit: 12.3m (Selloffer) 4.9m/h", say("!profit", null));
		assertEquals("[SBO] Playtime: 2h 30m", say("!playtime", null));
	}

	@Test void magicFindAndSinceMatchSbo() {
		assertEquals("[SBO] Wool (320% ✯) Manticore (0% ✯) Stinger (0% ✯) Chim (0% ✯) Relic (0% ✯) Food (0% ✯) Stick (0% ✯)", say("!mf", null));
		assertEquals("[SBO] Inqs since chim: 17", say("!since", "chim"));
		assertEquals("[SBO] Mobs since inq: 6", say("!since", "inq"));
		assertEquals("[SBO] Sphinx since looting 7: 8", say("!since", "looting"));
		assertEquals("[SBO] Inqs since lootshare chim: 9", say("!since", "chimls"));
		assertEquals("[SBO] Mantis since lootshare core: 0", say("!since", "lscore"));
	}

	@Test void lootSharesMatchSbo() {
		assertEquals("[SBO] Inquisitor LS: 40", say("!inqsls", null));
		assertEquals("[SBO] King LS: 4", say("!kingls", null));
		assertEquals("[SBO] Sphinx LS: 0", say("!sphinxls", null));
		assertEquals("[SBO] Chimera LS: 2 (5.00%)", say("!chimls", null));
	}

	@Test void personalBestsMatchSbo() {
		assertEquals("[SBO] Personal bests: Minos Inquisitor: 12.3s (avg 1m) · Manticore: 0.0s (avg -) · King Minos: 0.0s (avg -) · Sphinx: 0.0s (avg -)", say("!pb", null));
	}

	@Test void theStatsLineLeavesOutWhatIsZero() {
		assertEquals("Pt:2h 30m-Pr:12.3m/4.9m/h-B:5.0k/2000.00-M:1000/400.00-I:50/5.00%-LSI:40-S:20/2.00%-K:10/1.00%-M:40/4.00%-C3/6.00%-LS: 2/(5.00%)-S9/3.00%-R7/3.50%-", say("!stats", null));
		assertEquals("Pt:0s-Pr:0/0/h-B:0/0.00-M:0/0.00-", SboBridge.stats(new SboBridge.Data()));
		assertTrue(SboBridge.forOnePlayer("stats") && SboBridge.forOnePlayer("!totalstats") && SboBridge.forOnePlayer("sessionstat"));
		assertFalse(SboBridge.forOnePlayer("chim"));
	}

	@Test void aStatsLineInWords() {
		assertEquals("2h 30m  ·  12.3m profit (4.9m/h)  ·  5.0k burrows (2000.00/h)  ·  1000 mobs  ·  50 Inq  ·  40 Inq LS  ·  20 Sphinx  ·  10 King  ·  40 Manti  ·  3 Chim  ·  2 Chim LS  ·  9 Stick  ·  7 Relic",
				SboBridge.readStats(say("!stats", null)));
		assertEquals("5h 0m  ·  40.0m profit (8.0m/h)  ·  999 burrows (199.80/h)  ·  700 mobs  ·  2 Manti  ·  1 Core",
				SboBridge.readStats("Pt:5h 0m-Pr:40.0m/8.0m/h-B:999/199.80-M:700/140.00-M:2/0.29%-C0/0.00%-C1/50.00%-"));
		assertNull(SboBridge.readStats("Pt: hello"));
		assertNull(SboBridge.readStats("[SBO] Chimera: 3 (6.00%) +0 LS"));
	}

	@Test void eachAnswerAsksForItsOwnNumbers() {
		SboBridge.Span[] asked = new SboBridge.Span[1];
		java.util.function.Function<SboBridge.Span, SboBridge.Data> numbers = span -> {
			asked[0] = span;
			return data();
		};
		SboBridge.answer("chim", null, numbers);
		assertEquals(SboBridge.Span.EVENT, asked[0], "SBO counts the event");
		SboBridge.answer("totalstats", null, numbers);
		assertEquals(SboBridge.Span.TOTAL, asked[0]);
		SboBridge.answer("sessionstats", null, numbers);
		assertEquals(SboBridge.Span.SESSION, asked[0]);
		asked[0] = null;
		assertNull(SboBridge.answer("hello", null, numbers));
		assertNull(asked[0], "nothing is counted for a word that is no command");
	}

	@Test void formatsMatchSbo() {
		assertEquals("0.00", SboBridge.pct(0, 0));
		assertEquals("5.00", SboBridge.pct(1, 20));
		assertEquals("X: 1 (0.001%)", SboBridge.fmt("X", 1, 100_000)); // widens so a real count never reads 0.00
		assertEquals("12.3m", SboBridge.num(12_340_000));
		assertEquals("1.2k", SboBridge.num(1234));
		assertEquals("999", SboBridge.num(999));
		assertEquals("1,234,567", SboBridge.commas(1_234_567));
		assertEquals("0s", SboBridge.time(0));
		assertEquals("45s", SboBridge.time(45_000));
		assertEquals("5m", SboBridge.time(5 * 60_000 + 3000));
		assertEquals("2h 0m", SboBridge.time(2 * 3_600_000L));
		assertEquals("1d 0h 5m", SboBridge.time((24 * 60 + 5) * 60_000L));
		assertEquals("1d 2h 3m", SboBridge.time((26 * 3600 + 3 * 60) * 1000L));
		assertEquals("12.3s", SboBridge.killTime(12_340));
		assertEquals("1m", SboBridge.killTime(75_000));
		assertEquals("2000.0", SboBridge.perHour(5000, 2.5));
	}

	@Test void whatIsNoCommandStaysUnanswered() {
		assertNull(say("!hello", null));
		assertNull(say("!warp", null));
		assertNull(say("!since", null));
		assertNull(say("!since", "yesterday"));
		assertNull(say("!chim", "please"), "SBO leaves a command with more words alone");
	}
}
