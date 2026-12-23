package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 23.12.2026: the Lift Operators of the rebuilt Deep Caverns, read from the island's paths. */
class DeepLiftTest {
	@Test
	void fourLayersFromTopToBottom() {
		List<DwarvenHelpers.Lift> lifts = DwarvenHelpers.lifts();
		assertEquals(List.of("Lapis Quarry", "Redstone Caverns", "Slimehill", "Diamond Reserve"), lifts.stream().map(DwarvenHelpers.Lift::layer).toList());
		for (int i = 1; i < lifts.size(); i++) assertTrue(lifts.get(i).at().y < lifts.get(i - 1).at().y);
		assertEquals("Lapis Quarry · next down: Redstone Caverns", lifts.getFirst().line());
		assertTrue(lifts.getLast().line().contains("Rhys"));
	}
}
