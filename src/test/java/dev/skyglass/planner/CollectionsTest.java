package dev.skyglass.planner;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The tier panes of a collection menu, as recorded on Hypixel (Gemstone Collection, 10.12.2026). */
class CollectionsTest {
	@Test
	void readsADoneTierWithItsRewards() {
		Collections.Tier t = Collections.tier("Gemstone II", List.of("", "Progress: 100%", "                          4,344,507,337/250", "", "Rewards:",
				"   Flawed Ruby Gemstone Recipe", "   Flawed Aquamarine Gemstone", "  Recipe", "  +4 SkyBlock XP", "", "Click to view rewards!"));
		assertEquals(100, t.progress());
		assertEquals(4_344_507_337d, t.have());
		assertEquals(250, t.need());
		assertEquals(List.of("Flawed Ruby Gemstone Recipe", "Flawed Aquamarine Gemstone Recipe"), t.rewards());
	}

	@Test
	void readsShortNumbers() {
		Collections.Tier t = Collections.tier("Gemstone XII", List.of("Progress: 87.5%", "4.3B/5B", "Rewards:", "  Something"));
		assertEquals(87.5, t.progress());
		assertEquals(4.3e9, t.have(), 1);
		assertEquals(5e9, t.need(), 1);
	}

	@Test
	void ignoresOtherItems() {
		assertNull(Collections.tier("Go Back", List.of("To Mining Collections")));
	}
}
