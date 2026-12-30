package dev.skyglass.map;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.gui.Theme;
import dev.skyglass.gui.Tone;
import dev.skyglass.gui.TurnedPicture;
import dev.skyglass.nav.NpcScreen;
import dev.skyglass.nav.Npcs;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import dev.skyglass.util.Mc;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * The big map (24.12.2026, phase 2 of docs/MINIMAP-PLAN.md): all of the island you are on, its blocks from straight above; what you have not seen yet is dark.
 * One drags it and zooms with the wheel; a click on something, or on what the search finds, starts the way there, as {@code /sg goto} does. On it: the NPCs,
 * the warps, the places, your waypoints, you and your way. The slider cuts the island open at a height; in a cave the map begins with that cave. Opened with its
 * key (M unless changed) or {@code /sg map}.
 */
public final class MapScreen extends Screen {
	static final MapPicture GROUND = new MapPicture(Identifier.fromNamespaceAndPath("skyglass", "minimap/whole"), "SkyGlass map");
	/** Its key among the saved ones. */
	public static final String KEY = "@map";

	private static final int HEAD = 52, EDGE = 8, ROW = 17, ROWS = 8;
	/** How far under the window's upper edge the filters are, how high they are, and where the list of what was found opens. */
	private static final int TABS = 30, TAB = 16, LIST = 31;
	/** So much of the slider is the heights; at its upper end one looks from the sky. */
	private static final float FLOORS = 0.9f;
	/** What one has not seen yet comes in as often as that. */
	private static final long AGAIN = 700;
	static final int H_DONE = 1, H_STOP = 2, H_SEARCH = 3, H_CLEAR = 4, H_KIND = 5, H_CLOSER = 6, H_FARTHER = 7, H_ME = 8, H_FLOOR = 9, H_FOUND = 10, H_ELSEWHERE = 11, H_NOTHING = 12;

	/** What can be switched off; the names of the areas belong to the ground and stay. */
	private static final int[] KINDS = {MapData.NPC, MapData.WARP, MapData.PLACE, MapData.OWN};
	private static final String[] LABELS = {"NPCs", "Warps", "Places", "Waypoints"};
	private static final String[] WHAT = {"NPC", "Warp", "Area", "Place", "Your waypoint", "You are on your way there"};
	/** Which are off, until the game ends. */
	private static final boolean[] OFF = new boolean[KINDS.length];

	private final Screen parent;
	private final Texts texts = new Texts();
	final Hits hits = new Hits();
	private final Motion motion = new Motion();

	private Island island = Island.UNKNOWN;
	private MapData data;
	MapView view;
	private Vec3 me = Vec3.ZERO;
	private float yaw;
	/** Where the island is cut open; null: one looks from the sky. */
	MapGround.Eye eye;
	/** What {@link BlockWorld#version} was when one asked how far the land reaches. */
	private int land = -1;
	/** It is certain what the map begins with: the blocks around you are known, or you have picked a height. */
	private boolean begun;
	private List<MapData.Mark> own = List.of();
	private MapWay way;
	/** Everything with a sign, the uppermost last, and how much there is of what can be switched off. */
	private List<MapData.Mark> marks = List.of();
	private final int[] many = new int[KINDS.length];
	/** When one looked last, and since when the ground is to be seen (0: it is not yet). */
	private long looked, shown;

	String query = "";
	private boolean typing;
	/** The key that opened the map was let go since: it closes the map now, and letters are letters. */
	private boolean released;
	private MapSearch search;
	List<MapData.Mark> found = List.of();
	int marked, elsewhere;

	private Map<MapData.Mark, Integer> names = Map.of();
	/** The names on the map, those that are just going, too: how much of each is there, and on which side of its mark. */
	private final Map<MapData.Mark, float[]> words = new LinkedHashMap<>();
	private long named;
	private boolean stale = true;

	/** The map is under the hand, or the floors are; how far the mouse went since it was pressed, and what it was pressed on. */
	private boolean drags, slides;
	private double went;
	private MapData.Mark pressed;

	/** The window, and the map in it. */
	private int wx, wy, ww, wh;
	int x, y, w, h;

	public MapScreen(Screen parent) {
		super(Component.literal("Map"));
		this.parent = parent;
	}

	/** Whether the big map is on the screen. */
	static boolean open() {
		return Minecraft.getInstance().gui.screen() instanceof MapScreen;
	}

	@Override
	protected void init() {
		ww = Math.min(900, width - 16);
		wh = Math.min(600, height - 12);
		wx = (width - ww) / 2;
		wy = (height - wh) / 2;
		x = wx + EDGE;
		y = wy + HEAD;
		w = ww - 2 * EDGE;
		h = wh - HEAD - EDGE;
		looked = 0;
		stale = true;
	}

	// ------------------------------------------------------------------------------------------------ what it shows

