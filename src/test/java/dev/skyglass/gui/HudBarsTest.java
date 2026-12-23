package dev.skyglass.gui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 23.12.2026: health, mana, defense and vitality out of the action bar, with Hypixel's new signs and with the old ones. */
class HudBarsTest {
	private static final int[] RGB = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};

	@BeforeEach
	@AfterEach
	void forget() {
		HudBars.forget();
	}

	/** Reads a line written with colour codes, as the server means it. */
	private static void line(String coded) {
		StringBuilder plain = new StringBuilder();
		java.util.List<Integer> cols = new java.util.ArrayList<>();
		int c = 0xFFFFFF;
		for (int i = 0; i < coded.length(); i++) {
			if (coded.charAt(i) == '§') c = RGB["0123456789abcdef".indexOf(coded.charAt(++i))];
			else {
				plain.append(coded.charAt(i));
				cols.add(c);
			}
		}
		HudBars.parse(plain.toString(), cols.stream().mapToInt(Integer::intValue).toArray());
	}

	private static void is(long hp, long hpMax, long mana, long manaMax, long def, long vit, long vitMax) {
		assertArrayEquals(new long[] {hp, hpMax, mana, manaMax, def, vit, vitMax}, HudBars.read());
	}

	@Test
	void theNewSigns() {
		line("§c2,345/2,510\uE010     §a1,204§a\uE008 Defense     §b672/900\uE003 Mana");
		is(2345, 2510, 672, 900, 1204, -1, -1);
		assertEquals("", HudBars.rest());
	}

	/** The one of the screenshot: health was the only number missing, and a red bar stood on the vitality's card. */
	@Test
	void inADungeon() {
		line("§c2,345/2,510\uE010     §c0/5 Secrets     §b672/900\uE003 Mana");
		is(2345, 2510, 672, 900, -1, -1, -1);
		assertEquals("0/5 Secrets", HudBars.rest().strip(), "the secrets stay readable above the bars");
	}

	@Test
	void absorptionAndVitality() {
		line("§63,100/2,510\uE010     §a1,204§a\uE008 Defense     §b672/900\uE003 Mana     §c100/124\uE028");
		is(3100, 2510, 672, 900, 1204, 100, 124);
	}

	@Test
	void theOldSigns() {
		line("§c1,500/1,500❤     §a300§a❈ Defense     §b120/500✎ Mana");
		is(1500, 1500, 120, 500, 300, -1, -1);
	}

	/** Should Hypixel change its signs again: the health comes first, the vitality after it. */
	@Test
	void signsNobodyKnows() {
		line("§c1,500/1,600\uE0F0     §a300§a\uE0F1     §b120/500\uE0F2     §c90/124\uE0F3");
		is(1500, 1600, 120, 500, 300, 90, 124);
	}

	@Test
	void theTimeInTheRiftIsNoDefense() {
		line("§a10m 20s\uE020 Left     §b100/110\uE003 Mana");
		is(-1, -1, 100, 110, -1, -1, -1);
	}
}
