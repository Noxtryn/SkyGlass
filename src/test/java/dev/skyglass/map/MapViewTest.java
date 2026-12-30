package dev.skyglass.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** 24.12.2026: what the big map's window shows of an island while one zooms, drags and is brought somewhere - and a block is always whole pixels of the screen. */
class MapViewTest {
	private static final double[][] WINDOWS = {{884, 468}, {608, 288}, {395, 176}, {200, 400}};
	/** How many of the screen's pixels a GUI pixel is. */
	private static final double[] PIXELS = {1, 2, 3, 4};

	/** Half a pixel of the screen, in blocks: so much a view gives way for its blocks to lie on the pixels. */
	private static double half(MapView v, double pixels) {
		return v.per / pixels / 2 + 1e-6;
	}

	private static void onTheIsland(MapView v, MapData d, double w, double h, double pixels, String what) {
		double west = d.west - MapView.SHORE, east = d.east + MapView.SHORE, north = d.north - MapView.SHORE, south = d.south + MapView.SHORE, some = half(v, pixels);
		if (w * v.per < d.east - d.west) assertTrue(v.wx(-w / 2) >= west - some && v.wx(w / 2) <= east + some, what);
		else assertEquals((west + east) / 2, v.x, some, what);
		if (h * v.per < d.south - d.north) assertTrue(v.wz(-h / 2) >= north - some && v.wz(h / 2) <= south + some, what);
		else assertEquals((north + south) / 2, v.z, some, what);
	}

	/** How many of the screen's pixels a block is: a whole number of them, and every pixel lies in one block alone. */
	private static int block(MapView v, double w, double h, double pixels, String what) {
		double block = pixels / v.per;
		assertTrue(Math.abs(block - Math.rint(block)) < 1e-6 && block > 0.99, what + ": a block is " + block + " pixels");
		int n = (int) Math.rint(block);
		for (double first : new double[] {v.wx((0.5 / pixels) - w / 2) * n, v.wz((0.5 / pixels) - h / 2) * n}) {
			double in = first - Math.floor(first);
			assertEquals(0.5, in, 1e-3, what + ": the first pixel looks right into the middle of its part of a block");
		}
		return n;
	}

	/** All of the island is in the window as large as it fits - where that is too small for it, a block is a pixel all the same. */
	@Test
	void fromAfarAllOfTheIslandIsThere() {
		for (Island is : MapDataTest.ISLANDS) for (double[] room : WINDOWS) for (double pixels : PIXELS) {
			MapData d = MapData.of(is, false);
			MapView v = new MapView(d, d.west, d.south);
			v.room(room[0], room[1], pixels);
			assertTrue(v.rests(), "nothing moves when it opens");
			int first = block(v, room[0], room[1], pixels, is.toString());
			for (int i = 0; i < 12; i++) v.zoom(0.6, 100, 50);
			v.step(1);
			int far = block(v, room[0], room[1], pixels, is.toString());
			double fits = Math.min(room[0] * pixels / (d.east - d.west), room[1] * pixels / (d.south - d.north));
			assertEquals(Math.max(1, (int) (fits * 1.15)), first, is + ": it begins with all of it, or nearly");
			assertEquals(Math.max(1, (int) fits), far);
			if (fits >= 1) assertTrue(v.wx(-room[0] / 2) <= d.west + 1 && v.wx(room[0] / 2) >= d.east - 1 && v.wz(-room[1] / 2) <= d.north + 1 && v.wz(room[1] / 2) >= d.south - 1, is + " from end to end");
			onTheIsland(v, d, room[0], room[1], pixels, is.toString());
		}
	}

	/** Where it begins with a part of the island, you are in its middle, or as close to it as the shore allows. */
	@Test
	void itBeginsWhereYouAre() {
		MapData d = MapData.of(Island.CRIMSON, false);
		double x = (d.west + d.east) / 2 + 20, z = (d.north + d.south) / 2 - 30;
		MapView v = new MapView(d, x, z);
		v.room(300, 200, 2); // 600 by 400 blocks of 770 by 652
		assertEquals(x, v.x, 1);
		assertEquals(z, v.z, 1);
		v = new MapView(d, d.west, d.north);
		v.room(300, 200, 2);
		assertEquals(d.west - MapView.SHORE, v.wx(-150), 1);
		assertEquals(d.north - MapView.SHORE, v.wz(-100), 1);
	}

