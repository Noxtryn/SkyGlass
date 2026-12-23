package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class DianaPickTest {
	private static DianaPick.Spot spot(long key, double x, double y, double z, boolean closing, boolean start) {
		DianaPick.Spot s = new DianaPick.Spot();
		s.key = key; s.x = x; s.y = y; s.z = z; s.closing = closing; s.start = start;
		return s;
	}

	@Test void aSeenBurrowTakesItsGuessPlace() {
		var guess = new net.minecraft.world.phys.Vec3(10.5, 71, 10.5);
		assertTrue(DianaPick.guessed(new net.minecraft.world.phys.Vec3(12.5, 71, 11.5), guess, List.of())); // the spade a block or two off
		assertFalse(DianaPick.guessed(new net.minecraft.world.phys.Vec3(16.5, 71, 10.5), guess, List.of())); // another chain's burrow
		var line = List.of(new net.minecraft.world.phys.Vec3(30.5, 72, 10.5), new net.minecraft.world.phys.Vec3(50.5, 73, 10.5));
		assertTrue(DianaPick.guessed(new net.minecraft.world.phys.Vec3(50.5, 73, 10.5), guess, line)); // the arrow pointed past the first block
		assertFalse(DianaPick.guessed(new net.minecraft.world.phys.Vec3(52.5, 73, 10.5), guess, line));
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

	@Test void fourOpenChainsOrderStartsLastButKeepThem() {
		var start = spot(1, 1, 70, 0, false, true);
		var continuation = spot(2, 100, 70, 0, false, false);
		var close = spot(3, 10, 70, 0, true, true);
		var spots = new ArrayList<>(List.of(start, continuation, close));
		DianaPick.select(spots, 0, 70, 0, 4, 4, 5);
		// 23.12.2026: a waiting start is no longer removed, only ordered behind the chains that are going on
		assertEquals(List.of(close, continuation, start), spots);
	}

	@Test void startReturnsWhenChainCloses() {
		var start = spot(1, 1, 70, 0, false, true);
		var other = spot(2, 20, 70, 0, false, false);
		var spots = new ArrayList<>(List.of(other, start));
		DianaPick.select(spots, 0, 70, 0, 3, 4, 5);
		assertEquals(List.of(start, other), spots);
	}

	@Test void atMostTenMarkersAndEightChainsWhateverTheConfigSays() {
		var spots = new ArrayList<DianaPick.Spot>();
		for (int i = 14; i >= 1; i--) spots.add(spot(i, i * 70, 70, 0, false, false));
		DianaPick.select(spots, 0, 70, 0, 0, 8, 99);
		assertEquals(10, spots.size());
		assertEquals(700.0, spots.get(9).dist, 0.001);
		spots = new ArrayList<>();
		for (int i = 14; i >= 1; i--) spots.add(spot(i, i * 70, 70, 0, false, false));
		DianaPick.select(spots, 0, 70, 0, 0, 8, 5);
		assertEquals(5, spots.size());
		assertEquals(8, DianaPick.chainLimit(8));
		assertEquals(8, DianaPick.chainLimit(40));
		assertEquals(1, DianaPick.markerLimit(-1));
		// seven chains open with eight allowed: a start is still led to; with eight open it waits
		var start = spot(1, 1, 70, 0, false, true);
		var s2 = new ArrayList<>(List.of(start));
		DianaPick.select(s2, 0, 70, 0, 7, 8, 10);
		assertEquals(1, s2.size());
		DianaPick.select(s2, 0, 70, 0, 8, 8, 10);
		assertEquals(1, s2.size()); // 23.12.2026: it still shows, only quieter and last
	}

	@Test void anUnwantedKindIsLeftLyingAndAStartTakesItsPlace() {
		var mob = spot(1, 5, 70, 0, false, false);
		mob.kind = 2;
		var opened = spot(2, 8, 70, 0, true, false);
		opened.kind = 2;
		var treasure = spot(3, 50, 70, 0, false, false);
		treasure.kind = 3;
		var start = spot(4, 20, 70, 0, false, true);
		var spots = new ArrayList<>(List.of(mob, opened, treasure, start));
		DianaPick.select(spots, 0, 70, 0, 4, 4, 5, 1); // four chains open, one of them waits at the mob burrow that is left lying
		assertEquals(List.of(opened, start, treasure), spots);
		spots = new ArrayList<>(List.of(mob, treasure, start));
		DianaPick.select(spots, 0, 70, 0, 1, 4, 5, 2);
		assertEquals(List.of(mob, start), spots);
		spots = new ArrayList<>(List.of(mob, treasure));
		DianaPick.select(spots, 0, 70, 0, 1, 4, 5, 0);
		assertEquals(2, spots.size());
	}

	@Test void aLoneStartStaysWhenFullSoTheScreenIsNotEmpty() {
		var spots = new ArrayList<>(List.of(spot(1, 1, 70, 0, false, true)));
		DianaPick.select(spots, 0, 70, 0, 4, 4, 5);
		// 23.12.2026: with every chain's next burrow unknown, the start must stay or nothing is shown at all
		assertEquals(1, spots.size());
	}
}
