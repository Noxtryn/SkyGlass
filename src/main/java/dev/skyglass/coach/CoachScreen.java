package dev.skyglass.coach;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Mayor;
import dev.skyglass.coach.CoachBlocks.Block;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.gui.Theme;
import dev.skyglass.nav.EnigmaSouls;
import dev.skyglass.nav.Npcs;
import dev.skyglass.planner.DashboardScreen;
import dev.skyglass.planner.Ironman;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import dev.skyglass.util.Mc;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The coach ({@code /sg coach}, 24.12.2026): what to do next and how, for the profile you are on. Home is the dashboard - the best next steps,
 * today's list, every area with its number, the next events; Goals, Gear and Guides are the library behind it. It reads what SkyGlass knows
 * anyway and never does anything by itself: a click is a way, one command or a page.
 * <p>
 * This class is the window: which page is open, scrolling, typing and what the clicks do. {@link CoachPages} says what stands on a page,
 * {@link CoachPlan} works out the steps. A page is laid out once and again only when something of it changed.
 */
public final class CoachScreen extends Screen {
	/** Its key in the settings. */
	public static final String KEY = "@coach";
	private static final int HEAD = 47, FOOT = 20, PAD = 12, BLUE = 0x62C4FF;
	private static final String[] TABS = {"Home", "Goals", "Gear", "Guides"};
	/** Opened again within ten minutes it is where you left it: in the middle of a guide, say. */
	private static final long KEEP_MS = 10 * 60_000L;
	private static String lastPage = "home";
	private static long lastAt;

	private final Screen parent;
	final CoachPen pen = new CoachPen();
	final CoachData data = CoachData.get();
	/** Numbers of a made-up player (the look pictures), else null. */
	private final CoachFacts sample;
	private CoachReader.Own own;
	/** Of which state of the remembered pages it is. */
	private long ownPages;
	CoachFacts facts;
	List<CoachPlan.Advice> plan = List.of();
	private int version = -1, digest;
	/** Counts up whenever the page has to be laid out anew. */
	int stamp;
	private long readAt, minute;

	String page;
	private final Deque<String> back = new ArrayDeque<>();
	private CoachPages.Page shown;
	private String laidFor = "";
	private final Column[] columns = {new Column(), new Column()};
	/** How far each page was scrolled when you left it. */
	final Map<String, float[]> places = new HashMap<>();
	private boolean wide, big;

	/** Steps folded open, and the rung of a ladder whose words are shown. */
	final Set<String> unfolded = new HashSet<>();
	private final Map<Integer, Integer> rungs = new HashMap<>();
	private String query = "", editing = "", edited = "";
	private boolean typing, released;
	private String said = "";
	private Runnable undo;
	private long saidAt;

	/** One column of the page: its blocks, where they stand, and how far it is scrolled. */
	private static final class Column {
		List<Block> blocks = List.of();
		int[] at = {};
		int x, w, all;
		float scroll, target;
	}

	public CoachScreen(Screen parent) {
		this(parent, null);
	}

	/** The coach with a search in it ({@code /sg coach scatha}). */
	public static CoachScreen searching(Screen parent, String words) {
		CoachScreen s = new CoachScreen(parent);
		s.search(words.strip().substring(0, Math.min(40, words.strip().length())));
		return s;
	}

	CoachScreen(Screen parent, CoachFacts sample) {
		super(Component.literal("SkyGlass Coach"));
		this.parent = parent;
		this.sample = sample;
		boolean keep = sample == null && System.currentTimeMillis() - lastAt < KEEP_MS && CoachPages.exists(data, lastPage) && !lastPage.equals("find");
		page = keep ? lastPage : "home";
		if (!main(page)) back.push(CoachPages.root(page));
	}

	// ------------------------------------------------------------------------------------------------ what it knows

	CoachStore.Profile profile() {
		return CoachStore.profile(facts.profile);
	}

	long now() {
		return System.currentTimeMillis();
	}

	Mayor.Info mayor() {
		return sample != null ? new Mayor.Info(sample.mayor, List.of(), "", "") : Mayor.get(BoardReader.onHypixel());
	}

	/** What you have of the Museum's XP and all there is. */
	int[] museum() {
		return sample != null ? new int[] {1240, 3650} : own.museumXp;
	}

