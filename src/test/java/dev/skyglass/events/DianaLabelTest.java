package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What stands at a marked burrow (23.12.2026, asked for: more precise). Pure text. */
class DianaLabelTest {
	private static DianaPick.Spot spot(int kind, boolean closing, boolean start, boolean sure, int step, int of, double dist) {
		DianaPick.Spot s = new DianaPick.Spot();
		s.kind = kind;
		s.closing = closing;
		s.start = start;
		s.sure = sure;
		s.step = step;
		s.of = of;
		s.dist = dist;
		return s;
	}

	@Test void whatEachKindIsCalled() {
		assertEquals("Close", DianaLabel.what(spot(2, true, false, true, 0, 0, 0)));
		assertEquals("Mob", DianaLabel.what(spot(2, false, false, true, 0, 0, 0)));
		assertEquals("Treasure", DianaLabel.what(spot(3, false, false, true, 0, 0, 0)));
		assertEquals("Start", DianaLabel.what(spot(0, false, true, false, 0, 0, 0)));
		assertEquals("Burrow", DianaLabel.what(spot(0, false, false, false, 0, 0, 0)));
	}

	@Test void distanceIsTenthsUpClose() {
		assertEquals("3.2m", DianaLabel.far(3.24));
		assertEquals("9.9m", DianaLabel.far(9.94));
		assertEquals("12m", DianaLabel.far(12.4));
	}

	@Test void aSureNextBurrowWithStepHeightAndWarp() {
		DianaPick.Spot s = spot(2, false, false, true, 3, 8, 12.4);
		assertEquals("Next: Mob 3/8  12m ↑5  ·  warp Castle [Z]",
				DianaLabel.text(s, true, true, 5, "warp Castle [Z]"));
	}

	@Test void anUncertainBurrowSaysSoAndCountsTheSpots() {
		DianaPick.Spot s = spot(0, false, false, false, 0, 0, 4.2);
		s.more = List.of(new Vec3(1, 70, 1), new Vec3(2, 70, 2));
		assertEquals("Burrow?  4.2m  ·  1 of 3 spots",
				DianaLabel.text(s, false, false, 0, null));
	}

	@Test void anUnloadedBlockAlsoGetsTheQuestionMarkAndDownArrow() {
		DianaPick.Spot s = spot(3, false, false, true, 2, 4, 30);
		assertEquals("Treasure? 2/4  30m ↓7", DianaLabel.text(s, false, false, -7, null));
	}
}
