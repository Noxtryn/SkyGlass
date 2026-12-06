package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.nav.Waypoints;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;

/**
 * The Crystal Hollows map: a glass card with the four areas (Jungle north-west, Mithril Deposits north-east, Goblin Holdout south-west,
 * Precursor Remnants south-east, the Nucleus in the middle; Magma Fields are everything below y 64), you as an arrow, every structure
 * {@link HollowsStructures} found in this lobby as a dot in its own colour (a tick once its crystal is found) and your waypoints, plus the
 * powder-chest counters. Area walls: translucent walls on the area borders while you are close to them. {@code /skyglass ch <structure>}
 * guides you to a found one.
 */
public final class HollowsMap {
	private HollowsMap() {
	}

	static final int MIN = 202, MAX = 823, MID = 512;
	private static final int SIZE = 104;

	public static void init() {
		HollowsStructures.init();
	}

	public static String guide(String name) {
		return HollowsStructures.guide(name);
	}

	// ----------------------------------------------------------------------------------------------- draw ---

	/** The crystals the tab list calls found or placed, read again only when the tab list is a new one (1.56.29: every frame). */
	private static TabInfo crystalsOf;
	private static Set<String> crystalsDone = new HashSet<>();
	/** A structure's tag with its tick ("JT ✔"), made once. */
	private static final Map<String, String> TICKED = new HashMap<>();
	/** The powder-chest lines, made again only when the counters change (1.56.29: two number formats every frame). */
	private static int chestsN = -1;
	private static long chestsGem = -1, chestsMith = -1;
	private static String chestsLine = "", powderLine = "";

	private static Set<String> crystalsDone() {
		TabInfo tab = BoardReader.tab();
		if (tab != crystalsOf) {
			crystalsOf = tab;
			Set<String> done = new HashSet<>();
			if (tab != null) {
				for (Map.Entry<String, String> e : tab.pairs("crystals").entrySet()) {
					String state = e.getValue().toLowerCase(Locale.ROOT);
					if (state.contains("found") && !state.contains("not") || state.contains("placed")) done.add(e.getKey());
				}
			}
			crystalsDone = done;
		}
		return crystalsDone;
	}

