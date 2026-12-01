package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class DianaPickTest {
	private static DianaPick.Spot spot(long key, double x, double y, double z, boolean closing, boolean start) {
		DianaPick.Spot s = new DianaPick.Spot();
		s.key = key; s.x = x; s.y = y; s.z = z; s.closing = closing; s.start = start;
		return s;
	}

	@Test void allTargetsRemainEvenBeyondRenderDistance() {
		List<DianaPick.Spot> spots = new ArrayList<>();
		for (int i = 12; i >= 1; i--) spots.add(spot(i, i * 70, 70, 0, false, false));
		DianaPick.nearestFirst(spots, 0, 70, 0);
		assertEquals(12, spots.size());
		assertEquals(1L, spots.get(0).key);
		assertEquals(840.0, spots.get(11).dist, 0.001);
	}

	@Test void nearestWinsRegardlessOfChainType() {
		var close = spot(1, 12, 70, 0, true, false);
		var start = spot(2, 5, 70, 0, false, true);
		var other = spot(3, 10, 70, 0, false, false);
		var spots = new ArrayList<>(List.of(close, other, start));
		DianaPick.nearestFirst(spots, 0, 70, 0);
		assertEquals(List.of(start, other, close), spots);
	}

	@Test void pathChangesAsPlayerMovesAndUsesVerticalDistance() {
		var a = spot(1, 2, 100, 0, false, false);
		var b = spot(2, 10, 70, 0, false, false);
		var spots = new ArrayList<>(List.of(a, b));
		DianaPick.nearestFirst(spots, 0, 70, 0);
		assertEquals(b, spots.get(0));
		DianaPick.nearestFirst(spots, 0, 100, 0);
		assertEquals(a, spots.get(0));
	}

	@Test void tiesAreDeterministicAndEmptyListIsSafe() {
		var a = spot(1, 10, 70, 0, false, false);
		var b = spot(2, -10, 70, 0, false, false);
		var spots = new ArrayList<>(List.of(b, a));
		DianaPick.nearestFirst(spots, 0, 70, 0);
		assertEquals(a, spots.get(0));
		spots.clear();
		DianaPick.nearestFirst(spots, 0, 70, 0);
		assertEquals(0, spots.size());
	}

	@Test void fourOpenChainsHideStartsAndKeepNearestContinuation() {
		var start = spot(1, 1, 70, 0, false, true);
		var continuation = spot(2, 100, 70, 0, false, false);
		var close = spot(3, 10, 70, 0, true, true);
		var spots = new ArrayList<>(List.of(start, continuation, close));
		DianaPick.select(spots, 0, 70, 0, 4, 4, 5);
		assertEquals(List.of(close, continuation), spots);
	}

	@Test void startReturnsWhenChainCloses() {
		var start = spot(1, 1, 70, 0, false, true);
		var other = spot(2, 20, 70, 0, false, false);
		var spots = new ArrayList<>(List.of(other, start));
		DianaPick.select(spots, 0, 70, 0, 3, 4, 5);
		assertEquals(List.of(start, other), spots);
	}

	@Test void maximumFiveEvenWithOldConfigAndLongRange() {
		var spots = new ArrayList<DianaPick.Spot>();
		for (int i = 12; i >= 1; i--) spots.add(spot(i, i * 70, 70, 0, false, false));
		DianaPick.select(spots, 0, 70, 0, 0, 8, 10);
		assertEquals(5, spots.size());
		assertEquals(350.0, spots.get(4).dist, 0.001);
		assertEquals(4, DianaPick.chainLimit(8));
		assertEquals(1, DianaPick.markerLimit(-1));
	}

	@Test void noNewStartFallbackWhenFullAndNoContinuationKnown() {
		var spots = new ArrayList<>(List.of(spot(1, 1, 70, 0, false, true)));
		DianaPick.select(spots, 0, 70, 0, 4, 4, 5);
		assertEquals(0, spots.size());
	}
}
