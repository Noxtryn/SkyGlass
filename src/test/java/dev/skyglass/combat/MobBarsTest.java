package dev.skyglass.combat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

/** Health bars over mobs (5.2): the names below are the ones SkyGlass already reads for sea creatures and Diana's mobs. */
class MobBarsTest {
	@Test void healthFromAName() {
		assertArrayEquals(new double[] {100, 100}, MobBars.hp("[Lv15] Zombie 100/100❤"));
		assertArrayEquals(new double[] {12_500_000, 50_000_000}, MobBars.hp("Manticore 12.5M/50M❤ ✯"));
		assertArrayEquals(new double[] {2000, 2000}, MobBars.hp("Sven Pup 2,000/2,000❤"));
		assertArrayEquals(new double[] {0.1, 10_000_000}, MobBars.hp("Sphinx 0.1/10M❤"));
		assertNull(MobBars.hp("Manticore 0❤ ✯"), "one number is no bar");
		assertNull(MobBars.hp("✧12,345✧"), "a damage number");
		assertNull(MobBars.hp("Fairy Soul"));
	}

	@Test void colours() {
		assertEquals(0x55E06B, MobBars.color(1f));
		assertEquals(0xFFD24A, MobBars.color(0.4f));
		assertEquals(0xFF5A4E, MobBars.color(0.1f));
	}

	@Test void theNumbersOutOfTheName() {
		assertArrayEquals(new int[] {13, 22}, MobBars.range("[Lv15] Zombie 100/100❤"));
		assertArrayEquals(new int[] {6, 19}, MobBars.rawRange("Zombie §a100§f/100❤"), "with colour codes inside");
		Component name = Component.literal("[Lv15] ").withStyle(Style.EMPTY.withColor(0x555555)).append(Component.literal("Zombie").withStyle(Style.EMPTY.withColor(0xFF5555)))
				.append(Component.literal(" 100").withStyle(Style.EMPTY.withColor(0x55FF55))).append(Component.literal("/").withStyle(Style.EMPTY.withColor(0xFFFFFF)))
				.append(Component.literal("100").withStyle(Style.EMPTY.withColor(0x55FF55))).append(Component.literal("❤").withStyle(Style.EMPTY.withColor(0xFF5555)));
		Component out = MobBars.strip(name);
		assertEquals("[Lv15] Zombie", out.getString());
		assertEquals("Manticore ✯", MobBars.strip(Component.literal("Manticore 12.5M/50M❤ ✯")).getString());
		assertEquals("Fairy Soul", MobBars.strip(Component.literal("Fairy Soul")).getString());
	}
}
