package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Letters;
import dev.skyglass.gui.Theme;
import dev.skyglass.nav.Waypoints;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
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
 * The Crystal Hollows map (7.12.2026, asked for: every place as the ground it covers, as Skyblocker's map has it - drawn and worked out here on
 * its own). The four areas in their colours with their names (Jungle north-west, Mithril Deposits north-east, Goblin Holdout south-west,
 * Precursor Remnants south-east), the Nucleus as a disc in the middle; every structure {@link HollowsStructures} found in this lobby as the
 * ground it covers, in its own colour with its word on it - dimmed and ticked once its crystal is found, see-through and with a question
 * mark while only its blocks were seen. Over it your waypoints and you as an arrow, around it a red frame while you are in the Magma Fields
 * (everything below y 64), under it the powder-chest counters. Area walls: translucent walls on the area borders while you are close to them.
 * {@code /skyglass ch <structure>} guides you to a found one.
 */
public final class HollowsMap {
	private HollowsMap() {
	}

	static final int MIN = 202, MAX = 823, MID = 512;
	/** The map and the edge around it. */
	private static final int SIZE = 120, PAD = 4;
	/** The four areas, left to right and top to bottom: their ground and their names. */
	private static final int[] GROUND = {0x2F9A62, 0x2E8DC2, 0x85582F, 0x646972};
	private static final String[][] NAMES = {{"Jungle"}, {"Mithril", "Deposits"}, {"Goblin", "Holdout"}, {"Precursor", "Remnants"}};
	/** The Nucleus: its colour and how many blocks it reaches from the middle. */
	private static final int NUCLEUS = 0x6A3FA6, NUCLEUS_R = 58;
	private static final int INK = 0xFF12151B, MAGMA = 0xFFFF4A2C;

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
	/** A structure's word with its question mark, made once. */
	private static final Map<String, String> GUESS = new HashMap<>();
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
		int w = SIZE + 2 * PAD;
		boolean chests = PowderChests.opened > 0;
		int h = SIZE + 2 * PAD + (chests ? 21 : 0);
		dev.skyglass.hud.HudLayout.begin(g, "hollows_map", x, y, w, h);
		try {
			drawMap(g, mc, cfg, font, x, y, w, h, chests);
		} finally {
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	/** Where a coordinate lies on the map; {@code m}: the map's left or upper edge. */
	private static float at(int m, double v) {
		return m + (float) ((v - MIN) * SIZE / (MAX - MIN));
	}

	private static void drawMap(GuiGraphicsExtractor g, Minecraft mc, GlassConfig cfg, Font font, int x, int y, int w, int h, boolean chests) {
		GlassKit.pane(g, x, y, w, h, Math.max(4, cfg.cornerRadius));
		int mx = x + PAD, my = y + PAD, half = SIZE / 2, r = Theme.r(3);
		boolean deep = mc.player.getY() < 64;
		// the ground: everything of one layer is one element, the words come between the layers
		Glass.begin();
		try {
			if (Theme.plain()) Glass.rect(g, mx - 1, my - 1, mx + SIZE + 1, my + SIZE + 1, deep ? MAGMA : INK); // Classic: the edge is all there is around it
			for (int i = 0; i < 4; i++) quarter(g, mx + (i & 1) * half, my + (i >> 1) * half, half, r, i);
			Glass.line(g, mx + half, my + 0.5f, mx + half, my + SIZE - 0.5f, 1f, INK);
			Glass.line(g, mx + 0.5f, my + half, mx + SIZE - 0.5f, my + half, 1f, INK);
			float nr = NUCLEUS_R * SIZE / (float) (MAX - MIN);
			Glass.ring(g, mx + half, my + half, 0, nr + 0.8f, INK);
			Glass.ring(g, mx + half, my + half, 0, nr, 0xFF000000 | NUCLEUS);
		} finally {
			Glass.end(g);
		}
		float size = crisp(Letters.on() ? 0.78f : 1f), line = size * 9.5f;
		for (int i = 0; i < 4; i++) { // the names at the outer edge, where the middle stays free
			String[] name = NAMES[i];
			for (int k = 0; k < name.length; k++) {
				float cy = i < 2 ? my + 3 + line * (k + 0.5f) : my + SIZE - 3 - line * (name.length - k - 0.5f);
				word(g, font, name[k], mx + half * (0.5f + (i & 1)), cy, size, 0xB0000000, false);
			}
		}
		word(g, font, "Nucleus", mx + half, my + half, crisp(0.5f), 0xE8FFFFFF, false);
		List<HollowsStructures.Shown> shown = HollowsStructures.shown();
		Set<String> done = crystalsDone();
		Glass.begin();
		try {
			for (HollowsStructures.Shown s : shown) ground(g, mx, my, s, found(s, done));
			if (!Theme.plain()) {
				Glass.stroke(g, mx, my, SIZE, SIZE, r, (px, py) -> deep ? MAGMA : INK);
				if (deep) Glass.stroke(g, mx - 1, my - 1, SIZE + 2, SIZE + 2, r + 1, (px, py) -> MAGMA);
			}
			for (Waypoints.Wp wp : Waypoints.here()) {
				float px = at(mx, wp.x() + 0.5), pz = at(my, wp.z() + 0.5);
				if (px < mx || pz < my || px > mx + SIZE || pz > my + SIZE) continue;
				Theme.diamond(g, px, pz, 3.2f, INK);
				Theme.diamond(g, px, pz, 2.2f, Glass.argb(0xFF, cfg.accent));
			}
		} finally {
			Glass.end(g);
		}
		for (HollowsStructures.Shown s : shown) label(g, font, mx, my, s, found(s, done));
		arrow(g, mc, mx, my);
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
			Glass.textScaled(g, font, powderLine, x + 6, ty + 10, Letters.on() ? 0.8f : 1f, 0xFFC9D3E3);
		}
	}

