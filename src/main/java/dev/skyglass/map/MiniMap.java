package dev.skyglass.map;

import dev.skyglass.pace.Beat;
import dev.skyglass.Preview;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.gui.Theme;
import dev.skyglass.gui.TurnedPicture;
import dev.skyglass.hud.HudLayout;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector2f;

/**
 * The minimap (24.12.2026, asked for: every island as in a shooter, with you as a point on it - and every block as one pixel, as if one really looked down):
 * the blocks around you from straight above, in a cave those of the cave ({@link BlockWorld}, {@link MapGround}), the NPCs and the warps, the way you are led
 * and your waypoints, at most four names. In Glassy round in a rim of glass, in Classic square; what you look at is up, or north. No player is on it, and mobs
 * only in a Glacite Mineshaft ({@link MapMobs}). There is none in a dungeon.
 * <p>
 * The ground is one picture, painted on a thread of its own when you come to its edge or into a cave, and when blocks were seen or changed - a frame only draws
 * a round piece of it, the marks (one element) and a few words. What stands on the map is worked out four times a second.
 */
public final class MiniMap {
	private MiniMap() {
	}

	public static final String ID = "minimap";
	/** From close (0) to far. */
	private static final int FAR = 2;
	/** With more blocks than that across the map the areas are named, not the NPCs. */
	private static final int AREAS = 180;
	/** Half the map's width, and what lies around it: the rim and the "N". */
	static final int R = 55, RIM = 6;
	/** How large a mob's dot is beside that of an NPC: there are more of them. */
	static final float MOB = 0.8f;
	/** So far from the middle a name may reach. */
	private static final int ROOM = R - 3;
	public static final int SIZE = 2 * (R + RIM);
	static final MapPicture GROUND = new MapPicture(Identifier.fromNamespaceAndPath("skyglass", "minimap/ground"), "SkyGlass minimap");