	/** Four times a second: where you are, your waypoints and your way. */
	private void look() {
		if (minecraft.player == null) return;
		Vec3 at = minecraft.player.position();
		Island is = BoardReader.island();
		MapData now = MapHere.map(is, at);
		boolean other = now != data;
		if (other) {
			data = now;
			island = is;
			view = now == null ? null : new MapView(now, at.x, at.z);
			if (view != null) view.room(w, h, 1 / Glass.hp());
			eye = null;
			begun = false;
			land = -1;
			names = Map.of();
			words.clear();
			own = List.of();
			search = null;
			drags = slides = false;
		}
		if (data == null) return;
		if (land != BlockWorld.version()) {
			land = BlockWorld.version();
			view.land(BlockWorld.reach());
		}
		if (!begun && BlockWorld.knows(at.x, at.z)) {
			begun = true;
			look(yours(at));
		}
		MapMobs.look(minecraft, is);
		List<MapData.Mark> mine = new ArrayList<>(MapHere.own());
		mine.addAll(MapMobs.marks());
		boolean changed = search == null || !mine.equals(own);
		own = mine;
		if (changed) search = new MapSearch(List.of(data.marks, data.places, own));
		MapData.Mark goal = way == null ? null : way.goal;
		way = MapHere.way(at, 1.5);
		if (!changed && (way == null ? goal == null : way.goal.equals(goal))) return;
		gather();
		if (changed) find();
	}

	/** What a map begins with: the sky, or the cave you are in. */
	private static MapGround.Eye yours(Vec3 at) {
		return BlockGround.eye(BlockWorld.seen(), at.x, at.y, at.z, null);
	}

	private void look(MapGround.Eye to) {
		if (!Objects.equals(eye, to)) stale = true;
		eye = to;
	}

	/** Collects what has a sign: the smaller places at the bottom, where you are going on top. */
	private void gather() {
		List<MapData.Mark> out = new ArrayList<>();
		for (int i = 0; i < KINDS.length; i++) many[i] = 0;
		for (int i : new int[] {2, 0, 1, 3}) for (MapData.Mark m : i == 2 ? data.places : i == 3 ? own : data.marks) {
			if (m.kind() != KINDS[i] && i != 3) continue; // beside your waypoints lies what a mineshaft has
			many[i]++;
			if (!OFF[i] && (way == null || i != 3 || !same(m, way.goal))) out.add(m);
		}
		if (way != null) out.add(way.goal);
		marks = out;
		stale = true;
	}

	/** Whether a waypoint is where you are going: one sign is enough. */
	static boolean same(MapData.Mark m, MapData.Mark goal) {
		return m.name().equals(goal.name()) && Math.hypot(m.x() - goal.x(), m.z() - goal.z()) < 3;
	}

	/** What the typed words find here, and how many NPCs on other islands have them in their name. */
	private void find() {
		found = search == null ? List.of() : search.find(query, me.x, me.z);
		marked = 0;
		elsewhere = 0;
		String q = query.toLowerCase(Locale.ROOT).strip();
		if (q.isEmpty()) return;
		String here = MapHere.tunnels(data) ? "Glacite Tunnels" : island.display;
		String[] all = q.split("\\s+");
		next:
		for (Npcs.Npc n : Npcs.all()) {
			if (n.place().equals(here)) continue;
			for (String s : all) if (!n.words().contains(s)) continue next;
			elsewhere++;
		}
		show();
	}

	/** Goes to what is marked in the list, when one is so close that it may lie outside: into the middle of what the list leaves free. */
	private void show() {
		if (view == null || found.isEmpty()) return;
		double free = Math.max(80, listX() - x);
		view.to(found.get(marked).x() + (w - free) / 2 * view.per, found.get(marked).z());
	}

	private float near(MapData.Mark m) {
		return eye == null || m.kind() == MapData.GOAL ? 1 : MapGround.near(m.y() - eye.y());
	}

	/** Has the ground painted: when one looks at another height, and when more of it was seen. */
	private void ground(long now) {
		MapGround.Look look = MapGround.Look.now().solid();
		MapGround.Piece p = view.ground(eye);
		if (!p.equals(GROUND.piece(data, look)) || GROUND.old() && Math.abs(now - GROUND.painted()) > AGAIN) GROUND.paint(data, p, look);
	}

