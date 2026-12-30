package dev.skyglass.dungeon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import dev.skyglass.dungeon.LividFight.Trait;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class LividMemoryTest {
	private static final Vec3 MIDDLE = new Vec3(5, 69, 42);

	/** Eight in a ring of nine places around the middle, the one at {@code free} missing. */
	private static List<Vec3> ring(int free) {
		List<Vec3> l = new ArrayList<>();
		for (int i = 0; i < 9; i++) if (i != free) l.add(place(i));
		return l;
	}

	private static Vec3 place(int i) {
		double a = Math.PI * 2 * i / 9;
		return new Vec3(5 + Math.cos(a) * 10, 69, 42 + Math.sin(a) * 10);
	}

	@Test
	void aCallIsSilentAfterAWrongOne() {
		List<Boolean> l = new ArrayList<>();
		assertTrue(LividMemory.trusted(l)); // new: it is shown, as a guess
		LividMemory.judge(l, true);
		assertTrue(LividMemory.trusted(l));
		LividMemory.judge(l, false);
		assertFalse(LividMemory.trusted(l));
		LividMemory.judge(l, true);
		assertFalse(LividMemory.trusted(l));
		LividMemory.judge(l, true);
		assertTrue(LividMemory.trusted(l)); // twice right again
		for (int i = 0; i < 9; i++) LividMemory.judge(l, true);
		assertEquals(5, l.size());
	}

	@Test
	void nothingIsShownBeforeARuleHasProvedItself() {
		LividMemory m = new LividMemory();
		for (int run = 0; run < 2; run++) {
			Map<String, Vec3> g = m.guesses(Trait.FROG, MIDDLE, ring(run));
			assertNull(m.trusted(g), "run " + run);
			m.stood(g, Trait.FROG, MIDDLE.add(0.4, 0, 0.3)); // he always starts where he talked
		}
		Vec3 at = m.trusted(m.guesses(Trait.SMILE, MIDDLE, ring(5)));
		assertNotNull(at);
		assertTrue(at.distanceTo(MIDDLE) < 0.6, at.toString());
	}

	@Test
	void theFreePlaceInTheRingIsFound() {
		LividMemory m = new LividMemory();
		for (int free : new int[] {2, 7, 4}) {
			Map<String, Vec3> g = m.guesses(Trait.FROG, MIDDLE, ring(free));
			assertTrue(g.get("gap").distanceTo(place(free)) < 1.5, g.toString());
			m.stood(g, Trait.FROG, place(free));
		}
		Vec3 at = m.trusted(m.guesses(Trait.DOCTOR, MIDDLE, ring(0)));
		assertNotNull(at);
		assertTrue(at.distanceTo(place(0)) < 1.5, at.toString());
	}

	@Test
	void whenHeStandsSomewhereElseEachTimeNothingIsShown() {
		LividMemory m = new LividMemory();
		int[] free = {0, 3, 6, 1}, stood = {4, 8, 2, 5};
		for (int i = 0; i < 4; i++) m.stood(m.guesses(Trait.FROG, MIDDLE, ring(free[i])), Trait.FROG, place(stood[i]));
		assertNull(m.trusted(m.guesses(Trait.FROG, MIDDLE, ring(2))));
	}

	@Test
	void oneMissSilencesARule() {
		LividMemory m = new LividMemory();
		for (int i = 0; i < 3; i++) m.stood(m.guesses(Trait.FROG, MIDDLE, List.of()), Trait.FROG, MIDDLE);
		assertNotNull(m.trusted(m.guesses(Trait.FROG, MIDDLE, List.of())));
		m.stood(m.guesses(Trait.FROG, MIDDLE, List.of()), Trait.FROG, MIDDLE.add(9, 0, 0));
		assertNull(m.trusted(m.guesses(Trait.FROG, MIDDLE, List.of())));
	}

	@Test
	void aRingWithoutAGapSaysNothing() {
		List<Vec3> eight = new ArrayList<>();
		for (int i = 0; i < 8; i++) eight.add(new Vec3(5 + Math.cos(Math.PI * i / 4) * 10, 69, 42 + Math.sin(Math.PI * i / 4) * 10));
		assertNull(LividMemory.gap(eight));
		assertNull(LividMemory.gap(List.of(MIDDLE)));
	}

	@Test
	void itSurvivesItsFile() {
		LividMemory m = new LividMemory();
		LividMemory.judge(m.early, true);
		for (int i = 0; i < 3; i++) m.stood(m.guesses(Trait.FROG, MIDDLE, ring(3)), Trait.FROG, place(3));
		Gson gson = new Gson();
		LividMemory back = gson.fromJson(gson.toJson(m), LividMemory.class).tidy();
		assertEquals(m.early, back.early);
		assertEquals(m.rules, back.rules);
		assertEquals(3, back.places.size());
		assertNotNull(back.trusted(back.guesses(Trait.FROG, MIDDLE, ring(3))));
		LividMemory half = gson.fromJson("{\"early\":[true,null],\"rules\":{\"gap\":null},\"places\":[null,{\"x\":1}]}", LividMemory.class).tidy(); // half a file is no reason to stop
		assertEquals(List.of(true), half.early);
		assertTrue(half.places.isEmpty() && half.rules.isEmpty() && half.change.isEmpty());
	}
}