	/** What the planner knows about today: commissions, the forge, what can be made. */
	List<Object[]> auto() {
		List<Object[]> out = new ArrayList<>();
		if (sample != null) {
			out.add(new Object[] {"Commissions today  2/4", false, null});
			return out;
		}
		for (Ironman.Auto a : Ironman.autoTodos()) out.add(new Object[] {a.text(), a.done(), a.id()});
		return out;
	}

	/** Reads anew when something was ticked, typed or read in a menu, and every ten seconds; what you own only when the window opens or your pages came in later. */
	private void look() {
		long now = System.currentTimeMillis();
		if (facts != null && version == CoachStore.version() && now - readAt < 10_000) return;
		readAt = now;
		if (sample != null) facts = sample;
		else {
			long pages = dev.skyglass.data.PageStore.get().version();
			if (pages != ownPages) own = null;
			ownPages = pages;
			try {
				if (own == null) own = CoachReader.own();
				facts = CoachReader.facts(own);
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("coach.CoachScreen:look", e);
				if (own == null) own = new CoachReader.Own();
				if (facts == null) facts = new CoachFacts();
			}
		}
		if (sample != null) CoachStore.into(facts, profile());
		int d = facts.digest();
		if (version == CoachStore.version() && d == digest && minute == now / 60_000) return; // the same as before: the page stays as it is
		version = CoachStore.version();
		digest = d;
		minute = now / 60_000;
		plan = CoachPlan.work(facts, data, profile(), now);
		stamp++;
	}

	// ------------------------------------------------------------------------------------------------ what the pages ask for

	boolean wide() {
		return wide;
	}

	String query() {
		return query;
	}

	String editing() {
		return editing;
	}

	String edited() {
		return edited;
	}

	int rung(int ladder) {
		return rungs.getOrDefault(ladder, -1);
	}

	/** A search shows the rung it found; one you chose yourself stays. */
	void show(int ladder, int rung) {
		rungs.putIfAbsent(ladder, rung);
	}

	void pick(int ladder, int rung) {
		if (rung(ladder) == rung) rungs.put(ladder, -1);
		else rungs.put(ladder, rung);
		stamp++;
	}

	void fold(String step) {
		if (!unfolded.remove(step)) unfolded.add(step);
		stamp++;
	}

	/** Opens a page; the arrow at the top leads back. */
	void open(String to) {
		if (to.equals(page)) return;
		remember();
		if (main(to)) back.clear();
		else back.push(page);
		turn(to);
	}

	/** Home, Goals, Gear and Guides: nothing lies before them. */
	private static boolean main(String page) {
		return page.equals(CoachPages.root(page)) && !page.equals("find");
	}

	void turn(String to) {
		page = to;
		editing = "";
		float[] at = places.getOrDefault(to, new float[2]);
		for (int i = 0; i < 2; i++) columns[i].scroll = columns[i].target = at[i];
		pen.motion = new Motion();
		pen.motion.snap("page", Fx.none() ? 0f : 10f);
		laidFor = "";
	}

	private void remember() {
		places.put(page, new float[] {columns[0].target, columns[1].target});
	}

	private void back() {
		if (page.equals("find")) {
			query = "";
			typing = false;
		}
		remember();
		String root = CoachPages.root(page);
		turn(!back.isEmpty() ? back.pop() : root.equals("find") ? "home" : root);
	}

	private void say(String text, Runnable undo) {
		said = text;
		this.undo = undo;
		saidAt = System.currentTimeMillis();
	}

	/** Ticks something off, or takes the tick away; {@code text}: what the line at the foot says ("" - nothing). */
	void tick(String name, boolean on, String text) {
		CoachStore.tick(facts.profile, name, on);
		if (sample != null && !on) sample.ticks.remove(name);
		if (!text.isEmpty()) say(text, on ? () -> tick(name, false, "") : null);
	}

	void today(String day, String id) {
		CoachStore.tickToday(facts.profile, day, id);
	}

	void later(CoachPlan.Advice a) {
		CoachStore.hide(facts.profile, a.id(), System.currentTimeMillis() + 86_400_000L);
		say("Out of sight until tomorrow: " + a.title(), () -> CoachStore.hide(facts.profile, a.id(), 0));
	}