	/** Whether the crystal of a structure is found. */
	private static boolean found(HollowsStructures.Shown s, Set<String> done) {
		return s.def().crystal() != null && done.contains(s.def().crystal());
	}

	/** A quarter of the map in its colour, with a round corner where the map has one. */
	private static void quarter(GuiGraphicsExtractor g, int x, int y, int s, int r, int i) {
		int c = 0xFF000000 | GROUND[i];
		if (r > 0) Glass.round(g, x, y, s, s, r, c);
		int left = (i & 1) == 0 ? r : 0, right = (i & 1) == 1 ? r : 0, top = i < 2 ? r : 0, foot = i >= 2 ? r : 0;
		Glass.rect(g, x + left, y, x + s - right, y + s, c); // all but the column of the round corner
		Glass.rect(g, x, y + top, x + s, y + s - foot, c); // and that one without the corner
	}

	/** The ground a structure covers: {left, top, width, height} on the map, inside its edge and never too small to be seen. */
	private static float[] box(int mx, int my, HollowsStructures.Area a) {
		float x0 = Math.max(mx + 1, at(mx, a.x0())), y0 = Math.max(my + 1, at(my, a.z0())), x1 = Math.min(mx + SIZE - 1, at(mx, a.x1())), y1 = Math.min(my + SIZE - 1, at(my, a.z1()));
		float w = Math.max(5, x1 - x0), h = Math.max(5, y1 - y0);
		return new float[] {Math.min(x0, mx + SIZE - 1 - w), Math.min(y0, my + SIZE - 1 - h), w, h};
	}

	private static void ground(GuiGraphicsExtractor g, int mx, int my, HollowsStructures.Shown s, boolean done) {
		float[] b = box(mx, my, s.area());
		int c = s.def().color(), rgb = done ? Glass.lerp(0xFF000000 | c, 0xFF1B2028, 0.62f) & 0xFFFFFF : c;
		int fill = Glass.argb(s.sure() ? 0xFF : 0x78, rgb), edge = s.sure() ? INK : Glass.argb(0xE0, rgb);
		if (Theme.plain()) { // square, on whole pixels
			int x0 = Math.round(b[0]), y0 = Math.round(b[1]), x1 = Math.round(b[0] + b[2]), y1 = Math.round(b[1] + b[3]);
			Glass.rect(g, x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill);
			Glass.rect(g, x0, y0, x1, y0 + 1, edge);
			Glass.rect(g, x0, y1 - 1, x1, y1, edge);
			Glass.rect(g, x0, y0 + 1, x0 + 1, y1 - 1, edge);
			Glass.rect(g, x1 - 1, y0 + 1, x1, y1 - 1, edge);
			return;
		}
		Glass.shape(g, b[0], b[1], b[2], b[3], 2f, (px, py) -> fill);
		Glass.stroke(g, b[0], b[1], b[2], b[3], 2f, (px, py) -> edge);
	}

