package dev.skyglass.foraging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 6.12.2026: the owner's shard export - what level 10 still takes, minus what you have, per skill. */
class ShardExportTest {
	private static final Map<String, int[]> TABLES = new HashMap<>(ShardExport.TABLES);

	@Test
	void stillNeededToMax() {
		List<ShardExport.Info> infos = List.of(new ShardExport.Info("Phanpyre", "COMMON", "Foraging", true),
				new ShardExport.Info("Kraken", "LEGENDARY", "Fishing", true), new ShardExport.Info("Chameleon", "LEGENDARY", "Combat", false),
				new ShardExport.Info("Grove", "COMMON", "Global", true), new ShardExport.Info("Crow", "COMMON", "Foraging", true));
		Map<String, Integer> read = Map.of("Phanpyre", 8, "Kraken", 10, "Crow", 0); // from the Attribute Menu
		Map<String, Object[]> have = Map.of("Phanpyre", new Object[] {7, 5, "Hunting · Galatea"}, "Grove", new Object[] {3, 2, "Foraging · Galatea"});
		List<ShardExport.Row> rows = ShardExport.rows(infos, read, have, TABLES);
		ShardExport.Row phanpyre = rows.stream().filter(r -> r.name().equals("Phanpyre")).findFirst().orElseThrow();
		assertEquals(8, phanpyre.level(), "the menu's level wins over SkyAttribute's older one");
		assertEquals(18 + 24 - 5, phanpyre.need(), "levels 9 and 10 of a common cost 18 and 24, five are in the box");
		ShardExport.Row crow = rows.stream().filter(r -> r.name().equals("Crow")).findFirst().orElseThrow();
		assertEquals(96, crow.need(), "a locked common: the whole table");
		ShardExport.Row kraken = rows.stream().filter(r -> r.name().equals("Kraken")).findFirst().orElseThrow();
		assertEquals(0, kraken.need(), "maxed");
		ShardExport.Row grove = rows.stream().filter(r -> r.name().equals("Grove")).findFirst().orElseThrow();
		assertEquals(3, grove.level(), "not seen in the menu: SkyAttribute's level");
		assertEquals(10 + 14 + 18 + 24 + 6 + 7 + 8 - 2, grove.need());
		assertEquals(List.of("Combat", "Fishing", "Foraging", "Foraging", "Global"), rows.stream().map(ShardExport.Row::skill).toList(),
				"the menu's skills in order, Global last");
	}

	@Test
	void theFile() {
		List<ShardExport.Row> rows = List.of(new ShardExport.Row("Crow", "Foraging", "COMMON", 0, 0, 96, "Hunting · Galatea", true, true),
				new ShardExport.Row("Phanpyre", "Foraging", "COMMON", 8, 5, 37, "Hunting · Galatea", true, true),
				new ShardExport.Row("Chameleon", "Combat", "LEGENDARY", -1, 0, 24, "", false, false));
		String t = ShardExport.text(rows, "06.12.2026 14:05", 12, 12, 287, true);
		assertTrue(t.contains("## Foraging · 2 shards · 0 maxed · 133 still needed"), t);
		assertTrue(t.contains("Phanpyre\tCommon\t8\t5\t37\tHunting · Galatea"), t);
		assertTrue(t.contains("Chameleon\tLegendary\t-\t0\t24\tcannot be syphoned"), t);
		assertTrue(t.contains("12 of 12 pages read, 287 attributes"), t);
	}
}
