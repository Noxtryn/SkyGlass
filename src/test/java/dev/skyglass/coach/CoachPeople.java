package dev.skyglass.coach;

import java.util.Map;

/** Made-up profiles for the coach's tests and pictures: nobody's numbers. */
final class CoachPeople {
	private CoachPeople() {
	}

	private static CoachFacts skills(CoachFacts f, double... levels) {
		for (int i = 0; i < CoachFacts.SKILLS.length; i++) f.put("skill." + CoachFacts.SKILLS[i], levels[i]);
		return f;
	}

	private static CoachFacts slayers(CoachFacts f, double... levels) {
		for (int i = 0; i < levels.length; i++) f.put("slayer." + CoachFacts.SLAYERS[i], levels[i]);
		return f;
	}

	private static void own(CoachFacts f, String... ids) {
		f.itemsSeen = true;
		for (String id : ids) f.items.put(id, 1L);
	}

	private static CoachFacts done(CoachFacts f) {
		CoachReader.steps(f.settle());
		return f;
	}

	/** The first evening. */
	static CoachFacts start() {
		CoachFacts f = new CoachFacts().put("level", 3.2).put("minionslots", 6).put("minions", 4).put("minions.more", 1).put("collections", 9);
		// farming, mining, combat, foraging, fishing, enchanting, alchemy, carpentry, taming, hunting
		skills(f, 4.3, 3.6, 4.8, 2.5, 0.4, 1.2, 0, 2.1, 0, 0);
		own(f, "WOOD_SWORD", "COBBLESTONE");
		f.petsSeen = true;
		f.profile = "Kiwi";
		return done(f);
	}

	/** Some weeks. */
	static CoachFacts early() {
		CoachFacts f = new CoachFacts().put("level", 22.4).put("minionslots", 11).put("minions", 62).put("minions.more", 8).put("hotm", 2.4).put("garden", 2).put("ap", 142).put("power", 1);
		skills(f, 13.2, 14.6, 13.4, 9.7, 5.2, 12.8, 6.1, 11.5, 7.9, 0);
		slayers(f, 1.6, 0, 0, 0, 0);
		own(f, "UNDEAD_SWORD", "CLEAVER", "LAPIS_ARMOR_CHESTPLATE", "MITHRIL_PICKAXE", "GRAPPLING_HOOK");
		f.petsSeen = true;
		f.pets.putAll(Map.of("SILVERFISH", 1, "BEE", 0));
		f.been.addAll(java.util.Set.of("deep", "dwarven", "park", "spider", "farming"));
		f.mayor = "Paul";
		f.profile = "Kiwi";
		return done(f);
	}

	/** Dungeons, a real drill, the first slayers done. */
	static CoachFacts mid() {
		CoachFacts f = new CoachFacts().put("level", 96.3).put("minionslots", 18).put("minions", 290).put("minions.more", 14).put("hotm", 5.35).put("hotf", 2.6).put("garden", 6).put("ap", 436)
				.put("power", 1).put("cata", 13.4).put("trophies", 0).put("timecharms", 1).put("bestiary", 28).put("bestiary.more", 3);
		skills(f, 24.4, 31.2, 26.8, 21.6, 14.9, 32.5, 19.3, 27.1, 24.7, 7.4);
		slayers(f, 5.4, 4.8, 4.1, 1.2, 0);
		own(f, "GIANT_CLEAVER", "HYPER_CLEAVER", "ASPECT_OF_THE_DRAGON", "STRONG_DRAGON_CHESTPLATE", "TITANIUM_DRILL_1", "GLACITE_CHESTPLATE", "HEAT_CHESTPLATE", "TREECAPITATOR_AXE",
				"CRYPT_DREADLORD_SWORD", "SEAL_OF_THE_FAMILY", "ENCHANTED_LAVA_BUCKET", "ASPECT_OF_THE_VOID", "RADIANT_POWER_ORB", "ANGLER_CHESTPLATE", "CHALLENGE_ROD");
		f.petsSeen = true;
		f.pets.putAll(Map.of("SILVERFISH", 4, "MITHRIL_GOLEM", 3, "WOLF", 4, "BEE", 2, "OCELOT", 3));
		f.been.addAll(java.util.Set.of("deep", "dwarven", "hollows", "park", "spider", "farming", "end", "galatea", "catacombs", "dungeon_hub", "bayou", "garden", "rift"));
		f.ticks.putAll(Map.of("maxwell", 1L, "minion-fuel", 1L, "experiments", 1L));
		f.accessories.add(new CoachFacts.Accessory("TITANIUM_RING", "Titanium Ring", "Forge · 14h", 16));
		f.mayor = "Paul";
		f.profile = "Kiwi";
		return done(f);
	}

