package dev.skyglass.coach;

import dev.skyglass.board.Mayor;
import dev.skyglass.coach.CoachBlocks.Block;
import dev.skyglass.coach.CoachPlan.Advice;
import dev.skyglass.events.SbEvents;
import dev.skyglass.planner.ForgeData;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * What stands on every page of the coach: the dashboard, the goals, the gear, the guides, an area, one goal, one guide, all steps, the levels
 * and what a search finds. A page is two columns of {@link CoachBlocks}; in a small window they stand under each other.
 */
final class CoachPages {
	/** A page: its name and the grey words behind it ("" for the four main ones), both columns, and the left one's part of the width. */
	record Page(String title, String sub, List<Block> left, List<Block> right, float share, boolean rightFirst) {
	}

	private final CoachScreen s;
	private final CoachFacts f;
	private final CoachData d;
	private final CoachStore.Profile p;
	private final List<Block> left = new ArrayList<>(), right = new ArrayList<>();

	private CoachPages(CoachScreen s) {
		this.s = s;
		this.f = s.facts;
		this.d = s.data;
		this.p = s.profile();
	}

	static Page make(CoachScreen s, String id) {
		CoachPages c = new CoachPages(s);
		int at = id.indexOf(':');
		String kind = at < 0 ? id : id.substring(0, at), what = at < 0 ? "" : id.substring(at + 1);
		return switch (kind) {
			case "goals" -> c.goals();
			case "gear" -> c.gear();
			case "guides" -> c.guides();
			case "steps" -> c.steps();
			case "level" -> c.level();
			case "find" -> c.find();
			case "area" -> c.area(Area.named(what));
			case "goal" -> c.goal(c.d.goals.get(what));
			case "guide" -> c.guide(c.d.guides.get(what));
			default -> c.home();
		};
	}

	/** Whether there is such a page (a remembered one may be gone after an update). */
	static boolean exists(CoachData d, String id) {
		int at = id.indexOf(':');
		if (at < 0) return List.of("home", "goals", "gear", "guides", "steps", "level", "find").contains(id);
		String what = id.substring(at + 1);
		return switch (id.substring(0, at)) {
			case "area" -> Area.named(what) != null;
			case "goal" -> d.goals.containsKey(what);
			case "guide" -> d.guides.containsKey(what);
			default -> false;
		};
	}

	/** The main page a page belongs to: its tab stays lit. A search belongs to none. */
	static String root(String id) {
		return id.startsWith("goal") ? "goals" : id.startsWith("guide") ? "guides" : id.equals("gear") || id.equals("find") ? id : "home";
	}

	// ------------------------------------------------------------------------------------------------ the way there

	/** What the button says that brings you there. */
	static String goLabel(String go) {
		return go.startsWith("plan:") ? "Plan" : go.startsWith("cmd:") ? "Open" : go.startsWith("warp:") ? "Warp" : go.startsWith("do:") ? "Show" : "Go";
	}

	/** What it does, in the line at the foot. */
	static String goHint(String go) {
		int c = go.indexOf(':');
		String what = c < 0 ? "" : go.substring(c + 1);
		return go.startsWith("npc:") ? "The way to " + what : go.startsWith("warp:") ? "Warps you there: /warp " + what : go.startsWith("cmd:") ? "Opens it: /" + what
				: go.startsWith("plan:") ? "What it takes, in the forge planner" : go.startsWith("do:") ? "Shows them in the world, and the way" : "How it is done, step by step";
	}

	private Runnable to(String page) {
		return () -> s.open(page);
	}

	private Runnable guideOf(String id) {
		return id == null || !d.guides.containsKey(id) ? null : to("guide:" + id);
	}

	// ------------------------------------------------------------------------------------------------ steps

	private Block card(Advice a, boolean open, boolean folds) {
		Runnable goes = a.go().isEmpty() ? null : () -> s.go(a.go());
		Runnable done = a.tick() == null ? null : () -> s.tick(a.tick(), true, "Done: " + a.title());
		return new CoachBlocks.StepCard(a, open, new CoachBlocks.Does(folds ? () -> s.fold(a.id()) : null, goLabel(a.go()), goes, guideOf(a.guide()), done, () -> s.later(a)));
	}

	private Block fold(Advice a) {
		return card(a, s.unfolded.contains(a.id()), true);
	}

	// ------------------------------------------------------------------------------------------------ home

