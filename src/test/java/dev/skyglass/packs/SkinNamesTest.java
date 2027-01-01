package dev.skyglass.packs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** 4.20: every menu icon named in the table is really in the mod, and names find them. */
class SkinNamesTest {
	@Test void findsButtonsByName() {
		assertEquals("close", SkinNames.of("Close"));
		assertEquals("back", SkinNames.of("§aGo Back"));
		assertEquals("sell_now", SkinNames.of("Sell Sacks Now"));
		assertNull(SkinNames.of("Hyperion"));
		assertNull(SkinNames.of("Close Combat"), "only the whole name counts");
		assertNull(SkinNames.of(""));
	}

	/** 5.1: buttons found without an icon when all recorded menus were checked against the table (sacks, calendar, Thaumaturgy, the bank). */
	@Test void buttonsOfTheRecordedMenus() {
		assertEquals("claim", SkinNames.of("Pickup All"));
		assertEquals("filter", SkinNames.of("Filter"));
		assertEquals("calendar", SkinNames.of("Calendar"));
		assertEquals("accessory_bag", SkinNames.of("Accessory Bag Shortcut"));
		assertEquals("bank", SkinNames.of("Personal Bank Account"));
		assertEquals("bank_coop", SkinNames.of("Co-op Bank Account"));
		assertEquals("bank_upgrades", SkinNames.of("Bank Upgrades"));
	}

	/** The names as the recorded market menus of Hypixel have them. */
	@Test void theMarketsRealButtons() {
		assertEquals("cat_weapons", SkinNames.of("§6Weapons"));
		assertEquals("cat_woods", SkinNames.of("Woods & Fishes"));
		assertEquals("price", SkinNames.of("§fItem price: §6500 coins"));
		assertEquals("duration", SkinNames.of("Duration: 6 Hours"));
		assertEquals("select_item", SkinNames.of("Click an item in your inventory!"));
		assertEquals("sell_now", SkinNames.of("Sell Inventory Now"));
		assertEquals("history", SkinNames.of("Bazaar History"));
		assertNull(SkinNames.of("Create BIN Auction"), "that button's red and green say whether it is ready");
		assertEquals("loc_crimson", SkinNames.of("§aCrimson Isle"), "a place, as the Bestiary names it");
		assertTrue(SkinNames.market("cat_weapons") && SkinNames.market("orders"));
		assertTrue(!SkinNames.market("close"));
	}

	/** Phase 3 of the icons (1.1.2027): bosses, events with their count, stats with their symbol. */
	@Test void bossesEventsAndStats() {
		assertEquals("revenant", SkinNames.of("§c☠ §eRevenant Horror"));
		assertEquals("voidgloom", SkinNames.of("Voidgloom Seraph IV"));
		assertEquals("sven", SkinNames.of("Sven Packmaster RNG Meter"));
		assertEquals("essence_wither", SkinNames.of("Wither Essence Shop"));
		assertEquals("spooky", SkinNames.of("540th Spooky Festival"));
		assertEquals("jerry", SkinNames.of("1,503rd Season of Jerry"));
		assertNull(SkinNames.of("540th Something Else"));
		assertEquals("st_strength", SkinNames.of("\uE00D Strength"));
		assertEquals("st_mining_speed", SkinNames.of("\uE01C Mining Speed 7,655"));
		assertEquals("st_crit_chance", SkinNames.of("\uE02C Crit Chance 80%"));
		assertNull(SkinNames.of("Strength"), "without its symbol it could be a loadout");
		assertNull(SkinNames.of("\uE01C Ore Fortune 34"));
		assertNull(SkinNames.of("✦ Hyperion"));
	}

