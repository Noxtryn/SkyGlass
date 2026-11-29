package dev.skyglass.combat;

import dev.skyglass.board.BoardTracker;
import dev.skyglass.board.SlayerCalc;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.planner.ForgeData;
import dev.skyglass.planner.ForgePlan;
import dev.skyglass.planner.Ironman;
import dev.skyglass.planner.PlannerStore;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What you slay for (1.57.16): one item per slayer ("/sg goal Overflux Power Orb"), shown in the slayer card with the steps of its
 * recipe - what the recipe asks for, then the raw materials still missing, each with how many you have (sacks, storage, inventory)
 * and how many it takes. A drop that is one of the goal's rare pieces gets the big show. The recipes are the planner's (ForgeData,
 * NotEnoughUpdates-REPO); nothing is ever bought (Ironman).
 */
public final class SlayerGoal {
	private SlayerGoal() {
	}

	/** One step: the item, how many you have and how many it takes. */
	public record Step(String id, String name, long have, long need) {
		public boolean done() {
			return have >= need;
		}

		public float frac() {
			return need <= 0 ? 1f : (float) Math.min(1.0, have / (double) need);
		}
	}

	/**
	 * The goal with its steps; {@code frac}: how far all of it is; {@code missing}: how many of the slayer's own material (Wolf Tooth)
	 * are still to come, 0 when the goal takes none or all are there.
	 */
	public record View(String id, String name, List<Step> steps, float frac, long missing) {
	}

	// ----------------------------------------------------------------------------- the slayer's own material --

	/** What every boss of a slayer drops, the thing its recipes are made of. */
	public static String material(SlayerHelper.Kind k) {
		return switch (k) {
			case REVENANT -> "REVENANT_FLESH";
			case TARANTULA -> "TARANTULA_WEB";
			case SVEN -> "WOLF_TOOTH";
			case VOID -> "NULL_SPHERE";
			case INFERNO -> "DERELICT_ASHE";
			case VAMPIRE -> "COVEN_SEAL";
			default -> null;
		};
	}

	/** How many of its material a boss drops on average, by tier (the middle of what SkyBlock gives); 0: not known. */
	private static double tableDrop(SlayerHelper.Kind k, int tier) {
		double[] t = switch (k) {
			case REVENANT -> new double[] {2, 13.5, 40, 57, 63.5};
			case TARANTULA -> new double[] {2, 13.5, 38, 58, 62};
			case SVEN, INFERNO -> new double[] {2, 13.5, 40, 57};
			case VOID -> new double[] {2.5, 19, 70, 130};
			default -> new double[0];
		};
		return tier >= 1 && tier <= t.length ? t[tier - 1] : 0;
	}

	/** Counted while you slay: bosses slain and the material that came into your sacks, per kind and tier ("SVEN_4"). */
	private static final java.util.Map<String, long[]> SEEN = new java.util.HashMap<>();

	private static String nowKey() {
		SlayerCalc.Info in = BoardTracker.slayer.info();
		if (in == null || in.type() == null) return null;
		return SlayerHelper.kindOf(in.type().boss).name() + "_" + in.tier();
	}

	/** A boss is slain ("SLAYER QUEST COMPLETE!"). */
	public static void onBoss() {
		String key = nowKey();
		if (key != null) SEEN.computeIfAbsent(key, x -> new long[2])[0]++;
	}

	/** A "[Sacks]" line: what came in of the material of the slayer you are on. */
	public static void onSack(String name, long delta) {
		if (delta <= 0 || name == null) return;
		SlayerCalc.Info in = BoardTracker.slayer.info();
		if (in == null || in.type() == null) return;
		String mat = material(SlayerHelper.kindOf(in.type().boss));
		if (mat == null || !ForgeData.name(mat).equalsIgnoreCase(name.strip())) return;
		String key = nowKey();
		if (key != null) SEEN.computeIfAbsent(key, x -> new long[2])[1] += delta;
	}

	/**
	 * How many of its material one boss gives you: what you really got this session once three bosses are slain (your own numbers,
	 * whatever your gear), else the table. {@code [0]} the number (0: unknown), {@code [1]} 1 when it was measured.
	 */
	public static double[] perBoss(SlayerHelper.Kind k, int tier) {
		long[] s = SEEN.get(k.name() + "_" + tier);
		if (s != null && s[0] >= 3 && s[1] > 0) return new double[] {s[1] / (double) s[0], 1};
		return new double[] {tableDrop(k, tier), 0};
	}

