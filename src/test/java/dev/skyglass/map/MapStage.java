package dev.skyglass.map;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.look.Easel;
import dev.skyglass.nav.Navigator;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

/** The maps somewhere on an island, for the pictures of the themes (look/LookTest): their own painter and their own drawing, only you are made up. */
public final class MapStage {
	private MapStage() {
	}

	/** Paints the map with its upper left corner at (x, y), you standing at (px, py, pz) and looking to {@code yaw}. */
	public static void paint(Easel e, Font f, int x, int y, Island is, boolean tunnels, double px, double py, double pz, float yaw, int zoom, boolean turns) {
		paint(e, f, x, y, is, tunnels, px, py, pz, yaw, zoom, turns, List.of(), null);
	}

	/** The same with your own waypoints, and with the way you are led. */
	private static void paint(Easel e, Font f, int x, int y, Island is, boolean tunnels, double px, double py, double pz, float yaw, int zoom, boolean turns, List<MapData.Mark> own, MapWay way) {
		MapData d = is == Island.MINESHAFT ? MapData.shaft(px, py, pz) : MapData.of(is, tunnels);
		Map<Long, BlockTile> land = BlockLand.of(is);
		double across = across(zoom), corner = Theme.classic() ? Math.sqrt(2) : 1;
		MapGround.Piece p = MapGround.next(null, px, pz, across * corner, BlockGround.eye(land::get, px, py, pz, null));
		int[] ground = new int[p.wide() * p.high()];
		new MapGround().paint(d, land::get, p, MapGround.Look.now(), ground);
		Easel.put("/assets/skyglass/" + MiniMap.GROUND.id.getPath(), picture(ground, p.wide()), false); // its pixels stay hard
		signs();
		List<MapMarks.Dot> dots = MapMarks.around(d, own, px, py, pz, across / 2 * corner, true, true);
		Map<MapData.Mark, MiniMap.Word> names = new LinkedHashMap<>();
		for (MapData.Mark m : MiniMap.named(d, dots, List.of(), px, pz, across, turns, f)) names.computeIfAbsent(m, k -> new MiniMap.Word()).there = 1;
		MiniMap.draw(e, f, x, y, new MiniMap.View(px, py, pz, yaw, across, turns), p, dots, is == Island.MINESHAFT ? BEASTS : new float[0], way, names, 1, 1);
	}

	/** Made-up mobs of the made-up mineshaft ({@link BlockLand}): in the rooms and corridors around its entrance, the last one a floor further down. */
	private static final float[] BEASTS = {-9.5f, 60, 11.5f, -5.5f, 60, 15.5f, 14.5f, 60, -3.5f, 27.5f, 60, 6.5f, 31.5f, 60, 1.5f, 2.5f, 60, -31.5f, 36.5f, 60, -27.5f, 12.5f, 38, 24.5f};

	/** The minimap in a Glacite Mineshaft: its mobs, two corpses, and the way out where you came in. */
	public static void shaft(Easel e, Font f, int x, int y, float yaw, int zoom, boolean turns) {
		paint(e, f, x, y, Island.MINESHAFT, false, 0.5, 60, 0.5, yaw, zoom, turns, List.of(new MapData.Mark(MapData.PLACE, "Lapis Corpse", -13.5, 60, 14.5, 0x3F6BFF),
				new MapData.Mark(MapData.PLACE, "Umber Corpse", 33.5, 60, -24.5, 0xFF8A1F), new MapData.Mark(MapData.WARP, "Entrance", -3.5, 60, -7.5, 0x3CFF6B)), null);
	}

	/** How many blocks lie across the minimap. */
	private static double across(int zoom) {
		return MiniMap.across(2 * MiniMap.R / Glass.hp(), zoom);
	}

	private static void signs() {
		Easel.put("/assets/skyglass/" + MapDraw.SIGNS.getPath(), picture(MapSigns.paint(), MapSigns.COUNT * MapSigns.CELL));
		MapDraw.ready = true;
	}

