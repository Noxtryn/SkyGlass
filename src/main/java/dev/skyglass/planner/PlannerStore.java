package dev.skyglass.planner;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the planners remember ({@code config/skyglass/planner.json}): the forge goal, the Ironman goals, what you have beyond what SkyGlass
 * sees, your todos, the forge slots as last seen and today's commissions.
 */
public final class PlannerStore {
	private PlannerStore() {
	}

	/** One Ironman goal. */
	public static final class Goal {
		public String id;
		public int qty = 1;

		public Goal() {
		}

		public Goal(String id, int qty) {
			this.id = id;
			this.qty = qty;
		}
	}

	/** One of your own todos. */
	public static final class Todo {
		public String text = "";
		public boolean done;
		/** Unticked again every day. */
		public boolean daily;
		/** 1 important, 0 normal, -1 some time. */
		public int prio;

		public Todo() {
		}

		public Todo(String text, boolean daily, int prio) {
			this.text = text;
			this.daily = daily;
			this.prio = prio;
		}
	}

	/** One forge slot as the tab list showed it last. */
	public static final class Slot {
		public int number;
		public String name = "";
		/** When it is (or was) done, epoch ms; 0 when not known. */
		public long readyAt;
		public boolean empty;
	}

	public static final class Data {
		/** The item the forge planner works out. */
		public String target = "TITANIUM_DRILL_4";
		public int qty = 1;
		/** Forge slots you can use at once. */
		public int slots = 2;
		/** Quick Forge perk, percent off every forge time. */
		public int quickForge = 0;
		/** What you have beyond what SkyGlass sees (minions, island chests, ...), by SkyBlock id: added to the sacks, inventory and storage. */
		public Map<String, Long> extra = new HashMap<>();
		/** 1.43.0 kept the typed numbers here (they become {@link #extra}). */
		public Map<String, Long> have;
		/** Count what SkyGlass sees (sacks, inventory, storage). */
		public boolean autoStock = true;
		/** Parts that are not broken down (counted as one material). */
		public Set<String> stop = new HashSet<>();
		/** Goals picked lately, newest first. */
		public List<String> recent = new ArrayList<>();
		/** The Ironman goals, in the order they take from what you have. */
		public List<Goal> goals = new ArrayList<>();
		public List<Todo> todos = new ArrayList<>();
		/** The hour the day starts (daily todos untick, the commission count starts over). */
		public int dayStart = 0;
		/** Commissions a day to aim for. */
		public int commGoal = 4;
		/** The day the counters belong to ("2026-11-26"). */
		public String day = "";
		public int commToday;
		public List<Slot> forge = new ArrayList<>();
		/** When the forge slots were read from the tab list, epoch ms. */
		public long forgeSeen;
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Data data;
	private static int rev;
	private static long savedAt;
	private static boolean dirty;

	private static Path file() {
		return GlassConfig.dir().resolve("planner.json");
	}

	public static Data get() {
		if (data == null) load();
		return data;
	}

	/** Goes up with every change, so the plan is only worked out again when something changed. */
	public static int rev() {
		return rev;
	}

	private static void load() {
		Data d = null;
		try {
			Path f = file();
			if (Files.exists(f)) d = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Data.class);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Planner could not be read: {}", e.toString());
		}
		if (d == null) d = new Data();
		if (d.extra == null) d.extra = new HashMap<>();
		if (d.have != null) { // 1.43.0: the typed numbers were all you had; now they are what SkyGlass cannot see
			if (d.extra.isEmpty()) d.extra.putAll(d.have);
			d.have = null;
		}
		if (d.stop == null) d.stop = new HashSet<>();
		if (d.recent == null) d.recent = new ArrayList<>();
		if (d.goals == null) d.goals = new ArrayList<>();
		if (d.todos == null) d.todos = new ArrayList<>();
		if (d.forge == null) d.forge = new ArrayList<>();
		if (d.day == null) d.day = "";
		d.extra.values().removeIf(v -> v == null || v <= 0);
		d.recent.removeIf(id -> ForgeData.recipe(id) == null);
		d.goals.removeIf(g -> g == null || ForgeData.recipe(g.id) == null);
		for (Goal g : d.goals) g.qty = Math.max(1, Math.min(999, g.qty));
		d.todos.removeIf(t -> t == null || t.text == null || t.text.isBlank());
		if (ForgeData.recipe(d.target) == null) d.target = new Data().target;
		d.qty = Math.max(1, Math.min(999, d.qty));
		d.slots = Math.max(1, Math.min(10, d.slots));
		d.quickForge = Math.max(0, Math.min(30, d.quickForge));
		d.dayStart = Math.max(0, Math.min(23, d.dayStart));
		d.commGoal = Math.max(1, Math.min(20, d.commGoal));
		data = d;
		rev++;
	}

