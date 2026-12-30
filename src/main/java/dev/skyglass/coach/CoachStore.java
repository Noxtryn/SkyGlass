package dev.skyglass.coach;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * What the coach remembers ({@code config/skyglass/coach.json}), for each SkyBlock profile by its name: the numbers it read in menus (and
 * those you typed in), what you ticked, the steps you do not want to see for a while, the goals you follow, your focus and the islands you
 * were on. It stays on your PC.
 */
final class CoachStore {
	private CoachStore() {
	}

	/** A number: its value, when it was read, and whether you typed it. */
	static final class Value {
		double n;
		long at;
		boolean typed;

		Value() {
		}

		Value(double n, long at, boolean typed) {
			this.n = n;
			this.at = at;
			this.typed = typed;
		}
	}

	/** One profile. */
	static final class Profile {
		Map<String, Value> nums = new TreeMap<>();
		/** A number is at least this ("cata" 24: you were on Floor 7). */
		Map<String, Double> mins = new TreeMap<>();
		/** Ticked by hand: name -> when. */
		Map<String, Long> ticks = new TreeMap<>();
		/** Steps out of sight: id -> until when. */
		Map<String, Long> hidden = new TreeMap<>();
		/** Goals you follow, the last one first. */
		List<String> goals = new ArrayList<>();
		/** The area you want to see first ("" - none). */
		String focus = "";
		/** Islands you were on: name -> when last. */
		Map<String, Long> been = new TreeMap<>();
		/** The day the daily ticks belong to, and what is ticked of it. */
		String day = "";
		List<String> daily = new ArrayList<>();
	}

	static final class Data {
		Map<String, Profile> profiles = new TreeMap<>();
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Data data;
	private static boolean dirty;
	private static int version;
	/** Tests and the look pictures never touch the file. */
	private static boolean memoryOnly;

	private static Path file() {
		return GlassConfig.dir().resolve("coach.json");
	}

	/** For tests: everything in memory, empty. */
	static void memory() {
		memoryOnly = true;
		data = new Data();
		version++;
	}

	private static Data all() {
		if (data != null) return data;
		Data d = null;
		try {
			if (Files.isRegularFile(file())) d = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), Data.class);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("The coach's notes could not be read: {}", e.toString());
			keep();
		}
		if (d == null) d = new Data();
		if (d.profiles == null) d.profiles = new TreeMap<>();
		d.profiles.values().removeIf(java.util.Objects::isNull);
		d.profiles.values().forEach(CoachStore::whole);
		data = d;
		return d;
	}

	/** A file nobody can read is put aside, not written over. */
	private static void keep() {
		try {
			Files.move(file(), file().resolveSibling("coach-unreadable.json"), StandardCopyOption.REPLACE_EXISTING);
		} catch (Exception ignored) {
			// then it is written over with the next change
		}
	}

	/** An older or half file: what is missing is empty. */
	private static void whole(Profile p) {
		if (p.nums == null) p.nums = new TreeMap<>();
		if (p.mins == null) p.mins = new TreeMap<>();
		if (p.ticks == null) p.ticks = new TreeMap<>();
		if (p.hidden == null) p.hidden = new TreeMap<>();
		if (p.goals == null) p.goals = new ArrayList<>();
		if (p.focus == null) p.focus = "";
		if (p.been == null) p.been = new TreeMap<>();
		if (p.day == null) p.day = "";
		if (p.daily == null) p.daily = new ArrayList<>();
		p.nums.values().removeIf(java.util.Objects::isNull);
	}

	/** The profile of this name (made when it is new). */
	static Profile profile(String name) {
		return all().profiles.computeIfAbsent(name == null || name.isBlank() ? "default" : name.toLowerCase(java.util.Locale.ROOT), k -> new Profile());
	}

	/** Goes up with every change: the plan is worked out again only then. */
	static int version() {
		return version;
	}

	static void changed() {
		version++;
		dirty = true;
	}

	/** A number read in a menu; one you typed gives way to it. */
	static void put(String profile, String key, double n) {
		if (Double.isNaN(n)) return;
		Profile p = profile(profile);
		Value v = p.nums.get(key);
		if (v != null && v.n == n && !v.typed) return;
		p.nums.put(key, new Value(n, System.currentTimeMillis(), false));
		changed();
	}

	/** A number you typed in; a negative one takes it away again. */
	static void type(String profile, String key, double n) {
		Profile p = profile(profile);
		if (n < 0) p.nums.remove(key);
		else p.nums.put(key, new Value(n, System.currentTimeMillis(), true));
		changed();
	}

	static void least(String profile, String key, double n) {
		Profile p = profile(profile);
		if (p.mins.getOrDefault(key, 0.0) >= n) return;
		p.mins.put(key, n);
		changed();
	}

	/** You are on this island now; written when it is new, else at most once a day. */
	static void visit(String profile, String island) {
		Profile p = profile(profile);
		long now = System.currentTimeMillis();
		Long last = p.been.get(island);
		if (last != null && now - last < 86_400_000L) return;
		p.been.put(island, now);
		if (last == null) changed();
		else dirty = true;
	}

	static void tick(String profile, String name, boolean on) {
		Profile p = profile(profile);
		if (on) p.ticks.put(name, System.currentTimeMillis());
		else p.ticks.remove(name);
		changed();
	}

	static void hide(String profile, String step, long until) {
		profile(profile).hidden.put(step, until);
		changed();
	}

	/** Follows a goal or lets it go. */
	static void follow(String profile, String goal) {
		Profile p = profile(profile);
		if (!p.goals.remove(goal)) p.goals.add(0, goal);
		changed();
	}

	/** Whether this is ticked for today ({@code day} "2026-12-24"); a new day starts empty. */
	static boolean today(String profile, String day, String id) {
		Profile p = profile(profile);
		return day.equals(p.day) && p.daily.contains(id);
	}

	static void tickToday(String profile, String day, String id) {
		Profile p = profile(profile);
		if (!day.equals(p.day)) {
			p.day = day;
			p.daily.clear();
		}
		if (!p.daily.remove(id)) p.daily.add(id);
		changed();
	}

	/** Writes what changed (now and then from the tick, when the window closes and when the game ends). */
	static void flush() {
		if (!dirty || memoryOnly) return;
		dirty = false;
		try {
			Path f = file(), part = f.resolveSibling("coach.json.part");
			Files.createDirectories(f.getParent());
			Files.writeString(part, GSON.toJson(all()), StandardCharsets.UTF_8);
			try {
				Files.move(part, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (java.nio.file.AtomicMoveNotSupportedException e) {
				Files.move(part, f, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("The coach's notes could not be written: {}", e.toString());
		}
	}

	/** What a profile holds, copied into the facts. */
	static void into(CoachFacts f, Profile p) {
		p.nums.forEach((k, v) -> {
			if (f.nums.containsKey(k)) return; // what the game shows right now goes first
			f.nums.put(k, v.n);
			if (v.typed) f.typed.add(k);
		});
		p.mins.forEach(f::least);
		f.ticks.putAll(p.ticks);
		f.been.addAll(p.been.keySet());
	}

	static Map<String, Long> hidden(Profile p, long now) {
		Map<String, Long> out = new HashMap<>();
		p.hidden.forEach((k, v) -> {
			if (v > now) out.put(k, v);
		});
		return out;
	}
}
