package dev.skyglass.mining;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PowderRewardTest {
	@Test void normalChatAlreadyIncludesThePerkButNotTheEvent() {
		var reward = PowderReward.parse("§d᠅ Gemstone Powder x1,600");
		assertFalse(reward.base());
		assertEquals(1600, reward.credited(60, false));
		assertEquals(3200, reward.credited(60, true));
		assertEquals(3200, PowderReward.parse("+3,200 Gemstone Powder (2x Powder)").credited(60, true));
	}

	@Test void appliesTheHotmPerkOnlyToExplicitBaseRewards() {
		double buff = PowderReward.hotmPercent(List.of("Gain §a+60% more powder", "Next level +61% more powder"));
		assertEquals(60, buff);
		assertEquals(1600, PowderReward.parse("+1,000 Base Gemstone Powder").credited(buff, false));
		assertEquals(3200, PowderReward.parse("Gemstone Powder x1,000 (base)").credited(buff, true));
		assertTrue(PowderReward.mentionsDouble("PASSIVE EVENT 2X POWDER RUNNING FOR 06:21"));
	}

	@Test void staysGreenUntilTwentyFiveSecondsThenTransitionsThroughYellow() {
		assertEquals(0x4295FF, PowderChests.color(60_000) & 0xFFFFFF);
		assertEquals(0x55E580, PowderChests.color(30_000) & 0xFFFFFF);
		assertEquals(PowderChests.color(30_000), PowderChests.color(25_000));
		assertNotEquals(PowderChests.color(25_000), PowderChests.color(24_000));
		assertEquals(0xFFDC50, PowderChests.color(12_500) & 0xFFFFFF);
		assertEquals(0xFF4545, PowderChests.color(0) & 0xFFFFFF);
	}
}
