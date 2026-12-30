package dev.skyglass.coach;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * What the coach knows about a profile at one moment: numbers by their key ("skill.mining", "hotm", "ap"), items and pets, what you ticked,
 * the islands you were on, the events running and the mayor. Plain data, so the plan can be tested without the game. A number that is
 * missing is not known - that is not the same as 0.
 */
public final class CoachFacts {
	/** The skills whose average the game shows (Runecrafting, Social and Dungeoneering are not in it). */
	static final String[] SKILLS = {"farming", "mining", "combat", "foraging", "fishing", "enchanting", "alchemy", "carpentry", "taming", "hunting"};
	static final String[] SLAYERS = {"zombie", "spider", "wolf", "enderman", "blaze", "vampire"};

	/** The numbers known, and those known to be at least something (you were on Floor 7: Catacombs 24 or more). */
	final Map<String, Double> nums = new TreeMap<>(), mins = new HashMap<>();
	/** Where a number was typed in by hand: it shows as yours and can be changed. */
	final Set<String> typed = new HashSet<>();
	/** What you own by SkyBlock id; pets by type with the rarest one ("SCATHA" -> 4 for legendary). */
	final Map<String, Long> items = new HashMap<>();
	final Map<String, Integer> pets = new HashMap<>();
	/** Your storage was seen at least once: an item not in it counts as not owned. */
	boolean itemsSeen, petsSeen;
	/** Ticked by hand: name -> when. */
	final Map<String, Long> ticks = new HashMap<>();
	/** The next step of a number: "skill.alchemy" -> level 15 with 12,400 XP missing. */
	final Map<String, Next> next = new HashMap<>();
	/** What can be made right now from what you have. */
	final Set<String> makeable = new HashSet<>();
	/** The next accessories, the best first. */
	final java.util.List<Accessory> accessories = new java.util.ArrayList<>();
	/** Museum items you own and have not donated: how many, and their SkyBlock XP. */
	int museumItems, museumXp;
	/** Islands you were on ("dwarven", "end"). */
	final Set<String> been = new HashSet<>();
	/** Events running now, as the calendar names them, and the mayor ("" - not known). */
	final Set<String> events = new HashSet<>();
	String mayor = "";
	String profile = "";

	/** A number to reach and what is missing for it (XP). */
	record Next(int to, double left) {
	}

	/** An accessory you do not have: what it adds, and how to get it. */
	record Accessory(String id, String name, String how, int power) {
	}

	/** A number, or NaN while it is not known. */
	public double num(String key) {
		Double v = nums.get(key);
		return v == null ? Double.NaN : v;
	}

	/** What a number is at least: itself when known, else what other things say about it; 0 when nothing does. */
	public double atLeast(String key) {
		Double v = nums.get(key);
		if (v != null) return v;
		return mins.getOrDefault(key, 0.0);
	}

	public boolean knows(String key) {
		return nums.containsKey(key);
	}

	/** A number read somewhere; NaN is ignored. */
	CoachFacts put(String key, double value) {
		if (!Double.isNaN(value)) nums.put(key, value);
		return this;
	}

	/** A number that is this much or more. */
	CoachFacts least(String key, double value) {
		mins.merge(key, value, Math::max);
		return this;
	}

	long owns(String id) {
		Long n = items.get(id);
		if (n == null) n = items.get("STARRED_" + id); // a dungeon item upgraded with a star chest keeps its name in front
		return n == null ? 0 : n;
	}

	/** One number for everything in it: two readings with the same one say the same, so nothing has to be worked out again. */
	int digest() {
		return java.util.Objects.hash(nums, mins, typed, items, pets, itemsSeen, petsSeen, ticks, next, makeable, accessories, museumItems, museumXp, been, events, mayor, profile);
	}

	/** What follows from the rest: the skill average, and the islands a number proves you were on. Call once when everything is in. */
	CoachFacts settle() {
		if (!nums.containsKey("skillavg")) {
			double sum = 0;
			for (String s : SKILLS) sum += num("skill." + s); // one that is missing makes it NaN
			put("skillavg", sum / SKILLS.length);
		}
		if (atLeast("hotm") >= 1) been.add("dwarven");
		if (been.contains("dwarven")) been.add("deep");
		if (atLeast("hotf") >= 1) been.add("galatea");
		if (atLeast("cata") >= 1) been.add("catacombs");
		if (atLeast("garden") >= 1) been.add("garden");
		if (atLeast("rep") >= 1 || atLeast("trophies") >= 1) been.add("crimson");
		if (atLeast("timecharms") >= 1) been.add("rift");
		// what has to be there to have been somewhere (the game's own doors)
		if (been.contains("hollows")) least("hotm", 3);
		if (been.contains("mineshaft")) least("hotm", 5);
		if (been.contains("end")) least("skill.combat", 12);
		if (been.contains("catacombs")) least("cata", 1);
		if (been.contains("crimson")) least("skill.combat", 22);
		if (been.contains("galatea")) least("skill.foraging", 12);
		if (been.contains("torrhus")) least("hotf", 4);
		if (been.contains("safari")) least("skill.hunting", 15);
		if (been.contains("garden")) least("garden", 1);
		if (been.contains("rift")) least("level", 12);
		return this;
	}
}