	private Page home() {
		if (CoachToday.empty(f)) {
			left.add(new CoachBlocks.Note(Signs.INFO, Ui.BLUE, "Show the coach where you are",
					"Open the SkyBlock Menu, Your Skills, Heart of the Mountain and your Accessory Bag once. SkyGlass reads what you open."));
		}
		Area focus = Area.named(p.focus);
		left.add(new CoachBlocks.Head("What now?", focus == null ? "" : focus.title + " first", "All " + s.plan.size(), to("steps")));
		List<Advice> best = CoachPlan.pick(s.plan, 3, focus == null ? 1 : 2);
		for (Advice a : best) left.add(card(a, true, false));
		if (best.isEmpty()) left.add(new CoachBlocks.Say("Nothing is open right now. Pick a goal, or look into the guides.", Ui.SECONDARY));
		List<CoachData.Goal> goals = near(2);
		if (!goals.isEmpty()) {
			left.add(new CoachBlocks.Head("Goals", "", "All", to("goals")));
			pairs(left, goals.stream().map(this::goalCard).toList(), s.wide() ? 2 : 1);
		}

		String day = CoachReader.day();
		List<CoachToday.Item> today = CoachToday.list(f, d, p, day, s.auto());
		if (!today.isEmpty()) {
			int[] n = CoachToday.count(today);
			left.add(new CoachBlocks.Head("Today", n[0] + " of " + n[1], "", null));
			List<Block> rows = new ArrayList<>();
			for (CoachToday.Item i : today) {
				Runnable go = !i.go().isEmpty() ? () -> s.go(i.go()) : guideOf(i.guide());
				rows.add(new CoachBlocks.TodayRow(i, i.own() ? () -> s.today(day, i.id().substring(4)) : null, go));
			}
			left.add(new CoachBlocks.Panel(rows));
		}

		right.add(new CoachBlocks.LevelCard(f.num("level"), Stage.of(f), to("level")));
		right.add(new CoachBlocks.Head("Areas"));
		Block[] pair = new Block[2];
		int k = 0;
		for (Area a : Area.values()) {
			if (a == Area.LEVEL) continue; // it is the card above
			pair[k++] = new CoachBlocks.Tile(a, CoachAreas.of(a, f), to("area:" + a.key()));
			if (k == 2) {
				right.add(new CoachBlocks.Side(4, pair).gap(k == 0 ? 4 : 3));
				pair = new Block[2];
				k = 0;
			}
		}
		if (k > 0) right.add(new CoachBlocks.Side(4, pair).gap(3));
		right.add(new CoachBlocks.Head("Soon"));
		right.add(new CoachBlocks.Panel(soon()));
		return new Page("", "", left, right, 0.56f, false);
	}

	/** The goals for the dashboard: the ones you follow, then the nearest of your stage. */
	private List<CoachData.Goal> near(int n) {
		List<CoachData.Goal> out = new ArrayList<>();
		for (String id : p.goals) if (out.size() < n && d.goals.containsKey(id) && !CoachPlan.goalDone(d.goals.get(id), f)) out.add(d.goals.get(id));
		Stage at = Stage.of(f);
		for (CoachData.Goal g : sorted(g -> at.outside(g.from(), g.to()) == 0 && !p.goals.contains(g.id()) && !CoachPlan.goalDone(g, f))) if (out.size() < n) out.add(g);
		return out;
	}

	/** Events that come round all the time, and the guide each one belongs to. */
	private static final List<String> OFTEN = List.of("Dark Auction", "Jacob's Contest", "Fallen Star Cult", "Bank Interest");

	private static String guideOfEvent(String event) {
		return switch (event) {
			case "Jacob's Contest" -> "jacobs-contest";
			case "Jerry's Workshop", "Season of Jerry" -> "jerry-workshop";
			case "Hoppity's Hunt" -> "chocolate-factory";
			case "Election opens", "New Mayor" -> "mayors";
			case "Fishing Festival" -> "fishing";
			case "Year of the Seal" -> "year-of-the-seal";
			case "Bank Interest" -> "ironman-money";
			default -> "events";
		};
	}

