package dev.skyglass.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 4.28: the sidebar sorted into its parts. */
class BoardParserTest {
	@Test void aSkyBlockSidebar() {
		BoardState st = BoardParser.parse("§e§lSKYBLOCK", List.of("§704/12/26 §8m12AB", "", " §fLate Spring 3rd", " §75:20pm §b☽", " §7⏣ §bHub", "",
				"§fPurse: §61,234,567 §e(+20)", "§fBits: §b4,000", "", "§fSlayer Quest", "§cRevenant Horror IV", "§7(§e1,200§7/§c1,440§7) Combat XP", "", "§ewww.hypixel.net"));
		assertTrue(st.skyblock);
		assertEquals("SKYBLOCK", st.title);
		assertEquals("04/12/26", st.date);
		assertEquals("m12AB", st.lobby);
		assertEquals("Late Spring 3rd", st.skyblockDate);
		assertTrue(st.time.startsWith("5:20pm"), st.time);
		assertEquals("Hub", st.location);
		assertEquals("1,234,567", st.stats.get(BoardState.Stat.PURSE).value());
		assertEquals("+20", st.stats.get(BoardState.Stat.PURSE).gain());
		assertEquals("4,000", st.stats.get(BoardState.Stat.BITS).value());
		assertEquals("Revenant Horror IV", st.slayerBoss);
		assertEquals(1200, st.slayerCurrent);
		assertEquals(1440, st.slayerNeeded);
		assertEquals("www.hypixel.net", st.footer);
	}

	@Test void whatItDoesNotKnowIsKept() {
		BoardState st = BoardParser.parse("SKYBLOCK", List.of("Something new: yes please, a very long line", "Objective", "Talk to Jerry", "(1/3)"));
		assertEquals(List.of("Talk to Jerry", "(1/3)"), st.objective);
		assertTrue(st.extras.contains("Something new: yes please, a very long line") || st.stats.isEmpty(), st.extras.toString());
		assertTrue(st.extras.stream().anyMatch(l -> l.startsWith("Something new")));
	}

	@Test void numbersAndSigns() {
		assertEquals(1_234_567, BoardParser.number("1,234,567"));
		assertEquals(12_500_000, BoardParser.number("12.5M coins"));
		assertEquals(-2_000, BoardParser.number("-2k"));
		assertTrue(Double.isNaN(BoardParser.number("coins")));
		assertTrue(Double.isNaN(BoardParser.number(null)));
		assertEquals("a b", BoardParser.clean("§aa  😀 b"));
	}
}