	/** Where you are and how the map lies: your spot, where you look (the game's degrees), how many blocks lie across it, whether it turns with you. */
	record View(double x, double y, double z, float yaw, double span, boolean turns) {
		/** By how much the map is turned, clockwise: so that you look upwards. */
		double turn() {
			return turns ? -MapDraw.turn(yaw) : 0;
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

	/** The map of where you are; null where there is none, or where it gives way to another one. */
	private static MapData data;
	private static long looked, frame;
	/** The cave you are in; null under the sky. */
	private static MapGround.Eye eye;
	private static Vec3 lookedAt = Vec3.ZERO;
	private static double span;
	private static List<MapMarks.Dot> dots = List.of();
	/** The way you are led; null when you are not. */
	private static MapWay way;
	private static List<MapData.Mark> names = List.of();
	/** The names on the map, those that are just going, too. */
	private static final Map<MapData.Mark, Word> WORDS = new LinkedHashMap<>();

	public static void init() {
		if (!Preview.MAP) return;
		HudLayout.add(new HudLayout.Element(ID, "Minimap", SIZE, SIZE));
		BlockWorld.init();
		int[] ticks = {0};
		Beat.end("map.MiniMap", mc -> {
			if (++ticks[0] % 100 != 0) return;
			if (mc.level == null || !GlassConfig.get().miniMap || System.currentTimeMillis() - looked > 5000) show(null);
			if (data == null && !MapScreen.open()) MapMobs.forget();
			if (data == null && GROUND.drop() && !MapScreen.open()) MapPainter.rest(); // some megabytes
			MapHere.tidy();
		});
	}

	/** A block of the world changed. */
	public static void changed(BlockPos pos) {
		if (Preview.MAP) BlockWorld.changed(pos, System.currentTimeMillis());
	}

	private static void show(MapData d) {
		if (d == data) return;
		data = d;
		eye = null;
		dots = List.of();
		way = null;
		names = List.of();
		WORDS.clear();
	}

	/** Four times a second: which island it is, what stands around you, and whether the ground has to be painted again. */
	private static void look(Minecraft mc, GlassConfig c) {
		Island is = BoardReader.island();
		Vec3 me = mc.player.position();
		show(is == Island.HOLLOWS && c.hollowsMap ? null : MapHere.map(is, me)); // the Crystal Hollows have a map of their own
		if (data == null) return;
		MapMobs.look(mc, is);
		double across = across(c), corner = Theme.classic() ? Math.sqrt(2) : 1;
		way = c.miniMapWay ? MapHere.way(me, across / 60) : null;
		List<MapData.Mark> own = new ArrayList<>(MapMobs.marks());
		if (c.miniMapWay) own.addAll(MapHere.own());
		if (way != null) {
			own.removeIf(m -> MapScreen.same(m, way.goal));
			own.add(way.goal);
		}
		dots = MapMarks.around(data, own, me.x, me.y, me.z, across / 2 * corner, c.miniMapNpcs, c.miniMapWarps);
		names = c.miniMapNames ? named(data, dots, WORDS.keySet(), me.x, me.z, across, c.miniMapTurns, mc.font) : List.of();

		eye = BlockGround.eye(BlockWorld.seen(), me.x, me.y, me.z, eye);
		MapGround.Look colours = MapGround.Look.now();
		MapGround.Piece now = GROUND.piece(data, colours), next = MapGround.next(now, me.x, me.z, across * (c.miniMapTurns ? corner : 1), eye); // a square one that turns shows its corners, too
		if (next != null || GROUND.old()) GROUND.paint(data, next != null ? next : now, colours);
	}

	/** What gets a name: from close the NPCs and the warps on your floor, from afar the areas. */
	static List<MapData.Mark> named(MapData d, List<MapMarks.Dot> dots, Collection<MapData.Mark> had, double x, double z, double across, boolean turns, Font font) {
		boolean far = across > AREAS && !d.marks.isEmpty(); // where no area is known what there is keeps its name
		List<MapData.Mark> from = far ? MapMarks.areas(d, x, z, across / 2) : dots.stream().filter(o -> o.near() > 0.5f).map(MapMarks.Dot::mark).toList();
		float size = words(across > AREAS), tall = 4 * size;
		if (far) from = java.util.stream.Stream.concat(from.stream(), dots.stream().map(MapMarks.Dot::mark).filter(m -> m.kind() >= MapData.OWN)).toList();
		return MapMarks.names(from, had, x, z, 2 * R / across, ROOM, turns, tall, dot(across) / 2 + 0.5f + tall, s -> font.width(s) * size);
	}

	/** How big the dots are: the more there is on the map, the smaller. */
	private static float dot(double span) {
		return (float) (8.5 * Math.pow(60 / span, 0.33));
	}

	private static int zoom(GlassConfig c) {
		return Math.clamp(c.miniMapZoom, 0, FAR);
	}

	/** How many blocks lie across the map. */
	private static double across(GlassConfig c) {
		return across(2 * R / Glass.hp() * scale(c), zoom(c));
	}

	/** The same for a map so many of the screen's pixels wide: from afar a block is one of them - on very fine screens two -, then twice and four times as many. */
	static double across(double pixels, int zoom) {
		return pixels / (Math.max(1, Math.round(pixels / 240)) << FAR - zoom);
	}

	private static float scale(GlassConfig c) {
		GlassConfig.HudPos p = c.hudPos.get(ID);
		return p == null ? 1 : p.scale;
	}

	/** The keys for closer and farther. */
	public static void zoom(int by) {
		GlassConfig c = GlassConfig.get();
		if (!Preview.MAP) return;
		if (!c.miniMap) {
			LuckShow.say("The minimap is off - /sg, Navigation, Minimap", 0x9CA8BC);
			return;
		}
		c.miniMapZoom = Math.clamp(zoom(c) + by, 0, FAR);
		GlassConfig.save();
		looked = 0;
		LuckShow.say("Map: " + Math.round(across(c)) + " blocks", MapData.color(MapData.WARP));
	}

	// ------------------------------------------------------------------------------------------------ drawing

	public static void render(GuiGraphicsExtractor g) {
		GlassConfig c = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (!c.miniMap || !Preview.MAP || MapPicture.failed || mc.player == null || mc.level == null) return;
		long now = System.currentTimeMillis();
		if (now - looked >= 250 || now < looked || mc.player.position().distanceToSqr(lookedAt) > 64) { // or at once after a jump
			looked = now;
			lookedAt = mc.player.position();
			look(mc, c);
		}
		MapGround.Piece shown = GROUND.piece(data);
		if (shown == null) return;
		MapDraw.ready();
		// closer and farther: it glides there, unless effects are off
		double to = across(c);
		float passed = Math.clamp(now - frame, 0, 200);
		frame = now;
		span = c.effects == 0 || span == 0 || Math.abs(span / to - 1) < 0.004 ? to : span + (to - span) * (1 - Math.exp(-passed / 90));
		float fade = c.effects == 0 ? 1 : Math.clamp((now - GROUND.since()) / 220f, 0f, 1f), soft = c.effects == 0 ? 1 : passed / 180;
		for (MapData.Mark m : names) WORDS.computeIfAbsent(m, k -> new Word());
		WORDS.forEach((m, w) -> w.there = Math.clamp(names.contains(m) ? w.there + soft : w.there - soft, 0f, 1f));
		WORDS.values().removeIf(w -> w.there <= 0);

		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 me = mc.player.getPosition(pt);
		boolean left = c.boardEnabled && c.boardAnchor == 1; // the scoreboard is up there on the right
		int x = left ? 4 : g.guiWidth() - SIZE - 4, y = left || !c.hideEffects ? 28 : 4;
		HudLayout.begin(g, ID, x, y, SIZE, SIZE);
		try {
			draw(g, mc.font, x, y, new View(me.x, me.y, me.z, mc.player.getViewYRot(pt), span, c.miniMapTurns), shown, dots, MapMobs.spots(pt), way, WORDS, soft, fade);
		} finally {
			HudLayout.end(g);
		}
	}

	/**
	 * The whole map with its upper left corner at (x, y); {@code mobs}: where they are, x, y and z of one after the other; {@code soft}: how much of its way a
	 * name goes that changes sides (1: at once).
	 */
	static void draw(GuiGraphicsExtractor g, Font font, int x, int y, View v, MapGround.Piece ground, List<MapMarks.Dot> dots, float[] mobs, MapWay way, Map<MapData.Mark, Word> names,
			float soft, float fade) {
		boolean round = !Theme.classic();
		float cx = x + R + RIM, cy = y + R + RIM;
		double turn = v.turn(), you = turn + MapDraw.turn(v.yaw()), cos = Math.cos(turn), sin = Math.sin(turn), scale = 2 * R / v.span();
		if (round) shade(g, cx, cy, fade);
		double mx = v.x(), mz = v.z();
		if (turn == 0) { // the blocks lie right on the screen's pixels: each is as large as the other
			Vector2f middle = g.pose().transformPosition(cx, cy, new Vector2f());
			double block = scale * g.pose().m00() / Glass.hp();
			mx = MapView.even(mx, middle.x / Glass.hp(), block);
			mz = MapView.even(mz, middle.y / Glass.hp(), block);
		}
		TurnedPicture.draw(g, GROUND.id, cx, cy, R, round, ground.u(mx), ground.v(mz), 1 / (scale * ground.wide()), turn, Math.round(255 * fade) << 24 | 0xFFFFFF);
		Glass.begin();
		try {
			MapDraw.cone(g, cx, cy, you, 30, fade);
			if (way != null) for (int line = 0; line < 2; line++) { // dark first, so it is seen on every ground
				float[] l = {0, 0, 0, 0}; // from you on
				for (int i = 0; i < way.at.length; i += 2) {
					double bx = way.at[i] - v.x(), bz = way.at[i + 1] - v.z();
					float px = (float) ((bx * cos - bz * sin) * scale), py = (float) ((bx * sin + bz * cos) * scale);
					l[2] = px;
					l[3] = py;
					if (MapWay.cut(l, R, round)) Glass.line(g, cx + l[0], cy + l[1], cx + l[2], cy + l[3], line == 0 ? 3.4f : 1.9f, line == 0 ? Glass.argb(Math.round(120 * fade), 0x05070B) : Glass.argb(Math.round(255 * fade), MapWay.LINE));
					l[0] = px;
					l[1] = py;
				}
			}
			if (round) rim(g, cx, cy, fade);
			else frame(g, x + RIM, y + RIM, fade);
		} finally {
			Glass.end(g);
		}

		MapDraw.MARKS.clear();
		float size = dot(v.span());
		for (MapMarks.Dot d : dots) {
			double bx = d.mark().x() - v.x(), bz = d.mark().z() - v.z();
			float px = (float) ((bx * cos - bz * sin) * scale), py = (float) ((bx * sin + bz * cos) * scale), in = inside(px, py, round);
			if (in <= 2) continue;
			// where you are going is seen from every floor
			MapDraw.sign(d.mark().kind(), cx + px, cy + py, size, Glass.argb(Math.round(255 * fade * Math.min(1, (in - 2) / 4) * (d.mark().kind() == MapData.GOAL ? 1 : 0.34f + 0.66f * d.near())), d.mark().rgb()));
		}
		for (int i = 0; i < mobs.length; i += 3) {
			double bx = mobs[i] - v.x(), bz = mobs[i + 2] - v.z();
			float px = (float) ((bx * cos - bz * sin) * scale), py = (float) ((bx * sin + bz * cos) * scale), in = inside(px, py, round);
			if (in > 2) MapDraw.sign(MapData.MOB, cx + px, cy + py, size * MOB, Glass.argb(Math.round(255 * fade * Math.min(1, (in - 2) / 4) * (0.34f + 0.66f * MapGround.near(mobs[i + 1] - v.y()))), MapMobs.RGB));
		}
		MapDraw.MARKS.submit(g);
		MapDraw.you(g, cx, cy, you, 1, fade);

		float word = words(v.span() > AREAS), tall = 4 * word;
		for (Map.Entry<MapData.Mark, Word> e : names.entrySet()) {
			MapData.Mark m = e.getKey();
			Word w = e.getValue();
			double bx = m.x() - v.x(), bz = m.z() - v.z(), at = Math.hypot(bx, bz) * scale;
			boolean area = m.kind() == MapData.AREA;
			float half = font.width(m.name()) * word / 2, in = at == 0 ? 1 : (float) (MapMarks.held(m, at, half, tall, ROOM) / at);
			float px = (float) ((bx * cos - bz * sin) * scale) * in, py = (float) ((bx * sin + bz * cos) * scale) * in;
			w.go(!v.turns() || Math.abs(py) > 3 || w.side == 0 ? py > 0 ? 1 : -1 : w.to, soft);
			py = MapMarks.beside(px, py, half, tall, area ? 0 : size / 2 + 0.5f + tall + (m.kind() == MapData.OWN ? Math.max(0, -w.side) * size * 0.7f : 0), w.side); // a pin is higher
			// faint while it changes sides, gone where (the map just gets closer) it would lie over the rim
			float a = fade * w.there * Math.abs(w.side) * Math.clamp(inside(Math.abs(px) + half, Math.abs(py) + tall, round) / 2, 0f, 1f);
			if (a > 0.03f) MapDraw.word(g, font, m.name(), cx + px, cy + py, word, Glass.argb(Math.round(255 * a), area ? m.rgb() : 0xFFFFFF));
		}
		north(g, font, cx, cy, turn, round, fade);
	}

	/** How far a spot lies inside the map's edge. */
	private static float inside(float px, float py, boolean round) {
		return round ? R - (float) Math.hypot(px, py) : R - Math.max(Math.abs(px), Math.abs(py));
	}

	/** How big the names are. */
	private static float words(boolean areas) {
		return MapDraw.letters(areas ? 0.68f : 0.62f);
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
		MapDraw.word(g, font, "N", x + 0.2f, y + (round ? 0.4f : 0), round ? 0.72f : 1, Glass.argb(Math.round(255 * fade), round ? 0xFFA45C : 0xFF5555));
	}
}
