package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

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
		d.since.put("inqsSinceChim", 17L);
		d.since.put("mobsSinceInq", 6L);
		d.bestMf.put("SHIMMERING_WOOL", 320L);
		return d;
	}

	@Test void countAndPercentMatchSbo() {
		SboBridge.Data d = data();
		assertEquals("Inquisitor: 50 (5.00%)", SboBridge.answer("!inq", null, d));
		assertEquals("Chimera: 3 (6.00%) +0 LS", SboBridge.answer("!chim", null, d));
		assertEquals("Relics: 7 (3.50%)", SboBridge.answer("!relic", null, d));
		assertEquals("Sticks: 9 (3.00%)", SboBridge.answer("!sticks", null, d));
	}

	@Test void plainCountsAndClaws() {
		SboBridge.Data d = data();
		assertEquals("Feathers: 25", SboBridge.answer("!feathers", null, d));
		assertEquals("Ancient Claws: 12 | Enchanted: 4", SboBridge.answer("!claws", null, d));
		assertEquals("Coins: 1,234,567", SboBridge.answer("!coins", null, d));
	}

	@Test void burrowsMobsProfitPlaytime() {
		SboBridge.Data d = data();
		assertEquals("Burrows: 5,000 (2000.0/h)", SboBridge.answer("!burrows", null, d));
		assertEquals("Mobs: 1000 (400.0/h)", SboBridge.answer("!mobs", null, d));
		assertEquals("Profit: 12.3m (Market) 4.9m/h", SboBridge.answer("!profit", null, d));
		assertEquals("Playtime: 2h 30m", SboBridge.answer("!playtime", null, d));
	}

	@Test void magicFindAndSince() {
		SboBridge.Data d = data();
		assertEquals("Wool (320% ✯) Manticore (0% ✯) Stinger (0% ✯) Chim (0% ✯) Relic (0% ✯) Food (0% ✯) Stick (0% ✯)",
				SboBridge.answer("!mf", null, d));
		assertEquals("Inqs since chim: 17", SboBridge.answer("!since", "chim", d));
		assertEquals("Mobs since inq: 6", SboBridge.answer("!since", "inq", d));
	}

	@Test void formatHelpersMatchSbo() {
		assertEquals("0.00", SboBridge.pct(0, 0));
		assertEquals("5.00", SboBridge.pct(1, 20));
		assertEquals("X: 1 (0.001%)", SboBridge.fmt("X", 1, 100_000)); // widens so a real count never reads 0.00
		assertEquals("12.3m", SboBridge.num(12_340_000));
		assertEquals("1.2k", SboBridge.num(1234));
		assertEquals("999", SboBridge.num(999));
		assertEquals("1,234,567", SboBridge.commas(1_234_567));
		assertEquals("0s", SboBridge.time(0));
		assertEquals("45s", SboBridge.time(45_000));
		assertEquals("1d 2h 3m", SboBridge.time((26 * 3600 + 3 * 60) * 1000L));
		assertEquals("2000.0", SboBridge.perHour(5000, 2.5));
	}

	@Test void unknownAndLootshareCommandsStaySilent() {
		SboBridge.Data d = data();
		assertNull(SboBridge.answer("!chimls", null, d)); // lootshare: not tracked
		assertNull(SboBridge.answer("!pb", null, d)); // kill-time bests: not tracked
		assertNull(SboBridge.answer("!hello", null, d));
		assertNull(SboBridge.since("chimls", d));
	}
}