	/** The next two of the frequent events, the next two of the rare ones, and the mayor. */
	private List<Block> soon() {
		long now = s.now();
		List<Object[]> often = new ArrayList<>(), rare = new ArrayList<>();
		for (SbEvents.Event e : SbEvents.ALL) {
			List<SbEvents.Slot> next = e.rule().next(now, 1);
			if (!next.isEmpty()) (OFTEN.contains(e.name()) ? often : rare).add(new Object[] {e, next.get(0)});
		}
		Comparator<Object[]> first = Comparator.comparingLong(x -> ((SbEvents.Slot) x[1]).start());
		often.sort(first);
		rare.sort(first);
		List<Object[]> both = new ArrayList<>(often.subList(0, Math.min(2, often.size())));
		both.addAll(rare.subList(0, Math.min(2, rare.size())));
		both.sort(first);
		List<Block> out = new ArrayList<>();
		for (Object[] x : both) {
			SbEvents.Event e = (SbEvents.Event) x[0];
			out.add(new CoachBlocks.SoonRow(e, (SbEvents.Slot) x[1], guideOf(guideOfEvent(e.name()))));
		}
		Mayor.Info m = s.mayor();
		if (m != null && m.name() != null && !m.name().isBlank()) {
			out.add(new CoachBlocks.Line(Signs.MAYOR, Area.ACCESSORIES.color, "Mayor " + m.name(), m.minister() == null || m.minister().isBlank() ? "" : "with " + m.minister(), guideOf("mayors"),
					"What the mayors are good for"));
		}
		return out;
	}

	// ------------------------------------------------------------------------------------------------ all steps

	private Page steps() {
		for (CoachData.Time t : CoachData.Time.values()) {
			List<Block> to = t.ordinal() < 2 ? left : right;
			List<Advice> of = s.plan.stream().filter(a -> a.time() == t).toList();
			if (of.isEmpty()) continue;
			to.add(new CoachBlocks.Head(t == CoachData.Time.QUICK ? "You have 15 minutes" : t == CoachData.Time.HOUR ? "An hour" : t == CoachData.Time.EVENING ? "An evening" : "Some days", String.valueOf(of.size()), "", null));
			for (Advice a : of) to.add(fold(a));
		}
		if (left.isEmpty() && right.isEmpty()) left.add(new CoachBlocks.Say("Nothing is open right now.", Ui.SECONDARY));
		return new Page("Everything you can do now", s.plan.size() + " steps, the best first", left, right, 0.5f, false);
	}

	// ------------------------------------------------------------------------------------------------ an area

	private Page area(Area a) {
		List<Advice> of = s.plan.stream().filter(x -> x.area() == a).toList();
		left.add(new CoachBlocks.Head("Next steps", of.size() > 6 ? "the best 6 of " + of.size() : "", "", null));
		for (int i = 0; i < Math.min(6, of.size()); i++) left.add(i == 0 ? card(of.get(0), true, false) : fold(of.get(i)));
		if (of.isEmpty()) left.add(new CoachBlocks.Say(CoachAreas.of(a, f).known() ? "Nothing open here for your stage. Look at the goals and the guides." : "Nothing yet. " + CoachAreas.hint(a, f) + ", then there is more to say.", Ui.SECONDARY));
		boolean head = false;
		for (CoachData.Line l : d.gear) {
			if (l.area() != a) continue;
			if (!head) left.add(new CoachBlocks.Head("Gear"));
			head = true;
			left.add(ladder(l, l.name()));
		}

		boolean mine = a.key().equals(p.focus);
		right.add(new CoachBlocks.Buttons(List.of(new CoachBlocks.Press(mine ? "First on Home" : "Put it first on Home", mine ? Controls.Style.FILLED : Controls.Style.TINTED,
				() -> s.focus(mine ? "" : a.key()), mine ? "Click: no area goes first any more" : "Steps of " + a.title + " go to the front of \"What now?\""))));
		right.add(new CoachBlocks.Head("Your numbers"));
		right.add(new CoachBlocks.Panel(numbers(CoachAreas.numbers(a))));
		Stage at = Stage.of(f);
		List<CoachData.Goal> goals = new ArrayList<>(sorted(g -> g.area() == a && !CoachPlan.goalDone(g, f)));
		goals.sort(Comparator.comparingInt(g -> Math.abs(at.outside(g.from(), g.to())))); // your stage first; the furthest along stay in front within one
		if (!goals.isEmpty()) {
			right.add(new CoachBlocks.Head("Goals"));
			for (int i = 0; i < Math.min(5, goals.size()); i++) right.add(goalCard(goals.get(i)));
		}
		right.add(new CoachBlocks.Head("Guides"));
		for (CoachData.Guide g : d.guides(a, Stage.of(f))) right.add(new CoachBlocks.GuideRow(g, "", to("guide:" + g.id())));
		CoachAreas.Status st = CoachAreas.of(a, f);
		return new Page(a.title, st.text(), left, right, 0.56f, false);
	}

