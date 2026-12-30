package dev.skyglass.map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 24.12.2026: the way you are led, on the maps. */
class MapWayTest {
	@Test
	void itsPointsAreNotCloserThanOneSees() {
		List<Vec3> way = List.of(new Vec3(1, 70, 0), new Vec3(2, 70, 0), new Vec3(3, 70, 0), new Vec3(10, 74, 0), new Vec3(10.5, 74, 0));
		MapWay w = MapWay.of(new Vec3(0, 70, 0), way, new Vec3(12, 74, 0), "Liz", 4);
		assertArrayEquals(new double[] {1, 0, 10, 0, 10.5, 0}, w.at, "the first one, those that are apart, and always the last one");
		assertEquals(new MapData.Mark(MapData.GOAL, "Liz", 12, 74, 0), w.goal);
		assertEquals(3 + Math.sqrt(49 + 16) + 0.5 + 1.5, w.blocks, 1e-9, "as long as it is on foot");
	}

	@Test
	void withoutAWayItIsAsFarAsTheCrowFlies() {
		MapWay w = MapWay.of(new Vec3(0, 70, 0), List.of(), new Vec3(30, 70, 40), "Liz", 4);
		assertEquals(0, w.at.length);
		assertEquals(50, w.blocks, 1e-9);
	}

	/** What is left of a line lies on the map, on the line, and nothing on the map is missing. */
	@Test
	void aLineEndsWhereTheMapEnds() {
		Random r = new Random(24);
		for (boolean round : new boolean[] {true, false}) for (int i = 0; i < 5000; i++) {
			float[] was = new float[4], l = new float[4];
			for (int k = 0; k < 4; k++) was[k] = l[k] = (r.nextFloat() - 0.5f) * 300;
			boolean there = MapWay.cut(l, 55, round);
			int in = 0;
			for (int k = 0; k <= 100; k++) {
				double x = was[0] + (was[2] - was[0]) * k / 100.0, y = was[1] + (was[3] - was[1]) * k / 100.0;
				if ((round ? Math.hypot(x, y) : Math.max(Math.abs(x), Math.abs(y))) > 54.9) continue;
				in++;
				double len = Math.hypot(l[2] - l[0], l[3] - l[1]);
				assertTrue(there && Math.abs(Math.hypot(x - l[0], y - l[1]) + Math.hypot(x - l[2], y - l[3]) - len) < 0.05, "a point on the map is on what is left");
			}
			if (!there) {
				assertEquals(0, in);
				continue;
			}
			for (int k = 0; k < 4; k += 2) {
				assertTrue((round ? Math.hypot(l[k], l[k + 1]) : Math.max(Math.abs(l[k]), Math.abs(l[k + 1]))) < 55.01);
				double cross = (was[2] - was[0]) * (l[k + 1] - was[1]) - (was[3] - was[1]) * (l[k] - was[0]);
				assertEquals(0, cross / Math.hypot(was[2] - was[0], was[3] - was[1]), 0.01, "and on the line");
			}
		}
		assertTrue(MapWay.cut(new float[] {3, 3, 3, 3}, 55, true));
		assertFalse(MapWay.cut(new float[] {90, 3, 90, 3}, 55, false));
	}
}
