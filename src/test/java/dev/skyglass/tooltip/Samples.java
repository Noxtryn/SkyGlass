package dev.skyglass.tooltip;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

/** Made-up items, written the way Hypixel writes them (its colour codes, its order), for the tests and pictures of the tooltip. */
final class Samples {
	private Samples() {
	}

	static List<TipLine> lines(String text) {
		List<TipLine> out = new ArrayList<>();
		for (String s : text.split("\n", -1)) out.add(TipLine.of(Component.literal(s)));
		return out;
	}

	static final String SWORD_DATA = "{id:\"TEST_SWORD\",upgrade_level:8,rarity_upgrades:1,modifier:\"heroic\",enchantments:{champion:10},champion_combat_xp:4812345.0d,"
			+ "gems:{SAPPHIRE_0:\"PERFECT\",COMBAT_0:\"FLAWLESS\",COMBAT_0_gem:\"JASPER\",unlocked_slots:[\"COMBAT_0\"]}}";
	static final String SWORD = """
			§dHeroic Moonblade §6✪§6✪§6✪§6✪§6✪§c➌
			§7Gear Score: §d1021 §8(3540)
			§7Damage: §c+310 §e(+30) §8(+1,255.5)
			§7Strength: §c+210 §e(+30) §9(+50) §d(+16) §8(+850.5)
			§7Crit Damage: §c+70% §8(+283.5%)
			§7Bonus Attack Speed: §c+7% §9(+7%) §8(+10.5%)
			§7Intelligence: §a+455 §9(+125) §d(+20) §8(+1,842.8)
			§7Ferocity: §a+33 §8(+45.9)
			§7Gemstones: §6[§b✎§6] §5[§d⚔§5]

			§d§lUltimate Wise V§9, §9Bane of Arthropods VI, §9Champion X
			§9Cleave V, §9Critical VI, §9Cubism V
			§9Ender Slayer VI, §9Execute V, §9Experience IV
			§9Fire Aspect III, §9First Strike IV, §9Giant Killer VII
			§9Impaling III, §9Lethality VI, §9Life Steal IV
			§9Looting IV, §9Luck VI, §9Scavenger V
			§9Sharpness VII, §9Smite VII, §9Thunderlord VI
			§9Vampirism VI, §9Venomous V

			§5◆ Moonlight Rune III

			§7Deals §c+50% §7damage to tired mobs.
			§7Grants §c+1 Damage §7and §a+2
			§aIntelligence §7per Catacombs level.

			§aScroll Abilities:
			§6Ability: Moonfall §e§lRIGHT CLICK
			§7Teleport §a10 blocks§7 ahead of you,
			§7dealing §c25,850.5 §7damage to nearby
			§7enemies. Also reduces your damage
			§7taken and grants an absorption
			§7shield for §e5 §7seconds.
			§8Mana Cost: §3150
			§8Cooldown: §a5s

			§8§l* §8Co-op Soulbound §8§l*
			§d§l§ka§r §d§l§d§lMYTHIC DUNGEON SWORD §d§l§ka

			§7NPC sell: §61
			§7Bazaar: §8buy §61.2M§8  sell §61.1M
			§7Obtained: §f3 Mar 2024
			§7Est. value: §61.38B""";

	static final String DRILL_DATA = "{id:\"TEST_DRILL\",enchantments:{compact:6},compact_blocks:23456,gems:{JADE_0:\"PERFECT\",JADE_1:\"PERFECT\",AMBER_0:\"PERFECT\",TOPAZ_0:\"PERFECT\",MINING_0:\"PERFECT\",MINING_0_gem:\"AMBER\"}}";
	static final String DRILL = """
			§6Auspicious Pebble Drill
			§8Breaking Power 9

			§7Damage: §c+75
			§7Mining Speed: §a+1,580 §9(+75) §d(+310)
			§7Mining Fortune: §a+225 §9(+8) §d(+120)
			§7Mining Wisdom: §a+10
			§7Gemstones: §6[§a☘§6] §6[§a☘§6] §6[§6⸕§6] §6[§e✧§6] §6[§6✦§6]

			§9Compact VI, §9Efficiency X, §9Experience IV
			§9Fortune IV, §9Pristine V, §9Smelting Touch I

			§7Fuel Tank: §cNot Installed
			§7Increases fuel capacity with part
			§7installed.

			§7Fuel: §22,250§8/3k

			§6Ability: Mining Speed Boost  §e§lRIGHT CLICK
			§7Grants §a+300% §6⸕ Mining Speed §7for
			§7§a20s§7.
			§8Cooldown: §a120s

			§8This item can be reforged!
			§6§lLEGENDARY DRILL""";

