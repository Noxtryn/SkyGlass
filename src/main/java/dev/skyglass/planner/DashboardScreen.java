package dev.skyglass.planner;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardTracker;
import dev.skyglass.board.HotmCalc;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.gui.Anim;
import dev.skyglass.gui.Fuzzy;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Logo;
import dev.skyglass.gui.SearchField;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/**
 * The SkyGlass dashboard ({@code /sg dashboard}) with three tabs:
 * <ul>
 * <li><b>Forge planner</b> - every item with a forge or crafting recipe on the left; on the right the chosen goal with its amount, your
 * forge slots and Quick Forge, the forge time, and three views: the recipe tree (fold it open, right click a part to keep it whole), the
 * materials and the steps.</li>
 * <li><b>Ironman</b> - your goals (the forge planner's, or the maxed mining gear in one go) on the left; on the right your mining (HotM,
 * powder, commissions today, the forge slots), and for all goals or one: progress, what is missing (with how long it takes at your rate),
 * the steps and the forge.</li>
 * <li><b>Todos</b> - what the mining asks for today (automatic) and your own todos: tick, sort by dragging, important ones first on the
 * "Today" card, daily ones untick every day.</li>
 * </ul>
 * "Have" is what SkyGlass sees (sacks, storage, inventory) plus what you type in for places it cannot see. Frames stay cheap: plans are
 * only worked out when something changes, every line's texts when the plan or the width changes.
 */
public final class DashboardScreen extends Screen {
	private static final int RH = 18, PILL_W = 66;
	private static final int TEXT = 0xFFE4EAF4, SOFT = 0xFFB8C4D6, DIM = 0x90B8C4D6, GOOD = 0xFF7CE08A, WARN = 0xFFFFC266, BAD = 0xFFFF6B6B;
	private static final String[] TABS = {"Forge planner", "Ironman", "Todos"};
	private static final String[] VIEWS = {"Tree", "Materials", "Steps"};
	private static final String[] IRON_VIEWS = {"Missing", "Steps", "Forge"};
	private static final String[] FOLDS = {"Open all", "Fold all"};
	/** Maxed mining gear: Divan's Drill with the best parts, the Gemstone Gauntlet, Divan's armor and pendant, the Titanium Relic. */
	private static final String[] MAXED = {"DIVAN_DRILL", "AMBER_POLISHED_DRILL_ENGINE", "PERFECTLY_CUT_FUEL_TANK", "DIVAN_POWDER_COATING", "GEMSTONE_GAUNTLET",
			"DIVAN_HELMET", "DIVAN_CHESTPLATE", "DIVAN_LEGGINGS", "DIVAN_BOOTS", "DIVAN_PENDANT", "TITANIUM_RELIC"};

	// what the click areas do
	private static final int K_PICK = 1, K_VIEW = 2, K_QTY = 3, K_SLOTS = 4, K_QF = 5, K_QTY_EDIT = 6, K_NODE = 7, K_HAVE = 8, K_FOLD = 9, K_DONE = 10, K_SEARCH = 11,
			K_TAB = 12, K_GOAL = 13, K_GOAL_ADD = 14, K_GQTY = 15, K_IVIEW = 16, K_TODO_CHECK = 17, K_TODO_DEL = 18, K_TODO_DRAG = 19, K_TODO_FIELD = 20,
			K_TODO_PRIO = 21, K_TODO_DAILY = 22, K_TODO_ADD = 23, K_DAYSTART = 24, K_COMMGOAL = 25, K_TODAYHUD = 26, K_TO_GOAL = 27;
	// kinds of lines on the right
	private static final int R_HEAD = 0, R_NOTE = 1, R_NODE = 2, R_RAW = 3, R_PART = 4, R_READY = 5, R_NEXT = 6, R_STEP = 7, R_AUTO = 8, R_TODO = 9, R_SLOT = 10;

	/** A click area; {@code area} 1 / 2: only inside the left / right list it scrolls in. */
	private record Hit(int x, int y, int w, int h, int kind, String id, int arg, ForgePlan.Node node, int area) {
	}

	/** One line on the right. What it says is worked out when the data changes, how it fits when the width changes - never per frame. */
	private static final class Row {
		final int kind;
		final ForgePlan.Node node;
		final String id;
		final int depth;
		final String label;
		final String qty;
		final String status;
		final int color;
		final boolean pill;
		final float bar;
		/** The step number, or the todo's place in the list. */
		final int num;
		/** The key of its hover animation. */
		final String hk;
		final ItemStack stack;
		/** What the "have" field says (raw materials: counted up, compacted forms included). */
		String pillText;
		int pillColor;
		// fitted to the width fitW
		int fitW = -1;
		Component text;
		String shown;
		String number;
		int iconX, textX, statusX, pillTextX, numberX;

		Row(int kind, ForgePlan.Node node, String id, int depth, String label, String qty, String status, int color, boolean pill, float bar, int num, String hk) {
			this.kind = kind;
			this.node = node;
			this.id = id;
			this.depth = depth;
			this.label = label;
			this.qty = qty;
			this.status = status;
			this.color = color;
			this.pill = pill;
			this.bar = bar;
			this.num = num;
			this.hk = hk;
			this.stack = id == null ? null : stack(id);
			long have = pill ? PlannerStore.have(id) : 0;
			this.pillText = have > 0 ? "have " + compact(have) : "have -";
			this.pillColor = have > 0 ? TEXT : DIM;
		}
	}

	/** One line on the left of the forge planner: a heading or an item. */
	private static final class Pick {
		final String head;
		final String id;
		final String name;
		final String tag;
		final String hk;
		/** The picture, looked up the first time the line is shown (3,000 recipes: not all at once when the list is made). */
		private ItemStack stack;
		int fitW = -1;
		String shown;
		int tagX;

		Pick(String head, String id) {
			this.head = head == null ? null : head.toUpperCase(Locale.ROOT);
			this.id = id;
			if (id == null) {
				name = tag = hk = null;
				return;
			}
			ForgeData.Recipe r = ForgeData.recipe(id);
			name = ForgeData.name(id);
			tag = r == null ? "" : r.forge() ? dur(r.seconds()) : r.npc() ? "NPC" : "craft";
			hk = "l:" + id;
		}

		ItemStack stack() {
			if (stack == null && id != null) stack = DashboardScreen.stack(id);
			return stack;
		}
	}

	private final Screen parent;
	private final Anim anim = new Anim();
	private final long openedAt = System.currentTimeMillis();
	private final SearchField search = new SearchField();
	private final SearchField todoField = new SearchField();
	private final List<Hit> hits = new ArrayList<>();

	/** 0 forge planner, 1 Ironman, 2 todos - kept while the game runs, like the views. */
	private static int tab;
	/** Forge planner: 0 tree, 1 materials, 2 steps. */
	private static int view;
	/** Ironman: 0 missing, 1 steps, 2 forge. */
	private static int ironView;
	/** Ironman: the goal looked at (its place in the list), -1 for all of them. */
	private static int sel = -1;
	/** 0: two levels open, 1: all open, 2: all folded; {@link #flipped} are the parts clicked open or shut since. */
	private static int foldMode;
	private static final Set<String> flipped = new HashSet<>();
	private static String flippedFor = "";
	/** A new todo: its priority and whether it is a daily one. */
	private static int newPrio;
	private static boolean newDaily;

	private ForgePlan plan;
	private long planKey = Long.MIN_VALUE;
	private List<Row> rows = List.of();
	private boolean rowsDirty = true;
	private long rowsKey;
	private int todoRev;
	private List<Pick> picks = List.of();
	private String picksFor = null;
	private String picksTarget = null;
	// the goal card and the four numbers, fitted when the plan or the width changes
	private long cardKey = Long.MIN_VALUE;
	private int cardW = -1;
	private String goalName, goalSub;
	private final String[] statLabel = new String[4], statValue = new String[4];
	private int[] tabW;
	private int accentText;
	/** Todos: the one being dragged (its place in the list), and where each todo line was drawn last (for dropping it). */
	private int dragTodo = -1;
	private final List<int[]> todoYs = new ArrayList<>();

	/** What is being typed into: an item's extra "have" (its id), the amount ("#qty"), or nothing. */
	private String editId;
	private String editBuf = "";
	/** The old number is still "selected": the first key replaces it. */
	private boolean editFresh;

	private float lScroll, lTarget, rScroll, rTarget;
	private long lastFrame = System.currentTimeMillis();
	private int lTop, lBottom, lRight, rTop, rBottom;

	private static ItemStack coin, unknown;

	public DashboardScreen(Screen parent) {
		super(Component.literal("SkyGlass Dashboard"));
		this.parent = parent;
	}

	// ------------------------------------------------------------------------------------------------ the data --

	/** The forge planner's plan. */
	private ForgePlan plan() {
		PlannerStore.Data d = PlannerStore.get();
		long key = PlannerStore.planKey();
		if (plan == null || planKey != key) {
			if (!d.target.equals(flippedFor)) {
				flipped.clear();
				flippedFor = d.target;
			}
			plan = ForgePlan.of(d.target, d.qty, PlannerStore.haveAll(), d.stop, d.slots, d.quickForge);
			planKey = key;
			rowsDirty = true;
		}
		return plan;
	}

	/** The Ironman plan looked at: all goals together, or the chosen one; null without goals. */
	private static ForgePlan ironPlan() {
		List<PlannerStore.Goal> goals = PlannerStore.get().goals;
		if (sel >= goals.size()) sel = -1;
		return sel < 0 ? Ironman.plan() : Ironman.plan(goals.get(sel));
	}

