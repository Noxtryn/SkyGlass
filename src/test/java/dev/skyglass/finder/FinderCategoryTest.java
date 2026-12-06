package dev.skyglass.finder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 6.12.2026: the item finder's skill categories - from the type line, the stats, a pet's skill line and a material's collection. */
class FinderCategoryTest {
	private static FinderCategory of(String id, String name, String... lore) {
		return FinderCategory.of(id, name, List.of(lore));
	}

	@Test
	void petsByTheirSkill() {
		// the owner's Pets menu (recorded 5.12.2026): "[Lvl 100] Mithril Golem" with "Mining Pet" under its name
		assertEquals(FinderCategory.MINING, of("PET", "[Lvl 100] Mithril Golem", "Mining Pet", "", "Mining Speed: +30"));
		assertEquals(FinderCategory.FISHING, of("PET", "[Lvl 100] Flying Fish", "Fishing Pet"));
		assertEquals(FinderCategory.COMBAT, of("PET", "[Lvl 200] Golden Dragon", "Combat Pet"));
		assertEquals(FinderCategory.ENCHANTING, of("PET", "[Lvl 100] Guardian", "Enchanting Pet"));
		assertEquals(FinderCategory.OTHER, of("PET", "[Lvl 1] Mystery", "Who knows"));
	}

	@Test
	void gearByItsType() {
		assertEquals(FinderCategory.MINING, of("DIVAN_DRILL", "Divan's Drill", "Mining Speed: +1,600", "", "LEGENDARY DRILL"));
		assertEquals(FinderCategory.MINING, of("TITANIUM_PICKAXE", "Pickonimbus 2000", "a EPIC PICKAXE a"));
		assertEquals(FinderCategory.FISHING, of("ROD_OF_THE_SEA", "Rod of the Sea", "LEGENDARY FISHING ROD"));
		assertEquals(FinderCategory.FARMING, of("THEORETICAL_HOE_WHEAT_3", "Euclid's Wheat Hoe", "MYTHIC HOE"));
		assertEquals(FinderCategory.FARMING, of("MELON_DICER_3", "Melon Dicer 3.0", "Farming Fortune: +60", "LEGENDARY AXE"), "a dicer is an axe with Farming Fortune");
		assertEquals(FinderCategory.FORAGING, of("TREECAPITATOR_AXE", "Treecapitator", "EPIC AXE"));
		assertEquals(FinderCategory.COMBAT, of("HYPERION", "Hyperion", "Damage: +260", "a MYTHIC DUNGEON SWORD a"));
		assertEquals(FinderCategory.COMBAT, of("TERMINATOR", "Terminator", "LEGENDARY BOW"));
		assertEquals(FinderCategory.ACCESSORIES, of("CROOKED_ARTIFACT", "Crooked Artifact", "RARE ACCESSORY"));
	}

	@Test
	void armourByItsStats() {
		assertEquals(FinderCategory.MINING, of("DIVAN_HELMET", "Helmet of Divan", "Mining Speed: +80", "Mining Fortune: +30", "LEGENDARY HELMET"));
		assertEquals(FinderCategory.FARMING, of("FERMENTO_CHESTPLATE", "Fermento Chestplate", "Farming Fortune: +40", "LEGENDARY CHESTPLATE"));
		assertEquals(FinderCategory.FISHING, of("THUNDER_BOOTS", "Thunder Boots", "Sea Creature Chance: +3%", "EPIC BOOTS"));
		assertEquals(FinderCategory.COMBAT, of("NECRON_CHESTPLATE", "Necron's Chestplate", "Strength: +40", "Crit Damage: +30%", "LEGENDARY DUNGEON CHESTPLATE"));
		assertNull(FinderCategory.stats(List.of("Strength: +40", "Health: +100")), "combat stats are no other skill's");
	}

	@Test
	void materialsByTheirCollection() {
		assertEquals(FinderCategory.MINING, of("ENCHANTED_COAL", "Enchanted Coal", "UNCOMMON"));
		assertEquals(FinderCategory.MINING, of("SULPHUR_ORE", "Sulphur", "COMMON"), "the Crimson Isle's sulphur is mined");
		assertEquals(FinderCategory.COMBAT, of("SULPHUR", "Gunpowder", "COMMON"));
		assertEquals(FinderCategory.FARMING, of("ENCHANTED_GOLDEN_CARROT", "Enchanted Golden Carrot", "RARE"), "golden is no gold");
		assertEquals(FinderCategory.FISHING, of("ENCHANTED_RAW_FISH", "Enchanted Raw Fish", "UNCOMMON"));
		assertEquals(FinderCategory.FORAGING, of("ENCHANTED_DARK_OAK_LOG", "Enchanted Dark Oak Wood", "UNCOMMON"));
		assertEquals(FinderCategory.ENCHANTING, of("ENCHANTED_BOOK", "Enchanted Book", "Sharpness VII", "LEGENDARY"));
		assertEquals(FinderCategory.ALCHEMY, of("POTION", "God Potion", "SPECIAL"));
		assertEquals(FinderCategory.OTHER, of("BOOSTER_COOKIE", "Booster Cookie", "LEGENDARY"));
	}

	@Test
	void theTypeLine() {
		assertEquals("DRILL", FinderCategory.type(List.of("Mining Speed: +10", "LEGENDARY DRILL")));
		assertEquals("DUNGEON SWORD", FinderCategory.type(List.of("a MYTHIC DUNGEON SWORD a")));
		assertEquals("", FinderCategory.type(List.of("COMMON")));
		assertEquals("", FinderCategory.type(List.of("Click to open!")));
	}
}
