package dev.skyglass.wheel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.look.Easel;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** SkyGlass 7, phase 4: what stands on the wheel, where one points, and how it looks (build/look/wheel-*.png). */
class WheelTest {
	@BeforeAll static void boot() throws Exception {
		look("boot");
	}

	@org.junit.jupiter.api.AfterAll static void leave() throws Exception {
		look("back");
	}

	private static void look(String what) throws Exception {
		var m = Class.forName("dev.skyglass.look.LookTest").getDeclaredMethod(what);
		m.setAccessible(true);
		m.invoke(null);
	}

	@AfterEach void back() {
		GlassConfig.get().theme = "glassy";
	}

	@Test void everyIslandHasEightDifferentPlaces() {
		for (Island i : Island.values()) {
			List<Slot> on = WheelBook.on(i, List.of(), Map.of());
			assertEquals(8, on.size());
			var ids = new HashSet<String>();
			for (Slot s : on) assertTrue(ids.add(s.id()), i + ": " + s.id() + " twice");
			assertEquals("storage", on.get(0).id(), "the hand learns it");
			assertEquals("hub", on.get(4).id());
			for (Slot s : on) assertFalse(s.act().startsWith("/") || s.act().isBlank());
		}
	}

	@Test void whatYouChoseStaysWhereYouPutIt() {
		List<Slot> on = WheelBook.on(Island.HUB, List.of("", "storage", "/h", "gone", "/removed"), Map.of("h", "/warp hollows"));
		assertEquals("storage", on.get(1).id());
		assertEquals("warp hollows", on.get(2).act());
		assertEquals(1, on.stream().filter(s -> s.id().equals("storage")).count());
		assertEquals("hub", on.get(4).id(), "a shortcut that is gone leaves its place free");
	}

	@Test void whereOnePoints() {
		assertEquals(-1, WheelBook.at(3, 4, 16));
		assertEquals(0, WheelBook.at(0, -50, 16));
		assertEquals(1, WheelBook.at(40, -40, 16));
		assertEquals(2, WheelBook.at(50, 0, 16));
		assertEquals(4, WheelBook.at(0, 50, 16));
		assertEquals(6, WheelBook.at(-50, 0, 16));
		assertEquals(7, WheelBook.at(-40, -40, 16));
		assertEquals(0, WheelBook.at(-10, -50, 16));
	}

	@Test void aRunIsNotLeftByAccident() {
		for (Slot s : WheelBook.choices(Map.of())) assertEquals(s.act().startsWith("warp "), s.leaves(), s.id());
	}

	@Test void picture() throws Exception {
		for (String theme : new String[] {"glassy", "classic"}) {
			GlassConfig.get().theme = theme;
			Easel e = Easel.of(680, 230);
			int letters = dev.skyglass.gui.Letters.begin();
			e.world();
			Island[] where = {Island.DWARVEN, Island.HUB, Island.CATACOMBS};
			int[] chosen = {-1, 1, 4};
			for (int k = 0; k < 3; k++) {
				List<Slot> on = WheelBook.on(where[k], List.of(), Map.of());
				float[] light = new float[8];
				boolean[] off = new boolean[8];
				for (int i = 0; i < 8; i++) off[i] = where[k].run() && on.get(i).leaves();
				if (chosen[k] >= 0 && !off[chosen[k]]) light[chosen[k]] = 1;
				WheelArt.draw(e, e.font(), 115 + 225 * k, 115, on, light, off, chosen[k], where[k].display, "Let go: nothing");
			}
			dev.skyglass.gui.Letters.end(letters);
			e.save("wheel-" + theme);
		}
	}
}