	private List<Pick> picks() {
		String q = search.text.strip();
		String target = PlannerStore.get().target; // the recent ones only change with the goal
		if (q.equals(picksFor) && target.equals(picksTarget)) return picks;
		boolean newQuery = !q.equals(picksFor);
		picksFor = q;
		picksTarget = target;
		List<Pick> out = new ArrayList<>();
		if (q.isEmpty()) {
			List<String> recent = PlannerStore.get().recent;
			if (!recent.isEmpty()) {
				out.add(new Pick("Recent", null));
				for (String id : recent) out.add(new Pick(null, id));
			}
			out.add(new Pick("All recipes", null));
			for (String id : ForgeData.targets()) out.add(new Pick(null, id));
		} else {
			record Found(String id, int score) {
			}
			List<Found> found = new ArrayList<>();
			for (String id : ForgeData.targets()) {
				Fuzzy.Result r = Fuzzy.match(ForgeData.name(id), q);
				if (r != null) found.add(new Found(id, r.score()));
			}
			found.sort(Comparator.comparingInt(Found::score).reversed());
			out.add(new Pick(found.isEmpty() ? "Nothing found" : found.size() + " found", null));
			for (Found f : found) out.add(new Pick(null, f.id()));
		}
		picks = out;
		if (newQuery) {
			lTarget = 0;
			lScroll = 0;
		}
		return picks;
	}

	/** Everything the lines of the open tab depend on: when it changes, they are worked out again. */
	private long rowsKeyNow() {
		long k = Objects.hash(tab, view, ironView, sel, foldMode, todoRev, PlannerStore.get().goals.size());
		k = k * 31 + PlannerStore.planKey();
		if (tab == 1 && ironView == 2) k = k * 31 + PlannerStore.get().forgeSeen;
		if (tab == 2) k = k * 31 + System.identityHashCode(Ironman.autoTodos());
		return k;
	}

	private List<Row> rows() {
		long key = rowsKeyNow();
		if (!rowsDirty && key == rowsKey) return rows;
		rowsKey = key;
		rowsDirty = false;
		List<Row> out = new ArrayList<>();
		if (tab == 0) forgeRows(plan(), out);
		else if (tab == 1) ironRows(out);
		else todoRows(out);
		rows = out;
		return rows;
	}

	private void forgeRows(ForgePlan p, List<Row> out) {
		if (view == 0) tree(p, p.root, out);
		else if (view == 1) {
			out.add(head("Raw materials", p.raws.size()));
			for (ForgePlan.Line l : p.raws) out.add(rawRow(l, false));
			if (!p.parts.isEmpty()) {
				out.add(head("Parts - type in the ones SkyGlass cannot see", p.parts.size()));
				for (ForgePlan.Line l : p.parts) {
					ForgeData.Recipe r = ForgeData.recipe(l.id);
					String status = num(l.need) + " needed" + (l.crafts > 0 ? " · " + r.verb().toLowerCase(Locale.ROOT) + " " + num(l.crafts) + "×" : "  ✓");
					out.add(new Row(R_PART, null, l.id, 0, ForgeData.name(l.id), null, status, l.crafts > 0 ? SOFT : GOOD, true, -1, 0, "p" + l.id));
				}
			}
		} else stepRows(p, out);
	}

	/**
	 * A raw material: needed with nothing in hand, missing, and (with {@code eta}) how long collecting the rest takes at your tracked rate.
	 * "have" is counted up: what you have of it plus what your compacted forms of it stand for (70 Rough + 3 Fine Ruby = 19,270 Rough).
	 */
	private static Row rawRow(ForgePlan.Line l, boolean eta) {
		boolean miss = l.missing() > 0;
		long need = l.fullNeed(), covered = l.covered();
		String status = num(need) + " needed" + (miss ? " · " + num(l.missing()) + " missing" : "  ✓");
		if (eta && miss && !ForgeData.COINS.equals(l.id)) {
			double rate = dev.skyglass.track.Tracker.perHour(l.id);
			if (rate > 0) status += " · ≈ " + dur(Math.round(l.missing() / rate * 3600)) + " at your rate";
		}
		Row r = new Row(R_RAW, null, l.id, 0, ForgeData.name(l.id), null, status, miss ? WARN : GOOD, true, need <= 0 ? 1f : Math.min(1f, covered / (float) need), 0, "m" + l.id);
		r.pillText = covered > 0 ? "have " + compact(covered) : "have -";
		r.pillColor = covered > 0 ? TEXT : DIM;
		return r;
	}

	/** "Forge", "Craft" or "Buy" for a step. */
	private static String verb(ForgePlan.Step s) {
		ForgeData.Recipe r = ForgeData.recipe(s.id());
		return r == null ? "Craft" : r.verb();
	}

	/** Where a step that is not forged happens. */
	private static String place(ForgePlan.Step s) {
		ForgeData.Recipe r = ForgeData.recipe(s.id());
		return r != null && r.npc() ? "NPC shop" : "crafting table";
	}

	private static void stepRows(ForgePlan p, List<Row> out) {
		out.add(head("Ready now", p.ready.size()));
		if (p.ready.isEmpty()) out.add(note("Nothing yet: no step has all its ingredients in \"have\"."));
		for (ForgePlan.Step s : p.ready) {
			String qty = "×" + compact(s.possible()) + (s.possible() < s.crafts() ? " of " + compact(s.crafts()) : "");
			out.add(new Row(R_READY, null, s.id(), 0, verb(s) + " " + ForgeData.name(s.id()), qty, s.forge() ? dur(s.seconds()) + " each" : place(s), GOOD, false, -1, 0, "r" + s.id()));
		}
		out.add(head("Collect next", p.collectNext.size()));
		if (p.collectNext.isEmpty()) out.add(note("Nothing is missing - every material is there."));
		for (int i = 0; i < Math.min(8, p.collectNext.size()); i++) {
			ForgePlan.Line l = p.collectNext.get(i);
			String status = num(l.missing()) + " missing" + (l.chainAbove > 0 ? " · then " + dur(l.chainAbove) + " of forging" : "");
			out.add(new Row(R_NEXT, null, l.id, 0, ForgeData.name(l.id), null, status, WARN, false, -1, 0, "c" + l.id));
		}
		out.add(head("Every step, from the bottom up", p.order.size()));
		if (p.order.isEmpty()) out.add(note("Nothing to make: you have it already."));
		int i = 1;
		for (ForgePlan.Step s : p.order) {
			String qty = "×" + compact(s.crafts()) + (s.count() > 1 ? " → " + compact(s.crafts() * s.count()) : "");
			String status = s.forge() ? dur(s.seconds()) + " each" + (s.crafts() > 1 ? " · " + dur(s.seconds() * s.crafts()) + " in one slot" : "") : place(s);
			boolean ready = s.possible() >= s.crafts();
			out.add(new Row(R_STEP, null, s.id(), 0, verb(s) + " " + ForgeData.name(s.id()), qty, (ready ? "ready · " : "") + status, ready ? GOOD : SOFT, false, -1, i, "s" + i));
			i++;
		}
	}

	private void tree(ForgePlan p, ForgePlan.Node n, List<Row> out) {
		String status;
		int color;
		ForgeData.Recipe r = n.recipe();
		if (n.raw) {
			String pre = n.stopped ? "kept whole · " : n.cycle ? "loops · " : "";
			long miss = n.missing();
			status = pre + (miss > 0 ? compact(miss) + " missing" : "✓ have");
			color = miss > 0 ? WARN : GOOD;
		} else if (n.crafts <= 0) {
			status = "✓ have";
			color = GOOD;
		} else if (r.forge()) {
			status = "forge ×" + compact(n.crafts) + " · " + dur(p.seconds(r));
			color = TEXT;
		} else {
			status = (r.npc() ? "buy ×" : "craft ×") + compact(n.crafts);
			color = SOFT;
		}
		out.add(new Row(R_NODE, n, n.id, n.depth, ForgeData.name(n.id), "×" + compact(n.need), status, color, true, -1, 0, "n" + n.key));
		if (open(n)) for (ForgePlan.Node k : n.kids) tree(p, k, out);
	}

	private static void ironRows(List<Row> out) {
		PlannerStore.Data d = PlannerStore.get();
		if (ironView == 2) { // the forge
			if (d.forge.isEmpty()) {
				out.add(note("Not seen yet: the tab list's \"Forges\" widget shows them (Dwarven Mines, Crystal Hollows)."));
				return;
			}
			long now = System.currentTimeMillis();
			out.add(head("Forge slots · seen " + ago(now - d.forgeSeen), d.forge.size()));
			for (PlannerStore.Slot s : d.forge) {
				String id = s.empty ? null : ForgeData.idOf(s.name);
				String status;
				int color;
				if (s.empty) {
					status = "empty";
					color = DIM;
				} else if (s.readyAt > 0 && s.readyAt <= now) {
					status = "ready to claim";
					color = GOOD;
				} else if (s.readyAt > 0) {
					status = dur((s.readyAt - now) / 1000) + " left";
					color = TEXT;
				} else {
					status = "running";
					color = SOFT;
				}
				out.add(new Row(R_SLOT, null, id, 0, s.number + ")  " + (s.empty ? "Empty slot" : s.name), null, status, color, false, -1, 0, "f" + s.number));
			}
			return;
		}
		ForgePlan p = ironPlan();
		if (p == null) {
			out.add(note("No goals yet: add the forge planner's goal or the maxed mining gear on the left."));
			return;
		}
		if (ironView == 1) {
			stepRows(p, out);
			return;
		}
		int missing = 0;
		for (ForgePlan.Line l : p.raws) if (l.missing() > 0) missing++;
		out.add(head("Missing materials", missing));
		if (missing == 0) out.add(note("Nothing is missing: every material is there."));
		for (ForgePlan.Line l : p.collectNext) out.add(rawRow(l, true));
		int done = p.raws.size() - missing;
		if (done > 0) {
			out.add(head("There already", done));
			for (ForgePlan.Line l : p.raws) if (l.missing() == 0) out.add(rawRow(l, false));
		}
	}