	/** Heart of the Mountain at the top, half the slayers, low side skills. */
	static CoachFacts late() {
		CoachFacts f = new CoachFacts().put("level", 231.8).put("minionslots", 29).put("minions", 610).put("minions.more", 6).put("hotm", 9.2).put("hotf", 5.4).put("garden", 11).put("ap", 986)
				.put("power", 1).put("cata", 27.6).put("trophies", 9).put("trophies.silver", 4).put("trophies.gold", 1).put("trophies.diamond", 0).put("timecharms", 5).put("bestiary", 96)
				.put("bestiary.more", 7).put("rep", 4200).put("dojo", 4650).put("petscore", 214).put("minions.pages", 3).put("minions.xp.1", 610).put("minions.xp.2", 540).put("minions.xp.3", 390);
		skills(f, 33.5, 52.3, 41.7, 37.2, 28.6, 44.1, 24.8, 38.3, 47.2, 22.9);
		slayers(f, 7.2, 7.6, 6.9, 5.3, 2.1, 1);
		own(f, "HYPERION", "POWER_WITHER_CHESTPLATE", "TITANIUM_DRILL_4", "DIVAN_CHESTPLATE", "SORROW_CHESTPLATE", "FIG_AXE", "FLORID_ZOMBIE_SWORD", "SPIRIT_MASK", "INFINITE_SPIRIT_LEAP", "SQUASH_CHESTPLATE",
				"SALMON_CHESTPLATE_NEW", "CHAMP_ROD", "STARTER_LAVA_ROD", "ROYAL_PIGEON", "MELODY_HAIR", "TRAPPER_CREST", "WAND_OF_RESTORATION", "PLASMAFLUX_POWER_ORB");
		f.petsSeen = true;
		f.pets.putAll(Map.of("SCATHA", 4, "BAL", 3, "ENDER_DRAGON", 4, "ELEPHANT", 4, "MONKEY", 4, "BLUE_WHALE", 3, "SPIRIT", 4, "WITHER_SKELETON", 4));
		f.been.addAll(java.util.Set.of("deep", "dwarven", "hollows", "mineshaft", "park", "spider", "farming", "end", "galatea", "torrhus", "catacombs", "dungeon_hub", "bayou", "garden", "rift", "crimson",
				"safari", "winter"));
		f.accessories.add(new CoachFacts.Accessory("ARTIFACT_OF_CONTROL", "Artifact of Control", "Crafting table", 22));
		f.museumItems = 14;
		f.museumXp = 96;
		f.mayor = "Paul";
		f.events.add("Season of Jerry");
		f.profile = "Kiwi";
		return done(f);
	}

	/** Nearly everything. */
	static CoachFacts endgame() {
		CoachFacts f = late();
		f.put("level", 356.4).put("hotm", 10).put("hotf", 8).put("ap", 1620).put("cata", 44.1).put("timecharms", 8).put("dojo", 7000).put("garden", 15).put("minionslots", 33);
		f.nums.remove("minions.more");
		skills(f, 60, 60, 58.2, 57, 50, 60, 50, 50, 60, 41.3);
		slayers(f, 9, 9, 9, 8.4, 7.7, 5);
		f.next.clear();
		return done(f);
	}

	/** SkyGlass was installed a minute ago. */
	static CoachFacts unknown() {
		return done(new CoachFacts());
	}
}