	/** After a change: work the plan out again and write the file. */
	public static void changed() {
		rev++;
		save();
	}

	/** A change that does not touch the plan (a todo ticked, the forge read again): written at most every few seconds. */
	public static void touched() {
		dirty = true;
		if (System.currentTimeMillis() - savedAt > 5000) save();
	}

	/** Writes what is not written yet (when the dashboard closes, now and then from the tick). */
	public static void flush() {
		if (dirty) save();
	}

	private static void save() {
		dirty = false;
		savedAt = System.currentTimeMillis();
		try {
			Files.writeString(file(), GSON.toJson(get()), StandardCharsets.UTF_8);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Planner could not be saved: {}", e.toString());
		}
	}

	/** What you typed in beyond what SkyGlass sees. */
	public static long extra(String id) {
		Long v = get().extra.get(id);
		return v == null ? 0 : v;
	}

	public static void setExtra(String id, long n) {
		if (n <= 0) get().extra.remove(id);
		else get().extra.put(id, Math.min(n, 999_999_999_999L));
		changed();
	}

	/** What you have of an item: what SkyGlass sees (when switched on) plus what you typed in. */
	public static long have(String id) {
		return (get().autoStock ? Stock.seen(id) : 0) + extra(id);
	}

	/** Everything you have, by id (see {@link #have(String)}). */
	public static Map<String, Long> haveAll() {
		Map<String, Long> m = new HashMap<>(get().autoStock ? Stock.seen() : Map.of());
		for (Map.Entry<String, Long> e : get().extra.entrySet()) m.merge(e.getKey(), e.getValue(), Long::sum);
		return m;
	}

	/** Changes whenever {@link #haveAll()} or the planner's own data changes: the key for cached plans. */
	public static long planKey() {
		return ((long) rev << 32) | (get().autoStock ? Stock.version() & 0xFFFFFFFFL : 0);
	}

	/** Makes {@code id} the forge goal and puts it at the front of the recent ones. */
	public static void setTarget(String id) {
		Data d = get();
		if (ForgeData.recipe(id) == null) return;
		if (!id.equals(d.target)) d.qty = 1;
		d.target = id;
		d.recent.remove(id);
		d.recent.add(0, id);
		while (d.recent.size() > 8) d.recent.remove(d.recent.size() - 1);
		changed();
	}

	/** Adds a goal (or more of one that is there already). */
	public static void addGoal(String id, int qty) {
		if (ForgeData.recipe(id) == null) return;
		for (Goal g : get().goals) {
			if (g.id.equals(id)) {
				g.qty = Math.min(999, g.qty + Math.max(1, qty));
				changed();
				return;
			}
		}
		get().goals.add(new Goal(id, Math.max(1, Math.min(999, qty))));
		changed();
	}

	// ------------------------------------------------------------------------------------------------ the day --

	/** Today, by your clock, with the day starting at {@link Data#dayStart}. */
	public static String today() {
		return LocalDateTime.now().minusHours(get().dayStart).toLocalDate().toString();
	}

	/** A new day: daily todos untick, the commissions count starts over. */
	public static void rollDay() {
		Data d = get();
		String now = today();
		if (now.equals(d.day)) return;
		boolean first = d.day.isEmpty();
		d.day = now;
		if (!first) {
			d.commToday = 0;
			for (Todo t : d.todos) if (t.daily) t.done = false;
		}
		touched();
	}
}