	// ------------------------------------------------------------------------------------- choosing the goal --

	private static final java.util.Map<SlayerHelper.Kind, List<String>> CHOICES = new java.util.EnumMap<>(SlayerHelper.Kind.class);

	/** Everything that is made of a slayer's material (minions and sacks left out), by name. */
	public static List<String> choices(SlayerHelper.Kind k) {
		return CHOICES.computeIfAbsent(k, x -> {
			String mat = material(x);
			List<String> out = new ArrayList<>();
			if (mat == null) return out;
			java.util.Map<String, Boolean> memo = new java.util.HashMap<>();
			for (String id : ForgeData.targets()) {
				if (id.contains("_GENERATOR_") || id.endsWith("_SLAYER_SACK") || id.equals(mat)) continue;
				if (uses(id, mat, memo, 0)) out.add(id);
			}
			return out;
		});
	}

	private static boolean uses(String id, String mat, java.util.Map<String, Boolean> memo, int depth) {
		if (id.equals(mat)) return true;
		Boolean known = memo.get(id);
		if (known != null) return known;
		ForgeData.Recipe r = ForgeData.recipe(id);
		if (r == null || depth > 12) return false;
		memo.put(id, false); // a recipe that leads back to itself ends here
		boolean yes = false;
		for (ForgeData.Ing i : r.inputs()) {
			if (uses(i.id(), mat, memo, depth + 1)) {
				yes = true;
				break;
			}
		}
		memo.put(id, yes);
		return yes;
	}

	/** The menu of the settings: "None", then the choices by name. */
	public static String[] names(SlayerHelper.Kind k) {
		List<String> c = choices(k);
		String[] out = new String[c.size() + 1];
		out[0] = "None";
		for (int i = 0; i < c.size(); i++) out[i + 1] = ForgeData.name(c.get(i));
		return out;
	}

	public static int index(SlayerHelper.Kind k) {
		String id = idFor(k);
		return id == null ? 0 : Math.max(0, choices(k).indexOf(id) + 1);
	}

	public static void pick(SlayerHelper.Kind k, int i) {
		List<String> c = choices(k);
		GlassConfig.get().slayerGoals.put(k.name(), i >= 1 && i <= c.size() ? c.get(i - 1) : "");
		viewKey = -1;
	}

	private static final int MAX_STEPS = 6;
	private static View view;
	private static String viewFor = "";
	private static long viewKey = -1;

	/** The goal a slayer starts with when none was chosen (the piece most players slay it for); null: none. */
	private static String preset(SlayerHelper.Kind k) {
		return k == SlayerHelper.Kind.SVEN ? "OVERFLUX_POWER_ORB" : null;
	}

	/** The id of the goal for a slayer; null when there is none (or it was switched off). */
	public static String idFor(SlayerHelper.Kind k) {
		if (k == null) return null;
		String id = GlassConfig.get().slayerGoals.get(k.name());
		if (id == null) id = preset(k);
		return id == null || id.isEmpty() || !ForgeData.known(id) ? null : id;
	}

	/** The goal of a slayer with its steps, worked out again only when what you have changed. */
	public static View view(SlayerHelper.Kind k) {
		String id = idFor(k);
		if (id == null) return null;
		long key = PlannerStore.planKey();
		if (view != null && id.equals(viewFor) && key == viewKey) return view;
		viewFor = id;
		viewKey = key;
		view = build(id, material(k));
		return view;
	}

