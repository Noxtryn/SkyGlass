package dev.skyglass.map;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.Preview;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Letters;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.gui.Pictures;
import dev.skyglass.gui.SheetBatch;
import dev.skyglass.gui.Theme;
import dev.skyglass.gui.TurnedPicture;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.nav.IslandGraph;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * The minimap (24.12.2026, asked for: every island as in a shooter, from above and in colours, with you as a point on it): the ground around you, the NPCs and
 * the warps, at most four names. In Glassy round in a rim of glass and drawn, in Classic square and in blocks like the game's own maps; what you look at is
 * up, or north. It is made only from the paths and the names of the areas that come with the mod: nothing is read from the world, and no player and no mob
 * is on it.
 * <p>
 * The ground is one picture, painted on a thread of its own when you come to an island, to another floor or to the picture's edge - a frame only draws a round
 * piece of it, the marks (one element) and a few words. What stands on the map is worked out four times a second.
 */
public final class MiniMap {
	private MiniMap() {
	}

	public static final String ID = "minimap";
	/** How many blocks lie across the map, from close to far; from afar the areas are named, not the NPCs. */
	public static final int[] SPANS = {60, 120, 240};
	/** Half the map's width, and what lies around it: the rim and the "N". */
	static final int R = 55, RIM = 6;
	/** So far from the middle a name may reach. */
	private static final int ROOM = R - 3;
	public static final int SIZE = 2 * (R + RIM);
	static final Identifier GROUND = Identifier.fromNamespaceAndPath("skyglass", "minimap/ground"), SIGNS = Identifier.fromNamespaceAndPath("skyglass", "minimap/signs");
	private static final int NPC = 0xFFD257, WARP = 0x6BB2FF;

	/** Where you are and how the map lies: your spot, where you look (the game's degrees), how many blocks lie across it, whether it turns with you. */
	record View(double x, double y, double z, float yaw, double span, boolean turns) {
		/** By how much the map is turned, clockwise: so that you look upwards. */
		double turn() {
			return turns ? Math.toRadians(-(yaw + 180)) : 0;
		}
	}

	/** A name: how much of it is there, and on which side of its mark it stands (-1 above, 1 below) - always the one away from you. */
	static final class Word {
		float there, side;
		private int to;

		private void go(int side, float soft) {
			this.side = to == 0 ? side : Math.clamp(this.side + side * 2 * soft, -1f, 1f);
			to = side;
		}
	}

	// ------------------------------------------------------------------------------------------------ what it knows (the game's own thread only)

	private static Island island = Island.UNKNOWN;
	/** The island, the part of it with paths of its own (the Glacite Tunnels), and which of the two you are in. */
	private static MapData whole, tunnels, data;
	/** What lies on the graphics card, and since when this island's ground does. */
	private static MapGround.Piece shown;
	private static MapGround.Look look;
	private static Pictures.Canvas canvas;
	private static int canvasSize;
	private static boolean signs;
	private static long since, painted, looked, frame;
	private static Vec3 lookedAt = Vec3.ZERO;
	private static float span;
	private static List<MapMarks.Dot> dots = List.of();
	private static List<MapData.Mark> names = List.of();
	/** The names on the map, those that are just going, too. */
	private static final Map<MapData.Mark, Word> WORDS = new LinkedHashMap<>();
	private static boolean failed;

	// ------------------------------------------------------------------------------------------------ the painter's thread