	// ------------------------------------------------------------------------------------------------ drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		dev.skyglass.gui.Theme.soften(g);
		g.fillGradient(0, 0, width, height, 0x5A000000, 0x8A000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		motion.frame();
		hits.clear();
		long now = System.currentTimeMillis();
		if (minecraft.player != null) {
			me = minecraft.player.getPosition(partial);
			yaw = minecraft.player.getViewYRot(partial);
		}
		if (now - looked >= 250 || now < looked) {
			looked = now;
			look();
		}
		head(g, mx, my);
		if (data == null || MapPicture.failed) {
			String s = MapPicture.failed ? "The map could not be drawn." : MapHere.coming() ? "The map is being drawn." : "There is no map of this place.";
			g.text(font, s, x + (w - font.width(s)) / 2, y + h / 2 - 4, Ui.SECONDARY, false);
			return;
		}
		view.room(w, h, 1 / Glass.hp());
		if (view.step(Fx.none() ? 1 : 1 - (float) Math.exp(-motion.dt() * 15))) stale = true;
		ground(now);
		MapDraw.ready();
		controls();
		MapData.Mark hot = drags || slides || hits.find(mx, my) >= 0 || !inside(mx, my) ? null : at(mx, my);
		Tone.pause(); // a map has its colours in the light mode, too
		try {
			map(g, now, hot);
		} finally {
			Tone.resume();
		}
		floating(g, mx, my);
		if (!query.isEmpty()) list(g, mx, my);
		if (hot != null) tip(g, hot, mx, my);
	}