	private static void todoRows(List<Row> out) {
		List<Ironman.Auto> auto = Ironman.autoTodos();
		out.add(head("Automatic - from the commissions, the forge and your goals", auto.size()));
		for (Ironman.Auto a : auto) out.add(new Row(R_AUTO, null, a.id(), 0, a.text(), null, a.done() ? "✓ done" : null, a.done() ? GOOD : (0xFF000000 | a.color()), false, -1, 0, "a" + a.text()));
		List<PlannerStore.Todo> own = PlannerStore.get().todos;
		int open = 0;
		for (PlannerStore.Todo t : own) if (!t.done) open++;
		out.add(head("Yours - drag to sort, right click: importance", open));
		if (own.isEmpty()) out.add(note("None yet: type one on the left and press Enter."));
		for (int i = 0; i < own.size(); i++) {
			PlannerStore.Todo t = own.get(i);
			int c = t.prio > 0 ? BAD : t.prio < 0 ? DIM : SOFT;
			out.add(new Row(R_TODO, null, null, 0, t.text, null, t.daily ? "daily" : null, c, false, t.done ? 1f : 0f, i, "t" + i + t.text));
		}
	}

	private static boolean open(ForgePlan.Node n) {
		if (n.kids.isEmpty()) return false;
		boolean base = foldMode == 1 || (foldMode == 0 ? n.depth < 2 : n.depth == 0);
		return base != flipped.contains(n.key);
	}

	private static Row head(String text, int count) {
		return new Row(R_HEAD, null, null, 0, text, count > 0 ? String.valueOf(count) : null, null, 0, false, -1, 0, null);
	}

	private static Row note(String text) {
		return new Row(R_NOTE, null, null, 0, text, null, null, 0, false, -1, 0, null);
	}

	/** Where everything of a line goes, and its texts shortened to the width. */
	private void fit(Row r, int rw) {
		r.fitW = rw;
		if (r.kind == R_HEAD) {
			r.text = r.qty == null ? Component.literal(r.label) : Component.literal(r.label).append(Component.literal("  " + r.qty).withColor(0x7C8799));
			return;
		}
		if (r.kind == R_NOTE) return;
		int x0 = 4;
		if (r.kind == R_NODE) x0 += Math.min(10, r.depth) * 12 + 9;
		else if (r.kind == R_STEP) {
			r.number = r.num + ".";
			r.numberX = x0 + 14 - font.width(r.number);
			x0 += 18;
		} else if (r.kind == R_TODO) x0 += 34; // the handle, the box and the importance dot
		else if (r.kind == R_AUTO) x0 += 8; // the dot
		r.iconX = x0;
		r.textX = r.stack != null || r.kind == R_RAW || r.kind == R_PART || r.kind == R_NODE ? x0 + 21 : x0 + 2;
		int right = rw - 6;
		if (r.pill) {
			int px = rw - PILL_W - 2;
			r.pillTextX = px + (PILL_W - Math.min(PILL_W - 8, font.width(r.pillText))) / 2;
			right = px - 8;
		}
		if (r.kind == R_TODO) right -= 16; // the cross
		String st = r.status;
		int stW = st == null ? 0 : font.width(st);
		if (st != null && stW > right - r.textX - 30) {
			st = Glass.ellipsize(font, st, Math.max(20, right - r.textX - 30));
			stW = font.width(st);
		}
		r.shown = st;
		r.statusX = right - stW;
		int room = right - stW - 10 - r.textX;
		String q = r.qty == null ? null : "  " + r.qty;
		int qW = q == null ? 0 : font.width(q);
		String label = Glass.ellipsize(font, r.label, Math.max(20, room - qW));
		// name and amount as one text: one GUI element instead of two
		r.text = q != null && room > qW + 20 ? Component.literal(label).append(Component.literal(q).withColor(accentText & 0xFFFFFF)) : Component.literal(label);
	}

	// ------------------------------------------------------------------------------------------------ drawing --

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (GlassConfig.get().blur) g.blurBeforeThisStratum();
		g.fillGradient(0, 0, width, height, 0x6E03060C, 0x9601030A);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		anim.frame();
		hits.clear();
		GlassConfig cfg = GlassConfig.get();
		int accent = cfg.accent & 0xFFFFFF;
		int at = 0xFF000000 | Glass.lighten(accent, 0.35f);
		if (at != accentText) { // the accent changed: the amounts take its colour
			accentText = at;
			for (Row r : rows) r.fitW = -1;
		}
		long now = System.currentTimeMillis();
		float dt = Math.min(0.1f, (now - lastFrame) / 1000f); // eased by time, not by frames
		lastFrame = now;

		int w = Math.min(width - 20, 780), h = Math.min(height - 16, 480);
		int x = (width - w) / 2, y = (height - h) / 2;
		float open = Fx.light() ? 1 - (float) Math.pow(1 - Math.min(1f, (now - openedAt) / 240f), 3) : 1f;
		boolean scaled = open < 1f;
		if (scaled) {
			g.pose().pushMatrix();
			g.pose().translate(width / 2f, height / 2f);
			g.pose().scale(0.95f + 0.05f * open, 0.95f + 0.05f * open);
			g.pose().translate(-width / 2f, -height / 2f);
		}
		// a dark base under the glass: the HUD cards behind the dashboard (scoreboard, commissions) must not shine through its text
		Glass.round(g, x, y, w, h, cfg.cornerRadius + 4, Glass.argb(0xE6, Glass.lerp(0xFF000000 | dev.skyglass.gui.Theme.tint(), 0xFF000000, 0.55f) & 0xFFFFFF));
		Glass.panel(g, x, y, w, h, cfg.cornerRadius + 4);