	@Test void skillsByNameAndLevel() {
		assertEquals("skill_farming", SkinNames.of("§aFarming LX"));
		assertEquals("skill_mining", SkinNames.of("Mining 60"));
		assertEquals("skill_enchanting", SkinNames.of("Enchanting XLIV"));
		assertEquals("skill_mining", SkinNames.of("Mining LVII"));
		assertEquals("skill_alchemy", SkinNames.of("Alchemy L"));
		assertEquals("skill_dungeoneering", SkinNames.of("Dungeoneering"));
		assertNull(SkinNames.of("Fishing"), "a loadout of that name is the player's");
		// a skill at level 0 (the owner's Alchemy, recorded 6.12.2026): no level in the name, the lore is on the way to Level I
		assertEquals("skill_alchemy", SkinNames.atZero("Alchemy", List.of("Brew potions to earn Alchemy EXP!", "", "Progress to Level I: 0%", "0/50")));
		assertEquals("skill_social", SkinNames.atZero("Social", List.of("Progress to Level 1: 0%")));
		assertNull(SkinNames.atZero("Fishing", List.of("Rod, armour and pet of your fishing set")), "a loadout keeps its picture");
		assertNull(SkinNames.atZero("Alchemy", List.of("Progress to Level II: 40%")), "with a level the name carries it");
		assertNull(SkinNames.atZero("Combat Mix", List.of("Progress to Level I: 0%")), "no skill of that name");
		assertEquals("time_pocket", SkinNames.of("Time Pocket"));
		assertEquals("set_garden", SkinNames.of("Island/Garden Settings"));
		assertEquals("gift", SkinNames.of("Advent Calendar 2026"));
		assertEquals("quests", SkinNames.of("Quests & Chapters"));
		assertEquals("skill_hunting", SkinNames.of("Hunting Recipes"));
		assertEquals("cat_farming", SkinNames.of("Farming"), "the Bazaar's category keeps its own");
		assertNull(SkinNames.of("Mining Speed"), "a stat is no skill");
		assertNull(SkinNames.of("Combat Mix"));
		assertEquals("loadouts", SkinNames.of("Loadouts"));
		assertEquals("hotm", SkinNames.of("Heart of the Mountain"));
	}

	@Test void everyIconHasItsPictureAndModelFiles() throws Exception {
		org.junit.jupiter.api.Assumptions.assumeTrue(PackCarrier.carries(), "this build carries no pack (-Ppack)");
		try (InputStream in = SkinNames.class.getResourceAsStream(PackCarrier.ZIP); var zip = new java.util.zip.ZipInputStream(in)) {
			for (var e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
				// the public pack has the icons in itself (they work without Catharsis), the owner's in a layer of their own
				String at = e.getName().startsWith(LAYER) ? LAYER : e.getName().startsWith(PLAIN) ? PLAIN : null;
				if (at != null && e.getName().contains("/gui/")) PACK.put(e.getName().substring(at.length()), zip.readAllBytes());
			}
		}
		Set<String> icons = new LinkedHashSet<>(SkinNames.all().values());
		icons.addAll(List.of("filler", "skyblock_menu", "price", "duration", "skill_farming", "skill_mining", "skill_combat"));
		List<String> wrong = new ArrayList<>();
		for (String icon : icons) {
			String model = "skyglass:item/gui/" + icon;
			try (var item = open("items/gui/" + icon + ".json"); var shape = open("models/item/gui/" + icon + ".json"); var picture = open("textures/item/gui/" + icon + ".png")) {
				if (item == null || shape == null || picture == null) {
					wrong.add(icon + ": a file is missing");
					continue;
				}
				assertEquals(model, JsonParser.parseReader(new InputStreamReader(item, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("model").get("model").getAsString());
				assertEquals(model, JsonParser.parseReader(new InputStreamReader(shape, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("textures").get("layer0").getAsString());
				BufferedImage image = ImageIO.read(picture);
				assertNotNull(image, icon);
				if (image.getWidth() != 256 || image.getHeight() != 256) wrong.add(icon + ": " + image.getWidth() + "x" + image.getHeight() + " instead of 256");
				if ((image.getRGB(0, 0) >>> 24) != 0) wrong.add(icon + ": its corner is not see-through");
			}
		}
		assertEquals(List.of(), wrong);
	}

	private static final String LAYER = "skyglass_menu_icons/assets/skyglass/", PLAIN = "assets/skyglass/";
	/** The icons' layer of the pack in this build. */
	private static final java.util.Map<String, byte[]> PACK = new java.util.HashMap<>();

	private static InputStream open(String path) {
		byte[] b = PACK.get(path);
		return b == null ? null : new java.io.ByteArrayInputStream(b);
	}
}