	private static final ThreadPoolExecutor WORKER = new ThreadPoolExecutor(1, 1, 20, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
		Thread t = new Thread(r, "SkyGlass map");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY + 1);
		return t;
	});
	static {
		WORKER.allowCoreThreadTimeOut(true);
	}

	/** The painter, its pixels and the picture it fills belong to its thread while it is busy, else to nobody. */
	private static MapGround painter;
	private static int[] pixels = {};
	private static NativeImage back;
	private static boolean busy;

	public static void init() {
		if (!Preview.MAP) return;
		HudLayout.add(new HudLayout.Element(ID, "Minimap", SIZE, SIZE));
		int[] ticks = {0};
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (++ticks[0] % 100 != 0) return;
			boolean off = mc.level == null || !GlassConfig.get().miniMap;
			if (off || data == null) free(); // also where there is no map: some megabytes
			if (off && island != Island.UNKNOWN) {
				leave();
				island = Island.UNKNOWN;
			}
		});
	}

	/** Gives the pictures back; while the painter is busy, the next time. */
	private static void free() {
		if (busy || canvas == null && back == null) return;
		Pictures.drop(GROUND);
		canvas = null;
		if (back != null) back.close();
		back = null;
		painter = null;
		pixels = new int[0];
		shown = null;
	}

	private static void leave() {
		whole = tunnels = data = null;
		shown = null;
		dots = List.of();
		names = List.of();
		WORDS.clear();
	}

	private static void arrive(Island is) {
		leave();
		island = is;
		WORKER.execute(() -> { // the first time the paths of all islands are read from the jar: not on the game's thread
			MapData all = null, under = null;
			try {
				all = MapData.of(is, false);
				under = is == Island.DWARVEN ? MapData.of(is, true) : null;
			} catch (RuntimeException e) {
				SkyGlass.LOGGER.warn("The map of {} could not be made", is, e);
			}
			MapData main = all, part = under;
			Minecraft.getInstance().execute(() -> {
				if (island != is) return;
				whole = main;
				tunnels = part;
			});
		});
	}

	/** Four times a second: which island it is, what stands around you, and whether the ground has to be painted again. */
	private static void look(Minecraft mc, GlassConfig c) {
		Island is = BoardReader.island();
		if (is != island) arrive(is);
		if (whole == null || is == Island.HOLLOWS && c.hollowsMap) { // the Crystal Hollows have a map of their own
			data = null;
			return;
		}
		Vec3 me = mc.player.position();
		MapData now = tunnels != null && IslandGraph.inTunnels(me) ? tunnels : whole;
		if (now != data) {
			data = now;
			shown = null;
			names = List.of();
			WORDS.clear();
		}
		int zoom = zoom(c);
		double across = SPANS[zoom], corner = Theme.classic() ? Math.sqrt(2) : 1;
		dots = MapMarks.around(data, me.x, me.y, me.z, across / 2 * corner, c.miniMapNpcs, c.miniMapWarps);
		names = c.miniMapNames ? named(data, dots, WORDS.keySet(), me.x, me.z, zoom, c.miniMapTurns, mc.font) : List.of();

		float pixels = 2 * R / Glass.hp() * scale(c);
		MapGround.Look colours = MapGround.Look.now();
		boolean other = shown == null || !colours.equals(look);
		double seen = c.miniMapTurns ? corner : 1; // a square one that turns shows its corners, too
		MapGround.Piece next = MapGround.next(other ? null : shown, me.x, me.y, me.z, across * seen, pixels * seen, colours.blocks());
		if (next == null || busy) return;
		// falling or climbing one passes a floor after the other: twice a second is enough
		boolean waits = shown != null && shown.scale() == next.scale() && shown.holds(me.x, me.z, across * seen) && Math.abs(System.currentTimeMillis() - painted) < 500;
		if (!waits) paint(data, next, colours);
	}

	/** What gets a name: from close the NPCs and the warps on your floor, from afar the areas. */
	static List<MapData.Mark> named(MapData d, List<MapMarks.Dot> dots, Collection<MapData.Mark> had, double x, double z, int zoom, boolean turns, Font font) {
		boolean far = zoom == SPANS.length - 1;
		List<MapData.Mark> from = far ? MapMarks.areas(d, x, z, SPANS[zoom] / 2.0) : dots.stream().filter(o -> o.near() > 0.5f).map(MapMarks.Dot::mark).toList();
		float size = words(far), tall = 4 * size;
		return MapMarks.names(from, had, x, z, 2.0 * R / SPANS[zoom], ROOM, turns, tall, dot(SPANS[zoom]) / 2 + 0.5f + tall, s -> font.width(s) * size);
	}

	/** How big the dots are: the more there is on the map, the smaller. */
	private static float dot(double span) {
		return (float) (8.5 * Math.pow(SPANS[0] / span, 0.33));
	}

	private static int zoom(GlassConfig c) {
		return Math.clamp(c.miniMapZoom, 0, SPANS.length - 1);
	}

	private static float scale(GlassConfig c) {
		GlassConfig.HudPos p = c.hudPos.get(ID);
		return p == null ? 1 : p.scale;
	}

	private static void paint(MapData d, MapGround.Piece p, MapGround.Look l) {
		busy = true;
		WORKER.execute(() -> {
			boolean ok = false;
			try {
				int n = p.size();
				if (painter == null) painter = new MapGround();
				if (pixels.length != n * n) pixels = new int[n * n];
				painter.paint(d, p, l, pixels);
				if (back == null || back.getWidth() != n) {
					if (back != null) back.close();
					back = new NativeImage(n, n, false);
				}
				for (int y = 0, i = 0; y < n; y++) for (int x = 0; x < n; x++) back.setPixel(x, y, pixels[i++]);
				ok = true;
			} catch (RuntimeException | OutOfMemoryError e) {
				SkyGlass.LOGGER.warn("The minimap's ground could not be painted - it stays off until the next start", e);
			}
			boolean good = ok;
			Minecraft.getInstance().execute(() -> painted(d, p, l, good));
		});
	}

	/** The painter is done: its picture goes to the graphics card. */
	private static void painted(MapData d, MapGround.Piece p, MapGround.Look l, boolean good) {
		busy = false;
		painted = System.currentTimeMillis();
		if (!good) failed = true;
		if (!good || d != data) return; // you are elsewhere by now
		if (canvas == null || canvasSize != p.size() || look == null || look.blocks() != l.blocks()) {
			canvas = Pictures.held(GROUND, "SkyGlass minimap", new NativeImage(p.size(), p.size(), false), !l.blocks());
			canvasSize = p.size();
		}
		canvas.image().copyFrom(back);
		canvas.update();
		if (shown == null) since = System.currentTimeMillis();
		shown = p;
		look = l;
	}

	/** The keys for closer and farther. */
	public static void zoom(int by) {
		GlassConfig c = GlassConfig.get();
		if (!Preview.MAP) return;
		if (!c.miniMap) {
			LuckShow.say("The minimap is off - /sg, Navigation, Minimap", 0x9CA8BC);
			return;
		}
		c.miniMapZoom = Math.clamp(zoom(c) + by, 0, SPANS.length - 1);
		GlassConfig.save();
		looked = 0;
		LuckShow.say("Map: " + SPANS[c.miniMapZoom] + " blocks", WARP);
	}

	// ------------------------------------------------------------------------------------------------ drawing

	public static void render(GuiGraphicsExtractor g) {
		GlassConfig c = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (!c.miniMap || !Preview.MAP || failed || mc.player == null || mc.level == null) return;
		long now = System.currentTimeMillis();
		if (now - looked >= 250 || now < looked || mc.player.position().distanceToSqr(lookedAt) > 64) { // or at once after a jump
			looked = now;
			lookedAt = mc.player.position();
			look(mc, c);
		}
		if (data == null || shown == null) return;
		if (!signs) {
			signs = true;
			int[] px = MapSigns.paint();
			NativeImage sheet = new NativeImage(MapSigns.COUNT * MapSigns.CELL, MapSigns.CELL, false);
			for (int i = 0; i < px.length; i++) sheet.setPixel(i % sheet.getWidth(), i / sheet.getWidth(), px[i]);
			Pictures.smooth(SIGNS, "SkyGlass minimap signs", sheet);
		}
		// closer and farther: it glides there, unless effects are off
		float to = SPANS[zoom(c)], passed = Math.clamp(now - frame, 0, 200);
		frame = now;
		span = c.effects == 0 || span == 0 || Math.abs(span / to - 1) < 0.004f ? to : span + (to - span) * (1 - (float) Math.exp(-passed / 90));
		float fade = c.effects == 0 ? 1 : Math.clamp((now - since) / 220f, 0f, 1f), soft = c.effects == 0 ? 1 : passed / 180;
		for (MapData.Mark m : names) WORDS.computeIfAbsent(m, k -> new Word());
		WORDS.forEach((m, w) -> w.there = Math.clamp(names.contains(m) ? w.there + soft : w.there - soft, 0f, 1f));
		WORDS.values().removeIf(w -> w.there <= 0);

		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 me = mc.player.getPosition(pt);
		boolean left = c.boardEnabled && c.boardAnchor == 1; // the scoreboard is up there on the right
		int x = left ? 4 : g.guiWidth() - SIZE - 4, y = left || !c.hideEffects ? 28 : 4;
		HudLayout.begin(g, ID, x, y, SIZE, SIZE);
		try {
			draw(g, mc.font, x, y, new View(me.x, me.y, me.z, mc.player.getViewYRot(pt), span, c.miniMapTurns), shown, dots, WORDS, soft, fade);
		} finally {
			HudLayout.end(g);
		}
	}

	private static final SheetBatch.Builder MARKS = new SheetBatch.Builder(SIGNS);

	/** The whole map with its upper left corner at (x, y); {@code soft}: how much of its way a name goes that changes sides (1: at once). */
	static void draw(GuiGraphicsExtractor g, Font font, int x, int y, View v, MapGround.Piece ground, List<MapMarks.Dot> dots, Map<MapData.Mark, Word> names, float soft, float fade) {
		boolean round = !Theme.classic();
		float cx = x + R + RIM, cy = y + R + RIM;
		double turn = v.turn(), cos = Math.cos(turn), sin = Math.sin(turn), scale = 2 * R / v.span();
		if (round) shade(g, cx, cy, fade);
		TurnedPicture.draw(g, GROUND, cx, cy, R, round, ground.u(v.x()), ground.v(v.z()), 1 / (scale * ground.blocks()), turn, Math.round(255 * fade) << 24 | 0xFFFFFF);
		Glass.begin();
		try {
			cone(g, cx, cy, turn + Math.toRadians(v.yaw() + 180), fade);
			if (round) rim(g, cx, cy, fade);
			else frame(g, x + RIM, y + RIM, fade);
		} finally {
			Glass.end(g);
		}

		MARKS.clear();
		float size = dot(v.span());
		for (MapMarks.Dot d : dots) {
			double bx = d.mark().x() - v.x(), bz = d.mark().z() - v.z();
			float px = (float) ((bx * cos - bz * sin) * scale), py = (float) ((bx * sin + bz * cos) * scale), in = inside(px, py, round);
			if (in <= 2) continue;
			boolean warp = d.mark().kind() == MapData.WARP;
			float s = warp ? size * 1.2f : size, a = fade * Math.min(1, (in - 2) / 4) * (0.34f + 0.66f * d.near());
			float u = (warp ? MapSigns.DIAMOND : MapSigns.DISC) / (float) MapSigns.COUNT;
			MARKS.add(cx + px - s / 2, cy + py - s / 2, s, s, u, 0, u + 1f / MapSigns.COUNT, 1, Glass.argb(Math.round(255 * a), warp ? WARP : NPC));
		}
		MARKS.submit(g);

		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().rotate((float) (turn + Math.toRadians(v.yaw() + 180)));
		Glass.begin();
		try {
			Theme.arrow(g, 1.35f, Glass.argb(Math.round(230 * fade), 0x0A0D13));
			Theme.arrow(g, 0.92f, Glass.argb(Math.round(255 * fade), 0xFFFFFF));
		} finally {
			Glass.end(g);
			g.pose().popMatrix();
		}

		float word = words(v.span() > 180), tall = 4 * word;
		for (Map.Entry<MapData.Mark, Word> e : names.entrySet()) {
			MapData.Mark m = e.getKey();
			Word w = e.getValue();
			double bx = m.x() - v.x(), bz = m.z() - v.z(), at = Math.hypot(bx, bz) * scale;
			boolean area = m.kind() == MapData.AREA;
			float half = font.width(m.name()) * word / 2, in = at == 0 ? 1 : (float) (MapMarks.held(m, at, half, tall, ROOM) / at);
			float px = (float) ((bx * cos - bz * sin) * scale) * in, py = (float) ((bx * sin + bz * cos) * scale) * in;
			w.go(!v.turns() || Math.abs(py) > 3 || w.side == 0 ? py > 0 ? 1 : -1 : w.to, soft);
			py = MapMarks.beside(px, py, half, tall, area ? 0 : size / 2 + 0.5f + tall, w.side);
			// faint while it changes sides, gone where (the map just gets closer) it would lie over the rim
			float a = fade * w.there * Math.abs(w.side) * Math.clamp(inside(Math.abs(px) + half, Math.abs(py) + tall, round) / 2, 0f, 1f);
			if (a > 0.03f) word(g, font, m.name(), cx + px, cy + py, word, Glass.argb(Math.round(255 * a), area ? 0xDCE7F7 : 0xFFFFFF));
		}
		north(g, font, cx, cy, turn, round, fade);
	}

	/** How far a spot lies inside the map's edge. */
	private static float inside(float px, float py, boolean round) {
		return round ? R - (float) Math.hypot(px, py) : R - Math.max(Math.abs(px), Math.abs(py));
	}

	/** How big the names are: the game's own letters only in sizes in which they are clean. */
	private static float words(boolean areas) {
		float size = areas ? 0.68f : 0.62f, hp = Glass.hp();
		return Letters.on() ? size : Math.max(hp, (float) Math.ceil(0.6f / hp - 0.01f) * hp);
	}

	private static void word(GuiGraphicsExtractor g, Font font, String s, float cx, float cy, float scale, int argb) {
		float x = cx - font.width(s) * scale / 2, y = cy - 4 * scale, hp = Glass.hp();
		if (!Letters.on()) {
			x = Math.round(x / hp) * hp;
			y = Math.round(y / hp) * hp;
		}
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		g.text(font, s, 0, 0, argb, true);
		g.pose().popMatrix();
	}

	// ------------------------------------------------------------------------------------------------ its rim

	private static final int SIDES = 48;
	private static final float[] COS = new float[SIDES + 1], SIN = new float[SIDES + 1];
	static {
		for (int i = 0; i <= SIDES; i++) {
			COS[i] = (float) Math.cos(Math.PI * 2 * i / SIDES);
			SIN[i] = (float) Math.sin(Math.PI * 2 * i / SIDES);
		}
	}

	/** A ring from one radius and colour to another; {@code light}: how much brighter it is towards the upper left, where the light comes from. */
	private static void ring(GuiGraphicsExtractor g, float cx, float cy, float r0, int c0, float r1, int c1, float light) {
		for (int i = 0; i < SIDES; i++) {
			int j = i + 1;
			float fi = 1 - light * (0.5f + 0.35f * (COS[i] + SIN[i])), fj = 1 - light * (0.5f + 0.35f * (COS[j] + SIN[j]));
			Glass.quad(g, cx + COS[i] * r0, cy + SIN[i] * r0, Glass.mulAlpha(c0, fi), cx + COS[j] * r0, cy + SIN[j] * r0, Glass.mulAlpha(c0, fj), cx + COS[j] * r1, cy + SIN[j] * r1,
					Glass.mulAlpha(c1, fj), cx + COS[i] * r1, cy + SIN[i] * r1, Glass.mulAlpha(c1, fi));
		}
	}

	/** Glassy: a soft shadow around the map. */
	private static void shade(GuiGraphicsExtractor g, float cx, float cy, float fade) {
		Glass.begin();
		try {
			ring(g, cx, cy + 1.5f, R - 1, Glass.argb(Math.round(92 * fade), 0), R + 7, 0, 0);
		} finally {
			Glass.end(g);
		}
	}

	/** Glassy: the rim - tinted glass, dark lines on both sides, and light on its edge that comes from the upper left. */
	private static void rim(GuiGraphicsExtractor g, float cx, float cy, float fade) {
		float hp = Glass.hp();
		int glass = Glass.argb(Math.round(225 * fade), Glass.lighten(Theme.tint(), 0.10f)), dark = Glass.argb(Math.round(170 * fade), 0x05070B), light = Glass.argb(Math.round(190 * fade), 0xDDE9FF);
		ring(g, cx, cy, R - 7, 0, R - 0.6f, Glass.argb(Math.round(80 * fade), 0x05070B), 0); // the ground sinks under it
		ring(g, cx, cy, R - 0.6f, glass, R + 2, glass, 0);
		ring(g, cx, cy, R + 2, dark, R + 2 + 2 * hp, dark & 0xFFFFFF, 0);
		ring(g, cx, cy, R + 2 - 1.5f * hp, light, R + 2, light, 0.85f);
		ring(g, cx, cy, R - 0.6f - hp / 2, Glass.mulAlpha(light, 0.5f), R - 0.6f + hp / 2, Glass.mulAlpha(light, 0.5f), 0.6f);
	}

	/** Classic: a dark line around the square. */
	private static void frame(GuiGraphicsExtractor g, int x, int y, float fade) {
		int c = Glass.argb(Math.round(255 * fade), 0x12151B), s = 2 * R;
		Glass.rect(g, x - 1, y - 1, x + s + 1, y, c);
		Glass.rect(g, x - 1, y + s, x + s + 1, y + s + 1, c);
		Glass.rect(g, x - 1, y, x, y + s, c);
		Glass.rect(g, x + s, y, x + s + 1, y + s, c);
	}

	/** What you see: a light in front of the arrow that fades out. */
	private static void cone(GuiGraphicsExtractor g, float cx, float cy, double dir, float fade) {
		int n = 10, near = Glass.argb(Math.round(112 * fade), 0xBFD8FF), far = 0x00BFD8FF;
		double open = Math.toRadians(35), from = dir - Math.PI / 2 - open;
		float r = 30;
		for (int i = 0; i < n; i++) {
			double a = from + 2 * open * i / n, b = from + 2 * open * (i + 1) / n;
			float ax = cx + (float) Math.cos(a) * r, ay = cy + (float) Math.sin(a) * r, bx = cx + (float) Math.cos(b) * r, by = cy + (float) Math.sin(b) * r;
			Glass.quad(g, cx, cy, near, ax, ay, far, bx, by, far, bx, by, far);
		}
	}

	/** The "N" on the rim, where north is. */
	private static void north(GuiGraphicsExtractor g, Font font, float cx, float cy, double turn, boolean round, float fade) {
		float dx = (float) Math.sin(turn), dy = (float) -Math.cos(turn), r = round ? R + 0.7f : R / Math.max(Math.abs(dx), Math.abs(dy));
		float x = cx + dx * r, y = cy + dy * r;
		if (round) {
			Glass.begin();
			try {
				Glass.ring(g, x, y, 0, 5.2f, Glass.argb(Math.round(235 * fade), 0xB9CCEC));
				Glass.ring(g, x, y, 0, 4.7f, Glass.argb(Math.round(255 * fade), Glass.lerp(0xFF000000 | Theme.tint(), 0xFF000000, 0.15f) & 0xFFFFFF));
			} finally {
				Glass.end(g);
			}
		}
		word(g, font, "N", x + 0.2f, y + (round ? 0.4f : 0), round ? 0.72f : 1, Glass.argb(Math.round(255 * fade), round ? 0xFFA45C : 0xFF5555));
	}
}
