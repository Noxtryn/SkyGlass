package dev.skyglass.map;

import dev.skyglass.board.Island;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.look.Easel;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;

/** The minimap somewhere on an island, for the pictures of the themes (look/LookTest): its own painter and its own drawing, only you are made up. */
public final class MapStage {
	private MapStage() {
	}

	/** Paints the map with its upper left corner at (x, y), you standing at (px, py, pz) and looking to {@code yaw}. */
	public static void paint(Easel e, Font f, int x, int y, Island is, boolean tunnels, double px, double py, double pz, float yaw, int zoom, boolean turns) {
		MapData d = MapData.of(is, tunnels);
		double across = MiniMap.SPANS[zoom], corner = Theme.classic() ? Math.sqrt(2) : 1;
		MapGround.Look look = MapGround.Look.now();
		MapGround.Piece p = MapGround.next(null, px, py, pz, across * corner, 2 * MiniMap.R / Glass.hp() * corner, look.blocks());
		int[] ground = new int[p.size() * p.size()];
		new MapGround().paint(d, p, look, ground);
		Easel.put("/assets/skyglass/" + MiniMap.GROUND.getPath(), picture(ground, p.size()), !look.blocks());
		Easel.put("/assets/skyglass/" + MiniMap.SIGNS.getPath(), picture(MapSigns.paint(), MapSigns.COUNT * MapSigns.CELL));
		List<MapMarks.Dot> dots = MapMarks.around(d, px, py, pz, across / 2 * corner, true, true);
		Map<MapData.Mark, MiniMap.Word> names = new LinkedHashMap<>();
		for (MapData.Mark m : MiniMap.named(d, dots, List.of(), px, pz, zoom, turns, f)) names.computeIfAbsent(m, k -> new MiniMap.Word()).there = 1;
		MiniMap.draw(e, f, x, y, new MiniMap.View(px, py, pz, yaw, across, turns), p, dots, names, 1, 1);
	}

	/**
	 * A map on black ground with a red square of eight blocks somewhere to the north-east, and an NPC in its middle; what comes back is where on the screen the
	 * map's own reckoning puts that NPC.
	 */
	public static float[] square(Easel e, Font f, int x, int y, float yaw, int zoom, boolean turns) {
		MapGround.Piece p = new MapGround.Piece(-100, -100, 2, 400, 70);
		int[] ground = new int[400 * 400];
		for (int v = 0; v < 400; v++) for (int u = 0; u < 400; u++) ground[v * 400 + u] = Math.abs(u / 2.0 - 100 - 14) < 4 && Math.abs(v / 2.0 - 100 + 26) < 4 ? 0xFFFF0000 : 0xFF000000;
		Easel.put("/assets/skyglass/" + MiniMap.GROUND.getPath(), picture(ground, 400));
		MiniMap.View me = new MiniMap.View(5, 70, -8, yaw, MiniMap.SPANS[zoom], turns);
		MiniMap.draw(e, f, x, y, me, p, List.of(), Map.of(), 1, 1);
		double a = me.turn(), bx = (14 - 5) * 2.0 * MiniMap.R / me.span(), bz = (-26 + 8) * 2.0 * MiniMap.R / me.span();
		return new float[] {(float) (x + MiniMap.SIZE / 2.0 + bx * Math.cos(a) - bz * Math.sin(a)), (float) (y + MiniMap.SIZE / 2.0 + bx * Math.sin(a) + bz * Math.cos(a))};
	}

	static BufferedImage picture(int[] argb, int width) {
		BufferedImage out = new BufferedImage(width, argb.length / width, BufferedImage.TYPE_INT_ARGB);
		out.setRGB(0, 0, width, argb.length / width, argb, 0, width);
		return out;
	}
}
