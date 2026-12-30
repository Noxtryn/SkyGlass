package dev.skyglass.race;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RunTest {
	/** Five blocks a second to the east. */
	private static Run straight() {
		Run r = new Run();
		for (int i = 0; i <= 200; i++) r.add(i * 100, i * 0.5, 70, 0, 350 + i);
		return r;
	}

	@Test
	void whereItWas() {
		Run r = straight();
		assertEquals(20_000, r.time());
		assertEquals(5.25, r.at(1050)[0], 1e-6);
		assertEquals(100, r.at(99_999)[0], 1e-6); // it waits at the finish
		Run w = new Run();
		w.add(0, 0, 70, 0, 0);
		w.add(100, 50, 70, 0, 0);
		assertEquals(0, w.at(40)[0]); // a warp is no flight
		Run t = new Run();
		t.add(0, 0, 70, 0, 170);
		t.add(100, 0, 70, 0, -170);
		assertEquals(180, t.at(50)[3], 1e-3); // the short way round
	}

	@Test
	void whenItWasHere() {
		Run r = straight();
		assertEquals(4000, r.passed(20, 70, 1, 3500));
		assertEquals(-1, r.passed(20, 200, 0, 3500));
	}

	@Test
	void aWayThatCrossesItselfIsNotMixedUp() {
		Run r = new Run();
		for (int i = 0; i <= 600; i++) r.add(i * 100, i <= 300 ? i * 0.5 : 300 - i * 0.5, 70, 0, 0); // there and back
		assertEquals(2000, r.passed(10, 70, 0, 1500));
		assertEquals(58_000, r.passed(10, 70, 0, 57_000));
	}

	@Test
	void keptAndReadAgain(@TempDir Path dir) throws Exception {
		Path f = dir.resolve("a/b.run");
		straight().save(f);
		Run r = Run.load(f);
		assertEquals(201, r.size());
		assertEquals(5.25, r.at(1050)[0], 1e-6);
		Files.write(f, new byte[] {1, 2, 3});
		assertNull(Run.load(f));
		assertNull(Run.load(dir.resolve("none")));
	}

	@Test
	void aRoundOfYourOwn() {
		Course c = new Course("GARDEN", 0, 70, 0);
		assertEquals(Course.Step.NONE, c.step(0, 70, 0));
		c.to = new double[] {0, 70, 0}; // start and finish are one spot
		assertEquals(Course.Step.NONE, c.step(0, 70, 0));
		assertEquals(Course.Step.BEGIN, c.step(2, 70, 0));
		assertEquals(Course.Step.NONE, c.step(1, 70, 0)); // a step back at the start is no finish
		assertEquals(Course.Step.BEGIN, c.step(3, 70, 0));
		assertEquals(Course.Step.NONE, c.step(30, 70, 0));
		assertEquals(Course.Step.END, c.step(1, 70, 0));
		assertEquals(Course.Step.BEGIN, c.step(3, 70, 0)); // and the next round
	}

	@Test
	void words() {
		assertEquals("1:42.3", Ghost.clock(102_390));
		assertEquals("-1.2s", Ghost.signed(-1200));
		assertEquals("+0.4s", Ghost.signed(400));
	}
}