	void follow(String goal) {
		CoachStore.follow(facts.profile, goal);
		boolean on = profile().goals.contains(goal);
		say((on ? "You follow: " : "No longer followed: ") + data.goals.get(goal).title(), null);
	}

	void focus(String area) {
		profile().focus = area;
		CoachStore.changed();
	}

	void edit(String key) {
		editing = key;
		edited = "";
		typing = false;
	}

	/** Scrolls a guide to one of its headings. */
	void jump(CoachBlocks.Doc doc, String heading) {
		int i = doc.heads.indexOf(heading);
		if (i < 0) for (int k = 0; k < doc.heads.size() && i < 0; k++) if (heading.startsWith(doc.heads.get(k))) i = k; // a long one stands in two lines
		if (i < 0) return;
		for (Column c : columns) for (int k = 0; k < c.blocks.size(); k++) if (c.blocks.get(k) == doc) c.target = c.at[k] + doc.places.get(i);
	}

	void web(String url) {
		if (sample == null && url.startsWith("https://")) Mc.openUri(url);
	}

	/** The way there: a page, a plan, a path in the world, or one command - each only on a click. */
	void go(String go) {
		int c = go.indexOf(':');
		if (c < 0) return;
		String what = go.substring(c + 1);
		switch (go.substring(0, c)) {
			case "guide" -> open("guide:" + what);
			case "plan" -> minecraft.gui.setScreen(DashboardScreen.planning(this, what));
			case "npc" -> {
				Npcs.Npc n = Npcs.find(what);
				if (n == null || minecraft.player == null) {
					say(n == null ? "SkyGlass does not know where " + what + " stands." : "Only in the game.", null);
					return;
				}
				leave();
				String words = Npcs.go(n);
				if (words != null) LuckShow.say(words, BLUE);
			}
			case "do" -> {
				if (minecraft.player == null) return;
				leave();
				LuckShow.say(EnigmaSouls.toggle(), BLUE);
			}
			case "warp", "cmd" -> {
				if (minecraft.player == null) return;
				leave();
				minecraft.player.connection.sendCommand(go.startsWith("warp:") ? "warp " + what : what);
			}
			default -> {
			}
		}
	}

	/** Back into the game: the way begins there. */
	private void leave() {
		minecraft.gui.setScreen(null);
	}

	/** Whether there is a SkyGlass AI to ask: a jar built without the online service has none. */
	boolean ai() {
		return sample != null || dev.skyglass.ai.AiCloud.available();
	}

	/** SkyGlass AI with a question about this page in its field; the player reads it and sends it. */
	void ask() {
		minecraft.gui.setScreen(dev.skyglass.ai.AiScreen.with(this, CoachQuestion.about(page, facts, data)));
	}

	// ------------------------------------------------------------------------------------------------ laying out

	private void lay(int x, int w) {
		String now = page + "|" + w + "|" + stamp + "|" + (page.equals("find") ? query : "") + "|" + GlassConfig.get().theme + "|" + Ui.accent() + "|" + GlassConfig.get().lightMode;
		if (now.equals(laidFor)) return;
		laidFor = now;
		shown = CoachPages.make(this, page);
		boolean two = wide && !shown.right().isEmpty();
		Column a = columns[0], b = columns[1];
		a.x = x;
		if (two) {
			a.w = Math.round((w - 14) * shown.share());
			b.x = x + a.w + 14;
			b.w = w - a.w - 14;
			a.blocks = shown.left();
			b.blocks = shown.right();
		} else {
			a.w = w;
			b.blocks = List.of();
			List<Block> all = new ArrayList<>(shown.rightFirst() ? shown.right() : shown.left());
			all.addAll(shown.rightFirst() ? shown.left() : shown.right());
			a.blocks = all;
		}
		for (Column c : columns) {
			c.at = new int[c.blocks.size()];
			int y = 0;
			for (int i = 0; i < c.at.length; i++) {
				Block k = c.blocks.get(i);
				if (i > 0) y += k.gap;
				c.at[i] = y;
				k.h = k.lay(font, c.w);
				y += k.h;
			}
			c.all = y + 2;
		}
	}