	private List<Block> numbers(List<String> keys) {
		List<Block> rows = new ArrayList<>();
		for (String k : keys) rows.add(new CoachBlocks.NumberRow(s, k, f, () -> s.edit(k)));
		return rows;
	}

	// ------------------------------------------------------------------------------------------------ goals

	private int met(CoachData.Goal g) {
		int n = 0;
		for (int i = 0; i < g.parts().size(); i++) if (CoachPlan.part(g.parts().get(i), g.id(), i, f).yes()) n++;
		return n;
	}

	private Block goalCard(CoachData.Goal g) {
		return new CoachBlocks.GoalCard(g, met(g), CoachPlan.goalProgress(g, f), p.goals.contains(g.id()), to("goal:" + g.id()), () -> s.follow(g.id()));
	}

	/** Goals, the furthest along first. */
	private List<CoachData.Goal> sorted(Predicate<CoachData.Goal> which) {
		List<CoachData.Goal> out = new ArrayList<>(d.goals.values().stream().filter(which).toList());
		out.sort(Comparator.comparingDouble((CoachData.Goal g) -> CoachPlan.goalProgress(g, f)).reversed());
		return out;
	}

	private void grid(String head, String trail, List<CoachData.Goal> goals) {
		if (goals.isEmpty()) return;
		left.add(new CoachBlocks.Head(head, trail, "", null));
		pairs(left, goals.stream().map(this::goalCard).toList(), s.wide() ? 2 : 1);
	}

	/** Blocks in rows of {@code n}. */
	private static void pairs(List<Block> to, List<Block> all, int n) {
		for (int i = 0; i < all.size(); i += n) {
			Block[] row = new Block[n];
			for (int j = 0; j < n && i + j < all.size(); j++) row[j] = all.get(i + j);
			to.add(n == 1 ? row[0] : new CoachBlocks.Side(6, row));
		}
	}

	private Page goals() {
		Stage at = Stage.of(f);
		List<CoachData.Goal> mine = new ArrayList<>();
		for (String id : p.goals) if (d.goals.containsKey(id)) mine.add(d.goals.get(id));
		if (mine.isEmpty()) left.add(new CoachBlocks.Note(Signs.STAR, Ui.accent(), "Follow a goal", "Click its star: its next part then goes to the front of \"What now?\", and the coach plans the way there."));
		grid("You follow", "", mine);
		Predicate<CoachData.Goal> rest = g -> !p.goals.contains(g.id()), open = rest.and(g -> !CoachPlan.goalDone(g, f));
		grid("Now", at.title, sorted(open.and(g -> at.outside(g.from(), g.to()) == 0)));
		grid("Still open from before", "", sorted(open.and(g -> at.outside(g.from(), g.to()) > 0)));
		for (Stage next = at.next(); next != null; next = next.next()) {
			Stage n = next;
			grid("Later", n.title, sorted(open.and(g -> g.from() == n)));
		}
		grid("Done", "", sorted(rest.and(g -> CoachPlan.goalDone(g, f))));
		return new Page("", "", left, right, 1f, false);
	}