	/** The minimap while you are led to something, with waypoints of yours around you. */
	public static void led(Easel e, Font f, int x, int y, Island is, double px, double py, double pz, float yaw, int zoom, boolean turns, String to) throws ReflectiveOperationException {
		game(is, px, py, pz, yaw);
		MapData d = MapHere.map(is, Minecraft.getInstance().player.position());
		MapHere.go(mark(d, to));
		MapWay way = MapHere.way(Minecraft.getInstance().player.position(), across(zoom) / 60);
		paint(e, f, x, y, is, false, px, py, pz, yaw, zoom, turns, List.of(way.goal, new MapData.Mark(MapData.OWN, "My spot", px + 14, py, pz - 22, 0xFF7AB6), new MapData.Mark(MapData.OWN, "Farm", px - 25, py, pz + 9, 0x62E08A)), way);
		Navigator.stop();
	}

	static MapData.Mark mark(MapData d, String name) {
		return java.util.stream.Stream.concat(d.marks.stream(), d.places.stream()).filter(m -> m.name().equals(name)).findFirst().orElseThrow();
	}

	/** The ground is left out: for tests of what one does with the map, not of how it looks. */
	static boolean blank;
	/** How the game paints; here everything is painted at once. */
	private static final MapPicture.Brush REAL = MapPicture.brush;

	/** You are on this island, at this spot, and all of it was seen; the map of it is there. What is painted lies where the easel finds it: there is no graphics card. */
	static void game(Island is, double x, double y, double z, float yaw) throws ReflectiveOperationException {
		signs();
		MapPicture.brush = (to, d, p, l) -> {
			int[] px = new int[blank ? 4 : p.wide() * p.high()];
			if (!blank) new MapGround().paint(d, BlockWorld.seen(), p, l, px);
			Easel.put("/assets/skyglass/" + to.id.getPath(), picture(px, blank ? 2 : p.wide()), false);
			to.shows(d, p, l);
		};
		Easel.player(x, y, z, yaw);
		on(is);
		BlockWorld.show(is, MapData.of(is, false) == null ? Map.of() : BlockLand.of(is));
		if (is != Island.UNKNOWN) MapHere.arrived(is, MapData.of(is, false), is == Island.DWARVEN ? MapData.of(is, true) : null);
	}

	/** The server says that you are on this island. */
	static void on(Island is) throws ReflectiveOperationException {
		var says = Class.forName("dev.skyglass.board.ModApi").getDeclaredMethod("location", String.class, String.class, String.class, String.class);
		says.setAccessible(true);
		says.invoke(null, "mini7F", is == Island.UNKNOWN ? "" : "SKYBLOCK", "", is.display);
		if (dev.skyglass.board.BoardReader.island() != is) throw new IllegalStateException(is + " is not known by its name");
	}

	/** The big map of an island, you standing somewhere on it; {@code own}: with two waypoints of yours. */
	public static MapScreen big(Island is, double x, double y, double z, float yaw, int w, int h, boolean own) throws ReflectiveOperationException {
		Navigator.stop();
		game(is, x, y, z, yaw);
		var wps = dev.skyglass.nav.Waypoints.class.getDeclaredField("legacy");
		wps.setAccessible(true);
		wps.set(null, !own ? List.of() : List.of(new dev.skyglass.nav.Waypoints.Wp("My spot", is.display, (int) x + 60, (int) y, (int) z - 45),
				new dev.skyglass.nav.Waypoints.Wp("Ghost place", is.display, (int) x - 70, (int) y, (int) z + 30)));
		return window(w, h);
	}

	private static MapScreen window(int w, int h) {
		MapScreen s = new MapScreen(null);
		s.width = w;
		s.height = h;
		s.init();
		return s;
	}

	/** Opened once more, the way that was started still being shown. */
	public static MapScreen again(MapScreen s) {
		return window(s.width, s.height);
	}

	/** Where something is in the window right now. */
	public static int[] spot(MapScreen s, Island is, String name) {
		MapData.Mark m = mark(MapHere.map(is, Minecraft.getInstance().player.position()), name);
		return new int[] {(int) Math.round(s.x + s.w / 2.0 + s.view.px(m.x())), (int) Math.round(s.y + s.h / 2.0 + s.view.py(m.z()))};
	}