	// ------------------------------------------------------------------------------------------------ drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		dev.skyglass.gui.Theme.soften(g);
		dev.skyglass.gui.Theme.veil(g, 1f);
		if (!dev.skyglass.gui.Tone.light()) g.fill(0, 0, width, height, 0x5D000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		pen.motion.frame();
		pen.texts.clear = true;
		pen.hits.clear();
		pen.hint = "";
		look();
		int ww = Math.min(720, width - 20), wh = Math.min(440, height - 12), wx = (width - ww) / 2, wy = (height - wh) / 2;
		wide = ww >= 520;
		big = ww >= 600;
		lay(wx + PAD, ww - 2 * PAD - 4);

		pen.begin(g, font, mx, my, wy, wy + wh);
		try {
			Glass.pane(g, wx, wy, ww, HEAD, Ui.S3, 1f, false);
			head(wx, wy, ww);
			Glass.scale(g, wx + PAD, wy + HEAD, ww - 2 * PAD, Ui.accent(), 1f);
			pen.end();
		} catch (RuntimeException e) {
			pen.abort();
			throw e;
		}
		Glass.textScaled(g, font, "Coach", wx + 16, wy + 11, 1.3f, Ui.LABEL);

		int top = wy + HEAD + 8, bottom = wy + wh - FOOT;
		int slide = Math.round(pen.motion.spring("page", 0f));
		for (Column c : columns) if (!c.blocks.isEmpty()) column(g, c, mx, my, top, bottom, slide);

		pen.begin(g, font, mx, my, wy, wy + wh);
		foot(wx, wy + wh - 16, ww);
		pen.end();
	}

	/** Name and pages, search, Ask AI and Done; under them whose profile this is, or the way back and the page's name. */
	private void head(int wx, int wy, int ww) {
		int x = wx + 16 + Math.round(font.width("Coach") * 1.3f) + 14, y = wy + 10;
		String root = CoachPages.root(page);
		for (String t : TABS) {
			String id = t.toLowerCase(java.util.Locale.ROOT);
			int w = font.width(t) + 14;
			boolean on = root.equals(id), hot = pen.hot(x, y, w, Controls.CONTROL_H);
			Controls.tab(pen.g, x, y, w, Controls.CONTROL_H, on, pen.motion.fade(t, hot, 12f), Ui.accent());
			pen.text(t, x + 7, y + 4, Controls.tabText(on, hot ? 1f : 0f));
			pen.hits.add(x, y, w, Controls.CONTROL_H, 1, 0, id);
			x += w + 4;
		}
		int right = wx + ww - 14 - font.width("Done") - 18;
		boolean hot = pen.hot(right, y, font.width("Done") + 18, Controls.CONTROL_H);
		Controls.button(pen.g, font, pen.texts, right, y, font.width("Done") + 18, Controls.CONTROL_H, "Done", Controls.Style.TINTED, pen.motion.fade("done", hot, 12f), 1f);
		pen.hits.add(right, y, font.width("Done") + 18, Controls.CONTROL_H, 2, 0, null);
		if (big && ai()) {
			int w = font.width("Ask AI") + 16;
			right -= w + 6;
			hot = pen.hot(right, y, w, Controls.CONTROL_H);
			if (hot) pen.hint = "Opens SkyGlass AI with a question about this page - you send it";
			Controls.button(pen.g, font, pen.texts, right, y, w, Controls.CONTROL_H, "Ask AI", Controls.Style.GRAY, pen.motion.fade("ask", hot, 12f), 1f);
			pen.hits.add(right, y, w, Controls.CONTROL_H, 3, 0, null);
		}
		int sw = Math.min(170, right - 8 - x - 6);
		boolean field = sw >= 90;
		if (field) search(right - 8 - sw, y, sw);

		y = wy + 29;
		int from = wx + 16, end = wx + ww - 16;
		if (!field) { // a small window: a glass opens the search, its field stands here
			if (page.equals("find")) {
				pen.icon(Symbols.CHEVRON_LEFT, from, y - 1, "back", this::back, "Back");
				search(from + 20, y - 2, end - from - 20);
				return;
			}
			end -= CoachPen.BUTTON_H;
			pen.icon(Symbols.SEARCH, end, y - 1, "glass", () -> {
				open("find");
				typing = true;
			}, "Search guides, goals and gear");
			end -= 6;
		}
		if (shown.title().isEmpty()) {
			double level = facts.num("level");
			Stage stage = Stage.of(facts);
			String s = (facts.profile.isBlank() || facts.profile.equals("default") ? "Your profile" : facts.profile) + "  ·  " + (Double.isNaN(level) ? "level not known yet" : "Level " + (int) level + "  ·  " + stage.title + " game");
			pen.text(Texts.fit(font, s, end - from), from, y + 2, Ui.SECONDARY);
			return;
		}
		pen.icon(Symbols.CHEVRON_LEFT, from, y - 1, "back", this::back, "Back");
		String title = Texts.fit(font, shown.title(), end - from - 20);
		pen.text(title, from + 20, y + 2, Ui.LABEL);
		int after = from + 20 + font.width(title) + 9;
		if (end - after > 30) pen.text(Texts.fit(font, shown.sub(), end - after), after, y + 2, Ui.SECONDARY);
	}

