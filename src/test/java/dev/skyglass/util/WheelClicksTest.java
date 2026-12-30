package dev.skyglass.util;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** One click, one step: with a coarse wheel, a fine one, one that rests beside the click, and one that turns around. */
class WheelClicksTest {
	private final WheelClicks wheel = new WheelClicks();
	private long now = 5000;

	/** The parts of a stretch of the wheel, {@code gap} ms apart. */
	private int turn(int parts, double part, int gap) {
		int all = 0;
		for (int i = 0; i < parts; i++) all += wheel.add(part, now += gap);
		return all;
	}

	@Test
	void aCoarseWheelIsAsBefore() {
		for (int i = 0; i < 20; i++) assertEquals(1, wheel.add(1, now += 90));
		for (int i = 0; i < 20; i++) assertEquals(-1, wheel.add(-1, now += 90));
		assertEquals(3, wheel.add(3, now += 90), "three clicks in one message");
		assertEquals(-2, wheel.add(-2, now += 2000));
		assertEquals(0, wheel.add(0, now));
	}

	@Test
	void everyClickOfAFineWheelIsOneStep() {
		for (int parts : new int[] {2, 4, 8, 10, 12, 15, 16, 24, 120}) {
			for (int gap : new int[] {1, 7, 40}) {
				for (int click = 0; click < 60; click++) {
					assertEquals(1, turn(parts, (float) (1.0 / parts), gap), parts + " parts, click " + click);
					now += 120;
				}
			}
			for (int click = 0; click < 60; click++) assertEquals(-1, turn(parts, -(float) (1.0 / parts), 3), parts + " parts down, click " + click);
		}
	}

	@Test
	void aWheelThatRestsBesideTheClickStaysExact() {
		var random = new Random(7);
		int at = 0;
		for (int click = 1; click <= 400; click++) {
			int rest = 8 * click + random.nextInt(3) - 1;
			assertEquals(1, turn(rest - at, 0.125, 4), "click " + click);
			at = rest;
			now += 60 + random.nextInt(500);
		}
	}

	@Test
	void turningAroundCountsFromThere() {
		for (int i = 0; i < 50; i++) {
			assertEquals(1, turn(8, 0.125, 3));
			assertEquals(-1, turn(8, -0.125, 3));
			assertEquals(-1, turn(7, -0.125, 3));
			assertEquals(1, turn(9, 0.125, 3));
		}
	}

	@Test
	void aTouchIsNoClick() {
		for (int i = 0; i < 100; i++) {
			assertEquals(0, turn(1, 0.125, 5));
			assertEquals(0, turn(1, -0.125, 5));
		}
		assertEquals(0, turn(4, 0.125, 5), "half way is not over the edge");
		assertEquals(0, turn(4, -0.125, 5));
		now += 1500;
		assertEquals(0, turn(4, 0.125, 5));
		now += 1500;
		assertEquals(0, turn(4, 0.125, 5), "after a rest it begins anew");
		assertEquals(1, turn(1, 0.125, 5));
	}

	/** libinput holds the first half of a click back and sends it in one piece. */
	@Test
	void theFirstHalfMayComeInOnePiece() {
		for (int click = 0; click < 50; click++) {
			assertEquals(1, wheel.add(0.5, now += 4) + turn(4, 0.125, 4));
			now += 700;
		}
	}
}
