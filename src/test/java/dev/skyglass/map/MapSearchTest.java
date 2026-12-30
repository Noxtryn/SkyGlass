package dev.skyglass.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import dev.skyglass.map.MapData.Mark;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 24.12.2026: what the big map finds when one types. */
class MapSearchTest {
	private static List<String> names(List<Mark> l) {
		return l.stream().map(Mark::name).toList();
	}

	@Test
	void theBestFirstThenTheNearest() {
		List<Mark> npcs = List.of(new Mark(MapData.NPC, "Lost Banker", 0, 70, 0), new Mark(MapData.NPC, "Banker", 500, 70, 0), new Mark(MapData.NPC, "Banker", 50, 70, 0), new Mark(MapData.NPC, "Rebank", 1, 70, 0));
		MapSearch s = new MapSearch(List.of(npcs, List.of(new Mark(MapData.PLACE, "Bank", 300, 70, 0))));
		assertEquals(List.of(npcs.get(3).name(), "Bank"), List.of("Rebank", s.find("bank", 0, 0).getFirst().name()), "it is called just so");
		assertEquals(List.of("Bank", "Banker", "Banker", "Lost Banker", "Rebank"), names(s.find("bank", 0, 0)));
		assertEquals(50, s.find("banker", 0, 0).getFirst().x(), "of two the nearer one");
		assertEquals(500, s.find("banker", 600, 0).getFirst().x());
		assertEquals(List.of(), s.find("  ", 0, 0), "nothing typed, nothing found");
		assertEquals(List.of(), s.find("zzz", 0, 0));
	}

	@Test
	void howItIsTypedDoesNotMatter() {
		MapSearch s = new MapSearch(List.of(List.of(new Mark(MapData.AREA, "Stillgore Château", 0, 70, 0), new Mark(MapData.PLACE, "Shen's Auction", 0, 70, 0), new Mark(MapData.PLACE, "Abiphones & Co.", 0, 70, 0))));
		for (String q : new String[] {"stillgore chateau", "CHÂTEAU", "gore still", " chat"}) assertEquals(List.of("Stillgore Château"), names(s.find(q, 0, 0)), q);
		for (String q : new String[] {"shens", "shen's", "auction shen", "Shen’s"}) assertEquals(List.of("Shen's Auction"), names(s.find(q, 0, 0)), q);
		assertEquals(List.of("Abiphones & Co."), names(s.find("abiphones co", 0, 0)));
	}

	/** Whatever is on a map is found by its name, first of all. */
	@Test
	void everythingIsFoundByItsName() {
		for (Island is : MapDataTest.ISLANDS) {
			MapData d = MapData.of(is, false);
			MapSearch s = new MapSearch(List.of(d.marks, d.places));
			for (List<Mark> l : List.of(d.marks, d.places)) for (Mark m : l) {
				Mark first = s.find(m.name(), m.x(), m.z()).stream().findFirst().orElse(null);
				assertTrue(first != null && MapSearch.plain(first.name()).equals(MapSearch.plain(m.name())), is + ": " + m.name());
			}
		}
	}
}
