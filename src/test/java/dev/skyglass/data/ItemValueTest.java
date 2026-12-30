package dev.skyglass.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.look.Easel;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 25.12.2026: what an item is worth counts its gemstones, their slots, its stars and its reforge stone. Made-up items at made-up prices. */
class ItemValueTest {
	private static final Map<String, Object> BEFORE = new HashMap<>();

	@BeforeAll
	static void prices() throws Exception {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		var all = net.minecraft.data.registries.VanillaRegistries.createLookup(); // #mc26.2
		//#mc26.3 var all = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
		for (var p : BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(all)) p.apply();
		Enchants.bundled();
		put("bazaar", Map.ofEntries(price("PERFECT_JADE_GEM", 1000), price("FINE_SAPPHIRE_GEM", 100), price("ESSENCE_WITHER", 2), price("FIRST_MASTER_STAR", 5000), price("SECOND_MASTER_STAR", 7000),
				price("DRAGON_CLAW", 400), price("ENCHANTMENT_CHAMPION_1", 200), price("ENCHANTMENT_CHAMPION_10", 0), price("ENCHANTMENT_SHARPNESS_7", 1000), price("SIL_EX", 30), price("FINE_JADE_GEM", 10)));
		put("bin", Map.of("TEST_SWORD", 10000.0));
		put("npc", Map.of());
		put("stars", Map.of("TEST_SWORD", List.of(wither(10), wither(20), wither(30), wither(40), wither(50)), "TEST_BOOTS", List.of(wither(1), wither(2), wither(3), wither(4), wither(5), wither(6), wither(7))));
		put("gemSlots", Map.of("TEST_SWORD", List.of(new Prices.GemSlot("JADE", 0, List.of()), new Prices.GemSlot("COMBAT", 250, List.of(new Prices.Cost(null, "FINE_JADE_GEM", 4))),
				new Prices.GemSlot("COMBAT", 900, List.of()))));
	}

	@AfterAll
	static void back() {
		BEFORE.forEach((k, v) -> Easel.set(Prices.class, null, k, v));
	}

	private static void put(String field, Object value) throws Exception {
		Field f = Prices.class.getDeclaredField(field);
		f.setAccessible(true);
		BEFORE.putIfAbsent(field, f.get(null));
		f.set(null, value);
	}

	private static Map.Entry<String, double[]> price(String id, double buy) {
		return Map.entry(id, new double[] {buy, buy});
	}

	private static List<Prices.Cost> wither(int n) {
		return List.of(new Prices.Cost("WITHER", null, n));
	}

	private static ItemStack item(String data) throws Exception {
		ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
		CompoundTag t = TagParser.parseCompoundFully(data);
		s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
		return s;
	}

	private static Map<String, Double> parts(String data) throws Exception {
		return ItemValue.of(item(data)).parts().stream().collect(Collectors.toMap(ItemValue.Part::name, ItemValue.Part::coins));
	}

	@Test
	void gemstonesAndTheirSlotsCount() throws Exception {
		Map<String, Double> p = parts("{id:\"TEST_SWORD\",gems:{JADE_0:{quality:\"PERFECT\",uuid:\"x\"},COMBAT_0:\"FINE\",COMBAT_0_gem:\"SAPPHIRE\",unlocked_slots:[\"COMBAT_0\"]}}");
		assertEquals(1100, p.get("2 gemstones"), 0.01);
		assertEquals(250 + 40, p.get("Gemstone slots"), 0.01, "only the slot that was unlocked: the first is free, the third still locked");
		assertEquals(10000 + 1100 + 290, ItemValue.of(item("{id:\"TEST_SWORD\",gems:{JADE_0:\"PERFECT\",COMBAT_0:\"FINE\",COMBAT_0_gem:\"SAPPHIRE\",unlocked_slots:[\"COMBAT_0\"]}}")).total(), 0.01);
		assertEquals(290, parts("{id:\"TEST_SWORD\",gems:{COMBAT_0:\"ROUGH\",COMBAT_0_gem:\"OPAL\"}}").get("Gemstone slots"), 0.01, "a gemstone in it: it must be open");
		assertTrue(parts("{id:\"TEST_SWORD\",gems:{unlocked_slots:[]}}").isEmpty());
		assertTrue(parts("{id:\"TEST_SWORD\"}").isEmpty());
	}

