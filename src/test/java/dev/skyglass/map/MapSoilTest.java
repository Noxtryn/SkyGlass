package dev.skyglass.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import dev.skyglass.nav.IslandGraph;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** 24.12.2026: the colours of the minimap's ground - every area has its own, and none is so bright or so dark that the names on it cannot be read. */
class MapSoilTest {
	private static Set<String> names(String kind) {
		Set<String> out = new HashSet<>();
		for (Island is : MapDataTest.ISLANDS) for (Object[] n : IslandGraph.paths(is, false).named()) if (n[2].equals(kind)) out.add((String) n[1]);
		for (Object[] n : IslandGraph.paths(Island.DWARVEN, true).named()) if (n[2].equals(kind)) out.add((String) n[1]);
		return out;
	}

	/** New paths with an area nobody has thought of yet: this test says so, and the map paints it like the rest of its island until then. */
	@Test
	void everyLargeAreaHasItsGround() {
		Set<String> likeTheIsland = Set.of("Critter Safari Entrance", "North Reaches", "Southern Reaches", "West Reaches", "Tangleburg's Path", "Tranquil Pass", "Wizard Tower");
		Set<String> none = new TreeSet<>(names("area"));
		none.removeAll(MapSoil.AREAS.keySet());
		none.removeAll(likeTheIsland);
		assertEquals(Set.of(), none);
	}

	@Test
	void everyNameIsOneThePathsReallyHave() {
		Set<String> all = names("area");
		all.addAll(names("small_area"));
		Set<String> wrong = new TreeSet<>(MapSoil.AREAS.keySet());
		wrong.addAll(MapSoil.HOUSES);
		wrong.removeAll(all);
		assertEquals(Set.of(), wrong, "a typing error, or it is gone");
		Set<String> both = new TreeSet<>(MapSoil.HOUSES);
		both.retainAll(MapSoil.AREAS.keySet());
		assertEquals(Set.of(), both, "a house or a piece of land");
	}

	@Test
	void namesCanBeReadOnEveryGround() {
		for (MapSoil s : MapSoil.values()) {
			double sum = 0;
			int n = 0;
			for (int x = -60; x < 60; x += 2) for (int z = -60; z < 60; z += 2) {
				int c = s.at(x + 0.5, z + 0.5, 0.5f, null);
				assertEquals(0, c >>> 24, "a colour without alpha");
				assertEquals(c, s.at(x + 0.5, z + 0.5, 0.5f, null), "always the same");
				sum += (0.3 * (c >> 16 & 255) + 0.59 * (c >> 8 & 255) + 0.11 * (c & 255)) / 255;
				n++;
			}
			assertTrue(sum / n > 0.2 && sum / n < 0.92, s + ": " + sum / n);
		}
	}

	@Test
	void theNoiseIsEvenAndHasNoSteps() {
		double sum = 0, step = 0;
		for (int i = 0; i < 4000; i++) {
			double x = i * 0.173 - 300, z = i * 0.091 + 40;
			float a = MapSoil.noise(x, z, 3), b = MapSoil.noise(x + 0.01, z, 3);
			assertTrue(a >= 0 && a <= 1);
			sum += a;
			step = Math.max(step, Math.abs(a - b));
		}
		assertEquals(0.5, sum / 4000, 0.05);
		assertTrue(step < 0.03, "" + step);
	}

	@Test
	void mixingAndLight() {
		assertEquals(0x102030, MapSoil.mix(0x102030, 0xFFFFFF, 0));
		assertEquals(0xFFFFFF, MapSoil.mix(0x102030, 0xFFFFFF, 1));
		assertEquals(0x808080, MapSoil.mix(0, 0xFFFFFF, 0.5f), 0x010101);
		assertEquals(0, MapSoil.light(0x4080C0, -1));
		assertEquals(0x4080C0, MapSoil.light(0x4080C0, 0));
	}
}
