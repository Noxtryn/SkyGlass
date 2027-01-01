package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.ai.RouteText.Point;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class ShaftBestTest {
	/** {@code veins} veins 12 blocks apart, {@code each} blocks of each, one block every {@code ms}. */
	private static ShaftBest.Visit visit(int veins, int each, long ms) {
		var v = new ShaftBest.Visit();
		long t = 1000;
		for (int i = 0; i < veins; i++) for (int b = 0; b < each; b++) v.mined(new BlockPos(i * 12 + b % 3, 10 + b / 3 % 3, b / 9), t += ms);
		return v;
	}

	@Test void theVeinsInTheOrderYouMinedThem() {
		var v = visit(7, 10, 500);
		assertEquals(70, v.blocks);
		assertEquals(List.of(0, 12, 24, 36, 48, 60, 72), v.veins().stream().map(BlockPos::getX).toList());
		v.mined(new BlockPos(200, 10, 0), 99_000); // one block on the way is no vein
		v.mined(new BlockPos(1, 11, 1), 99_500); // back at the first: not another one
		assertEquals(7, v.veins().size());
		assertTrue(v.whole());
		assertFalse(visit(3, 30, 500).whole());
		assertFalse(visit(7, 5, 500).whole());
	}

	@Test void aWholeMineshaftBeatsAFewVeinsMinedFast() {
		assertTrue(visit(40, 10, 600).score() > visit(7, 10, 400).score());
		assertTrue(visit(20, 10, 400).score() > visit(20, 10, 600).score());
	}

	@Test void whatYouChangedStaysYours() {
		var points = List.of(new Point(1, 2, 3, "1", -1), new Point(9, 2, 3, "2", -1));
		var good = visit(20, 10, 400);
		var weak = new ShaftBest.Best(1, 60, points.hashCode());
		assertTrue(ShaftBest.better(good, null, null));
		assertTrue(ShaftBest.better(good, weak, points));
		assertFalse(ShaftBest.better(good, new ShaftBest.Best(9999, 900, points.hashCode()), points));
		assertFalse(ShaftBest.better(good, weak, points.subList(0, 1))); // edited
		assertFalse(ShaftBest.better(good, null, points)); // not ours
		assertFalse(ShaftBest.better(visit(3, 30, 400), null, null));
	}

	@Test void aRouteThatDoesNotFitPassesNothingOver() {
		assertTrue(ShaftVeins.fits(new boolean[] {true, true, true, false}));
		assertFalse(ShaftVeins.fits(new boolean[] {true, true, true, true, false}));
	}
}
