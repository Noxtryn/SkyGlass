package dev.skyglass.pace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CostTest {
	private long now;

	@BeforeEach
	void fresh() {
		now = 0;
		Cost.clock = () -> now;
		Cost.clear();
	}

	@AfterEach
	void back() {
		Cost.clock = System::nanoTime;
		Cost.clear();
	}

	@Test
	void theDearestComesFirstWithItsShare() {
		Cost.part(Cost.Kind.TICK, "a").add(10_000_000);
		Cost.part(Cost.Kind.TICK, "b").add(30_000_000);
		Cost.part(Cost.Kind.TICK, "b").add(10_000_000);
		Cost.part(Cost.Kind.HUD, "card").add(1_000_000); // measured in one of eight frames
		Cost.part(Cost.Kind.TICK, "idle");
		now = 1_000_000_000;
		List<Cost.Line> l = Cost.lines();
		assertEquals(List.of("b", "a", "card"), l.stream().map(Cost.Line::name).toList());
		assertEquals(4, l.get(0).share(), 1e-9);
		assertEquals(30, l.get(0).worst(), 1e-9);
		assertEquals(0.8, l.get(2).share(), 1e-9);
		assertTrue(Cost.report(100).getFirst().startsWith("100 fps. SkyGlass takes 5.8% of the time"));
	}

	@Test
	void whatIsLongAgoIsForgotten() {
		Cost.part(Cost.Kind.TICK, "a").add(10_000_000);
		now += Cost.PIECE;
		Cost.turn();
		assertEquals(1, Cost.lines().size());
		now += Cost.PIECE;
		Cost.turn();
		assertEquals(0, Cost.lines().size());
	}

	@Test
	void theWorldIsMeasuredInOneOfEightFrames() {
		for (int f = 0; f < Cost.EVERY * 3; f++) {
			Cost.frame();
			Cost.world("one");
			now += 1_000_000;
			Cost.world("two");
			now += 2_000_000;
			Cost.world(null);
			now += 1_000_000;
		}
		List<Cost.Line> l = Cost.lines();
		assertEquals(List.of("two", "one"), l.stream().map(Cost.Line::name).toList());
		assertEquals(50, l.get(0).share(), 1e-9);
		assertEquals(25, l.get(1).share(), 1e-9);
	}

	@Test
	void aPartThatFailsRestsAndTheOthersGoOn() {
		int[] bad = {0}, good = {0};
		List<Beat.Task> list = new ArrayList<>(List.of(new Beat.Task("bad", mc -> {
			bad[0]++;
			throw new IllegalStateException("test");
		}), new Beat.Task("good", mc -> good[0]++)));
		int ticks = Beat.TRIES + Beat.REST + 1;
		for (int i = 0; i < ticks; i++) Beat.run(list, null);
		assertEquals(ticks, good[0]);
		assertEquals(Beat.TRIES + 1, bad[0]); // it tries again after its rest
	}

	@Test
	void countersStartApart() {
		int a = Beat.phase();
		assertEquals(a + 1, Beat.phase());
	}
}