	private void search(int x, int y, int w) {
		boolean hot = pen.hot(x, y, w, Controls.CONTROL_H);
		int clear = Controls.search(pen.g, font, pen.texts, x, y, w, Controls.CONTROL_H, query, "Search the coach", typing, System.currentTimeMillis() / 500 % 2 == 0, pen.motion.fade("search", hot, 12f));
		pen.hits.add(x, y, w, Controls.CONTROL_H, 4, 0, null);
		if (clear >= 0) pen.hits.add(clear - 3, y, 15, Controls.CONTROL_H, 5, 0, null);
	}

	private void column(GuiGraphicsExtractor g, Column c, int mx, int my, int top, int bottom, int slide) {
		int room = bottom - top, x = c.x + slide;
		c.target = Math.clamp(c.target, 0, Math.max(0, c.all - room));
		c.scroll += (c.target - c.scroll) * (1f - (float) Math.exp(-pen.motion.dt() * 16f));
		if (Math.abs(c.target - c.scroll) < 0.4f) c.scroll = c.target;
		int off = Math.round(c.scroll);
		g.enableScissor(c.x - 2, top, c.x + c.w + 7, bottom);
		try {
			pen.begin(g, font, mx, my, top, bottom);
			for (int i = 0; i < c.blocks.size(); i++) {
				Block b = c.blocks.get(i);
				int y = top + c.at[i] - off;
				if (y + b.h > top && y < bottom) b.draw(pen, x, y, c.w);
			}
			if (c.all > room) {
				float h = Math.max(10, room * room / (float) c.all), at = top + (room - h) * (c.scroll / Math.max(1, c.all - room));
				Glass.round(g, c.x + c.w + 4, Math.round(at), 2, Math.round(h), 1, 0x40FFFFFF);
			}
			pen.end();
			for (int i = 0; i < c.blocks.size(); i++) if (c.blocks.get(i) instanceof CoachBlocks.Doc d) d.words(pen, x, top + c.at[i] - off);
		} catch (RuntimeException e) {
			pen.abort();
			throw e;
		} finally {
			g.disableScissor();
		}
	}

	/** The line at the foot: what was just done (and a way to take it back), what the thing under the mouse does, else where the numbers come from. */
	private void foot(int wx, int y, int ww) {
		if (!said.isEmpty() && System.currentTimeMillis() - saidAt < 7000) {
			String s = Texts.fit(font, said, ww - 90);
			pen.text(s, wx + 16, y + 2, 0xFF000000 | Ui.GREEN);
			if (undo != null) {
				int x = wx + 16 + font.width(s) + 10, w = font.width("Undo");
				boolean hot = pen.hot(x - 4, y - 2, w + 8, 14);
				pen.text("Undo", x, y + 2, hot ? Ui.LABEL : 0xFF000000 | Glass.lighten(Ui.accent(), 0.25f));
				pen.hits.add(x - 4, y - 2, w + 8, 14, 6, 0, null);
			}
			return;
		}
		String s = !editing.isEmpty() ? "Type " + CoachKeys.name(editing) + ", then Enter. Esc: leave it." : !pen.hint.isEmpty() ? pen.hint : "It reads the menus you open. Type to search.";
		pen.text(Texts.fit(font, s, ww - 32), wx + 16, y + 2, pen.hint.isEmpty() && editing.isEmpty() ? Ui.TERTIARY : Ui.SECONDARY);
	}

