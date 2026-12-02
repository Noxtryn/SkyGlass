package dev.skyglass.board;

import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MaxwellSimulatorTest {
	@Test void scalesAccessoryPowerButKeepsTheStoneBonusFixed() {
		var bloody = MaxwellSimulator.POWERS.get(MaxwellSimulator.index("Bloody"));
		assertEquals(32, MaxwellSimulator.POWERS.size());
		assertEquals(104.13, bloody.bonus("Strength", 250), 0.001);
		assertTrue(bloody.bonus("Strength", 500) > 104.13);
		assertEquals(10, bloody.bonus("Attack Speed", 500), 0.001);
		var bizarre = MaxwellSimulator.POWERS.get(MaxwellSimulator.index("Bizarre"));
		assertEquals(-23.14, bizarre.bonus("Strength", 250), 0.001);
	}

	@Test void limitsTuningToTheWholePointBudget() {
		assertEquals(24, MaxwellSimulator.budget(249));
		assertEquals(25, MaxwellSimulator.budget(250));
		assertEquals(Map.of("Health", 20, "Speed", 5), MaxwellSimulator.fit(Map.of("Health", 20, "Speed", 10), 250));
		assertEquals(7.5, MaxwellSimulator.tuning("Speed", 5), 0.001);
	}
}