	public static void render(GuiGraphicsExtractor g) {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (!cfg.hollowsMap || mc.player == null || !HollowsStructures.inHollows()) return;
		Font font = mc.font;
		int x = 4;
		int y = 26;
		int w = SIZE + 12;
		boolean chests = PowderChests.opened > 0;
		int h = dev.skyglass.ui.Widget.headHeight() + SIZE + 7 + (chests ? 22 : 0);
		dev.skyglass.hud.HudLayout.begin(g, "hollows_map", x, y, w, h);
		try {
			drawMap(g, mc, cfg, font, x, y, w, h, chests);
		} finally {
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	private static int mapX(int mx, double x) {
		return mx + (int) Math.round((x - MIN) * SIZE / (MAX - MIN));
	}

	private static void drawMap(GuiGraphicsExtractor g, Minecraft mc, GlassConfig cfg, Font font, int x, int y, int w, int h, boolean chests) {
		GlassKit.pane(g, x, y, w, h, Math.max(4, cfg.cornerRadius));
		dev.skyglass.ui.Widget.head(g, font, dev.skyglass.ui.Symbols.GEM, 0x4DD0E1, "Crystal Hollows", "", x, y, w);
		int mx = x + 6, my = y + dev.skyglass.ui.Widget.headHeight();
		int half = SIZE / 2;
		Set<String> done = crystalsDone();
		// every area, dot and rim as one element (1.56.29: each was its own); the labels and the arrow after it
		Glass.begin();
		try {
			if (dev.skyglass.gui.Theme.classic()) Glass.rect(g, mx, my, mx + SIZE, my + SIZE, 0x90000000); // there is no card behind it
			// the four areas, the nucleus in the middle
			Glass.round(g, mx, my, half, half, 3, Glass.argb(0x60, 0x4CAF50));
			Glass.round(g, mx + half, my, half, half, 3, Glass.argb(0x60, 0x26C6DA));
			Glass.round(g, mx, my + half, half, half, 3, Glass.argb(0x60, 0xFFA726));
			Glass.round(g, mx + half, my + half, half, half, 3, Glass.argb(0x60, 0x90A4AE));
			int nc = SIZE * 100 / (MAX - MIN);
			Glass.round(g, mx + half - nc / 2, my + half - nc / 2, nc, nc, 3, 0x70FFFFFF);
			Glass.outline(g, mx, my, SIZE, SIZE, 3, mc.player.getY() < 64 ? 0xD0FF5A3C : 0x60FFFFFF); // red rim: you are in the Magma Fields
			// structures seen by their blocks only (no named one in them), then the named ones (each in its own colour) and waypoints
			for (HollowsStructures.Building b : HollowsStructures.unnamed()) {
				int px = mapX(mx, b.center().x), pz = mapX(my, b.center().z);
				Glass.rect(g, px - 1, pz - 1, px + 1, pz + 1, 0xFF000000 | b.color());
			}
			for (HollowsStructures.Found f : HollowsStructures.found().values()) {
				Vec3 p = f.anchor();
				if (p == null || f.def.name().equals("Crystal Nucleus")) continue; // the nucleus is the middle square
				int px = mapX(mx, p.x), pz = mapX(my, p.z);
				Glass.rect(g, px - 2, pz - 2, px + 2, pz + 2, 0xE0101418);
				Glass.rect(g, px - 1, pz - 1, px + 1, pz + 1, 0xFF000000 | f.def.color());
			}
			for (Waypoints.Wp wp : Waypoints.here()) {
				int px = mx + (wp.x() - MIN) * SIZE / (MAX - MIN);
				int pz = my + (wp.z() - MIN) * SIZE / (MAX - MIN);
				Glass.rect(g, px - 1, pz - 1, px + 1, pz + 1, Glass.argb(0xFF, cfg.accent));
			}
		} finally {
			Glass.end(g);
		}
		// the structures' tags (with a tick once its crystal is found)
		for (HollowsStructures.Found f : HollowsStructures.found().values()) {
			Vec3 p = f.anchor();
			if (p == null || f.def.name().equals("Crystal Nucleus")) continue;
			int px = mapX(mx, p.x), pz = mapX(my, p.z);
			boolean ticked = f.def.crystal() != null && done.contains(f.def.crystal());
			int c = 0xFF000000 | f.def.color();
			g.pose().pushMatrix();
			g.pose().translate(px + 3, pz - 3);
			g.pose().scale(0.6f, 0.6f);
			g.text(font, ticked ? TICKED.computeIfAbsent(f.def.tag(), t -> t + " ✔") : f.def.tag(), 0, 0, ticked ? 0xFF6BE68A : c, true);
			g.pose().popMatrix();
		}
		// you: an arrow in the direction you look (its three bars as one element, in its own turned pose)
		double fx = (mc.player.getX() - MIN) / (MAX - MIN), fz = (mc.player.getZ() - MIN) / (MAX - MIN);
		if (fx >= 0 && fx <= 1 && fz >= 0 && fz <= 1) {
			float px = (float) (mx + fx * SIZE), pz = (float) (my + fz * SIZE);
			g.pose().pushMatrix();
			g.pose().translate(px, pz);
			g.pose().rotate((float) Math.toRadians(mc.player.getYRot() + 180));
			Glass.begin();
			try {
				Glass.rect(g, -1, -4, 1, 3, 0xFFFFFFFF);
				Glass.rect(g, -3, -2, 3, -1, 0xFFFFFFFF);
				Glass.rect(g, -2, -3, 2, -2, 0xFFFFFFFF);
			} finally {
				Glass.end(g);
			}
			g.pose().popMatrix();
		}
		if (chests) {
			if (PowderChests.opened != chestsN || PowderChests.gemstone != chestsGem || PowderChests.mithril != chestsMith) {
				chestsN = PowderChests.opened;
				chestsGem = PowderChests.gemstone;
				chestsMith = PowderChests.mithril;
				chestsLine = "Chests " + chestsN;
				powderLine = "Gem +" + dev.skyglass.data.Prices.fmt(chestsGem) + "  Mith +" + dev.skyglass.data.Prices.fmt(chestsMith);
			}
			int ty = my + SIZE + 4;
			Glass.text(g, font, chestsLine, x + 6, ty, 0xFFFFD76B);
			g.pose().pushMatrix();
			g.pose().translate(x + 6, ty + 10);
			g.pose().scale(0.8f, 0.8f);
			g.text(font, powderLine, 0, 0, 0xFFC9D3E3, true);
			g.pose().popMatrix();
		}
	}

	/** Translucent walls on the area borders near you. */
	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		if (!GlassConfig.get().hollowsWalls || mc.player == null || !HollowsStructures.inHollows()) return;
		double px = mc.player.getX(), pz = mc.player.getZ(), py = mc.player.getY();
		double r = 24;
		int fill = 0x22000000 | 0x9FD3FF;
		int line = 0x90000000 | 0x9FD3FF;
		double y0 = Math.max(64, py - 20), y1 = py + 20;
		if (Math.abs(px - MID) < r) {
			double z0 = Math.max(MIN, pz - r), z1 = Math.min(MAX, pz + r);
			Vec3 a = new Vec3(MID, y0, z0), b = new Vec3(MID, y0, z1), c = new Vec3(MID, y1, z1), d = new Vec3(MID, y1, z0);
			Gizmos.rect(a, b, c, d, GizmoStyle.strokeAndFill(line, 1.5f, fill)).setAlwaysOnTop();
		}
		if (Math.abs(pz - MID) < r) {
			double x0 = Math.max(MIN, px - r), x1 = Math.min(MAX, px + r);
			Vec3 a = new Vec3(x0, y0, MID), b = new Vec3(x1, y0, MID), c = new Vec3(x1, y1, MID), d = new Vec3(x0, y1, MID);
			Gizmos.rect(a, b, c, d, GizmoStyle.strokeAndFill(line, 1.5f, fill)).setAlwaysOnTop();
		}
		if (Math.abs(py - 64) < 12) { // the Magma Fields start below y 64
			double x0 = Math.max(MIN, px - r), x1 = Math.min(MAX, px + r), z0 = Math.max(MIN, pz - r), z1 = Math.min(MAX, pz + r);
			Gizmos.rect(new Vec3(x0, 64, z0), new Vec3(x1, 64, z0), new Vec3(x1, 64, z1), new Vec3(x0, 64, z1), GizmoStyle.strokeAndFill(0x90000000 | 0xFF7A3C, 1.5f, 0x18000000 | 0xFF7A3C)).setAlwaysOnTop();
		}
	}
}