	// ------------------------------------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		int i = pen.hits.find(e.x(), e.y());
		boolean wasEditing = !editing.isEmpty();
		if (i < 0 || pen.hits.kind(i) != 4) typing = false;
		if (i < 0) {
			if (wasEditing) commit();
			return true;
		}
		if (wasEditing) commit();
		switch (pen.hits.kind(i)) {
			case 1 -> {
				query = "";
				back.clear();
				String to = (String) pen.hits.ref(i);
				if (page.equals(to)) columns[0].target = columns[1].target = 0;
				else open(to);
			}
			case 2 -> onClose();
			case 3 -> ask();
			case 4 -> {
				typing = true;
				editing = "";
			}
			case 5 -> search("");
			case 6 -> {
				Runnable r = undo;
				said = "";
				undo = null;
				if (r != null) r.run();
			}
			default -> {
				if (pen.hits.ref(i) instanceof Runnable r) r.run();
			}
		}
		return true;
	}

	/** The words looked for: the first letter opens the results, the last one taken away closes them. */
	void search(String words) {
		boolean was = page.equals("find");
		query = words;
		if (words.isEmpty() && was && wide) back();
		else if (!words.isEmpty() && !was) open("find");
		rungs.clear();
		columns[0].target = columns[1].target = 0;
		typing = was || !words.isEmpty();
	}

	/** Takes the number that was typed in. */
	private void commit() {
		if (!edited.isEmpty()) CoachStore.type(facts.profile, editing, Double.parseDouble(edited));
		editing = edited = "";
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		Column c = !columns[1].blocks.isEmpty() && mx >= columns[1].x - 7 ? columns[1] : columns[0];
		c.target -= (float) sy * 34f;
		return true;
	}

	@Override
	public void tick() {
		Integer key = GlassConfig.get().keybinds.get(KEY);
		if (!released) released = key == null || key < 0 || !Mc.keyDown(key);
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (!editing.isEmpty()) {
			if (k == InputConstants.KEY_ESCAPE) editing = edited = "";
			else if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) {
				if (edited.isEmpty() && facts.typed.contains(editing)) CoachStore.type(facts.profile, editing, -1); // nothing typed: your own number goes away
				commit();
			} else if (k == InputConstants.KEY_BACKSPACE && !edited.isEmpty()) edited = edited.substring(0, edited.length() - 1);
			return true;
		}
		if (k == InputConstants.KEY_ESCAPE) {
			if (!main(page)) back();
			else if (typing) typing = false;
			else onClose();
			return true;
		}
		if (k == InputConstants.KEY_BACKSPACE) {
			if (!query.isEmpty()) search(query.substring(0, query.offsetByCodePoints(query.length(), -1)));
			else if (!typing && !main(page)) back(); // not while a word is being deleted
			return true;
		}
		Integer key = GlassConfig.get().keybinds.get(KEY);
		if (key != null && Mc.is(e, key) && query.isEmpty() && !typing) {
			if (released) onClose();
			return true;
		}
		if (e.isPaste() && typing) {
			String s = minecraft.keyboardHandler.getClipboard().replaceAll("[^\\p{Print}]", " ").strip();
			search((query + s).substring(0, Math.min(40, (query + s).length())));
			return true;
		}
		float page = height * 0.6f;
		float by = switch (k) {
			case InputConstants.KEY_DOWN -> 34;
			case InputConstants.KEY_UP -> -34;
			case InputConstants.KEY_PAGEDOWN -> page;
			case InputConstants.KEY_PAGEUP -> -page;
			case InputConstants.KEY_HOME -> -1e6f;
			case InputConstants.KEY_END -> 1e6f;
			default -> 0;
		};
		if (by != 0) {
			columns[0].target += by;
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (!e.isAllowedChatCharacter() || !released) return false;
		String c = e.codepointAsString();
		if (!editing.isEmpty()) {
			if (edited.length() < 7 && (c.matches("\\d") || c.equals(".") && !edited.isEmpty() && !edited.contains("."))) edited += c;
			return true;
		}
		if (query.length() < 40 && !(query.isEmpty() && c.isBlank())) search(query + c);
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void removed() {
		if (sample != null) return;
		lastPage = page;
		lastAt = System.currentTimeMillis();
		CoachStore.flush();
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}
}