	/** The spot under the mouse stays there while one zooms, all the way - unless that would show what lies beyond the island. */
	@Test
	void whatTheMouseIsOnStaysUnderIt() {
		MapData d = MapData.of(Island.HUB, false);
		for (double pixels : PIXELS) {
			MapView v = new MapView(d, 0, -60);
			v.room(884, 468, pixels);
			for (int i = 0; i < 3; i++) v.zoom(1.6, 20, -30); // so close that no shore is near
			v.step(1);
			for (double by : new double[] {1.3, 1 / 1.3, 1.3}) {
				double x = v.wx(90), z = v.wz(-60);
				v.zoom(by, 90, -60);
				for (int i = 0; i < 100; i++) {
					v.step(0.2);
					assertEquals(90, v.px(x), 1 / pixels, "step " + i);
					assertEquals(-60, v.py(z), 1 / pixels);
				}
				assertTrue(v.rests(), "it comes to rest");
			}
		}
	}

	@Test
	void itNeverLeavesTheIsland() {
		Random r = new Random(24);
		for (Island is : MapDataTest.ISLANDS) for (double[] room : WINDOWS) for (double pixels : new double[] {2, 3}) {
			MapData d = MapData.of(is, false);
			MapView v = new MapView(d, 0, 0);
			v.room(room[0], room[1], pixels);
			for (int i = 0; i < 300; i++) {
				switch (r.nextInt(4)) {
					case 0 -> v.zoom(r.nextBoolean() ? 1.3 : 1 / 1.3, (r.nextDouble() - 0.5) * room[0], (r.nextDouble() - 0.5) * room[1]);
					case 1 -> v.drag((r.nextDouble() - 0.5) * 300, (r.nextDouble() - 0.5) * 300);
					case 2 -> v.to(d.west + r.nextDouble() * (d.east - d.west), d.north + r.nextDouble() * (d.south - d.north), 2);
					default -> v.step(1);
				}
				v.step(0.3);
				if (!v.rests()) continue;
				onTheIsland(v, d, room[0], room[1], pixels, is + " after " + i);
				block(v, room[0], room[1], pixels, is + " after " + i);
			}
			v.step(1);
			onTheIsland(v, d, room[0], room[1], pixels, is.toString());
			block(v, room[0], room[1], pixels, is.toString());
		}
	}

	/** Each turn of the wheel brings it closer, up to where one block is six GUI pixels, and all the way back. */
	@Test
	void theWheel() {
		for (Island is : MapDataTest.ISLANDS) for (double[] room : WINDOWS) for (double pixels : PIXELS) {
			MapView v = new MapView(MapData.of(is, false), 0, 0);
			v.room(room[0], room[1], pixels);
			for (int i = 0; i < 30; i++) v.zoom(1 / 1.3, 0, 0);
			v.step(1);
			int first = block(v, room[0], room[1], pixels, is.toString()), n = first, turns = 0;
			while (true) {
				v.zoom(1.3, 0, 0);
				v.step(1);
				int now = block(v, room[0], room[1], pixels, is + " " + n);
				if (now == n) break;
				assertTrue(now > n && now <= Math.max(n + 1, n * 1.3 + 1), n + " then " + now);
				n = now;
				turns++;
			}
			assertTrue(n >= 6 * pixels && turns < 14, is + ": " + n + " after " + turns);
			for (int i = 0; i < turns; i++) v.zoom(1 / 1.3, 0, 0);
			for (int i = 0; i < 3; i++) v.zoom(1 / 1.3, 0, 0);
			v.step(1);
			assertEquals(first, block(v, room[0], room[1], pixels, is.toString()));
		}
	}

