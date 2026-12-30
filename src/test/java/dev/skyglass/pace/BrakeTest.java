package dev.skyglass.pace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BrakeTest {
	private long now;

	@BeforeEach
	@AfterEach
	void fresh() {
		Brake.clear();
		now = 1;
	}

	private void play(double fps, double seconds, double goal) {
		long d = (long) (1e9 / fps);
		for (long end = now + (long) (seconds * 1e9); now < end;) Brake.frame(now += d, goal);
	}

	@Test
	void effectsStepBackOneByOneAndComeBack() {
		play(120, 5, 60);
		assertEquals(0, Brake.step());
		assertEquals(2, Brake.cap(2));
		play(40, 3, 60);
		assertEquals(1, Brake.step());
		assertEquals(1, Brake.cap(2));
		play(40, 3, 60);
		assertEquals(2, Brake.step());
		assertEquals(0, Brake.cap(2));
		play(40, 20, 60);
		assertEquals(2, Brake.step());
		play(120, 11, 60);
		assertEquals(1, Brake.step());
		play(120, 11, 60);
		assertEquals(0, Brake.step());
	}

	@Test
	void whatIsSetIsNeverRaised() {
		assertEquals(0, Brake.cap(0));
		assertEquals(1, Brake.cap(1));
		play(40, 3, 60);
		assertEquals(0, Brake.cap(0));
		assertEquals(1, Brake.cap(1));
	}

	@Test
	void aStutterOrALoadingScreenIsNoReason() {
		play(120, 3, 60);
		for (int i = 0; i < 20; i++) {
			Brake.frame(now += 300_000_000L, 60);
			play(120, 2, 60);
			Brake.frame(now += 5_000_000_000L, 60);
		}
		assertEquals(0, Brake.step());
	}

	@Test
	void justOverTheGoalKeepsWhatItIs() {
		play(40, 3, 60);
		assertEquals(1, Brake.step());
		play(64, 60, 60);
		assertEquals(1, Brake.step());
	}

	@Test
	void whenTheEffectsAreTheReasonItDoesNotFlicker() {
		int changes = 0, before = 0;
		for (int i = 0; i < 6000; i++) { // ten minutes: fast without them, slow with them
			play(Brake.step() == 0 ? 45 : 120, 0.1, 60);
			if (Brake.step() != before) changes++;
			before = Brake.step();
		}
		assertTrue(changes <= 16, "changes " + changes); // it waits longer each time; without that about a hundred
	}

	@Test
	void theGoalStaysUnderWhatTheGameMayDraw() {
		assertEquals(60, Brake.goal(60, 260));
		assertEquals(60, Brake.goal(60, Integer.MAX_VALUE));
		for (int limit : new int[] {10, 30, 60, 75}) {
			fresh();
			play(limit, 30, Brake.goal(60, limit));
			assertEquals(0, Brake.step(), "limit " + limit);
		}
		fresh();
		play(30, 3, Brake.goal(60, 60));
		assertEquals(1, Brake.step());
		play(60, 12, Brake.goal(60, 60)); // and it finds back at a limit of 60
		assertEquals(0, Brake.step());
	}
}
