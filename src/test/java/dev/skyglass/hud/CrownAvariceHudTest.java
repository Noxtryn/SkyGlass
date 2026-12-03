package dev.skyglass.hud;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CrownAvariceHudTest {
	@Test void readsTheExactItemCounterAndRecognizesTheCappedVariant() {
		var nbt = new CompoundTag();
		nbt.putLong("collected_coins", 100_119_320);
		long exact = CrownAvariceHud.storedCoins(nbt);
		assertEquals(100_119_320, exact);
		assertEquals(exact, CrownAvariceHud.coinCount(CrownAvariceHud.ID, exact, List.of("Coins Consumed: 100,000,000")));
		assertEquals(CrownAvariceHud.CAP, CrownAvariceHud.coinCount(CrownAvariceHud.CELEBRATION, -1, List.of()));
	}

	@Test void onlyUsesExactCounterLinesAsFallback() {
		assertEquals(100_119_320, CrownAvariceHud.coinCount(CrownAvariceHud.ID, -1, List.of("Coins Consumed: 100,119,320")));
		assertEquals(25, CrownAvariceHud.coinCount(CrownAvariceHud.ID, -1, List.of("Collected Coins: 25 coins")));
		assertEquals(-1, CrownAvariceHud.coinCount(CrownAvariceHud.ID, -1, List.of("Coins Consumed: 100M", "Purse: 15")));
		assertEquals(1_000_000, CrownAvariceHud.nextMilestone(100_000));
		assertEquals(CrownAvariceHud.CAP, CrownAvariceHud.nextMilestone(CrownAvariceHud.CAP));
	}

	@Test void onlyTracksGainsOnTheSameEquippedItem() {
		var session = new CrownAvariceHud.Session();
		session.observe("first", 99_700, 1_000);
		session.observe("first", 100_300, 31_000);
		assertEquals(99_700, session.display(31_000));
		assertEquals(100_300, session.display(31_550));
		assertEquals(72_000, session.perHour(31_000));

		session.observe("second", 800_000_000, 32_000);
		assertEquals(800_000_000, session.display(32_000));
		assertEquals(0, session.perHour(62_000));

		session.observe(null, -1, 62_000);
		session.observe("second", 800_020_000, 63_000);
		assertEquals(0, session.perHour(93_000));
	}
}