		header(g, x, y, w, mx, my, accent);
		int top = y + 40, bottom = y + h - 32;
		int lw = Math.max(140, Math.min(200, w * 26 / 100));
		int cx = x + 10 + lw + 10, cw = x + w - 10 - cx;
		if (tab == 0) {
			ForgePlan p = plan();
			left(g, x + 10, top, lw, bottom, mx, my, accent, dt);
			right(g, p, cx, top, cw, bottom, mx, my, accent, dt);
		} else if (tab == 1) {
			leftGoals(g, x + 10, top, lw, bottom, mx, my, accent);
			rightIron(g, cx, top, cw, bottom, mx, my, accent, dt);
		} else {
			leftTodos(g, x + 10, top, lw, bottom, mx, my, accent);
			drawList(g, cx, top, cw, bottom, mx, my, accent, dt);
		}
		foot(g, x, y + h - 25, w, mx, my);
		if (scaled) g.pose().popMatrix();
	}

	private void header(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, int accent) {
		Logo.draw(g, x + 10, y + 7, 20);
		Glass.textScaled(g, font, "Dashboard", x + 36, y + 10, 1.3f, 0xFFFFFFFF);
		if (tabW == null) {
			tabW = new int[TABS.length + 1];
			for (int i = 0; i < TABS.length; i++) tabW[i] = font.width(TABS[i]) + 18;
			tabW[TABS.length] = Math.round(font.width("Dashboard") * 1.3f);
		}
		int tx = x + 36 + tabW[TABS.length] + 16;
		Glass.begin();
		int bx = tx;
		for (int i = 0; i < TABS.length && bx + tabW[i] <= x + w - 10; i++) {
			float hv = anim.toward(TABS[i], Glass.inside(mx, my, bx, y + 8, tabW[i], 16));
			Glass.round(g, bx, y + 8, tabW[i], 16, 7, i == tab ? Glass.argb(0x55, accent) : Glass.lerp(0x12FFFFFF, 0x2AFFFFFF, hv));
			Glass.outline(g, bx, y + 8, tabW[i], 16, 7, i == tab ? Glass.argb(0xC8, accent) : 0x18FFFFFF);
			bx += tabW[i] + 5;
		}
		Glass.rect(g, x + 10, y + 32, x + w - 10, y + 33, 0x20FFFFFF);
		Glass.end(g);
		bx = tx;
		for (int i = 0; i < TABS.length && bx + tabW[i] <= x + w - 10; i++) {
			g.text(font, TABS[i], bx + 9, y + 12, i == tab ? 0xFFFFFFFF : SOFT, i == tab);
			hits.add(new Hit(bx, y + 8, tabW[i], 16, K_TAB, null, i, null, 0));
			bx += tabW[i] + 5;
		}
	}

	// ---- forge planner: the left side, search and every recipe

	private void left(GuiGraphicsExtractor g, int lx, int top, int lw, int bottom, int mx, int my, int accent, float dt) {
		boolean sHov = Glass.inside(mx, my, lx, top, lw, 16);
		search.draw(g, font, lx, top, lw, 16, anim.toward("search", sHov), "Search recipes...");
		hits.add(new Hit(lx, top, lw, 16, K_SEARCH, null, 0, null, 0));
		List<Pick> list = picks();
		lRight = lx + lw;
		lTop = top + 22;
		lBottom = bottom;
		int total = 0;
		for (Pick pk : list) total += pk.head != null ? 14 : RH;
		float max = Math.max(0, total - (lBottom - lTop));
		lTarget = Math.max(0, Math.min(max, lTarget));
		lScroll += (lTarget - lScroll) * (1f - (float) Math.exp(-dt * 16f));
		if (Math.abs(lTarget - lScroll) < 0.5f) lScroll = lTarget;
		String target = PlannerStore.get().target;
		boolean inList = my >= lTop && my < lBottom;
		g.enableScissor(lx - 2, lTop, lx + lw + 2, lBottom);
		// the glass of every line first (one element), then names and pictures
		Glass.begin();
		int ly = lTop - Math.round(lScroll);
		for (Pick pk : list) {
			int rh = pk.head != null ? 14 : RH;
			if (pk.id != null && ly + rh > lTop && ly < lBottom) {
				float hv = anim.toward(pk.hk, inList && Glass.inside(mx, my, lx, ly, lw - 4, rh - 1));
				boolean sel = pk.id.equals(target);
				if (sel) {
					Glass.round(g, lx, ly, lw - 4, rh - 1, 5, Glass.argb(0x48, accent));
					Glass.rect(g, lx + 1, ly + 4, lx + 3, ly + rh - 5, Glass.argb(0xFF, accent));
				} else if (hv > 0.01f) Glass.round(g, lx, ly, lw - 4, rh - 1, 5, Glass.argb((int) (0x22 * hv), 0xFFFFFF));
			}
			ly += rh;
		}
		scrollBar(g, lx + lw - 2, lTop, lBottom, total, lScroll, max, accent);
		Glass.end(g);
		ly = lTop - Math.round(lScroll);
		for (Pick pk : list) {
			int rh = pk.head != null ? 14 : RH;
			if (ly + rh > lTop && ly < lBottom) {
				if (pk.head != null) Glass.textScaled(g, font, pk.head, lx + 4, ly + 5, 0.75f, 0x90B8C4D6);
				else {
					if (pk.fitW != lw) {
						pk.fitW = lw;
						int tagW = font.width(pk.tag);
						pk.tagX = lw - 8 - tagW;
						pk.shown = Glass.ellipsize(font, pk.name, lw - 34 - tagW - 8);
					}
					ItemStack st = pk.stack();
					if (st != null) g.item(st, lx + 5, ly + 1);
					g.text(font, pk.shown, lx + 25, ly + 5, pk.id.equals(target) ? 0xFFFFFFFF : TEXT, false);
					g.text(font, pk.tag, lx + pk.tagX, ly + 5, DIM, false);
					hits.add(new Hit(lx, ly, lw - 4, rh - 1, K_PICK, pk.id, 0, null, 1));
				}
			}
			ly += rh;
		}
		g.disableScissor();
	}

	/** A thin scroll bar (inside an open glass batch); nothing when everything fits. */
	private static void scrollBar(GuiGraphicsExtractor g, int x, int top, int bottom, int total, float scroll, float max, int accent) {
		if (max <= 0) return;
		int track = bottom - top;
		int thumb = Math.max(16, Math.round(track * track / (float) Math.max(1, total)));
		int ty = top + Math.round((track - thumb) * scroll / max);
		Glass.round(g, x, ty, 2, thumb, 1, Glass.argb(0x90, accent));
	}

	// ---- forge planner: the right side, the goal, the numbers, the three views

	private void right(GuiGraphicsExtractor g, ForgePlan p, int cx, int top, int cw, int bottom, int mx, int my, int accent, float dt) {
		PlannerStore.Data d = PlannerStore.get();
		// the steppers have fixed widths, so nothing moves while typing
		int vwQ = Math.max(28, font.width("999") + 12), vwS = Math.max(28, font.width("10") + 12), vwF = Math.max(28, font.width("30%") + 12);
		int aw = stepperW("Amount", vwQ), sw = stepperW("Slots", vwS), qw = stepperW("Quick Forge", vwF);
		boolean isGoal = false;
		for (PlannerStore.Goal gl : d.goals) if (gl.id.equals(d.target)) isGoal = true;
		String goalBtn = isGoal ? "✓ Ironman goal" : "+ Ironman goal";
		int gbw = font.width(goalBtn) + 14;
		int gh = 46, sy = top + gh + 6, th = 30, gap = 6;
		int tw = (cw - gap * 3) / 4;
		if (cardKey != planKey || cardW != cw) card(p, cw, tw, aw + gbw + 8, sw, qw);
		// the goal card
		Glass.begin();
		Glass.round(g, cx, top, cw, gh, 8, 0x1AFFFFFF, 0x0CFFFFFF);
		Glass.outline(g, cx, top, cw, gh, 8, 0x18FFFFFF);
		tiles(g, cx, sy, tw, th, gap, p.complete, p.progress, accent);
		Glass.end(g);
		icon(g, d.target, cx + 9, top + 11, 1.5f);
		Glass.textScaled(g, font, goalName, cx + 42, top + 8, 1.2f, 0xFFFFFFFF);
		g.text(font, goalSub, cx + 42, top + 29, DIM, false);
		String qtyVal = editing("#qty") ? typed() : String.valueOf(d.qty);
		int gx = cx + cw - 8 - aw - 8 - gbw;
		Glass.button(g, font, gx, top + 6, gbw, 15, goalBtn, isGoal, anim.toward("goalbtn", Glass.inside(mx, my, gx, top + 6, gbw, 15)));
		hits.add(new Hit(gx, top + 6, gbw, 15, K_TO_GOAL, null, 0, null, 0));
		stepper(g, cx + cw - 8 - aw, top + 6, "Amount", qtyVal, vwQ, K_QTY, true, mx, my, accent);
		stepper(g, cx + cw - 8 - qw, top + 25, "Quick Forge", d.quickForge + "%", vwF, K_QF, false, mx, my, accent);
		stepper(g, cx + cw - 8 - qw - 10 - sw, top + 25, "Slots", String.valueOf(d.slots), vwS, K_SLOTS, false, mx, my, accent);
		tileTexts(g, cx, sy, tw, gap, p.complete);

		// the views (and fold all / open all for the tree)
		int vy = sy + th + 7;
		viewTabs(g, cx, vy, VIEWS, view, K_VIEW, mx, my, accent);
		if (view == 0) {
			int fx = cx + cw;
			for (int i = 1; i >= 0; i--) {
				int bw2 = font.width(FOLDS[i]) + 14;
				fx -= bw2;
				Glass.button(g, font, fx, vy, bw2, 15, FOLDS[i], false, anim.toward(FOLDS[i], Glass.inside(mx, my, fx, vy, bw2, 15)));
				hits.add(new Hit(fx, vy, bw2, 15, K_FOLD, null, i == 0 ? 1 : 2, null, 0));
				fx -= 4;
			}
		}
		drawList(g, cx, vy + 21, cw, bottom, mx, my, accent, dt);
	}

	/** The glass of the four number tiles and the progress bar (inside an open batch). */
	private static void tiles(GuiGraphicsExtractor g, int cx, int sy, int tw, int th, int gap, boolean complete, float progress, int accent) {
		for (int i = 0; i < 4; i++) {
			int tx = cx + i * (tw + gap);
			Glass.round(g, tx, sy, tw, th, 7, 0x16FFFFFF, 0x0AFFFFFF);
			Glass.outline(g, tx, sy, tw, th, 7, 0x12FFFFFF);
		}
		int bx = cx + 8, bw = tw - 16;
		Glass.round(g, bx, sy + th - 6, bw, 2, 1, 0x26FFFFFF);
		int fill = Math.round(bw * (complete ? 1f : progress));
		if (fill > 0) Glass.round(g, bx, sy + th - 6, fill, 2, 1, complete ? GOOD : Glass.argb(0xFF, accent));
	}

	private void tileTexts(GuiGraphicsExtractor g, int cx, int sy, int tw, int gap, boolean complete) {
		for (int i = 0; i < 4; i++) {
			int tx = cx + i * (tw + gap);
			Glass.textScaled(g, font, statLabel[i], tx + 8, sy + 4, 0.75f, 0xA0B8C4D6);
			g.text(font, statValue[i], tx + 8, sy + 13, i == 0 && complete ? GOOD : 0xFFFFFFFF, true);
		}
	}

	private void viewTabs(GuiGraphicsExtractor g, int cx, int vy, String[] names, int on, int kind, int mx, int my, int accent) {
		int vx = cx;
		Glass.begin();
		for (int i = 0; i < names.length; i++) {
			int bw2 = font.width(names[i]) + 18;
			float hv = anim.toward("v" + kind + names[i], Glass.inside(mx, my, vx, vy, bw2, 15));
			Glass.round(g, vx, vy, bw2, 15, 7, on == i ? Glass.argb(0x55, accent) : Glass.lerp(0x10FFFFFF, 0x30FFFFFF, hv));
			if (on == i) Glass.outline(g, vx, vy, bw2, 15, 7, Glass.argb(0xC8, accent));
			vx += bw2 + 4;
		}
		Glass.end(g);
		vx = cx;
		for (int i = 0; i < names.length; i++) {
			int bw2 = font.width(names[i]) + 18;
			g.text(font, names[i], vx + 9, vy + 4, on == i ? 0xFFFFFFFF : SOFT, on == i);
			hits.add(new Hit(vx, vy, bw2, 15, kind, null, i, null, 0));
			vx += bw2 + 4;
		}
	}

	/** The goal's name and line and the four numbers, fitted to the card (when the plan or the width changes). */
	private void card(ForgePlan p, int cw, int tw, int aw, int sw, int qw) {
		cardKey = planKey;
		cardW = cw;
		ForgeData.Recipe goal = ForgeData.recipe(p.target);
		goalName = Glass.ellipsize(font, ForgeData.name(p.target), Math.round(Math.max(40, cw - 48 - aw - 12) / 1.2f));
		String sub = goal == null ? "" : (goal.forge() ? "Forge · " + dur(p.seconds(goal)) : goal.npc() ? "NPC shop" : "Crafting table") + (goal.count() > 1 ? " · makes " + goal.count() : "") + " · " + goal.inputs().size() + " ingredients";
		goalSub = Glass.ellipsize(font, sub, Math.max(20, cw - 54 - sw - qw - 18));
		fillStats(p, tw);
	}

	/** The four numbers of a plan: progress, forge time, longest chain, with your slots. */
	private void fillStats(ForgePlan p, int tw) {
		String[] labels = {"Materials", "Forge time · " + compact(p.forgeJobs) + " runs", "Longest chain", "With " + p.slots + (p.slots == 1 ? " slot" : " slots")};
		String[] values = {
				p.complete ? "all there ✓" : Math.round(p.progress * 100) + "%",
				p.forgeJobs == 0 ? "none" : dur(p.forgeSeconds),
				p.chainSeconds == 0 ? "-" : dur(p.chainSeconds),
				p.estimateSeconds < 0 ? "too big" : p.estimateSeconds == 0 ? "-" : "≈ " + dur(p.estimateSeconds)};
		for (int i = 0; i < 4; i++) {
			statLabel[i] = Glass.ellipsize(font, labels[i], Math.round((tw - 14) / 0.75f));
			statValue[i] = Glass.ellipsize(font, values[i], tw - 14);
		}
	}

	// ---- Ironman: the goals on the left, the mining and the chosen goal on the right

	private void leftGoals(GuiGraphicsExtractor g, int lx, int top, int lw, int bottom, int mx, int my, int accent) {
		List<PlannerStore.Goal> goals = PlannerStore.get().goals;
		lRight = lx + lw;
		lTop = top;
		lBottom = bottom - 44;
		Glass.textScaled(g, font, "GOALS", lx + 4, top + 2, 0.75f, 0x90B8C4D6);
		int ly = top + 12;
		int n = goals.size();
		Glass.begin();
		for (int i = -1; i < n && ly + RH <= lBottom; i++) {
			if (i == -1 && n == 0) break;
			boolean on = sel == i;
			float hv = anim.toward("g" + i, Glass.inside(mx, my, lx, ly, lw, RH - 1));
			if (on) {
				Glass.round(g, lx, ly, lw, RH - 1, 5, Glass.argb(0x48, accent));
				Glass.rect(g, lx + 1, ly + 4, lx + 3, ly + RH - 5, Glass.argb(0xFF, accent));
			} else if (hv > 0.01f) Glass.round(g, lx, ly, lw, RH - 1, 5, Glass.argb((int) (0x22 * hv), 0xFFFFFF));
			ly += RH;
		}
		Glass.end(g);
		ly = top + 12;
		if (n == 0) g.text(font, "No goals yet.", lx + 6, ly + 5, DIM, false);
		for (int i = -1; i < n && ly + RH <= lBottom; i++) {
			if (i == -1 && n == 0) break;
			ForgePlan p = i < 0 ? Ironman.plan() : Ironman.plan(goals.get(i));
			String pct = p == null ? "" : p.complete ? "✓" : Math.round(p.progress * 100) + "%";
			int pw = font.width(pct);
			String name = i < 0 ? "All goals" : ForgeData.name(goals.get(i).id) + (goals.get(i).qty > 1 ? " ×" + goals.get(i).qty : "");
			if (i >= 0) g.item(stack(goals.get(i).id), lx + 5, ly + 1);
			g.text(font, Glass.ellipsize(font, name, lw - (i >= 0 ? 30 : 12) - pw - 8), lx + (i >= 0 ? 25 : 8), ly + 5, sel == i ? 0xFFFFFFFF : TEXT, false);
			g.text(font, pct, lx + lw - 6 - pw, ly + 5, p != null && p.complete ? GOOD : SOFT, false);
			hits.add(new Hit(lx, ly, lw, RH - 1, K_GOAL, null, i, null, 0));
			ly += RH;
		}
		// the two ways to add goals
		String a = "+ Forge planner's goal", b = "+ Maxed mining gear";
		int by = bottom - 38;
		Glass.button(g, font, lx, by, lw, 16, a, false, anim.toward("addA", Glass.inside(mx, my, lx, by, lw, 16)));
		hits.add(new Hit(lx, by, lw, 16, K_GOAL_ADD, null, 0, null, 0));
		Glass.button(g, font, lx, by + 20, lw, 16, b, false, anim.toward("addB", Glass.inside(mx, my, lx, by + 20, lw, 16)));
		hits.add(new Hit(lx, by + 20, lw, 16, K_GOAL_ADD, null, 1, null, 0));
	}

	private void rightIron(GuiGraphicsExtractor g, int cx, int top, int cw, int bottom, int mx, int my, int accent, float dt) {
		PlannerStore.Data d = PlannerStore.get();
		// your mining: HotM, powder, commissions today, the forge - the texts worked out once a second
		int mh = 40;
		int bx = cx + 10 + font.width("HotM 10") + 8, bw = 60;
		long now = System.currentTimeMillis();
		if (now - mineAt > 1000 || mineW != cw) mining(d, cw, bx + bw - cx);
		Glass.begin();
		Glass.round(g, cx, top, cw, mh, 8, 0x1AFFFFFF, 0x0CFFFFFF);
		Glass.outline(g, cx, top, cw, mh, 8, 0x18FFFFFF);
		Glass.round(g, bx, top + 9, bw, 3, 1, 0x26FFFFFF);
		if (mineFrac > 0) Glass.round(g, bx, top + 9, Math.max(2, Math.round(bw * Math.min(1f, mineFrac))), 3, 1, Glass.argb(0xFF, accent));
		Glass.end(g);
		g.text(font, mineText[0], cx + 10, top + 6, 0xFFFFFFFF, true);
		g.text(font, mineText[1], bx + bw + 10, top + 6, SOFT, false);
		g.text(font, mineText[2], cx + 10, top + 23, d.commToday >= d.commGoal ? GOOD : TEXT, false);
		g.text(font, mineText[3], cx + 24 + font.width(mineText[2]), top + 23, SOFT, false);

		// the goal looked at
		ForgePlan p = ironPlan();
		int hy = top + mh + 6;
		List<PlannerStore.Goal> goals = d.goals;
		if (sel >= 0 && sel < goals.size()) {
			PlannerStore.Goal gl = goals.get(sel);
			icon(g, gl.id, cx + 2, hy + 1, 1f);
			int vw = Math.max(28, font.width("999") + 12);
			int sw = vw + 30;
			g.text(font, Glass.ellipsize(font, ForgeData.name(gl.id), cw - 30 - sw - 60), cx + 22, hy + 5, 0xFFFFFFFF, true);
			g.text(font, "Amount", cx + cw - sw - 8 - font.width("Amount"), hy + 5, DIM, false);
			stepperBox(g, cx + cw - sw, hy + 1, String.valueOf(gl.qty), vw, K_GQTY, false, mx, my, accent);
		} else {
			g.text(font, goals.isEmpty() ? "No goals yet" : "All goals together · " + goals.size() + " goal" + (goals.size() == 1 ? "" : "s") + " (the first takes first)", cx + 2, hy + 5, 0xFFFFFFFF, true);
		}
		int sy = hy + 22, th = 30, gap = 6;
		int tw = (cw - gap * 3) / 4;
		if (p != null) {
			long key = PlannerStore.planKey() * 31 + sel;
			if (cardKey != key || cardW != cw) {
				cardKey = key;
				cardW = cw;
				fillStats(p, tw);
			}
			Glass.begin();
			tiles(g, cx, sy, tw, th, gap, p.complete, p.progress, accent);
			Glass.end(g);
			tileTexts(g, cx, sy, tw, gap, p.complete);
		}
		int vy = sy + (p != null ? th + 7 : 0);
		viewTabs(g, cx, vy, IRON_VIEWS, ironView, K_IVIEW, mx, my, accent);
		String src = d.autoStock ? "have: " + Stock.sources() : "have: only what you typed in";
		int sw2 = font.width(src);
		if (sw2 < cw - 200) g.text(font, src, cx + cw - sw2, vy + 4, DIM, false);
		drawList(g, cx, vy + 21, cw, bottom, mx, my, accent, dt);
	}

	private final String[] mineText = {"", "", "", ""};
	private float mineFrac;
	private long mineAt;
	private int mineW = -1;

	/** The mining card's texts: HotM, the powders of the tab list, today's commissions, the forge (once a second, not every frame). */
	private void mining(PlannerStore.Data d, int cw, int powderX) {
		mineAt = System.currentTimeMillis();
		mineW = cw;
		double xp = BoardTracker.hotmXp();
		int tier = Double.isNaN(xp) ? -1 : HotmCalc.tierFor(xp);
		mineFrac = Double.isNaN(xp) ? 0f : (float) HotmCalc.fraction(xp);
		mineText[0] = tier < 0 ? "HotM ?" : "HotM " + tier;
		TabInfo tabInfo = BoardReader.tab();
		Map<String, String> pw = tabInfo == null ? Map.of() : tabInfo.pairs("powders");
		StringBuilder powder = new StringBuilder();
		for (String k : new String[] {"Mithril", "Gemstone", "Glacite"}) {
			String v = pw.get(k);
			if (v == null) continue;
			if (!powder.isEmpty()) powder.append("  ·  ");
			powder.append(k).append(' ').append(v);
		}
		mineText[1] = Glass.ellipsize(font, powder.isEmpty() ? "powder: shown on a mining island" : powder.toString(), cw - powderX - 20);
		mineText[2] = "Commissions today " + d.commToday + "/" + d.commGoal;
		mineText[3] = Glass.ellipsize(font, forgeLine(d), cw - font.width(mineText[2]) - 36);
	}

	/** One line about the forge slots: ready, running, free, the next one done. */
	private static String forgeLine(PlannerStore.Data d) {
		if (!Ironman.forgeKnown()) return "Forge: not seen yet (tab list, Forges widget)";
		long now = System.currentTimeMillis();
		int ready = 0, running = 0, free = 0;
		long next = Long.MAX_VALUE;
		for (PlannerStore.Slot s : d.forge) {
			if (s.empty) free++;
			else if (s.readyAt > 0 && s.readyAt <= now) ready++;
			else {
				running++;
				if (s.readyAt > 0) next = Math.min(next, s.readyAt);
			}
		}
		StringBuilder b = new StringBuilder("Forge: ");
		if (ready > 0) b.append(ready).append(" ready · ");
		b.append(running).append(" running · ").append(free).append(" free");
		if (next != Long.MAX_VALUE) b.append(" · next in ").append(dur((next - now) / 1000));
		return b.toString();
	}

	// ---- todos: a new one and the settings on the left, the list on the right

	private void leftTodos(GuiGraphicsExtractor g, int lx, int top, int lw, int bottom, int mx, int my, int accent) {
		PlannerStore.Data d = PlannerStore.get();
		lRight = lx + lw;
		Glass.textScaled(g, font, "NEW TODO", lx + 4, top + 2, 0.75f, 0x90B8C4D6);
		int fy = top + 12;
		todoField.draw(g, font, lx, fy, lw, 16, anim.toward("todofield", Glass.inside(mx, my, lx, fy, lw, 16)), "Type, then Enter...");
		hits.add(new Hit(lx, fy, lw, 16, K_TODO_FIELD, null, 0, null, 0));
		int cy = fy + 21;
		String prio = newPrio > 0 ? "! Important" : newPrio < 0 ? "Some time" : "Normal";
		int pw = font.width("! Important") + 14, dw = font.width("Daily") + 14, aw = Math.max(30, lw - pw - dw - 8);
		Glass.button(g, font, lx, cy, pw, 15, prio, newPrio > 0, anim.toward("nprio", Glass.inside(mx, my, lx, cy, pw, 15)));
		hits.add(new Hit(lx, cy, pw, 15, K_TODO_PRIO, null, 0, null, 0));
		Glass.button(g, font, lx + pw + 4, cy, dw, 15, "Daily", newDaily, anim.toward("ndaily", Glass.inside(mx, my, lx + pw + 4, cy, dw, 15)));
		hits.add(new Hit(lx + pw + 4, cy, dw, 15, K_TODO_DAILY, null, 0, null, 0));
		Glass.button(g, font, lx + pw + dw + 8, cy, aw, 15, "Add", true, anim.toward("nadd", Glass.inside(mx, my, lx + pw + dw + 8, cy, aw, 15)));
		hits.add(new Hit(lx + pw + dw + 8, cy, aw, 15, K_TODO_ADD, null, 0, null, 0));

		int sy = cy + 30;
		Glass.textScaled(g, font, "SETTINGS", lx + 4, sy, 0.75f, 0x90B8C4D6);
		sy += 12;
		int vw = Math.max(36, font.width("23:00") + 12), bw = vw + 30;
		g.text(font, Glass.ellipsize(font, "Day starts at", lw - bw - 6), lx + 2, sy + 4, SOFT, false);
		stepperBox(g, lx + lw - bw, sy, d.dayStart + ":00", vw, K_DAYSTART, false, mx, my, accent);
		sy += 20;
		g.text(font, Glass.ellipsize(font, "Commissions a day", lw - bw - 6), lx + 2, sy + 4, SOFT, false);
		stepperBox(g, lx + lw - bw, sy, String.valueOf(d.commGoal), vw, K_COMMGOAL, false, mx, my, accent);
		sy += 20;
		boolean hud = GlassConfig.get().todayHud;
		g.text(font, Glass.ellipsize(font, "\"Today\" card", lw - bw - 6), lx + 2, sy + 4, SOFT, false);
		Glass.button(g, font, lx + lw - bw, sy, bw, 15, hud ? "On" : "Off", hud, anim.toward("todayhud", Glass.inside(mx, my, lx + lw - bw, sy, bw, 15)));
		hits.add(new Hit(lx + lw - bw, sy, bw, 15, K_TODAYHUD, null, 0, null, 0));
		sy += 24;
		String[] help = {"Daily todos untick when", "the day starts; the card", "shows the next three."};
		for (String s : help) {
			if (sy + 10 > bottom) break;
			g.text(font, Glass.ellipsize(font, s, lw - 4), lx + 2, sy, DIM, false);
			sy += 10;
		}
	}

	// ---- the list on the right (all tabs)

	private void drawList(GuiGraphicsExtractor g, int cx, int top, int cw, int bottom, int mx, int my, int accent, float dt) {
		rTop = top;
		rBottom = bottom;
		List<Row> list = rows();
		int total = 0;
		for (Row r : list) total += lineH(r);
		float max = Math.max(0, total - (rBottom - rTop) + 4);
		rTarget = Math.max(0, Math.min(max, rTarget));
		rScroll += (rTarget - rScroll) * (1f - (float) Math.exp(-dt * 16f));
		if (Math.abs(rTarget - rScroll) < 0.5f) rScroll = rTarget;
		int rw = cw - 6;
		boolean inList = my >= rTop && my < rBottom;
		todoYs.clear();
		g.enableScissor(cx - 2, rTop, cx + cw + 2, rBottom);
		Glass.begin();
		int ly = rTop - Math.round(rScroll);
		for (Row r : list) {
			int rh = lineH(r);
			if (r.kind == R_TODO) todoYs.add(new int[] {r.num, ly, rh});
			if (ly + rh > rTop && ly < rBottom) {
				if (r.kind == R_HEAD) Glass.rect(g, cx + 2, ly + 6, cx + 4, ly + 14, Glass.argb(0xE0, accent));
				else if (r.kind != R_NOTE) {
					boolean dragging = r.kind == R_TODO && r.num == dragTodo;
					float hv = anim.toward(r.hk, dragging || inList && Glass.inside(mx, my, cx, ly, rw, rh - 1));
					if (hv > 0.01f) Glass.round(g, cx, ly, rw, rh - 1, 5, dragging ? Glass.argb(0x40, accent) : Glass.argb((int) (0x1E * hv), 0xFFFFFF));
					if (r.kind == R_NODE && !r.node.kids.isEmpty()) { // the fold arrow: a shape in the same batch, not a text element
						float ax = cx + 4 + Math.min(10, r.depth) * 12;
						// corners counter-clockwise on screen, like the pet ring's (the other way round they are not drawn)
						if (open(r.node)) Glass.quad(g, ax, ly + 7, SOFT, ax + 3.5f, ly + 11.5f, SOFT, ax + 7, ly + 7, SOFT, ax + 7, ly + 7, SOFT);
						else Glass.quad(g, ax + 1, ly + 5, SOFT, ax + 1, ly + 13, SOFT, ax + 5.5f, ly + 9, SOFT, ax + 5.5f, ly + 9, SOFT);
					}
					if (r.kind == R_TODO) { // the handle (three lines), the box (filled when done), the importance dot
						for (int k = 0; k < 3; k++) Glass.rect(g, cx + 5, ly + 6 + k * 3, cx + 12, ly + 7 + k * 3, 0x70FFFFFF);
						boolean done = r.bar >= 1f;
						Glass.round(g, cx + 17, ly + 4, 10, 10, 3, done ? Glass.argb(0xE0, accent) : 0x30000000);
						Glass.outline(g, cx + 17, ly + 4, 10, 10, 3, done ? Glass.argb(0xFF, Glass.lighten(accent, 0.3f)) : 0x70FFFFFF);
						if (r.color != SOFT) Glass.round(g, cx + 31, ly + 7, 5, 5, 2, r.color);
					}
					if (r.kind == R_AUTO) Glass.round(g, cx + 6, ly + 7, 5, 5, 2, r.color);
					if (r.pill) {
						int px = cx + rw - PILL_W - 2;
						boolean ed = editing(r.id);
						boolean ph = inList && Glass.inside(mx, my, px, ly + 2, PILL_W, rh - 5);
						Glass.round(g, px, ly + 2, PILL_W, rh - 5, 5, ed ? 0x58000000 : ph ? 0x40000000 : 0x26000000);
						Glass.outline(g, px, ly + 2, PILL_W, rh - 5, 5, ed ? Glass.argb(0xF0, accent) : ph ? Glass.argb(0x90, accent) : 0x22FFFFFF);
					}
					if (r.bar >= 0 && r.kind != R_TODO) { // how much of it you have, under the line
						int x0 = cx + 26, x1 = cx + rw - PILL_W - 10;
						Glass.rect(g, x0, ly + rh - 3, x1, ly + rh - 2, 0x18FFFFFF);
						int fx = x0 + Math.round((x1 - x0) * r.bar);
						if (fx > x0) Glass.rect(g, x0, ly + rh - 3, fx, ly + rh - 2, r.bar >= 1f ? GOOD : Glass.argb(0xC0, accent));
					}
				}
			}
			ly += rh;
		}
		scrollBar(g, cx + cw - 2, rTop, rBottom, total + 4, rScroll, max, accent);
		Glass.end(g);
		ly = rTop - Math.round(rScroll);
		for (Row r : list) {
			int rh = lineH(r);
			if (ly + rh > rTop && ly < rBottom) line(g, r, cx, ly, rw, rh, mx, my);
			ly += rh;
		}
		g.disableScissor();
	}

	private static int lineH(Row r) {
		return r.kind == R_HEAD ? 18 : r.kind == R_NOTE ? 14 : RH;
	}

	/** The texts and the picture of one line (its glass is drawn already). */
	private void line(GuiGraphicsExtractor g, Row r, int cx, int ly, int rw, int rh, int mx, int my) {
		if (r.fitW != rw) fit(r, rw);
		if (r.kind == R_HEAD) {
			g.text(font, r.text, cx + 9, ly + 6, accentText, true);
			return;
		}
		if (r.kind == R_NOTE) {
			g.text(font, Glass.ellipsize(font, r.label, rw - 16), cx + 12, ly + 3, DIM, false);
			return;
		}
		if (r.kind == R_NODE) hits.add(new Hit(cx, ly, rw, rh - 1, K_NODE, r.id, 0, r.node, 2));
		else if (r.kind == R_STEP) g.text(font, r.number, cx + r.numberX, ly + 5, DIM, false);
		else if (r.kind == R_TODO) {
			boolean done = r.bar >= 1f;
			if (done) g.text(font, "✓", cx + 19, ly + 5, 0xFFFFFFFF, false);
			hits.add(new Hit(cx, ly, 14, rh - 1, K_TODO_DRAG, null, r.num, null, 2));
			hits.add(new Hit(cx + 14, ly, rw - 30, rh - 1, K_TODO_CHECK, null, r.num, null, 2));
			boolean xh = Glass.inside(mx, my, cx + rw - 16, ly, 16, rh - 1);
			g.text(font, "✕", cx + rw - 12, ly + 5, xh ? BAD : DIM, false);
			hits.add(new Hit(cx + rw - 16, ly, 16, rh - 1, K_TODO_DEL, null, r.num, null, 2));
			g.text(font, r.text, cx + r.textX, ly + 5, done ? DIM : TEXT, false);
			if (r.shown != null) g.text(font, r.shown, cx + r.statusX, ly + 5, DIM, false);
			return;
		}
		if (r.stack != null) g.item(r.stack, cx + r.iconX, ly + 1);
		if (r.pill) {
			int px = cx + rw - PILL_W - 2;
			if (editing(r.id)) {
				String typed = "+ " + typed();
				g.text(font, typed, px + (PILL_W - font.width(typed)) / 2, ly + 5, typedColor(), false);
			} else g.text(font, r.pillText, cx + r.pillTextX, ly + 5, r.pillColor, false);
			hits.add(new Hit(px, ly + 2, PILL_W, rh - 5, K_HAVE, r.id, 0, null, 2));
		}
		g.text(font, r.text, cx + r.textX, ly + 5, r.kind == R_AUTO && r.status != null ? DIM : TEXT, false);
		if (r.shown != null) g.text(font, r.shown, cx + r.statusX, ly + 5, r.kind == R_AUTO ? GOOD : r.color, false);
	}

	private int stepperW(String label, int vw) {
		return font.width(label) + 6 + vw + 30;
	}

	/** "Label [-] value [+]"; a click on the value types it when {@code typed}. */
	private void stepper(GuiGraphicsExtractor g, int x, int y, String label, String val, int vw, int kind, boolean typed, int mx, int my, int accent) {
		g.text(font, label, x, y + 4, DIM, false);
		stepperBox(g, x + font.width(label) + 6, y, val, vw, kind, typed, mx, my, accent);
	}

	/** "[-] value [+]" ({@code vw} + 30 wide). */
	private void stepperBox(GuiGraphicsExtractor g, int bx, int y, String val, int vw, int kind, boolean typed, int mx, int my, int accent) {
		Glass.button(g, font, bx, y, 13, 15, "-", false, anim.toward(kind + "-", Glass.inside(mx, my, bx, y, 13, 15)));
		hits.add(new Hit(bx, y, 13, 15, kind, null, -1, null, 0));
		int vx = bx + 15;
		boolean ed = typed && editing("#qty");
		boolean hov = typed && Glass.inside(mx, my, vx, y, vw, 15);
		Glass.begin();
		Glass.round(g, vx, y, vw, 15, 5, ed ? 0x58000000 : 0x30000000);
		Glass.outline(g, vx, y, vw, 15, 5, ed ? Glass.argb(0xF0, accent) : Glass.argb(hov ? 0xA0 : 0x60, accent));
		Glass.end(g);
		g.text(font, val, vx + (vw - font.width(val)) / 2, y + 4, ed ? typedColor() : 0xFFFFFFFF, true);
		if (typed) hits.add(new Hit(vx, y, vw, 15, K_QTY_EDIT, null, 0, null, 0));
		int px = vx + vw + 2;
		Glass.button(g, font, px, y, 13, 15, "+", false, anim.toward(kind + "+", Glass.inside(mx, my, px, y, 13, 15)));
		hits.add(new Hit(px, y, 13, 15, kind, null, 1, null, 0));
	}

	private void foot(GuiGraphicsExtractor g, int x, int by, int w, int mx, int my) {
		String hint = switch (tab) {
			case 1 -> "click a goal to see it · right click: remove it · \"have\" = sacks, storage, inventory + what you type in";
			case 2 -> "click a todo to tick it · drag the handle to sort · right click: importance · Esc closes";
			default -> switch (view) {
				case 0 -> "click a part to fold it · right click: keep it whole · \"have\": sacks, storage, inventory + what you type in";
				case 1 -> "\"have\" counts compacted forms too (3 Fine Ruby = 19,200 Rough) · click it to add what SkyGlass cannot see (12k, 1.5m)";
				default -> "\"ready\" means every ingredient is there; the order goes from the raw materials up";
			};
		};
		int dw = font.width("Done") + 30, dx = x + w - dw - 12;
		g.text(font, Glass.ellipsize(font, hint, dx - x - 24), x + 12, by + 5, 0x70B8C4D6, false);
		Glass.button(g, font, dx, by, dw, 17, "Done", true, anim.toward("done", Glass.inside(mx, my, dx, by, dw, 17)));
		hits.add(new Hit(dx, by, dw, 17, K_DONE, null, 0, null, 0));
	}

	private void icon(GuiGraphicsExtractor g, String id, float x, float y, float scale) {
		ItemStack s = stack(id);
		if (s == null) return;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		g.item(s, 0, 0);
		g.pose().popMatrix();
	}

	private static ItemStack stack(String id) {
		if (ForgeData.COINS.equals(id)) {
			if (coin == null) coin = new ItemStack(Items.GOLD_NUGGET);
			return coin;
		}
		ItemStack s = Icons.of(id);
		if (s != null) return s;
		if (unknown == null) unknown = new ItemStack(Items.PAPER);
		return unknown;
	}

	private boolean editing(String id) {
		return id != null && id.equals(editId);
	}

	private static String caret() {
		return (System.currentTimeMillis() / 500) % 2 == 0 ? "_" : " ";
	}

	// ------------------------------------------------------------------------------------------------ input --

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		int mx = (int) e.x(), my = (int) e.y();
		boolean rightClick = e.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT;
		Hit hit = null;
		for (Hit h : hits) {
			if (!Glass.inside(mx, my, h.x(), h.y(), h.w(), h.h())) continue;
			if (h.area() == 1 && (my < lTop || my >= lBottom)) continue; // scrolled out of the list
			if (h.area() == 2 && (my < rTop || my >= rBottom)) continue;
			if (hit == null || h.kind() == K_HAVE || h.kind() == K_TODO_DEL || h.kind() == K_TODO_DRAG) hit = h; // the small parts sit on top of their line
		}
		boolean onEdit = hit != null && (hit.kind() == K_HAVE && editing(hit.id()) || hit.kind() == K_QTY_EDIT && editing("#qty"));
		if (editId != null && !onEdit) commit(); // a click anywhere else takes what was typed
		if (hit == null) return super.mouseClicked(e, doubleClick);
		PlannerStore.Data d = PlannerStore.get();
		int step = e.hasShiftDown() ? 10 : 1;
		List<PlannerStore.Todo> todos = d.todos;
		switch (hit.kind()) {
			case K_TAB -> {
				if (tab != hit.arg()) {
					tab = hit.arg();
					rowsDirty = true;
					cardKey = Long.MIN_VALUE;
					rTarget = rScroll = 0;
					todoField.focused = tab == 2;
					click(1f);
				}
			}
			case K_PICK -> {
				if (!hit.id().equals(d.target)) {
					PlannerStore.setTarget(hit.id());
					rTarget = rScroll = 0;
					click(1.1f);
				}
			}
			case K_VIEW -> {
				if (view != hit.arg()) {
					view = hit.arg();
					rowsDirty = true;
					rTarget = rScroll = 0;
					click(1f);
				}
			}
			case K_IVIEW -> {
				if (ironView != hit.arg()) {
					ironView = hit.arg();
					rowsDirty = true;
					rTarget = rScroll = 0;
					click(1f);
				}
			}
			case K_QTY -> {
				d.qty = Math.max(1, Math.min(999, d.qty + hit.arg() * step));
				PlannerStore.changed();
				click(hit.arg() < 0 ? 0.9f : 1.15f);
			}
			case K_SLOTS -> {
				d.slots = Math.max(1, Math.min(10, d.slots + hit.arg()));
				PlannerStore.changed();
				click(hit.arg() < 0 ? 0.9f : 1.15f);
			}
			case K_QF -> {
				d.quickForge = Math.max(0, Math.min(30, d.quickForge + hit.arg() * (e.hasShiftDown() ? 5 : 1)));
				PlannerStore.changed();
				click(hit.arg() < 0 ? 0.9f : 1.15f);
			}
			case K_QTY_EDIT -> {
				if (!editing("#qty")) startEdit("#qty", String.valueOf(d.qty));
			}
			case K_HAVE -> {
				if (!editing(hit.id())) {
					long extra = PlannerStore.extra(hit.id());
					startEdit(hit.id(), extra > 0 ? String.valueOf(extra) : "");
				}
			}
			case K_NODE -> {
				ForgePlan.Node n = hit.node();
				if (rightClick) { // keep this part whole, or break it down again
					if (n.stopped) d.stop.remove(n.id);
					else if (n.depth > 0 && n.recipe() != null && !n.cycle) d.stop.add(n.id);
					else return true;
					PlannerStore.changed();
					click(0.8f);
				} else if (!n.kids.isEmpty()) {
					if (!flipped.remove(n.key)) flipped.add(n.key);
					rowsDirty = true;
					click(1.2f);
				}
			}
			case K_FOLD -> {
				foldMode = hit.arg();
				flipped.clear();
				rowsDirty = true;
				rTarget = 0;
				click(1f);
			}
			case K_TO_GOAL -> { // the forge planner's goal into the Ironman goals (or there already: show it)
				int at = -1;
				for (int i = 0; i < d.goals.size(); i++) if (d.goals.get(i).id.equals(d.target)) at = i;
				if (at < 0) {
					PlannerStore.addGoal(d.target, d.qty);
					click(1.3f);
				} else {
					sel = at;
					tab = 1;
					rowsDirty = true;
					cardKey = Long.MIN_VALUE;
					rTarget = rScroll = 0;
					click(1f);
				}
			}
			case K_GOAL -> {
				if (rightClick && hit.arg() >= 0) {
					d.goals.remove(hit.arg());
					sel = -1;
					PlannerStore.changed();
					click(0.7f);
				} else if (!rightClick) {
					sel = hit.arg();
					rowsDirty = true;
					cardKey = Long.MIN_VALUE;
					rTarget = rScroll = 0;
					click(1.1f);
				}
			}
			case K_GOAL_ADD -> {
				if (hit.arg() == 0) PlannerStore.addGoal(d.target, d.qty);
				else { // the maxed mining gear: whatever of it is not a goal yet
					Set<String> have = new HashSet<>();
					for (PlannerStore.Goal gl : d.goals) have.add(gl.id);
					for (String id : MAXED) if (!have.contains(id) && ForgeData.recipe(id) != null) d.goals.add(new PlannerStore.Goal(id, 1));
					PlannerStore.changed();
				}
				sel = -1;
				click(1.3f);
			}
			case K_GQTY -> {
				if (sel >= 0 && sel < d.goals.size()) {
					PlannerStore.Goal gl = d.goals.get(sel);
					gl.qty = Math.max(1, Math.min(999, gl.qty + hit.arg() * step));
					PlannerStore.changed();
					click(hit.arg() < 0 ? 0.9f : 1.15f);
				}
			}
			case K_TODO_FIELD -> todoField.focused = true;
			case K_TODO_PRIO -> {
				newPrio = newPrio == 0 ? 1 : newPrio > 0 ? -1 : 0;
				click(1f);
			}
			case K_TODO_DAILY -> {
				newDaily = !newDaily;
				click(1f);
			}
			case K_TODO_ADD -> addTodo();
			case K_TODO_CHECK -> {
				if (hit.arg() < todos.size()) {
					PlannerStore.Todo t = todos.get(hit.arg());
					if (rightClick) t.prio = t.prio == 0 ? 1 : t.prio > 0 ? -1 : 0;
					else t.done = !t.done;
					todoChanged();
					click(t.done ? 1.3f : 0.9f);
				}
			}
			case K_TODO_DEL -> {
				if (hit.arg() < todos.size()) {
					todos.remove(hit.arg());
					todoChanged();
					click(0.7f);
				}
			}
			case K_TODO_DRAG -> dragTodo = hit.arg();
			case K_DAYSTART -> {
				d.dayStart = Math.floorMod(d.dayStart + hit.arg(), 24);
				PlannerStore.touched();
				click(1f);
			}
			case K_COMMGOAL -> {
				d.commGoal = Math.max(1, Math.min(20, d.commGoal + hit.arg()));
				PlannerStore.touched();
				Ironman.cardChanged();
				click(1f);
			}
			case K_TODAYHUD -> {
				GlassConfig.get().todayHud = !GlassConfig.get().todayHud;
				GlassConfig.save();
				click(1f);
			}
			case K_SEARCH -> search.focused = true;
			case K_DONE -> onClose();
			default -> {
			}
		}
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (dragTodo < 0) return super.mouseDragged(e, dx, dy);
		List<PlannerStore.Todo> todos = PlannerStore.get().todos;
		for (int[] t : todoYs) { // the line under the mouse: the dragged todo moves there
			if (e.y() < t[1] || e.y() >= t[1] + t[2] || t[0] == dragTodo) continue;
			if (dragTodo < todos.size() && t[0] < todos.size()) {
				todos.add(t[0], todos.remove(dragTodo));
				dragTodo = t[0];
				todoRev++;
			}
			break;
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (dragTodo >= 0) {
			dragTodo = -1;
			todoChanged();
			return true;
		}
		return super.mouseReleased(e);
	}

	private void todoChanged() {
		todoRev++;
		PlannerStore.touched();
		Ironman.cardChanged();
	}

	private void addTodo() {
		String text = todoField.text.strip();
		if (text.isEmpty()) return;
		PlannerStore.get().todos.add(new PlannerStore.Todo(text, newDaily, newPrio));
		todoField.text = "";
		todoChanged();
		click(1.3f);
	}

	private void click(float pitch) {
		if (this.minecraft != null && this.minecraft.player != null) this.minecraft.player.playSound(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 0.3f, pitch);
	}

	private void startEdit(String id, String start) {
		editId = id;
		editBuf = start;
		editFresh = !start.isEmpty();
		search.focused = false;
		todoField.focused = false;
	}

	/** What the field shows while typing: the old number highlighted (it is replaced by the first key), or what is typed and the caret. */
	private String typed() {
		return editFresh ? editBuf : editBuf + caret();
	}

	private int typedColor() {
		return editFresh ? accentText : 0xFFFFFFFF;
	}

	/** Takes what was typed: "12400", "12.4k", "1.5m", "2b". */
	private void commit() {
		String id = editId;
		editId = null;
		if (id == null) return;
		Long n = parse(editBuf);
		if (n == null) return;
		if (id.equals("#qty")) {
			PlannerStore.get().qty = (int) Math.max(1, Math.min(999, n));
			PlannerStore.changed();
		} else PlannerStore.setExtra(id, n);
	}

	static Long parse(String s) {
		String t = s.strip().toLowerCase(Locale.ROOT).replace(",", "").replace("_", "").replace(" ", "");
		if (t.isEmpty()) return 0L;
		double mult = 1;
		char last = t.charAt(t.length() - 1);
		if (last == 'k') mult = 1e3;
		else if (last == 'm') mult = 1e6;
		else if (last == 'b') mult = 1e9;
		if (mult > 1) t = t.substring(0, t.length() - 1);
		try {
			double v = Double.parseDouble(t) * mult;
			if (v < 0 || Double.isNaN(v) || v > 9e14) return null;
			return Math.round(v);
		} catch (NumberFormatException ex) {
			return null;
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (tab == 0 && mouseX < lRight + 4) lTarget -= (float) scrollY * RH * 2.5f;
		else if (mouseX >= lRight + 4) rTarget -= (float) scrollY * RH * 2.5f;
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (editId != null) {
			String c = e.codepointAsString().toLowerCase(Locale.ROOT);
			boolean qty = editId.equals("#qty");
			String allowed = qty ? "0123456789" : "0123456789.,kmb";
			if (c.length() == 1 && allowed.contains(c)) {
				if (editFresh) editBuf = ""; // typing replaces the old number
				editFresh = false;
				if (editBuf.length() < (qty ? 3 : 14)) editBuf += c;
			}
			return true;
		}
		if (!e.isAllowedChatCharacter()) return false;
		if (tab == 2) {
			todoField.focused = true;
			if (todoField.text.length() < 60) return todoField.chr(e);
			return true;
		}
		if (tab != 0) return false;
		search.focused = true;
		return search.chr(e);
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (editId != null) {
			if (e.isEscape()) editId = null;
			else if (e.isConfirmation() || e.key() == InputConstants.KEY_TAB) commit();
			else if (e.key() == InputConstants.KEY_BACKSPACE && !editBuf.isEmpty()) {
				editBuf = e.hasControlDown() || editFresh ? "" : editBuf.substring(0, editBuf.length() - 1);
				editFresh = false;
			}
			return true;
		}
		SearchField field = tab == 2 ? todoField : tab == 0 ? search : null;
		if (field != null) {
			if (e.isEscape() && !field.text.isEmpty()) {
				field.text = "";
				return true;
			}
			if (tab == 2 && e.isConfirmation()) {
				addTodo();
				return true;
			}
			if (!e.isEscape() && (field.focused || e.key() == InputConstants.KEY_BACKSPACE)) {
				field.focused = true;
				field.key(e);
				field.focused = true; // Enter does not leave the field here
				return true;
			}
		}
		return super.keyPressed(e);
	}

	@Override
	public void onClose() {
		if (editId != null) commit();
		PlannerStore.flush();
		this.minecraft.gui.setScreen(parent);
	}

	// ------------------------------------------------------------------------------------------------ numbers --

	/** 81,920 (grouped by hand: String.format is slow). */
	static String num(long n) {
		String s = Long.toString(Math.abs(n));
		StringBuilder b = new StringBuilder(s.length() + s.length() / 3 + 1);
		if (n < 0) b.append('-');
		int lead = s.length() % 3 == 0 ? 3 : s.length() % 3;
		b.append(s, 0, lead);
		for (int i = lead; i < s.length(); i += 3) b.append(',').append(s, i, i + 3);
		return b.toString();
	}

	/** 950, 12.4k, 3.4M, 1.2B */
	static String compact(long n) {
		if (n < 10_000) return num(n);
		if (n < 1_000_000) return one(n / 1e3) + "k";
		if (n < 1_000_000_000) return one(n / 1e6) + "M";
		return one(n / 1e9) + "B";
	}

	private static String one(double v) {
		if (v >= 100) return Long.toString(Math.round(v));
		long t = Math.round(v * 10);
		return t % 10 == 0 ? Long.toString(t / 10) : (t / 10) + "." + (t % 10);
	}

	/** 30s, 45m, 12h, 6h 30m, 3d 4h */
	static String dur(long s) {
		if (s < 60) return Math.max(0, s) + "s";
		if (s < 3600) return (s / 60) + "m";
		if (s < 86400) {
			long m = (s % 3600) / 60;
			return (s / 3600) + "h" + (m > 0 ? " " + m + "m" : "");
		}
		long h = (s % 86400) / 3600;
		return (s / 86400) + "d" + (h > 0 ? " " + h + "h" : "");
	}

	/** How long ago, short: "just now", "3m ago", "2h ago". */
	private static String ago(long ms) {
		return ms < 60_000 ? "just now" : dur(ms / 1000) + " ago";
	}
}
