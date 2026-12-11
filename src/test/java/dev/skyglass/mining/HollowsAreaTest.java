package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.mining.HollowsStructures.Area;
import dev.skyglass.mining.HollowsStructures.Shown;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** 7.12.2026: the Crystal Hollows map shows the ground a structure covers - where that is, and which structure the chat speaks of. */
class HollowsAreaTest {
	private final Map<Long, List<int[]>> built = new HashMap<>();
	private final Set<Long> looked = new HashSet<>();

	@AfterEach
	void nothingStays() throws Exception {
		HollowsSample.clear();
	}

	private Area cover(double x, double y, double z, int size, boolean anywhere) {
		return HollowsStructures.cover(new Vec3(x, y, z), size, anywhere, null, built, looked);
	}

	@Test
	void whatIsBuiltThereAndLoadedIsItsGround() {
		HollowsSample.build(built, looked, 622, 80, 284, 727, 120, 371, 60);
		Area whole = new Area(622, 284, 728, 372);
		assertEquals(whole, cover(672, 96, 330, 104, false), "from its middle");
		assertEquals(whole, cover(624, 85, 290, 104, false), "and from the Keeper at its corner");
		// a mine with a few planks runs on from it: it is not taken for a part of it
		HollowsSample.build(built, looked, 728, 96, 300, 790, 100, 306, 26);
		Area a = cover(672, 96, 330, 104, false);
		assertTrue(a.x0() == 622 && a.x1() <= 742 && a.z0() == 284 && a.z1() == 372, a.toString());
	}

	@Test
	void whatIsNotLoadedYetIsASquareOfItsSize() {
		assertEquals(new Area(620, 278, 724, 382), cover(672, 96, 330, 104, false));
		// at the border of the Mithril Deposits: all of it lies in them, not half in the Jungle
		assertEquals(new Area(512, 202, 616, 306), cover(520, 96, 230, 104, false));
		// Khazad-dûm lies under all four areas: there the square stays where it is
		assertEquals(new Area(460, 448, 564, 552), cover(512, 45, 500, 104, true));
		// and what you walked through belongs to it
		Area a = HollowsStructures.around(new Vec3(672, 96, 330), 104, false, new AABB(600, 80, 320, 640, 90, 340));
		assertEquals(new Area(600, 278, 724, 382), a);
	}

	@Test
	void aBuildingFarOverOrUnderItIsAnotherOne() {
		HollowsSample.build(built, looked, 622, 120, 284, 727, 150, 371, 60);
		assertEquals(new Area(620, 278, 724, 382), cover(672, 45, 330, 104, true), "Bal under the Mines of Divan");
	}

	@Test
	void theBiggestUnknownOneOfAnAreaIsGuessed() throws Exception {
		HollowsSample.fill();
		List<Shown> l = HollowsStructures.shown();
		Map<String, Shown> by = new HashMap<>();
		for (Shown s : l) assertNull(by.put(s.def().label(), s), "each once: " + s);
		assertEquals(Set.of("Temple", "Divan", "City", "Bal", "Grotto", "Corleone", "Odawa", "Queen"), by.keySet(), "the small building is not on the map");
		assertTrue(by.get("Divan").sure() && !by.get("Queen").sure());
		assertEquals(new Area(622, 284, 728, 372), by.get("Divan").area());
		assertEquals(new Area(232, 590, 339, 691), by.get("Queen").area());
		for (int i = 1; i < l.size(); i++) assertTrue(l.get(i - 1).area().size() >= l.get(i).area().size(), "the small ones are drawn over the big ones");
	}

	@Test
	void everyStructureHasItsOwnWord() {
		Set<String> words = new HashSet<>();
		for (HollowsStructures.Def d : HollowsStructures.DEFS) assertTrue(words.add(d.label()) && d.size() >= 32, d.name());
	}

	private static String called(String line) {
		HollowsStructures.Def d = HollowsStructures.called(line);
		return d == null ? null : d.name();
	}

	@Test
	void coordinatesFromTheChat() {
		Vec3 p = new Vec3(655.5, 120, 710.5);
		assertEquals(p, HollowsStructures.coords("Party > Steve: x: 655, y: 120, z: 710 city"));
		assertEquals(p, HollowsStructures.coords("[203] Steve: city 655 120 710"));
		assertEquals(p, HollowsStructures.coords("city: 655, 120, 710!"));
		assertNull(HollowsStructures.coords("bal 1 2 3"), "no spot of the Hollows");
		assertNull(HollowsStructures.coords("Your bid of 655 120 999 coins"), "outside of them");
		assertNull(HollowsStructures.coords("city +491655120710"));
		assertEquals("Lost Precursor City", called("[203] Steve: city 655 120 710"));
		assertEquals("Mines of Divan", called("divan 655 120 310"));
		assertEquals("Mines of Divan", called("MoD at 655 120 310"));
		assertEquals("Khazad-dûm", called("BAL 655 40 310"));
		assertEquals("Jungle Temple", called("temple 300 120 310"));
		assertNull(called("capacity ball 655 120 310"), "words, not parts of others");
	}
}