	private Page goal(CoachData.Goal g) {
		boolean done = CoachPlan.goalDone(g, f), follows = p.goals.contains(g.id());
		left.add(new CoachBlocks.Head("What it takes", done ? "" : met(g) + " of " + g.parts().size(), "", null));
		for (int i = 0; i < g.parts().size(); i++) {
			CoachData.Part part = g.parts().get(i);
			String tick = CoachPlan.goalTick(g.id(), i), item = CoachPlan.item(part.need());
			boolean ticked = f.ticks.containsKey(tick);
			Need.State st = done ? Need.YES : CoachPlan.part(part, g.id(), i, f);
			String hint = "";
			if (st.answer() == Need.Answer.UNKNOWN) for (Need n : part.need()) for (String k : n.unknown(f)) if (hint.isEmpty() && f.atLeast(k) <= 0) hint = CoachKeys.hint(k) + ".";
			String gd = part.guide().isEmpty() ? null : part.guide();
			left.add(new CoachBlocks.PartRow(part, st, g.area(), ticked, hint, () -> s.tick(tick, !ticked, ticked ? "" : "Ticked: " + part.text()), guideOf(gd), item == null ? null : () -> s.go("plan:" + item)));
		}
		right.add(new CoachBlocks.Hero(g, (float) CoachPlan.goalProgress(g, f)));
		List<CoachBlocks.Press> press = new ArrayList<>();
		press.add(new CoachBlocks.Press(follows ? "Following" : "Follow", follows ? Controls.Style.FILLED : Controls.Style.TINTED, () -> s.follow(g.id()),
				follows ? "Click: do not follow it any more" : "Its next part goes to the front of \"What now?\""));
		String item = CoachPlan.item(g.done());
		if (item != null) press.add(new CoachBlocks.Press("Plan", Controls.Style.GRAY, () -> s.go("plan:" + item), "What it takes, in the forge planner"));
		if (s.ai()) press.add(new CoachBlocks.Press("Ask AI", Controls.Style.GRAY, () -> s.ask(), "Opens SkyGlass AI with a question about it - you send it"));
		right.add(new CoachBlocks.Buttons(press).gap(6));
		right.add(new CoachBlocks.Head("Guides"));
		List<String> ids = new ArrayList<>();
		if (d.guides.containsKey(g.guide())) ids.add(g.guide());
		for (CoachData.Part part : g.parts()) if (d.guides.containsKey(part.guide()) && !ids.contains(part.guide())) ids.add(part.guide());
		for (String id : ids) right.add(new CoachBlocks.GuideRow(d.guides.get(id), "", to("guide:" + id)));
		return new Page(g.title(), g.area().title + "  ·  " + stages(g.from(), g.to()), left, right, 0.58f, true);
	}

	/** "Mid", "Mid to Late". */
	static String stages(Stage from, Stage to) {
		return from == to ? from.title : from.title + " to " + to.title;
	}

	// ------------------------------------------------------------------------------------------------ gear

	private Block ladder(CoachData.Line l, String name) {
		int at = d.gear.indexOf(l), chosen = s.rung(at);
		Runnable[] pick = new Runnable[l.tiers().size()];
		for (int i = 0; i < pick.length; i++) {
			int to = i;
			pick[i] = () -> s.pick(at, to);
		}
		Runnable plan = null, tick = null;
		if (chosen >= 0) {
			CoachData.Tier t = l.tiers().get(chosen);
			if (ForgeData.recipe(t.id()) != null && !CoachPlan.owned(t, f)) plan = () -> s.go("plan:" + t.id());
			String name2 = "gear:" + t.id();
			boolean ticked = f.ticks.containsKey(name2);
			if (ticked || !CoachPlan.owned(t, f)) tick = () -> s.tick(name2, !ticked, ticked ? "" : "Yours: " + t.name());
		}
		return new CoachBlocks.Ladder(l, f, chosen, name, pick, plan, tick, guideOf(l.guide()));
	}

	private Page gear() {
		if (!f.itemsSeen) left.add(new CoachBlocks.Note(Signs.CHEST, Ui.BLUE, "What do you have?", "Open your Ender Chest and backpacks (or /sg storage) once: then SkyGlass ticks what you own. You can tick it yourself, too."));
		for (Area a : Area.values()) {
			List<Block> of = new ArrayList<>();
			for (CoachData.Line l : d.gear) if (l.area() == a) of.add(ladder(l, l.name()));
			if (of.isEmpty()) continue;
			left.add(new CoachBlocks.Head(a.title, "", "Open", to("area:" + a.key())));
			pairs(left, of, s.wide() ? 2 : 1);
		}
		return new Page("", "", left, right, 1f, false);
	}

	// ------------------------------------------------------------------------------------------------ guides

	private Block row(CoachData.Guide g) {
		return new CoachBlocks.GuideRow(g, "", to("guide:" + g.id()));
	}

