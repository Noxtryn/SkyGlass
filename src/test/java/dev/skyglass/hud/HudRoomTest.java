package dev.skyglass.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.hud.HudLayout.Box;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 27.12.2026: the cards at the sides and beside the hotbar make room for each other. */
class HudRoomTest {
	private static final float SW = 960, SH = 600;
	private final int effects = GlassConfig.get().effects;

	@BeforeEach void clean() {
		GlassConfig.get().effects = 0;
		HudRoom.clear();
	}

	@AfterEach void back() {
		GlassConfig.get().effects = effects;
		HudRoom.clear();
	}

	private static Box put(String id, float x, float y, float w, float h, long now) {
		float[] by = HudRoom.move(id, new Box(x, y, w, h), SW, SH, now);
		return by == null ? new Box(x, y, w, h) : new Box(x + by[0], y + by[1], w, h);
	}

	private static boolean cover(Box a, Box b) {
		return a.x() + 1 < b.x() + b.w() && b.x() + 1 < a.x() + a.w() && a.y() + 1 < b.y() + b.h() && b.y() + 1 < a.y() + a.h();
	}

	/** The vitality moved by hand, the charges and the fuel still at their own places: what he saw. */
	@Test void besideTheHotbarTheyStandOnEachOther() {
		Box v = put("vitality", 578, 578, 74, 14, 1000), c = put("charges", 577, 569, 74, 14, 1000), f = put("fuel", 577, 553, 74, 14, 1000);
		assertEquals(578, v.y());
		assertEquals(562, c.y());
		assertEquals(546, f.y());
	}

	@Test void itGoesBackWhenThereIsRoom() {
		put("vitality", 578, 578, 74, 14, 1000);
		assertEquals(562, put("charges", 577, 569, 74, 14, 1010).y());
		assertEquals(569, put("charges", 577, 569, 74, 14, 2000).y());
	}

	@Test void besideAnotherWhenNeitherAboveNorBelowIsRoom() {
		put("board", 814, 100, 140, 420, 1000);
		Box fish = put("fishing", 774, 354, 176, 200, 1010);
		assertTrue(fish.x() + fish.w() <= 814, "left of the board: " + fish);
		assertEquals(354, fish.y());
	}

	@Test void theBoardAndTheBarsStay() {
		put("fishing", 774, 200, 176, 200, 1000);
		assertEquals(new Box(814, 200, 140, 266), put("board", 814, 200, 140, 266, 1010));
		assertEquals(400, put("bite", 774, 400, 60, 40, 1010).y(), "the crosshair's stay out of it");
	}

	@Test void theTopIsTakenGround() {
		HudRoom.taken("nav", new Box(400, 10, 160, 24), 1000);
		assertFalse(cover(new Box(400, 10, 160, 24), put("commissions", 380, 20, 150, 90, 1010)));
	}

	/** Any places at all: nobody covers another, nobody leaves the screen, and all of it comes to rest. */
	@Test void anyPlacesComeToRest() {
		String[] ids = {"bars", "board", "stats", "vitality", "charges", "fuel", "inventory", "pet", "commissions", "money", "fishing"};
		float[][] size = {{182, 30}, {134, 200}, {228, 21}, {74, 14}, {74, 14}, {74, 14}, {173, 59}, {120, 36}, {150, 84}, {156, 120}, {176, 140}};
		Random r = new Random(7);
		for (int round = 0; round < 300; round++) {
			HudRoom.clear();
			float[][] at = new float[ids.length][];
			at[0] = new float[] {389, 545};
			at[1] = new float[] {820, 200};
			at[2] = new float[] {4, 4};
			for (int i = 3; i < ids.length; i++) at[i] = new float[] {r.nextInt((int) (SW - size[i][0])), r.nextInt((int) (SH - 24 - size[i][1]))};
			List<Box> last = null;
			for (long t = 1000; t < 1200; t += 16) {
				List<Box> now = new ArrayList<>();
				for (int i = ids.length - 1; i >= 0; i--) now.add(0, put(ids[i], at[i][0], at[i][1], size[i][0], size[i][1], t));
				if (t > 1150) assertEquals(last, now, "it comes to rest, round " + round);
				last = now;
			}
			for (int i = 0; i < last.size(); i++) {
				Box a = last.get(i);
				assertTrue(a.x() >= 0 && a.y() >= 0 && a.x() + a.w() <= SW && a.y() + a.h() <= SH);
				for (int j = 0; j < i; j++) assertFalse(cover(a, last.get(j)), ids[i] + " over " + ids[j] + ", round " + round);
			}
		}
	}

	@Test void itGlides() {
		GlassConfig.get().effects = 1;
		GlassConfig.get().theme = "glassy";
		put("charges", 577, 569, 74, 14, 990);
		put("vitality", 578, 578, 74, 14, 1000);
		float y = put("charges", 577, 569, 74, 14, 1006).y();
		assertTrue(y < 569 && y > 562, "on its way: " + y);
		for (long t = 1022; t < 1700; t += 16) {
			put("vitality", 578, 578, 74, 14, t);
			y = put("charges", 577, 569, 74, 14, t).y();
		}
		assertEquals(562, y, 0.01f);
	}
}