	/** One frame of it, the mouse being where the easel has it. */
	static void frame(MapScreen s, Easel e) {
		s.extractRenderState(e, e.mouseX(), e.mouseY(), 0); // #mc<26.4
		//#mc26.4 s.extractRenderState(e);
	}

	/** Letters are typed; the key that opened the map was let go before. */
	public static void type(Screen s, String text) {
		Integer key = GlassConfig.get().keybinds.remove(MapScreen.KEY); // without a keyboard nobody can ask whether it is held
		s.tick();
		if (key != null) GlassConfig.get().keybinds.put(MapScreen.KEY, key);
		text.codePoints().forEach(c -> s.charTyped(new CharacterEvent(c)));
	}

	public static void key(Screen s, int key) {
		s.keyPressed(new KeyEvent(key, 0, 0)); // #mc<26.4
		//#mc26.4 s.keyPressed(new KeyEvent(key, 0, 0, false));
	}

	/** Pressed at one spot and let go at another one (the same: a click); {@code button}: 0 left, 1 right. */
	public static void drag(Screen s, double x, double y, double toX, double toY, int button) {
		var with = new MouseButtonInfo(button == 0 ? InputConstants.MOUSE_BUTTON_LEFT : InputConstants.MOUSE_BUTTON_RIGHT, 0);
		s.mouseClicked(new MouseButtonEvent(x, y, with), false);
		for (int i = 1; i <= 10 && (toX != x || toY != y); i++) s.mouseDragged(new MouseButtonEvent(x + (toX - x) * i / 10, y + (toY - y) * i / 10, with), (toX - x) / 10, (toY - y) / 10);
		s.mouseReleased(new MouseButtonEvent(toX, toY, with));
	}

	/** Nobody plays any more. */
	public static void leave() throws ReflectiveOperationException {
		Navigator.stop();
		BlockWorld.show(Island.UNKNOWN, Map.of());
		MapPicture.brush = REAL;
		var says = Class.forName("dev.skyglass.board.ModApi").getDeclaredMethod("location", String.class, String.class, String.class, String.class);
		says.setAccessible(true);
		says.invoke(null, "", "", "", "");
		var wps = dev.skyglass.nav.Waypoints.class.getDeclaredField("legacy");
		wps.setAccessible(true);
		wps.set(null, List.of());
	}

	/**
	 * A map on black ground with a red square of eight blocks somewhere to the north-east, and an NPC in its middle; what comes back is where on the screen the
	 * map's own reckoning puts that NPC.
	 */
	public static float[] square(Easel e, Font f, int x, int y, float yaw, int zoom, boolean turns) {
		MapGround.Piece p = new MapGround.Piece(-100, -100, 200, 200, null);
		int[] ground = new int[200 * 200];
		for (int v = 0; v < 200; v++) for (int u = 0; u < 200; u++) ground[v * 200 + u] = Math.abs(u + 0.5 - 100 - 14) < 4 && Math.abs(v + 0.5 - 100 + 26) < 4 ? 0xFFFF0000 : 0xFF000000;
		Easel.put("/assets/skyglass/" + MiniMap.GROUND.id.getPath(), picture(ground, 200), false);
		MiniMap.View me = new MiniMap.View(5, 70, -8, yaw, across(zoom), turns);
		MiniMap.draw(e, f, x, y, me, p, List.of(), new float[0], null, Map.of(), 1, 1);
		double a = me.turn(), bx = (14 - 5) * 2.0 * MiniMap.R / me.span(), bz = (-26 + 8) * 2.0 * MiniMap.R / me.span();
		return new float[] {(float) (x + MiniMap.SIZE / 2.0 + bx * Math.cos(a) - bz * Math.sin(a)), (float) (y + MiniMap.SIZE / 2.0 + bx * Math.sin(a) + bz * Math.cos(a))};
	}

	static BufferedImage picture(int[] argb, int width) {
		BufferedImage out = new BufferedImage(width, argb.length / width, BufferedImage.TYPE_INT_ARGB);
		out.setRGB(0, 0, width, argb.length / width, argb, 0, width);
		return out;
	}
}