	/** A structure's word: on its ground where it fits, else under it; with a tick under it once its crystal is found. */
	private static void label(GuiGraphicsExtractor g, Font font, int mx, int my, HollowsStructures.Shown s, boolean done) {
		float[] b = box(mx, my, s.area());
		String label = s.sure() ? s.def().label() : GUESS.computeIfAbsent(s.def().label(), l -> l + "?");
		float cx = b[0] + b[2] / 2, cy = b[1] + b[3] / 2, w = font.width(label);
		float scale = crisp(Math.min(Letters.on() ? 0.8f : 1f, (b[2] - 2.5f) / w));
		if (scale >= 0.46f && scale * w <= b[2] - 1 && b[3] >= 8) {
			word(g, font, label, cx, done ? cy - 3 : cy, scale, !s.sure() || done ? 0xFFFFFFFF : Theme.ink(s.def().color()), !s.sure());
			if (done) word(g, font, "✔", cx, cy + 3.5f, crisp(0.7f), 0xFF6BE68A, false);
			return;
		}
		scale = crisp(0.6f);
		float half = w * 0.5f * scale, under = b[1] + b[3] + 1 + 4 * scale;
		if (under > my + SIZE - 4) under = b[1] - 1 - 4 * scale;
		word(g, font, label, Math.max(mx + 2 + half, Math.min(mx + SIZE - 2 - half, cx)), under, scale, 0xFFFFFFFF, true);
	}

	/** The game's letters are only clean when one of their pixels is a whole number of the screen's: the next smaller size that is so. */
	private static float crisp(float scale) {
		if (Letters.on()) return scale;
		float hp = Glass.hp();
		return Math.max(hp, (float) Math.floor(scale / hp + 0.01f) * hp);
	}

	/** One word around (cx, cy). On the map it has a shadow only where it is asked for, in Classic too: there is a ground behind it. */
	private static void word(GuiGraphicsExtractor g, Font font, String s, float cx, float cy, float scale, int color, boolean shadow) {
		float x = cx - font.width(s) * scale / 2, y = cy - 4 * scale, hp = Glass.hp();
		if (!Letters.on()) {
			x = Math.round(x / hp) * hp;
			y = Math.round(y / hp) * hp;
		}
		boolean hud = Theme.hud;
		if (Theme.classic()) Theme.hud = false;
		g.pose().pushMatrix();
		try {
			g.pose().translate(x, y);
			g.pose().scale(scale, scale);
			g.text(font, s, 0, 0, color, shadow);
		} finally {
			g.pose().popMatrix();
			Theme.hud = hud;
		}
	}

	/** You: an arrow in the direction you look. */
	private static void arrow(GuiGraphicsExtractor g, Minecraft mc, int mx, int my) {
		float px = at(mx, mc.player.getX()), pz = at(my, mc.player.getZ());
		if (px < mx || pz < my || px > mx + SIZE || pz > my + SIZE) return;
		g.pose().pushMatrix();
		g.pose().translate(px, pz);
		g.pose().rotate((float) Math.toRadians(mc.player.getYRot() + 180));
		Glass.begin();
		try {
			kite(g, 1.3f, INK);
			kite(g, 0.86f, 0xFFFFFFFF);
		} finally {
			Glass.end(g);
			g.pose().popMatrix();
		}
	}

	/** The arrow's two wings, with soft edges. */
	private static void kite(GuiGraphicsExtractor g, float s, int c) {
		float tip = -4.6f * s, foot = 3.6f * s, wing = 3.1f * s, notch = 1.8f * s;
		Glass.quad(g, 0, tip, c, -wing, foot, c, 0, notch, c, 0, notch, c);
		Glass.quad(g, 0, tip, c, 0, notch, c, wing, foot, c, wing, foot, c);
		Glass.line(g, 0, tip, -wing, foot, 0.6f, c);
		Glass.line(g, 0, tip, wing, foot, 0.6f, c);
		Glass.line(g, -wing, foot, 0, notch, 0.6f, c);
		Glass.line(g, wing, foot, 0, notch, 0.6f, c);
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
