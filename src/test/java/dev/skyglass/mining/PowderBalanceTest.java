package dev.skyglass.mining;

import dev.skyglass.board.BoardState.Stat;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PowderBalanceTest {
	@Test void comparesAGroupOfChestsAfterTheBalanceSettles() {
		var audit = new PowderBalance();
		audit.sample(Stat.GEMSTONE, new PowderBalance.Reading(10_000, true), 100);
		audit.open(200);
		audit.close(Map.of(Stat.GEMSTONE, 320L), 300);
		audit.sample(Stat.GEMSTONE, new PowderBalance.Reading(10_320, true), 420);
		audit.open(500);
		audit.close(Map.of(Stat.GEMSTONE, 640L), 600);
		audit.sample(Stat.GEMSTONE, new PowderBalance.Reading(10_960, true), 850);
		audit.update(1500);
		assertTrue(audit.pending());
		audit.update(1700);
		assertEquals(new PowderBalance.Comparison(960, 960), audit.result().get(Stat.GEMSTONE));
	}

	@Test void keepsAnUnexpectedDepositSeparateFromChestCredits() {
		var audit = new PowderBalance();
		audit.sample(Stat.GEMSTONE, new PowderBalance.Reading(1000, true), 100);
		audit.open(200);
		audit.close(Map.of(Stat.GEMSTONE, 320L), 300);
		audit.sample(Stat.GEMSTONE, new PowderBalance.Reading(1400, true), 450);
		audit.update(1300);
		assertEquals(new PowderBalance.Comparison(320, 400), audit.result().get(Stat.GEMSTONE));
		assertFalse(audit.result().get(Stat.GEMSTONE).matches());
	}

	@Test void rejectsRoundedAmountsAndSourceChanges() {
		assertEquals(100_291L, PowderBalance.parseExact("§d100,291"));
		assertNull(PowderBalance.parseExact("100.3k"));
		var audit = new PowderBalance();
		audit.sample(Stat.GEMSTONE, new PowderBalance.Reading(1000, true), 100);
		audit.open(200);
		audit.close(Map.of(Stat.GEMSTONE, 320L), 300);
		audit.sample(Stat.GEMSTONE, new PowderBalance.Reading(1320, false), 3600);
		audit.update(3800);
		assertTrue(audit.result().isEmpty());
		assertFalse(audit.pending());
	}
}
