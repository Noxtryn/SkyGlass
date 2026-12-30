package dev.skyglass.data;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Which stone gives which reforge (25.12.2026, for the estimated value): the reforge as an item's data names it ({@code modifier}) and the
 * stone's id. Facts of the game, put together from its item list; a reforge the Blacksmith gives is not here, it costs next to nothing.
 */
public final class ReforgeStones {
	private ReforgeStones() {
	}

	private static final String TABLE = """
			ambered AMBER_MATERIAL
			ancient PRECURSOR_GEAR
			aotestone AOTE_STONE
			auspicious ROCK_GEMSTONE
			beady BEADY_EYES
			blazing BLAZEN_SPHERE
			blessed BLESSED_FRUIT
			bloodshot SHRIVELED_CORNEA
			bloodsoaked PRESUMED_GALLON_OF_RED_PAINT
			blooming FLOWERING_BOUQUET
			bountiful GOLDEN_BALL
			bulky BULKY_STONE
			bustling SKYMART_BROCHURE
			buzzing CLIPPED_WINGS
			calcified CALCIFIED_HEART
			candied CANDY_CORN
			chomp KUUDRA_MANDIBLE
			coldfused ENTROPY_SUPPRESSOR
			cubic MOLTEN_CUBE
			deepfried HASHBROWN
			dimensional TITANIUM_TESSERACT
			dirty DIRT_BOTTLE
			earthy LARGE_WALNUT
			empowered SADAN_BROOCH
			erudite DAEDALUS_NOTES
			fabled DRAGON_CLAW
			fanged FULL_JAW_FANGING_KIT
			festive FROZEN_BAUBLE
			fleet DIAMONITE
			fortified METEOR_SHARD
			fruitful ONYX
			geometric GEOMETRIC_ODDITY
			giant GIANT_TOOTH
			gilded MIDAS_JEWEL
			glacial FRIGID_HUSK
			glistening SHINY_PRISM
			groovy MANGROVE_GEM
			headstrong SALMON_OPAL
			heated HOT_STUFF
			hyper ENDSTONE_GEODE
			jaded JADERALD
			jerry JERRY_STONE
			jerrys JERRY_STONE
			knowledgeable WATERMENS_ENCYCLOPEDIA
			lively LIVING_ALLOY
			loving RED_SCARF
			lucky LUCKY_DICE
			lunar MOONSTONE
			lustrous GLEAMING_CRYSTAL
			magnetic LAPIS_CRYSTAL
			majestic MORNING_DEW
			mantid MANTID_CLAW
			marshy MARSHROOM
			mithraic PURE_MITHRIL
			moil MOIL_LOG
			moonglade MOONGLADE_JEWEL
			mossy OVERGROWN_GRASS
			necrotic NECROMANCER_BROOCH
			overpriced OVERPRICED_DRINK
			oxidizing OXIDIZING_SUBSTANCE
			perfect DIAMOND_ATOM
			pitchin PITCHIN_KOI
			polished CROSSGUARD_POLISH
			precise OPTICAL_LENS
			refined REFINED_AMBER
			reinforced RARE_DIAMOND
			renowned DRAGON_HORN
			ridiculous RED_NOSE
			rooted BURROWING_SPORES
			royal DWARVEN_TREASURE
			salty SALT_CUBE
			scraped POCKET_ICEBERG
			slimy SLIMERALD
			slippery BLADE_OIL
			snowy TERRY_SNOWGLOBE
			spiked DRAGON_SCALE
			spiritual SPIRIT_DECOY
			squeaky SQUEAKY_TOY
			stellar PETRIFIED_STARFALL
			sticky EXTREMELY_MILD_ADHESIVE
			stiff HARDENED_WOOD
			strengthened SEARING_STONE
			submerged DEEP_SEA_ORB
			sunny SUNSTONE
			suspicious SUSPICIOUS_VIAL
			tangled GORDIAN_KNOT
			thorny BLOOMING_THORNS
			toil TOIL_LOG
			trashy OVERFLOWING_TRASH_CAN
			treacherous RUSTY_ANCHOR
			undead PREMIUM_FLESH
			warped AOTE_STONE
			waxed BLAZE_WAX
			withered WITHER_BLOOD
			""";
	private static final Map<String, String> BY_REFORGE = new HashMap<>();

	static {
		for (String line : TABLE.split("\n")) {
			int cut = line.indexOf(' ');
			if (cut > 0) BY_REFORGE.put(line.substring(0, cut), line.substring(cut + 1).strip());
		}
	}

	/** The id of the stone an item got its reforge from ("fabled" -> "DRAGON_CLAW"), or null for one from the Blacksmith and none at all. */
	public static String of(String modifier) {
		if (modifier == null || modifier.isEmpty()) return null;
		return BY_REFORGE.get(modifier.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "")); // "blood_shot" and "bloodshot" are the same one
	}
}