	private Page guides() {
		Stage at = Stage.of(f);
		// what fits right now: the guides of the best steps
		List<Block> now = new ArrayList<>();
		List<String> seen = new ArrayList<>();
		for (Advice a : s.plan) {
			if (now.size() >= 4) break;
			if (!d.guides.containsKey(a.guide()) || seen.contains(a.guide())) continue;
			seen.add(a.guide());
			now.add(new CoachBlocks.GuideRow(d.guides.get(a.guide()), "For: " + a.title(), to("guide:" + a.guide())));
		}
		if (!now.isEmpty()) {
			left.add(new CoachBlocks.Head("Good to read now"));
			pairs(left, now, s.wide() ? 2 : 1);
		}
		for (Area a : Area.values()) {
			List<Block> of = new ArrayList<>();
			for (CoachData.Guide g : a == Area.LEVEL ? d.guides.values().stream().filter(x -> x.area() == a).toList() : d.guides(a, at)) of.add(row(g));
			if (of.isEmpty()) continue;
			left.add(new CoachBlocks.Head(a.title));
			pairs(left, of, s.wide() ? 2 : 1);
		}
		return new Page("", "", left, right, 1f, false);
	}

	private static String host(String url) {
		int a = url.indexOf("://"), b = url.indexOf('/', a + 3);
		String h = url.substring(a + 3, b < 0 ? url.length() : b);
		return h.startsWith("www.") ? h.substring(4) : h;
	}

	/** The last part of an address in words: "Heart of the Mountain". */
	private static String last(String url) {
		String t = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
		t = t.substring(t.lastIndexOf('/') + 1);
		int cut = t.indexOf('?');
		if (cut >= 0) t = t.substring(0, cut);
		return java.net.URLDecoder.decode(t, java.nio.charset.StandardCharsets.UTF_8).replace('_', ' ').replace('-', ' ');
	}

	private Page guide(CoachData.Guide g) {
		CoachBlocks.Doc doc = new CoachBlocks.Doc(g.body());
		if (g.old(java.time.LocalDate.now())) left.add(new CoachBlocks.Note(Signs.CLOCK, Ui.ORANGE, "Checked a while ago", "SkyBlock changes every few weeks: numbers in here may have moved."));
		left.add(doc);
		List<Block> heads = new ArrayList<>();
		for (String h : headings(g.body())) heads.add(new CoachBlocks.Link(h, () -> s.jump(doc, h), "Go to this part"));
		if (heads.size() > 1) {
			right.add(new CoachBlocks.Head("In this guide"));
			right.add(new CoachBlocks.Panel(heads));
		}
		List<CoachData.Guide> next = new ArrayList<>(d.guides(g.area(), Stage.of(f)));
		next.remove(g);
		if (!next.isEmpty()) {
			right.add(new CoachBlocks.Head("Read next"));
			for (int i = 0; i < Math.min(5, next.size()); i++) right.add(row(next.get(i)));
		}
		right.add(new CoachBlocks.Head("Where it is from"));
		List<Block> from = new ArrayList<>();
		for (String u : g.sources()) from.add(new CoachBlocks.Link(last(u) + "  ·  " + host(u), () -> s.web(u), "Opens in your browser"));
		right.add(new CoachBlocks.Panel(from));
		right.add(new CoachBlocks.Say("Checked " + day(g.checked()) + ", SkyBlock " + g.game() + ". In SkyGlass's own words.", Ui.TERTIARY));
		return new Page(g.title(), g.area().title + "  ·  " + stages(g.from(), g.to()), left, right, 0.66f, false);
	}

