package dev.skyglass.events;

import java.util.List;

enum DianaRollLoot {
	CHAMPION("Minos Champion", 3000, "MINOS_RELIC", "ANCIENT_CLAW", "ENCHANTED_GOLD", "MINOS_RELIC", "DYE_MYTHOLOGICAL"),
	MINOTAUR("Minotaur", 3000, "DAEDALUS_STICK", "ANCIENT_CLAW", "ENCHANTED_GOLD", "DAEDALUS_STICK", "DYE_MYTHOLOGICAL"),
	SPHINX("Sphinx", 5000, null, "ANCIENT_CLAW", "ENCHANTED_GOLD", "ENCHANTED_ANCIENT_CLAW", "BRAIN_FOOD", DianaRewards.LOOTING, "DYE_MYTHOLOGICAL"),
	INQUISITOR("Minos Inquisitor", 5000, null, "ANCIENT_CLAW", "ENCHANTED_GOLD", "ENCHANTED_ANCIENT_CLAW", DianaRewards.CHIMERA, "DYE_MYTHOLOGICAL"),
	MANTICORE("Manticore", 5000, null, "ANCIENT_CLAW", "ENCHANTED_GOLD", "ENCHANTED_ANCIENT_CLAW", "FATEFUL_STINGER", "MANTI_CORE", "DYE_MYTHOLOGICAL"),
	KING("King Minos", 5000, null, "ANCIENT_CLAW", "ENCHANTED_GOLD", "ENCHANTED_ANCIENT_CLAW", "CROWN_OF_GREED", "SHIMMERING_WOOL", "DYE_MYTHOLOGICAL");

	final String name, trigger;
	final long duration;
	final List<String> pool;

	DianaRollLoot(String name, long duration, String trigger, String... pool) {
		this.name = name;
		this.duration = duration;
		this.trigger = trigger;
		this.pool = List.of(pool);
	}

	static DianaRollLoot named(String text) {
		if (text == null) return null;
		for (var mob : values()) if (text.contains(mob.name)) return mob;
		return null;
	}

	static DianaRollLoot uniqueDrop(String item) {
		DianaRollLoot result = null;
		for (var mob : values()) {
			if (!mob.pool.contains(item)) continue;
			if (result != null) return null;
			result = mob;
		}
		return result;
	}

	static boolean eligible(String id) {
		for (var mob : values()) if (mob.pool.contains(id)) return true;
		return false;
	}
}