	@Test
	void aWindowOfAnotherSize() {
		MapData d = MapData.of(Island.HUB, false);
		MapView v = new MapView(d, -20, -60);
		v.room(884, 468, 2);
		for (int i = 0; i < 4; i++) v.zoom(0.5, 0, 0);
		v.step(1);
		v.room(500, 300, 2);
		assertTrue(v.rests());
		assertEquals((int) Math.min(1000 / (d.east - d.west), 600 / (d.south - d.north)), block(v, 500, 300, 2, "smaller"), "all of it was there: it still is");
		v.zoom(4, 0, 0);
		v.step(1);
		double per = v.per, x = v.x;
		v.room(884, 468, 2);
		assertEquals(per, v.per, 1e-9, "a part of it was there: the same part, and more around it");
		assertEquals(x, v.x, 60);
	}

	@Test
	void itGlidesAndComesToRest() {
		MapData d = MapData.of(Island.HUB, false);
		MapView v = new MapView(d, 0, 0);
		v.room(884, 468, 2);
		v.to(-20, -60, 3);
		assertFalse(v.rests());
		int steps = 0;
		while (v.step(0.2)) assertTrue(++steps < 80);
		assertEquals(1 / 3.0, v.per, 1e-9);
		assertEquals(-20, v.x, 0.1);
		assertEquals(-60, v.z, 0.1);
		v.to(10, -40, 1);
		assertTrue(v.step(1));
		assertEquals(1 / 3.0, v.per, 1e-9, "one that is closer already stays so");
	}

	/** Land that was seen beyond what is known of the island: the map goes there, too, and begins as large as before. */
	@Test
	void moreLandThanIsKnown() {
		MapData d = MapData.of(Island.HUB, false);
		MapView v = new MapView(d, 0, 0), plain = new MapView(d, 0, 0);
		v.room(884, 468, 2);
		plain.room(884, 468, 2);
		v.land(null);
		assertEquals(plain.ground(null), v.ground(null));
		v.land(new int[] {-330, -5000, 200, 280});
		assertEquals(plain.per, v.per, 1e-9);
		for (int i = 0; i < 3; i++) v.zoom(1.6, 0, 0);
		v.to(-9999, -9999);
		v.step(1);
		assertEquals(-384, v.wx(-442), 1, "up to it");
		assertEquals(d.north - MapView.SHORE - 160, v.wz(-234), 1, "but not endlessly far");
		v.to(9999, 9999);
		v.step(1);
		assertEquals(d.east + MapView.SHORE, v.wx(442), 1);
		assertEquals(320, v.wz(234), 1);
		MapGround.Piece p = v.ground(null);
		assertTrue(p.x() < -384 && p.z() < d.north - 184 && p.z() + p.high() > 320, "and it is painted: " + p);
	}

	/** The picture of the ground holds whatever the window can ever show of an island, and is never larger than it has to be. */
	@Test
	void theGroundReachesAsFarAsTheWindow() {
		Random r = new Random(7);
		for (Island is : MapDataTest.ISLANDS) for (double[] room : WINDOWS) for (double pixels : PIXELS) {
			MapData d = MapData.of(is, false);
			MapView v = new MapView(d, 0, 0);
			v.room(room[0], room[1], pixels);
			MapGround.Piece p = v.ground(null);
			assertTrue(p.wide() <= d.east - d.west + 380 && p.high() <= d.south - d.north + 380, is + ": " + p);
			for (int i = 0; i < 40; i++) {
				v.zoom(r.nextBoolean() ? 1.5 : 0.6, 0, 0);
				v.drag((r.nextDouble() - 0.5) * 900, (r.nextDouble() - 0.5) * 900);
				v.step(1);
				// one block of it is only its edge
				double west = Math.max(v.wx(-room[0] / 2), d.west - 180), east = Math.min(v.wx(room[0] / 2), d.east + 180), north = Math.max(v.wz(-room[1] / 2), d.north - 180), south = Math.min(v.wz(room[1] / 2), d.south + 180);
				assertTrue(p.x() + 1 <= west && p.x() + p.wide() - 1 >= east && p.z() + 1 <= north && p.z() + p.high() - 1 >= south, is + " " + i + ": " + p);
			}
			assertEquals(p, v.ground(null), "and it stays the same while one moves");
		}
	}
}