	private static String day(java.time.LocalDate d) {
		return d.format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH));
	}

	private static List<String> headings(String body) {
		List<String> out = new ArrayList<>();
		for (String l : body.split("\n")) if (l.startsWith("## ")) out.add(dev.skyglass.ai.Markdown.plain(l.substring(3)).strip());
		return out;
	}

	// ------------------------------------------------------------------------------------------------ the levels

	private Page level() {
		left.add(new CoachBlocks.Head("Where XP is left", "the most first", "", null));
		right.add(new CoachBlocks.Head("Not known yet"));
		java.util.Map<String, List<Block>> open = new java.util.LinkedHashMap<>();
		for (CoachLevel.Source x : CoachLevel.sources(f, s.museum())) {
			if (x.known()) left.add(new CoachBlocks.SourceRow(x, guideOf(x.guide())));
			else open.computeIfAbsent(x.hint(), k -> new ArrayList<>()).add(new CoachBlocks.Line(x.area().sign, x.area().color, x.name(), "up to " + Need.number(x.all()), guideOf(x.guide()), "The guide about it"));
		}
		open.forEach((hint, rows) -> {
			right.add(new CoachBlocks.Say(hint + ":", Ui.SECONDARY));
			right.add(new CoachBlocks.Panel(rows).gap(3));
		});
		if (left.size() == 1) left.add(new CoachBlocks.Say("Nothing yet: open the menus at the right once.", Ui.SECONDARY));
		right.add(new CoachBlocks.Head("Guides"));
		right.add(row(d.guides.get("level-guide")));
		right.add(row(d.guides.get("stages")));
		double level = f.num("level");
		return new Page("SkyBlock Level", Double.isNaN(level) ? "Open the SkyBlock Menu once" : Need.number(Math.floor(level)) + "  ·  " + Math.round(level % 1 * 100) + " / 100 XP to the next", left, right, 0.54f, false);
	}

	// ------------------------------------------------------------------------------------------------ search

	private static boolean all(String text, String[] words) {
		String low = text.toLowerCase(Locale.ROOT);
		for (String w : words) if (!low.contains(w)) return false;
		return true;
	}

	/** The line of a guide in which the words stand. */
	private static String around(CoachData.Guide g, String[] words) {
		for (String l : g.body().split("\n")) {
			String low = l.toLowerCase(Locale.ROOT);
			if (l.isBlank() || l.startsWith("#") || l.startsWith("|--") || !low.contains(words[0])) continue;
			String t = plain(l);
			int at = t.toLowerCase(Locale.ROOT).indexOf(words[0]);
			if (at > 34) t = "…" + t.substring(t.indexOf(' ', at - 24) + 1);
			return t;
		}
		return g.area().title;
	}

	/** A line of a guide without its marks: "- **Drill**: x" and "| Drill | 5 |" become "Drill: x" and "Drill · 5". */
	static String plain(String line) {
		String t = line.strip();
		if (t.startsWith("|")) {
			List<String> cells = new ArrayList<>();
			for (String c : t.split("\\|")) if (!c.isBlank()) cells.add(c.strip());
			t = String.join(" · ", cells);
		}
		return dev.skyglass.ai.Markdown.plain(t.replaceFirst("^(-|\\d+\\.)\\s+", "")).replaceAll("\\s+", " ").strip();
	}

	private Page find() {
		String q = s.query().strip();
		String[] words = q.toLowerCase(Locale.ROOT).split("\\s+");
		if (q.isEmpty()) {
			left.add(new CoachBlocks.Say("Type what you look for: an item, a boss, a skill, a word you do not know.", Ui.SECONDARY));
			return new Page("Search", "", left, right, 1f, false);
		}
		List<CoachData.Goal> goals = d.goals.values().stream().filter(g -> all(g.title(), words)).limit(4).toList();
		if (!goals.isEmpty()) {
			left.add(new CoachBlocks.Head("Goals"));
			for (CoachData.Goal g : goals) left.add(goalCard(g));
		}
		int n = 0;
		for (CoachData.Line l : d.gear) {
			int hit = -1;
			for (int i = 0; i < l.tiers().size(); i++) if (all(l.tiers().get(i).name(), words)) hit = i;
			if (hit < 0 && !all(l.title(), words)) continue;
			if (n++ == 0) left.add(new CoachBlocks.Head("Gear"));
			if (n > 4) break;
			if (hit >= 0) s.show(d.gear.indexOf(l), hit);
			left.add(ladder(l, l.title()));
		}
		List<Advice> steps = s.plan.stream().filter(a -> all(a.title() + " " + a.why() + " " + a.gain(), words)).limit(5).toList();
		if (!steps.isEmpty()) {
			left.add(new CoachBlocks.Head("What you can do"));
			for (Advice a : steps) left.add(fold(a));
		}
		List<CoachData.Guide> guides = d.search(q);
		if (!guides.isEmpty()) {
			right.add(new CoachBlocks.Head("Guides", guides.size() > 12 ? "the best 12 of " + guides.size() : "", "", null));
			for (CoachData.Guide g : guides.subList(0, Math.min(12, guides.size()))) right.add(new CoachBlocks.GuideRow(g, around(g, words), to("guide:" + g.id())));
		}
		if (left.isEmpty() && right.isEmpty()) left.add(new CoachBlocks.Say("Nothing with these words. SkyGlass AI may know it: the button is at the top.", Ui.SECONDARY));
		boolean one = left.isEmpty() || right.isEmpty();
		if (left.isEmpty()) {
			left.addAll(right);
			right.clear();
		}
		return new Page("Search", "\"" + q + "\"", left, right, one ? 1f : 0.5f, false);
	}
}
