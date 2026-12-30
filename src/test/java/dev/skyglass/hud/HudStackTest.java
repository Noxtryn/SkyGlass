package dev.skyglass.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.hud.HudLayout.Box;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 27.12.2026: nothing at the top covers another one, whatever place it was given. */
class HudStackTest {
	private final int effects = GlassConfig.get().effects;

	@BeforeEach void clean() {
		GlassConfig.get().effects = 0;
		HudStack.clear();
	}

	@AfterEach void back() {
		GlassConfig.get().effects = effects;
		HudStack.clear();
	}

	private static Box put(String id, float x, float y, float w, float h, long now) {
		float d = HudStack.down(id, new Box(x, y, w, h), 640, now);
		return new Box(x, y + d, w, h);
	}

	private static boolean cover(Box a, Box b) {
		return a.x() < b.x() + b.w() && b.x() < a.x() + a.w() && a.y() < b.y() + b.h() && b.y() < a.y() + a.h();
	}

	/** Places a player gave before it was looked after: the boss's card and the way right over it. One of them is drawn last, so it takes a frame. */
	@Test void allOfThemStandUnderEachOther() {
		Box[] all = new Box[6];
		for (long t = 1000; t < 1100; t += 16) {
			all[0] = put("nav", 270, 28, 100, 16, t);
			all[1] = put("treetitle", 221, 41, 200, 50, t);
			all[2] = put("slayerminis", 221, 60, 200, 45, t);
			all[3] = put("lasso", 260, 70, 120, 18, t);
			all[4] = put("boss", 200, 5, 240, 22, t);
			all[5] = put("slayerboss", 240, 25, 160, 24, t);
		}
		for (int i = 0; i < all.length; i++) for (int j = 0; j < i; j++) assertTrue(!cover(all[i], all[j]), i + " over " + j);
		assertEquals(5, all[4].y(), "the first stays");
		assertEquals(31, all[5].y(), "the boss right under it");
	}

	@Test void itGoesBackWhenThereIsRoom() {
		put("slayerboss", 240, 25, 160, 24, 1000);
		assertEquals(53, put("slayerminis", 221, 41, 200, 50, 1010).y());
		assertEquals(41, put("slayerminis", 221, 41, 200, 50, 2000).y(), "the boss is gone");
	}

	@Test void whatStandsAtTheSideStaysThere() {
		put("slayerboss", 240, 25, 160, 24, 1000);
		assertEquals(30, put("shaft_pity", 20, 30, 120, 30, 1010).y());
		assertEquals(30, put("commissions", 240, 30, 120, 90, 1010).y(), "no card of the top");
	}

	@Test void itGlidesAndArrives() {
		GlassConfig.get().effects = 1;
		GlassConfig.get().theme = "glassy";
		put("slayerminis", 221, 41, 200, 50, 990);
		put("slayerboss", 240, 25, 160, 24, 1000);
		float first = put("slayerminis", 221, 41, 200, 50, 1006).y(), y = first;
		assertTrue(first > 41 && first < 53, "on its way: " + first);
		for (long t = 1022; t < 1600; t += 16) {
			put("slayerboss", 240, 25, 160, 24, t);
			y = put("slayerminis", 221, 41, 200, 50, t).y();
		}
		assertEquals(53, y, 0.01f);
	}
}