	private static View build(String id, String mat) {
		List<Step> steps = new ArrayList<>();
		if (ForgeData.recipe(id) == null) { // a drop, nothing to make: have it or not
			steps.add(new Step(id, ForgeData.name(id), PlannerStore.have(id), 1));
			return new View(id, ForgeData.name(id), steps, steps.get(0).frac(), 0);
		}
		ForgePlan p = Ironman.plan(new PlannerStore.Goal(id, 1));
		Set<String> seen = new LinkedHashSet<>();
		// what the recipe itself asks for, in its order
		for (ForgePlan.Node n : p.root.kids) {
			if (n.id.equals(ForgeData.COINS) || !seen.add(n.id)) continue;
			ForgePlan.Line l = line(p, n.id);
			long need = l != null ? Math.max(1, l.fullNeed()) : Math.max(1, n.need);
			long have = l != null && l.missing() == 0 ? need : Math.min(need, PlannerStore.have(n.id));
			steps.add(new Step(n.id, ForgeData.name(n.id), have, need));
		}
		// then the raw materials still missing, the most missing first
		for (ForgePlan.Line l : p.raws) {
			if (steps.size() >= MAX_STEPS) break;
			if (l.missing() <= 0 || l.id.equals(ForgeData.COINS) || !seen.add(l.id)) continue;
			steps.add(new Step(l.id, ForgeData.name(l.id), l.covered(), Math.max(1, l.fullNeed())));
		}
		if (steps.size() > MAX_STEPS) steps = new ArrayList<>(steps.subList(0, MAX_STEPS));
		float sum = 0;
		for (Step s : steps) sum += s.frac();
		ForgePlan.Line m = mat == null ? null : line(p, mat);
		return new View(id, ForgeData.name(id), steps, steps.isEmpty() ? 0f : sum / steps.size(), m == null ? 0 : m.missing());
	}

	private static ForgePlan.Line line(ForgePlan p, String id) {
		for (ForgePlan.Line l : p.parts) if (l.id.equals(id)) return l;
		for (ForgePlan.Line l : p.raws) if (l.id.equals(id)) return l;
		return null;
	}

	/** A drop while slaying: one of the goal's rare pieces (the goal itself, or a part it takes one or two of) gets the big show. */
	public static void onDrop(String id, String item, ItemStack pic) {
		if (id == null) return;
		SlayerCalc.Info in = BoardTracker.slayer.info();
		if (in == null || in.type() == null) return;
		SlayerHelper.Kind k = SlayerHelper.kindOf(in.type().boss);
		String goal = idFor(k);
		if (goal == null) return;
		boolean hit = id.equals(goal);
		if (!hit && ForgeData.recipe(goal) != null) {
			ForgePlan p = Ironman.plan(new PlannerStore.Goal(goal, 1));
			ForgePlan.Line l = line(p, id);
			hit = l != null && l.fullNeed() <= 2 && ForgeData.recipe(id) == null;
		}
		if (!hit) return;
		String sub = id.equals(goal) ? "your goal - you got it!" : "for your " + ForgeData.name(goal);
		LuckShow.goal(item.toUpperCase(Locale.ROOT), sub, 0xFFC93A, pic != null ? pic : Icons.of(id));
		viewKey = -1;
	}

	/** "/sg goal <item>": the goal of the slayer you are on (or were last on). "off" takes it away, nothing after it says what it is. */
	public static String command(String arg) {
		SlayerCalc.Info in = BoardTracker.slayer.info();
		SlayerHelper.Kind k = in != null && in.type() != null ? SlayerHelper.kindOf(in.type().boss) : null;
		if (k == null || k == SlayerHelper.Kind.OTHER) return "Start a slayer quest first: the goal belongs to that slayer.";
		GlassConfig cfg = GlassConfig.get();
		String a = arg == null ? "" : arg.strip();
		if (a.isEmpty()) {
			String id = idFor(k);
			return id == null ? "No goal for this slayer. /sg goal <item name>" : "Goal: " + ForgeData.name(id) + ". /sg goal off takes it away.";
		}
		if (a.equalsIgnoreCase("off") || a.equalsIgnoreCase("none")) {
			cfg.slayerGoals.put(k.name(), "");
			GlassConfig.save();
			viewKey = -1;
			return "No goal for this slayer any more.";
		}
		String id = ForgeData.idOf(a);
		if (id == null && ForgeData.known(a.toUpperCase(Locale.ROOT).replace(' ', '_'))) id = a.toUpperCase(Locale.ROOT).replace(' ', '_');
		if (id == null) return "No item called \"" + a + "\". Write its name as SkyBlock shows it.";
		cfg.slayerGoals.put(k.name(), id);
		GlassConfig.save();
		viewKey = -1;
		return "Goal: " + ForgeData.name(id) + ".";
	}
}
