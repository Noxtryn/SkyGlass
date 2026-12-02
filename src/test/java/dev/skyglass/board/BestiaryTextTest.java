package dev.skyglass.board;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BestiaryTextTest {
	@Test void tabRetainsTheLevelAndProgress() {
		var p = BestiaryText.progress("§aZealot XII: 2,498/2,500");
		assertEquals("Zealot", p.name());
		assertEquals(12, p.level());
		assertEquals("Lv. 12", p.levelLabel());
		assertEquals(2, p.left());
		assertEquals("2,498/2,500", p.value());
		assertEquals(2, BestiaryText.progress("Wolf 2: 5/20").level());
		assertEquals(0, BestiaryText.progress("Wolf 0: 0/20").level());
		assertEquals(10, BestiaryText.progress("Minos Hunter 10: MAX").level());
		assertEquals(10, BestiaryText.progress("Minos Hunter X MAXED OUT").level());
		assertEquals("Lv. —", BestiaryText.progress("Minos Hunter MAX").levelLabel());
		assertEquals("Dungeon Mimic", BestiaryText.progress("Dungeon Mimic: MAX").name());
		assertNull(BestiaryText.progress("Zealot XII: 3"));
	}

	@Test void recognizesMultilineAndInlineAndIgnoresMilestones() {
		var reader = new BestiaryText.LevelUps();
		assertEquals(List.of(new BestiaryText.LevelUp("Lava Leech", 2, 3)), reader.read(
				"▬▬▬▬▬▬▬▬▬▬▬▬▬▬\n  §6BESTIARY\n  Lava Leech II ➜ III\nREWARDS\nBESTIARY MILESTONE\n12 ➜ 13", 100));
		assertEquals(List.of(new BestiaryText.LevelUp("Wolf", 3, 4), new BestiaryText.LevelUp("Crypt Ghoul", 5, 6)),
				reader.read("BESTIARY Wolf 3→4\nBESTIARY Crypt Ghoul V -> VI", 200));
		assertTrue(reader.read("BESTIARY Wolf 3→4", 201).isEmpty());
		assertTrue(reader.read("BESTIARY MILESTONE 12 ➜ 13", 202).isEmpty());
		assertTrue(reader.read("BESTIARY Wolf V ➜ IV", 203).isEmpty());
	}

	@Test void acceptsSplitPacketsButNotUnrelatedOrExpiredLines() {
		var reader = new BestiaryText.LevelUps();
		assertTrue(reader.read("Wolf I ➜ II", 0).isEmpty());
		assertTrue(reader.read("BESTIARY", 100).isEmpty());
		assertEquals(List.of(new BestiaryText.LevelUp("Wolf", 1, 2)), reader.read("Wolf I ➜ II", 200));
		assertTrue(reader.read("BESTIARY", 300).isEmpty());
		assertTrue(reader.read("Wolf II ➜ III", 3400).isEmpty());
		reader.read("BESTIARY", 3500);
		reader.reset();
		assertTrue(reader.read("Wolf II ➜ III", 3600).isEmpty());
	}
}