	@Test
	void theGemsOfAnItem() throws Exception {
		CompoundTag t = TagParser.parseCompoundFully("{gems:{SAPPHIRE_1:\"FLAWLESS\",SAPPHIRE_0:{quality:\"PERFECT\"},DEFENSIVE_0:\"FINE\",DEFENSIVE_0_gem:\"RUBY\",COMBAT_0:\"FINE\",unlocked_slots:[\"SAPPHIRE_1\",\"UNIVERSAL_0\"]}}");
		assertEquals("[Gem[slot=DEFENSIVE_0, kind=RUBY, quality=FINE], Gem[slot=SAPPHIRE_0, kind=SAPPHIRE, quality=PERFECT], Gem[slot=SAPPHIRE_1, kind=SAPPHIRE, quality=FLAWLESS]]", Gems.in(t).toString(),
				"a combat slot that does not say which gemstone it holds is left out");
		assertEquals("FINE_RUBY_GEM", Gems.in(t).get(0).id());
		assertEquals(java.util.Set.of("SAPPHIRE_0", "SAPPHIRE_1", "DEFENSIVE_0", "UNIVERSAL_0"), Gems.open(t));
		assertTrue(Gems.in(null).isEmpty());
		for (String kind : "RUBY AMBER TOPAZ JADE SAPPHIRE AMETHYST JASPER OPAL ONYX AQUAMARINE CITRINE PERIDOT".split(" "))
			assertEquals("PERFECT_" + kind + "_GEM", Gems.in(TagParser.parseCompoundFully("{gems:{" + kind + "_0:{quality:\"PERFECT\",uuid:\"x\"}}}")).getFirst().id());
	}

	@Test
	void starsAndMasterStars() throws Exception {
		assertEquals(2 * 60, parts("{id:\"TEST_SWORD\",upgrade_level:3}").get("3 stars"), 0.01);
		assertEquals(2 * 150 + 5000 + 7000, parts("{id:\"TEST_SWORD\",upgrade_level:7}").get("7 stars"), 0.01);
		assertEquals(2 * 28, parts("{id:\"TEST_BOOTS\",upgrade_level:7}").get("7 stars"), 0.01, "more than five stars of its own: no master stars");
		assertEquals(5000, parts("{id:\"OTHER_SWORD\",dungeon_item:1b,upgrade_level:6}").get("6 stars"), 0.01, "a price list without its essence costs");
		assertTrue(parts("{id:\"OTHER_BOOTS\",upgrade_level:6}").isEmpty());
	}

	@Test
	void reforgeStonesAndBooks() throws Exception {
		assertEquals(400, parts("{id:\"TEST_SWORD\",modifier:\"fabled\"}").get("Fabled reforge"), 0.01);
		assertTrue(parts("{id:\"TEST_SWORD\",modifier:\"sharp\"}").isEmpty(), "the Blacksmith's");
		assertEquals("SHRIVELED_CORNEA", ReforgeStones.of("blood_shot"));
		assertEquals("SHRIVELED_CORNEA", ReforgeStones.of("bloodshot"));
		assertEquals("PITCHIN_KOI", ReforgeStones.of("pitchin"));
		assertNull(ReforgeStones.of(""));
		assertNull(ReforgeStones.of(null));
		assertEquals(0.85 * 200, parts("{id:\"TEST_SWORD\",enchantments:{champion:10}}").get("Enchantments"), 0.01, "its book is sold at level I only");
		assertEquals(0.85 * 1200, parts("{id:\"TEST_SWORD\",enchantments:{champion:10,sharpness:7,unheard_of:3}}").get("Enchantments"), 0.01);
		assertEquals(90, parts("{id:\"TEST_SWORD\",enchantments:{efficiency:8}}").get("3x Silex"), 0.01);
		assertEquals(60, parts("{id:\"STONK_PICKAXE\",enchantments:{efficiency:8}}").get("2x Silex"), 0.01);
		assertTrue(parts("{id:\"TEST_SWORD\",enchantments:{efficiency:5}}").isEmpty());
	}

	/** Every stone in the table is written once and has an id that looks like one. */
	@Test
	void theTableOfStones() throws Exception {
		Field f = ReforgeStones.class.getDeclaredField("TABLE");
		f.setAccessible(true);
		String[] lines = ((String) f.get(null)).strip().split("\n");
		assertEquals(lines.length, java.util.Arrays.stream(lines).map(l -> l.split(" ")[0]).distinct().count());
		for (String l : lines) assertTrue(l.matches("[a-z]+ [A-Z_]+"), l);
	}
}