	static final String BOOTS = """
			§6Ancient Night Boots §6✪✪✪§8✪✪
			§7Gear Score: §d722 §8(1980)
			§7Health: §a+255 §e(+60) §8(+1,032.8)
			§7Defense: §a+147 §e(+30) §8(+595.4)
			§7Crit Damage: §a+31% §9(+28%) §8(+42%)
			§7Speed: §a+10
			§7Gemstones: §9[§c❤§9] §8[§8❈§8]

			§d§lLegion V§9, §9Growth VI, §9Protection VI
			§9Depth Strider III, §9Rejuvenate V

			§6Full Set Bonus: Night Shift §7(2/4)
			§7Reduces the damage you take from
			§7tired mobs by §c10%§7 per player on
			§7your team, up to §c40%§7.

			§4❣ §cRequires §aThe Catacombs Floor VII
			§cCompletion§c.
			§8§l* §8Co-op Soulbound §8§l*
			§6§lLEGENDARY DUNGEON BOOTS""";

	static final String RELIC_DATA = "{id:\"PAPER_RELIC\",gems:{JADE_0:\"PERFECT\",AMBER_0:\"FLAWLESS\",TOPAZ_0:\"PERFECT\",SAPPHIRE_0:\"FINE\",AMETHYST_0:\"FLAWED\",JASPER_0:\"PERFECT\","
			+ "RUBY_0:\"PERFECT\",OPAL_0:\"ROUGH\",ONYX_0:{quality:\"PERFECT\",uuid:\"none\"},PERIDOT_0:\"PERFECT\",CITRINE_0:\"PERFECT\",AQUAMARINE_0:\"PERFECT\"}}";
	/** One slot for every kind of gemstone, in three lines under a line of their own. */
	static final String RELIC = """
			§5Paper Relic
			§7Accessory Power: §6+7
			§7Health: §a+11 §d(+11)
			§7Crit Damage: §a+3% §d(+3%)
			§7Gemstones:
			 §6[§a☘§6] §5[§6⸕§5] §6[§e✧§6] §9[§b✎§9] §a[§5❈§a]
			 §6[§d❁§6] §6[§c❤§6] §f[§f❂§f] §6[§8☠§6] §6[§2☘§6]
			 §6[§4☘§6] §6[§3☂§6]

			§dGemstone Slots §7on this item only give half the stats!

			§8Works while in Accessory Bag!
			§5§lEPIC ACCESSORY""";

	static final String PET = """
			§7[Lvl 87] §6Paper Dragon
			§8Combat Pet

			§7Strength: §a+46.5
			§7Magic Find: §a+4.3
			§7Attack Speed: §a+4%

			§6Paper Wings
			§7Grants §a+8 §f✦ Speed §7and glides over
			§7the void for §a4s§7.

			§6Folded Twice
			§7Every §a10th §7hit deals §c+25%
			§7damage.

			§6Held Item: §9Paper Clip
			§7Increases this pet's §c❁ Strength §7by
			§a10%§7.

			§7Progress to Level 88: §e41.3%
			§2§m             §f§m             §r §e412,345.6§6/§e998k

			§7§eRight-click to add this pet to your
			§emenu!

			§6§lLEGENDARY""";

	static final String MENU = """
			§aEnchanting Skill
			§7Enchant items to earn Enchanting XP
			§7in the Enchanting Table.

			§7Progress to Level XLII: §e93.8%
			§2§m                       §f§m   §r §e2,250,077.2§6/§e2.4M

			§7Rewards:
			§8+§a4% ☠ Ability Damage
			§8+§612,000 §7Coins

			§eClick to view!""";

	static final String BOOK = """
			§fEnchanted Book
			§9Sharpness VI
			§7Increases melee damage dealt by
			§a45%§7.

			§7Apply Cost: §391 Exp Levels

			§7Use this on an item in an Anvil to
			§7apply it!

			§5§lEPIC

			§7Lowest BIN: §62.1M
			§7Obtained: §f12 Nov 2026""";

	static final String STONE = """
			§aEnchanted Pebble
			§8Collection Item

			§a§lUNCOMMON

			§7NPC sell: §664
			§7Bazaar: §8buy §6212§8  sell §6187
			§7Museum: §cnot donated""";

	static final String SHOP = """
			§9Pebble Relic
			§7Some say it was once a mountain.

			§9§lRARE ACCESSORY

			§7Cost
			§9Enchanted Pebble §8x64 §c✖
			§d1,000 Paper Essence §c✖
			§650,000 Coins §a✔

			§7Est. value: §6184M
			§8  Base item §e120M§8  65.2%
			§8  5 stars §e42M§8  22.8%
			§8  3 gemstones §e22M§8  12.0%

			§eClick to trade!""";

	static final String CLOSE = "§cClose";
	static final String BLOCK = "§fPolished Granite";
	static final String BUTTON = "§fOpens the list\n§7Shift for all pages";
}
