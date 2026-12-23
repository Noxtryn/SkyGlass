package dev.skyglass.util;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

/** 23.12.2026: Hypixel's new signs read as the old ones. */
class GlyphsTest {
	@Test
	void letterForLetter() {
		String tag = "[Lv15] \uE070 Zombie 100/100\uE010";
		assertEquals("[Lv15] \uE070 Zombie 100/100❤", Glyphs.old(tag), "a sign nothing asks for stays");
		assertEquals(tag.length(), Glyphs.old(tag).length());
		assertEquals("2,345/2,345❤ 1,204❈ 672/672✎ 124/124♨", Glyphs.old("2,345/2,345\uE010 1,204\uE008 672/672\uE003 124/124\uE028"));
		assertEquals("ൠ Dragonfly 1❤", Glyphs.old("\uE018 Dragonfly 1\uE010"));
		assertEquals("ൠ Fly 1❤", Glyphs.old("\uE07F Fly 1\uE010"));
	}

	@Test
	void nothingToDo() {
		String s = "Minos Inquisitor 40M/40M❤ ✯";
		assertSame(s, Glyphs.old(s));
		assertEquals("\uE200\uF8FF", Glyphs.old("\uE200\uF8FF"));
		assertNull(Glyphs.old(null));
	}

	/** Without any sign: the line begins with its word again, and no gap stays. */
	@Test
	void withoutThem() {
		assertEquals("TROPHY FISH! You caught Gusher BRONZE!", Glyphs.none("\uE02A TROPHY FISH! You caught Gusher BRONZE!"));
		assertEquals("New buff: Gain +50 Mining Fortune.", Glyphs.none("New buff: Gain +50\uE053 Mining Fortune."));
		assertEquals("You found Flawed Jade Gemstone x12!", Glyphs.none("You found \uE053 Flawed Jade Gemstone x12!"));
		assertEquals("Go to Far Reserve", Glyphs.none("Go to \uE067 Far Reserve"));
		String s = "RARE DROP! Volta (+114 ✯ Magic Find)";
		assertSame(s, Glyphs.none(s));
		assertNull(Glyphs.none(null));
	}

	/** The day's buff as the owner's log has it: two lines, the second with the stat's sign behind the number. */
	@Test
	void theBuffOfTheDay() {
		dev.skyglass.board.DailyBuff.onChat("New day! Your Lottery buff changed!");
		dev.skyglass.board.DailyBuff.onChat("New buff: Gain +10\uE023 Sweep.");
		assertEquals("+10 Sweep", dev.skyglass.board.DailyBuff.of("Lottery"));
		assertNull(dev.skyglass.board.DailyBuff.of("Sky Mall"));
		dev.skyglass.board.DailyBuff.onChat("New day! Your Sky Mall buff changed!");
		dev.skyglass.board.DailyBuff.onChat("New buff: Gain +50\uE053 Mining Fortune.");
		assertEquals("+50 Mining Fortune", dev.skyglass.board.DailyBuff.of("Sky Mall"));
	}

	/** What the features make of today's tags. */
	@Test
	void theTagsOfToday() {
		assertArrayEquals(new double[] {12_500_000, 50_000_000}, hp("Manticore 12.5M/50M\uE010 \uE01A"));
		assertEquals("Manticore \uE01A", dev.skyglass.combat.GlyphTags.strip("Manticore 12.5M/50M\uE010 \uE01A"), "what is shown stays Hypixel's");
	}

	private static double[] hp(String tag) {
		return dev.skyglass.combat.GlyphTags.hp(Glyphs.old(tag));
	}
}