	private boolean inside(double mx, double my) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}

	/** The window and its first lines: where you are, your way there, the search; the filters. */
	private void head(GuiGraphicsExtractor g, int mx, int my) {
		boolean there = data != null && !MapPicture.failed;
		int done = font.width("Done") + 18, dx = wx + ww - 14 - done, by = wy + 9, sw = searchWidth(), sx = dx - 8 - sw;
		String place = data != null && MapHere.tunnels(data) ? "Glacite Tunnels" : data == null || island.display.isEmpty() ? "Map" : island.display;
		String name = Texts.fit(font, place, Math.round((sx - wx - 24) / 1.3f)); // the smallest windows have no room for the longest names
		int at = wx + 16 + Math.round(font.width(name) * 1.3f) + 10;
		int stop = way == null ? 0 : font.width("Stop") + 14, room = sx - 12 - at - (stop == 0 ? 0 : stop + 7);
		String said = !there ? "" : way == null ? hint(room) : led(room);
		Glass.begin();
		try {
			Glass.window(g, wx, wy, ww, wh);
			Controls.button(g, font, texts, dx, by, done, 18, "Done", Controls.Style.TINTED, motion.fade("done", over(mx, my, dx, by, done, 18), 12f), 1f);
			hits.add(dx, by, done, 18, H_DONE, 0, null);
			if (there) {
				int clear = Controls.search(g, font, texts, sx, by, sw, 18, query, sw > 140 ? "Search NPC or place" : "Search", typing, System.currentTimeMillis() / 530 % 2 == 0,
						motion.fade("search", over(mx, my, sx, by, sw, 18), 12f));
				hits.add(sx, by, sw, 18, H_SEARCH, 0, null);
				if (clear >= 0) hits.add(clear - 3, by, sx + sw - clear + 3, 18, H_CLEAR, 0, null);
				if (stop > 0) {
					int bx = at + font.width(said) + 7;
					Controls.button(g, font, texts, bx, wy + 11, stop, 14, "Stop", Controls.Style.GRAY, motion.fade("stop", over(mx, my, bx, wy + 11, stop, 14), 12f), 1f);
					hits.add(bx, wy + 11, stop, 14, H_STOP, 0, null);
				}
				tabs(g, mx, my);
			} else Controls.group(g, x, y, w, h, 1f);
		} finally {
			Glass.end(g);
		}
		texts.add(said, at, wy + 14, way == null ? Ui.SECONDARY : 0xFF000000 | Glass.lighten(MapWay.LINE, 0.15f));
		texts.flush(g, font);
		Glass.textScaled(g, font, name, wx + 16, wy + 12, 1.3f, Ui.LABEL);
		signs(g);
	}

	/** What one can do here, as much of it as there is room for. */
	private String hint(int room) {
		String first = "Click something: the way there", all = first + "  ·  drag to move, scroll to zoom";
		return font.width(all) <= room ? all : font.width(first) <= room ? first : "";
	}

	/** Where you are led, and how far it is. */
	private String led(int room) {
		String far = "  ·  " + Math.round(way.blocks) + " m", all = "The way to " + way.goal.name() + far;
		return font.width(all) <= room ? all : Texts.fit(font, way.goal.name(), room - font.width(far)) + far;
	}

	private int searchWidth() {
		return Math.clamp(ww * 27 / 100, 110, 210);
	}

	/** The filters: what is on the map, and how much of it there is. */
	private void tabs(GuiGraphicsExtractor g, int mx, int my) {
		int bx = wx + 14, by = wy + TABS;
		for (int i = 0; i < KINDS.length; i++) {
			int tw = tab(i);
			float hover = motion.fade(LABELS[i], over(mx, my, bx, by, tw, TAB), 12f);
			Controls.tab(g, bx, by, tw, TAB, !OFF[i], hover, Ui.accent());
			texts.add(LABELS[i], bx + 18, by + 4, OFF[i] ? Glass.lerp(Ui.TERTIARY, Ui.LABEL, hover * 0.5f) : Ui.LABEL);
			if (numbers()) texts.add(String.valueOf(many[i]), bx + 22 + font.width(LABELS[i]), by + 4, OFF[i] ? Ui.TERTIARY : Ui.SECONDARY);
			hits.add(bx, by, tw, TAB, H_KIND, i, null);
			bx += tw + 4;
		}
	}

	/** The numbers are for windows with room for them. */
	private boolean numbers() {
		return ww > 480;
	}

	private int tab(int i) {
		return 18 + font.width(LABELS[i]) + (numbers() ? 4 + font.width(String.valueOf(many[i])) : 0) + 6;
	}

	/** The filters' signs: they look as they do on the map, in the light mode, too. */
	private void signs(GuiGraphicsExtractor g) {
		if (data == null || MapPicture.failed) return;
		Tone.pause();
		try {
			MapDraw.MARKS.clear();
			int bx = wx + 14;
			for (int i = 0; i < KINDS.length; i++) {
				small(KINDS[i], bx + 9.5f, wy + TABS + 8, Glass.argb(OFF[i] ? 90 : 255, KINDS[i] == MapData.OWN ? Ui.accent() : MapData.color(KINDS[i])));
				bx += tab(i) + 4;
			}
			MapDraw.MARKS.submit(g);
		} finally {
			Tone.resume();
		}
	}

	/** A sign beside a word, its middle at (x, y). */
	private static void small(int kind, float x, float y, int argb) {
		boolean pin = kind == MapData.OWN;
		MapDraw.sign(kind == MapData.AREA ? MapData.PLACE : kind, x, y + (pin ? 3.5f : 0), pin ? 6.4f : 8, argb);
	}

	private static boolean over(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}

	/** How large the signs are: from afar small, or there would be nothing but signs. */
	private float sign() {
		return Math.clamp(4.7f + 1.5f / (float) view.per, 5.4f, 9.4f);
	}

	/** The map itself: the ground, your way, the signs, you, the names. */
	private void map(GuiGraphicsExtractor g, long now, MapData.Mark hot) {
		float cx = x + w / 2f, cy = y + h / 2f, size = sign();
		MapGround.Piece ground = GROUND.piece(data);
		if (ground == null) shown = 0;
		else if (shown == 0) shown = now;
		float fade = ground == null ? 0 : Fx.none() ? 1 : Math.clamp((now - shown) / 200f, 0f, 1f);
		int sky = 0xFF000000 | MapGround.Look.now().dark();
		Glass.begin();
		try {
			Glass.shape(g, x, y, w, h, Ui.R_GROUP, (px, py) -> sky);
		} finally {
			Glass.end(g);
		}
		if (ground != null) plate(g, ground, fade);

		g.enableScissor(x, y, x + w, y + h);
		try {
			MapData.Mark focus = found.isEmpty() ? null : found.get(marked);
			Glass.begin();
			try {
				MapDraw.cone(g, cx + (float) view.px(me.x), cy + (float) view.py(me.z), MapDraw.turn(yaw), 34, fade);
				if (way != null) for (int line = 0; line < 2; line++) { // dark first, so it is seen on every ground
					float ax = cx + (float) view.px(me.x), ay = cy + (float) view.py(me.z);
					for (int i = 0; i < way.at.length; i += 2) {
						float bx = cx + (float) view.px(way.at[i]), by = cy + (float) view.py(way.at[i + 1]);
						if (i < way.at.length - 2 && Math.hypot(bx - ax, by - ay) < 2) continue;
						if (Math.max(ax, bx) > x && Math.min(ax, bx) < x + w && Math.max(ay, by) > y && Math.min(ay, by) < y + h)
							Glass.line(g, ax, ay, bx, by, line == 0 ? 4 : 2.3f, line == 0 ? Glass.argb(Math.round(130 * fade), 0x05070B) : Glass.argb(Math.round(255 * fade), MapWay.LINE));
						ax = bx;
						ay = by;
					}
				}
				if (focus != null) ring(g, focus, size, 0xFFFFFF);
			} finally {
				Glass.end(g);
			}
			MapDraw.MARKS.clear();
			for (MapData.Mark m : marks) {
				float px = (float) view.px(m.x()), py = (float) view.py(m.z());
				if (Math.abs(px) > w / 2f + 12 || Math.abs(py) > h / 2f + 14) continue;
				MapDraw.sign(m.kind(), cx + px, cy + py, m == hot || m == focus ? size * 1.35f : size, Glass.argb(Math.round(255 * fade * (0.3f + 0.7f * near(m))), m.rgb()));
			}
			if (focus != null && focus.kind() != MapData.AREA && !marks.contains(focus))
				MapDraw.sign(focus.kind(), cx + (float) view.px(focus.x()), cy + (float) view.py(focus.z()), size * 1.35f, 0xFF000000 | focus.rgb());
			float[] mobs = MapMobs.spots(minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
			for (int i = 0; i < mobs.length; i += 3) {
				float px = (float) view.px(mobs[i]), py = (float) view.py(mobs[i + 2]);
				if (Math.abs(px) > w / 2f + 12 || Math.abs(py) > h / 2f + 14) continue;
				MapDraw.sign(MapData.MOB, cx + px, cy + py, size * MiniMap.MOB, Glass.argb(Math.round(255 * fade * (0.3f + 0.7f * (eye == null ? 1 : MapGround.near(mobs[i + 1] - eye.y())))), MapMobs.RGB));
			}
			MapDraw.MARKS.submit(g);
			MapDraw.you(g, cx + (float) view.px(me.x), cy + (float) view.py(me.z), MapDraw.turn(yaw), 1.25f, fade);
			names(g, now, size, fade, hot);
		} finally {
			g.disableScissor();
		}
		int edge = Theme.classic() ? 0xFF0B0D10 : 0x3CDDE9FF;
		Glass.begin();
		try {
			Glass.stroke(g, x, y, w, h, Ui.R_GROUP, 1f, (px, py) -> edge);
		} finally {
			Glass.end(g);
		}
	}

	/** Around what the search has found. */
	private void ring(GuiGraphicsExtractor g, MapData.Mark m, float size, int rgb) {
		float px = x + w / 2f + (float) view.px(m.x()), py = y + h / 2f + (float) view.py(m.z()), r = size * 0.95f + 3;
		Glass.ring(g, px, py, 0, r + 1, 0x70000000);
		Glass.ring(g, px, py, r - 1.2f, r, 0xFF000000 | rgb);
	}

	/** The ground, as far as it reaches; its outermost blocks are only its edge. */
	private void plate(GuiGraphicsExtractor g, MapGround.Piece p, float fade) {
		float cx = x + w / 2f, cy = y + h / 2f;
		TurnedPicture.plate(g, GROUND.id, x, y, w, h, Ui.R_GROUP, cx + (float) view.px(p.x() + 1), cy + (float) view.py(p.z() + 1), cx + (float) view.px(p.x() + p.wide() - 1),
				cy + (float) view.py(p.z() + p.high() - 1), p.u(view.x), p.v(view.z), view.per / p.wide(), view.per / p.high(), Math.round(255 * fade) << 24 | 0xFFFFFF);
	}

	private static float letters(MapData.Mark m) {
		return MapDraw.letters(m.kind() == MapData.AREA ? 0.95f : m.kind() == MapData.GOAL || m.kind() == MapData.OWN ? 0.82f : 0.74f);
	}

	/** How far from its mark a name stands, on that side of it. */
	private static float off(MapData.Mark m, float size, int side) {
		if (m.kind() == MapData.AREA) return 0;
		float half = m.kind() != MapData.OWN ? size * (m.kind() == MapData.GOAL ? 0.75f : 0.5f) : side < 0 ? size * 1.2f : 0.5f;
		return side * (half + 0.8f + 4 * letters(m));
	}

	/** Works out which names there is room for when something moved, and draws them. */
	private void names(GuiGraphicsExtractor g, long now, float size, float fade, MapData.Mark hot) {
		if (stale && now - named >= 60 || now < named) {
			named = now;
			stale = !view.rests() || drags;
			List<MapData.Mark> from = new ArrayList<>(marks);
			for (MapData.Mark m : data.marks) if (m.kind() == MapData.AREA && (way == null || !m.name().equals(way.goal.name()))) from.add(m); // that one has a sign and its name
			from.removeIf(m -> near(m) < 0.5f);
			names = MapNames.pick(from, names, view, w, h, new MapNames.Size() {
				@Override
				public double half(MapData.Mark m) {
					return font.width(m.name()) * letters(m) / 2;
				}

				@Override
				public double tall(MapData.Mark m) {
					return 4 * letters(m);
				}

				@Override
				public double off(MapData.Mark m, int side) {
					return MapScreen.off(m, size, side);
				}
			});
		}
		float soft = Fx.none() ? 1 : motion.dt() / 0.16f;
		names.forEach((m, side) -> words.computeIfAbsent(m, k -> new float[] {0, side}));
		words.forEach((m, o) -> {
			Integer side = names.get(m);
			if (side != null && side != Math.round(o[1])) { // it goes over to the other side: there it appears anew
				o[0] = 0;
				o[1] = side;
			}
			o[0] = Math.clamp(side == null ? o[0] - soft : o[0] + soft, 0f, 1f);
		});
		words.values().removeIf(o -> o[0] <= 0);
		for (Map.Entry<MapData.Mark, float[]> e : words.entrySet()) {
			MapData.Mark m = e.getKey();
			float px = x + w / 2f + (float) view.px(m.x()), py = y + h / 2f + (float) view.py(m.z()) + off(m, size, Math.round(e.getValue()[1]));
			int rgb = m == hot ? 0xFFFFFF : m.kind() == MapData.AREA ? m.rgb() : m.kind() == MapData.PLACE ? 0xD5DDEA : 0xFFFFFF;
			MapDraw.word(g, font, m.name(), px, py, letters(m), Glass.argb(Math.round(255 * fade * e.getValue()[0] * (m.kind() == MapData.AREA ? 0.92f : 1)), rgb));
		}
	}

	/** What is under the mouse: the nearest sign, else a name. */
	private MapData.Mark at(double mx, double my) {
		float size = sign();
		double px = mx - x - w / 2.0, py = my - y - h / 2.0, best = size / 2 + 3;
		MapData.Mark on = null;
		for (MapData.Mark m : marks) {
			double d = Math.hypot(view.px(m.x()) - px, view.py(m.z()) - (m.kind() == MapData.OWN ? size * 0.7 : 0) - py);
			if (d > best) continue;
			best = d;
			on = m;
		}
		if (on == null) for (Map.Entry<MapData.Mark, float[]> e : words.entrySet()) {
			MapData.Mark m = e.getKey();
			if (e.getValue()[0] > 0.5f && Math.abs(view.px(m.x()) - px) <= font.width(m.name()) * letters(m) / 2 + 1
					&& Math.abs(view.py(m.z()) + off(m, size, Math.round(e.getValue()[1])) - py) <= 4 * letters(m) + 1) on = m;
		}
		return on;
	}

	// ------------------------------------------------------------------------------------------------ what lies over the map

	/** Where the pieces are that lie over the map, for the mouse; {@link #floating} and {@link #list} draw them. */
	private void controls() {
		int rx = x + w - 26;
		for (int i = 0; i < 3; i++) hits.add(rx, y + 6 + 18 * i, 20, 18, H_CLOSER + i, 0, null);
		hits.add(rx, y + 66, 20, track() + 16, H_FLOOR, 0, null);
		if (query.isEmpty()) return;
		int n = Math.min(rows(), found.size()), lw = listWidth(), lx = listX(), ly = wy + LIST;
		hits.add(lx, ly, lw, listHeight(), H_NOTHING, 0, null);
		for (int i = 0; i < n; i++) hits.add(lx + 4, ly + 4 + i * ROW, lw - 8, ROW, H_FOUND, first() + i, null);
		if (elsewhere > 0) hits.add(lx + 4, ly + 4 + (n == 0 ? 1 : n) * ROW, lw - 8, ROW, H_ELSEWHERE, 0, null);
	}

	/** How long the slider for the floors is. */
	private int track() {
		return Math.min(150, h - 66 - 16 - 6);
	}

	/** The buttons for closer, farther and back to you, and the floors. */
	private void floating(GuiGraphicsExtractor g, int mx, int my) {
		int hit = hits.find(mx, my), kind = hit < 0 ? 0 : hits.kind(hit), rx = x + w - 26, len = track(), fy = y + 74;
		boolean slider = kind == H_FLOOR || slides || eye != null && query.isEmpty();
		float at = eye == null ? 1 : part(eye.y());
		String said = eye == null ? "From above" : Math.abs(eye.y() - me.y) < 3 ? "Your floor" : "Height " + Math.round(eye.y());
		Glass.begin();
		try {
			Glass.window(g, rx, y + 6, 20, 54);
			for (int i = 0; i < 3; i++) {
				float hover = motion.fade(H_CLOSER + i, kind == H_CLOSER + i, 12f);
				if (hover > 0.01f) Glass.round(g, rx + 2, y + 8 + 18 * i, 16, 14, Ui.R_CONTROL - 1, Ui.fade(0x2CFFFFFF, hover));
				if (i == 2) continue; // you: an arrow as on the map
				Symbols.Glyph s = i == 0 ? Symbols.PLUS : Symbols.MINUS;
				Symbols.draw(g, s, rx + (20 - s.w) / 2, y + 6 + 18 * i + (18 - s.h) / 2, Ui.LABEL);
			}
			Glass.window(g, rx, y + 66, 20, len + 16);
			Controls.upright(g, rx + 10, fy, len, motion.spring("floor", at), motion.fade("slider", kind == H_FLOOR || slides, 12f), 1f);
			float yy = fy + len * (1 - part(me.y)); // your own height: a small arrow at its side
			int you = Ui.fade(0xFFFFFFFF, 0.9f);
			Glass.quad(g, rx + 1.5f, yy - 2.6f, you, rx + 1.5f, yy + 2.6f, you, rx + 5.2f, yy, you, rx + 5.2f, yy, you);
			if (slider) {
				int lw = font.width(said) + 12, ly = Math.round(fy + len * (1 - at)) - 7;
				Glass.window(g, rx - 6 - lw, ly, lw, 15);
				texts.add(said, rx - lw, ly + 4, Ui.LABEL);
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		g.pose().pushMatrix();
		g.pose().translate(rx + 9.2f, y + 51.8f);
		g.pose().rotate((float) Math.PI / 4);
		Glass.begin();
		try {
			Theme.arrow(g, 0.9f, Ui.LABEL);
		} finally {
			Glass.end(g);
			g.pose().popMatrix();
		}
	}

	/** Where a height is on the slider: 0 at its lower end. */
	private float part(double height) {
		return (float) Math.clamp((height - data.low) / Math.max(1, data.high - data.low), 0, 1) * FLOORS;
	}

	/** The slider was pressed or moved there. */
	private void slide(double my) {
		double at = 1 - (my - y - 74) / track(), height = Math.rint(data.low + Math.clamp(at / FLOORS, 0, 1) * (data.high - data.low));
		boolean mine = Math.abs(height - me.y) < Math.max(3, (data.high - data.low) * 0.025); // it stays at yours
		MapGround.Eye cave = mine ? yours(me) : null;
		begun = true;
		look(at > (1 + FLOORS) / 2 ? null : cave != null ? cave : new MapGround.Eye(mine ? Math.floor(me.y) : height));
	}

	// ------------------------------------------------------------------------------------------------ the search

	private int rows() {
		return Math.clamp((wh - LIST - 16) / ROW - 1, 1, ROWS);
	}

	/** Which of the found ones is the first in the list: the marked one is always in sight. */
	private int first() {
		return Math.max(0, marked - rows() + 1);
	}

	private int listWidth() {
		return Math.clamp(ww * 27 / 100, 190, 210);
	}

	private int listX() {
		return wx + ww - 14 - font.width("Done") - 18 - 8 - listWidth();
	}

	private int listHeight() {
		return 8 + ROW * (Math.max(1, Math.min(rows(), found.size())) + (elsewhere > 0 ? 1 : 0));
	}

	/** What was found, under the field. */
	private void list(GuiGraphicsExtractor g, int mx, int my) {
		int lx = listX(), ly = wy + LIST, lw = listWidth(), n = Math.min(rows(), found.size()), hit = hits.find(mx, my), kind = hit < 0 ? 0 : hits.kind(hit);
		Glass.begin();
		try {
			Glass.window(g, lx, ly, lw, listHeight());
			for (int i = 0; i < n; i++) {
				MapData.Mark m = found.get(first() + i);
				int ry = ly + 4 + i * ROW;
				boolean on = first() + i == marked, hot = kind == H_FOUND && hits.index(hit) == first() + i;
				if (on || hot) Controls.tab(g, lx + 4, ry, lw - 8, ROW - 1, on, hot ? 1f : 0f, Ui.accent());
				String far = Math.round(Math.hypot(Math.hypot(m.x() - me.x, m.z() - me.z), m.y() - me.y)) + " m";
				texts.add(far, lx + lw - 10 - font.width(far), ry + 4, Ui.SECONDARY);
				texts.add(Texts.fit(font, m.name(), lw - 40 - font.width(far)), lx + 22, ry + 4, Ui.LABEL);
			}
			if (n == 0) texts.add("Nothing here has that name.", lx + 10, ly + 8, Ui.SECONDARY);
			if (elsewhere > 0) {
				int ry = ly + 4 + Math.max(1, n) * ROW;
				if (kind == H_ELSEWHERE) Controls.tab(g, lx + 4, ry, lw - 8, ROW - 1, false, 1f, Ui.accent());
				texts.add(elsewhere + (elsewhere == 1 ? " NPC" : " NPCs") + " on other islands", lx + 10, ry + 4, 0xFF000000 | Glass.lighten(Ui.accent(), 0.35f));
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		Tone.pause();
		try {
			MapDraw.MARKS.clear();
			for (int i = 0; i < n; i++) small(found.get(first() + i).kind(), lx + 13, ly + 12 + i * ROW, 0xFF000000 | found.get(first() + i).rgb());
			MapDraw.MARKS.submit(g);
		} finally {
			Tone.resume();
		}
	}

	/** What the mouse is on. */
	private void tip(GuiGraphicsExtractor g, MapData.Mark m, int mx, int my) {
		String far = WHAT[m.kind()] + "  ·  " + Math.round(Math.hypot(Math.hypot(m.x() - me.x, m.z() - me.z), m.y() - me.y)) + " m", warp = m.kind() == MapData.WARP ? "Right-click: /" + MapData.command(m) : "";
		int tw = Math.max(font.width(m.name()), Math.max(font.width(far), font.width(warp))) + 14, th = warp.isEmpty() ? 28 : 39;
		int tx = mx + 12 + tw > x + w - 4 ? mx - 10 - tw : mx + 12, ty = Math.clamp(my + 6, y + 4, Math.max(y + 4, y + h - th - 4));
		Glass.begin();
		try {
			Glass.window(g, tx, ty, tw, th);
		} finally {
			Glass.end(g);
		}
		texts.add(m.name(), tx + 7, ty + 5, Ui.LABEL);
		texts.add(far, tx + 7, ty + 16, Ui.SECONDARY);
		texts.add(warp, tx + 7, ty + 27, 0xFF000000 | MapData.color(MapData.WARP));
		texts.flush(g, font);
	}

	// ------------------------------------------------------------------------------------------------ input

	/** The way there starts: it is in the world, so the map goes. */
	private void go(MapData.Mark m) {
		minecraft.gui.setScreen(null);
		LuckShow.say(MapHere.go(m), MapWay.LINE);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		int hit = hits.find(e.x(), e.y()), button = Mc.button(e);
		if (hit < 0) {
			typing = false;
			if (data == null || !inside(e.x(), e.y())) return true;
			MapData.Mark on = at(e.x(), e.y());
			if (button == 1 && on != null && on.kind() == MapData.WARP && minecraft.player != null) {
				minecraft.gui.setScreen(null);
				minecraft.player.connection.sendCommand(MapData.command(on)); // one click, one command
				LuckShow.say("/" + MapData.command(on), on.rgb());
			} else if (button == 0) {
				drags = true;
				went = 0;
				pressed = on;
			}
			return true;
		}
		if (button != 0) return true;
		switch (hits.kind(hit)) {
			case H_DONE -> onClose();
			case H_STOP -> {
				MapHere.stop();
				looked = 0;
			}
			case H_SEARCH -> typing = true;
			case H_CLEAR -> {
				typing = true;
				type("");
			}
			case H_KIND -> {
				OFF[hits.index(hit)] ^= true;
				if (data != null) gather();
			}
			case H_CLOSER -> view.zoom(1.6, 0, 0);
			case H_FARTHER -> view.zoom(1 / 1.6, 0, 0);
			case H_ME -> {
				view.to(me.x, me.z, 2);
				look(yours(me));
				stale = true;
			}
			case H_FLOOR -> {
				slides = true;
				slide(e.y());
			}
			case H_FOUND -> {
				if (hits.index(hit) < found.size()) go(found.get(hits.index(hit))); // a letter may have been typed since the list was drawn
			}
			case H_ELSEWHERE -> minecraft.gui.setScreen(new NpcScreen(this, query));
			default -> {
			}
		}
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (data == null) return true;
		if (slides) slide(e.y());
		if (drags) {
			went += Math.abs(dx) + Math.abs(dy);
			if (went > 3) {
				view.drag(dx, dy);
				stale = true;
			}
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		boolean click = drags && went <= 3;
		drags = slides = false;
		stale = true;
		if (click && pressed != null && pressed.kind() != MapData.GOAL) go(pressed);
		return true;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		int hit = hits.find(mx, my);
		if (hit >= 0 && hits.kind(hit) >= H_FOUND) mark(marked - (int) Math.signum(sy));
		else if (view != null && inside(mx, my)) view.zoom(Math.pow(1.3, Math.clamp(sy, -3, 3)), mx - x - w / 2.0, my - y - h / 2.0);
		return true;
	}

	private void type(String s) {
		query = s;
		if (data != null) find();
	}

	private void mark(int i) {
		if (found.isEmpty()) return;
		marked = Math.clamp(i, 0, found.size() - 1);
		show();
	}

	@Override
	public void tick() {
		Integer key = GlassConfig.get().keybinds.get(KEY);
		if (!released) released = key == null || key < 0 || !Mc.keyDown(key);
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (k == InputConstants.KEY_ESCAPE) {
			if (query.isEmpty()) onClose();
			else {
				typing = false;
				type("");
			}
			return true;
		}
		Integer key = GlassConfig.get().keybinds.get(KEY);
		if (key != null && Mc.is(e, key) && query.isEmpty() && !typing) {
			if (released) onClose();
			return true;
		}
		if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) {
			if (!found.isEmpty()) go(found.get(marked));
			return true;
		}
		if (k == InputConstants.KEY_DOWN || k == InputConstants.KEY_UP) {
			mark(marked + (k == InputConstants.KEY_DOWN ? 1 : -1));
			return true;
		}
		if (k == InputConstants.KEY_BACKSPACE) {
			if (!query.isEmpty()) type(e.hasControlDown() ? "" : query.substring(0, query.offsetByCodePoints(query.length(), -1)));
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (!e.isAllowedChatCharacter() || !released) return false;
		if (query.length() < 40 && !(query.isEmpty() && e.codepoint() == ' ')) {
			typing = true;
			type(query + e.codepointAsString());
		}
		return true;
	}

	@Override
	public void removed() {
		if (GROUND.drop()) MapPainter.rest(); // some megabytes; the small map's painter begins anew
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
