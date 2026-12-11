package dev.skyglass.nav;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Garden pests. The Garden is 5 x 5 plots of 96 x 96 blocks with the barn in the middle; the plot numbers are laid out in rings around it
 * (assumed layout, corrected by what the scoreboard says while you stand on a plot). The plots the tab list names as infested get a red
 * border with their number; every pest's name tag (the "ൠ" sign) gets a red box through walls. {@code /skyglass pests} guides you to the
 * nearest pest, or to the nearest infested plot while none is loaded.
 */
public final class GardenPests {
	private GardenPests() {
	}

	private static final int RED = 0xFF5A5A;
	/** Plot number of each cell, row by row from the north-west corner (0 = the barn). */
	private static final int[] LAYOUT = {21, 13, 9, 14, 22, 15, 5, 1, 6, 16, 10, 2, 0, 3, 11, 17, 7, 4, 8, 18, 23, 19, 12, 20, 24};
	private static final Map<Integer, Integer> LEARNED = new HashMap<>();
	private static final Pattern PLOT = Pattern.compile("Plot\\s*-\\s*(\\d+)");
	private static final Pattern NON_DIGITS = Pattern.compile("[^0-9]+");
	private static List<Vec3> pests = List.of();
	/** The pests' tags and bodies as last found: drawn where they are now, and not at all once gone. */
	private static List<Entity[]> pestLive = List.of();
	private static it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap bodies = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();
	/** 5.2: each live pest's colour (by the order of pestLive): the vinyl's pest purple, the contest crop's gold, any other red. */
	private static int[] pestColor = new int[0];
	private static final int VINYL = 0xC77DFF, CONTEST = 0xFFC93C;
	private static Integer bedrockY;
	private static Object bedrockLevel;
	private static List<Integer> infested = List.of();
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(GardenPests::tick);
	}

	static boolean inGarden() {
		return BoardReader.island() == Island.GARDEN;
	}

	private static int cellOf(int plot) {
		Integer l = LEARNED.get(plot);
		if (l != null) return l;
		for (int i = 0; i < LAYOUT.length; i++) if (LAYOUT[i] == plot) return i;
		return -1;
	}

	/** {minX, minZ} of a plot, or null. */
	static int[] corner(int plot) {
		int c = cellOf(plot);
		if (c < 0) return null;
		return new int[] {-240 + (c % 5) * 96, -240 + (c / 5) * 96};
	}

	private static void tick(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		if (mc.level == null || mc.player == null || !(cfg.gardenPests || cfg.pestPlots || cfg.gardenPlotBorders) || !inGarden()) {
			pests = List.of();
			infested = List.of();
			return;
		}
		if (ticks++ % 10 != 0) return;
		// learn the layout from the scoreboard: "Plot - 12" while standing in a cell
		BoardState st = BoardReader.state();
		if (st != null && st.location != null) {
			Matcher m = PLOT.matcher(st.location);
			if (m.find()) {
				int col = Math.floorDiv((int) Math.floor(mc.player.getX()) + 240, 96);
				int row = Math.floorDiv((int) Math.floor(mc.player.getZ()) + 240, 96);
				if (col >= 0 && col < 5 && row >= 0 && row < 5) LEARNED.put(Integer.parseInt(m.group(1)), row * 5 + col);
			}
		}
		infested = tabPlots();
		List<Vec3> out = new ArrayList<>();
		it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap glowing = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();
		List<Entity[]> live = new ArrayList<>();
		it.unimi.dsi.fastutil.ints.IntArrayList colors = new it.unimi.dsi.fastutil.ints.IntArrayList();
		dev.skyglass.garden.Pest vinyl = dev.skyglass.garden.GardenAlerts.vinyl();
		dev.skyglass.garden.Crop contest = dev.skyglass.garden.GardenAlerts.contest();
		for (Entity e : mc.level.entitiesForRendering()) {
			String tag = e.hasCustomName() ? dev.skyglass.world.NameCache.plain(e) : "";
			if (tag.contains("ൠ")) {
				out.add(e.position());
				dev.skyglass.garden.Pest kind = dev.skyglass.garden.Pest.of(tag);
				int c = kind != null && kind == vinyl ? VINYL : kind != null && contest != null && kind.crop() == contest ? CONTEST : RED;
				Entity body = dev.skyglass.combat.MobEsp.under(mc, e);
				if (body != null) glowing.put(body.getId(), c);
				live.add(new Entity[] {e, body});
				colors.add(c);
			}
		}
		pests = out;
		pestLive = live;
		pestColor = colors.toIntArray();
		bodies = glowing;
		// the floor of the Garden: the bedrock under you (looked for once per world)
		if (mc.level != bedrockLevel) {
			bedrockLevel = mc.level;
			bedrockY = null;
		}
		if (bedrockY == null) {
			net.minecraft.core.BlockPos.MutableBlockPos p = new net.minecraft.core.BlockPos.MutableBlockPos(mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ());
			for (int y = mc.player.getBlockY(); y >= mc.level.getMinY(); y--) {
				p.setY(y);
				if (mc.level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.BEDROCK)) {
					bedrockY = y;
					break;
				}
			}
			if (bedrockY == null) bedrockY = mc.level.getMinY();
		}
	}

	/** The infested plots as the tab list's "Pests" widget names them ("Plots: 4, 12"), in its order. */
	private static List<Integer> tabPlots() {
		List<Integer> plots = new ArrayList<>();
		TabInfo tab = BoardReader.tab();
		if (tab != null) {
			String p = tab.pairs("pests").get("Plots");
			if (p != null) for (String s : NON_DIGITS.split(p)) if (!s.isEmpty() && s.length() < 4) plots.add(Integer.parseInt(s));
		}
		return plots;
	}

	private static long plotKeyAt;

	/**
	 * The pest plot key (1.58, Settings > Farming): one press sends one {@code /plottp} to an infested plot - the first the tab list
	 * names that is not the plot you stand in. Nothing else is done: no walking, no aiming. Answers with a short line.
	 */
	public static void plotKey() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		if (!inGarden()) {
			dev.skyglass.gui.LuckShow.say("Pest plot: only in the Garden", 0xFFC94A);
			return;
		}
		long now = System.currentTimeMillis();
		if (now - plotKeyAt < 1000) return; // one command a second at most
		List<Integer> plots = tabPlots(); // read now: it also works with the pest ESP switched off
		int here = -1;
		BoardState st = BoardReader.state();
		if (st != null && st.location != null) {
			Matcher m = PLOT.matcher(st.location);
			if (m.find()) here = Integer.parseInt(m.group(1));
		}
		if (plots.isEmpty()) {
			dev.skyglass.gui.LuckShow.say("No infested plot", 0x6BE68A);
			return;
		}
		int go = -1;
		for (int p : plots) {
			if (p != here) {
				go = p;
				break;
			}
		}
		if (go < 0) {
			dev.skyglass.gui.LuckShow.say("The pests are on this plot", RED);
			return;
		}
		plotKeyAt = now;
		mc.player.connection.sendCommand("plottp " + go);
		dev.skyglass.gui.LuckShow.say("Plot " + go, RED);
	}

	/** Pests glow through walls in red. */
	public static int glowColor(Entity e) {
		return bodies.isEmpty() || !GlassConfig.get().gardenPests ? -1 : bodies.getOrDefault(e.getId(), -1);
	}

	/**
	 * The plots, outlined as boxes from the bedrock up to the build limit (10 blocks over the ground, Settings > Farming): the plot you stand in
	 * as a glass box in the accent colour, the others as thin lines in the world.
	 */
	private static void plotBorders(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.gardenPlotBorders) return;
		double y0 = bedrockY == null ? mc.level.getMinY() : bedrockY, y1 = buildTop(mc) + 1;
		int pc = Math.floorDiv((int) Math.floor(mc.player.getX()) + 240, 96), pr = Math.floorDiv((int) Math.floor(mc.player.getZ()) + 240, 96);
		int accent = cfg.accent & 0xFFFFFF;
		for (int cell = 0; cell < 25; cell++) {
			if (cell == 12) continue; // the barn
			int x0 = -240 + (cell % 5) * 96, z0 = -240 + (cell / 5) * 96, x1 = x0 + 96, z1 = z0 + 96;
			boolean mine = cell % 5 == pc && cell / 5 == pr;
			boolean pest = infested.contains(LAYOUT[cell]) || infested.contains(plotAt(cell));
			int c = pest ? RED : mine ? accent : 0xFFFFFF;
			int line = (mine ? 0xF0 : pest ? 0xD0 : 0x90) << 24 | c;
			float wdt = mine ? 3.5f : 2f;
			Vec3[] bottom = {new Vec3(x0, y0, z0), new Vec3(x1, y0, z0), new Vec3(x1, y0, z1), new Vec3(x0, y0, z1)};
			for (int i = 0; i < 4; i++) {
				Vec3 a = bottom[i], b = bottom[(i + 1) % 4];
				Vec3 at = new Vec3(a.x, y1, a.z), bt = new Vec3(b.x, y1, b.z);
				var l1 = Gizmos.line(a, b, line, wdt);
				var l2 = Gizmos.line(at, bt, line, wdt);
				var l3 = Gizmos.line(a, at, line, wdt);
				if (mine) {
					l1.setAlwaysOnTop();
					l2.setAlwaysOnTop();
					l3.setAlwaysOnTop();
					// the walls as glass, with a line every 16 blocks so they read as walls
					Gizmos.rect(a, b, bt, at, GizmoStyle.fill(0x26000000 | c));
					Gizmos.rect(b, a, at, bt, GizmoStyle.fill(0x26000000 | c)); // both sides: a face is drawn from its front only
					for (int k = 16; k < 96; k += 16) {
						double f = k / 96.0;
						Vec3 m0 = new Vec3(a.x + (b.x - a.x) * f, y0, a.z + (b.z - a.z) * f);
						Gizmos.line(m0, new Vec3(m0.x, y1, m0.z), 0xA0000000 | c, 2f);
					}
				}
			}
		}
	}

	private static int autoTop = -1;
	private static long autoAt;

	/**
	 * The highest block you can build: set by hand in the settings, or (0 = automatic) the ground of the plot you stand in plus ten - the
	 * ground being the height most columns of the plot have (crops do not count, they block nothing).
	 */
	public static int buildTop(Minecraft mc) {
		int set = GlassConfig.get().gardenBuildTop;
		if (set > 0) return set;
		long now = System.currentTimeMillis();
		if (autoTop < 0 || now - autoAt > 5000) {
			autoAt = now;
			int pc = Math.floorDiv((int) Math.floor(mc.player.getX()) + 240, 96), pr = Math.floorDiv((int) Math.floor(mc.player.getZ()) + 240, 96);
			int x0 = -240 + Math.max(0, Math.min(4, pc)) * 96, z0 = -240 + Math.max(0, Math.min(4, pr)) * 96;
			Map<Integer, Integer> votes = new HashMap<>();
			for (int i = 0; i < 9; i++) {
				for (int j = 0; j < 9; j++) {
					int x = x0 + 6 + i * 10, z = z0 + 6 + j * 10;
					if (!mc.level.isLoaded(new net.minecraft.core.BlockPos(x, 70, z))) continue;
					int y = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
					if (y > mc.level.getMinY()) votes.merge(y, 1, Integer::sum);
				}
			}
			int best = -1, n = 0;
			for (Map.Entry<Integer, Integer> e : votes.entrySet()) {
				if (e.getValue() > n) {
					n = e.getValue();
					best = e.getKey();
				}
			}
			if (best > 0) autoTop = best + 10;
			else if (autoTop < 0) autoTop = 76;
		}
		return autoTop;
	}

	/** The plot number of a cell (learned from the scoreboard where known). */
	private static int plotAt(int cell) {
		for (Map.Entry<Integer, Integer> e : LEARNED.entrySet()) if (e.getValue() == cell) return e.getKey();
		return LAYOUT[cell];
	}

	/** The plots' borders, and the infested ones with their number (as the tab list names them): no ESP, always drawn when chosen. */
	public static void plots() {
		if (!inGarden()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		plotBorders(mc);
		if (!GlassConfig.get().pestPlots) return;
		for (int plot : infested) {
			int[] c = corner(plot);
			if (c == null) continue;
			// on the ground of the plot when it is loaded, else at your feet
			int cx = c[0] + 48, cz = c[1] + 48;
			double y = mc.level.isLoaded(new net.minecraft.core.BlockPos(cx, 70, cz))
					? mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz) + 0.05
					: Math.floor(mc.player.getY()) + 0.05;
			Vec3 a = new Vec3(c[0], y, c[1]), b = new Vec3(c[0] + 96, y, c[1]), d = new Vec3(c[0] + 96, y, c[1] + 96), e = new Vec3(c[0], y, c[1] + 96);
			int col = 0xF0000000 | RED;
			Gizmos.line(a, b, col, 3f).setAlwaysOnTop();
			Gizmos.line(b, d, col, 3f).setAlwaysOnTop();
			Gizmos.line(d, e, col, 3f).setAlwaysOnTop();
			Gizmos.line(e, a, col, 3f).setAlwaysOnTop();
			for (Vec3 corner : new Vec3[] {a, b, d, e}) Gizmos.line(corner, corner.add(0, 12, 0), 0x90000000 | RED, 2f).setAlwaysOnTop();
			Gizmos.billboardText("Plot " + plot + " ൠ", new Vec3(c[0] + 48, y + 6, c[1] + 48), TextGizmo.Style.forColorAndCentered(0xFF000000 | RED).withScale(1.2f)).setAlwaysOnTop();
		}
	}

	/** The pests themselves, through walls. */
	public static void emit() {
		if (!inGarden() || !GlassConfig.get().gardenPests || Minecraft.getInstance().player == null) return;
		float pulse = dev.skyglass.gui.Fx.full() ? 0.6f + 0.4f * (float) Math.sin(System.currentTimeMillis() / 250.0) : 0.85f;
		List<Entity[]> liveNow = pestLive;
		int[] colorNow = pestColor;
		for (int i = 0; i < liveNow.size(); i++) {
			Entity[] pe = liveNow.get(i);
			if (pe[0].isRemoved() || pe[1] != null && dev.skyglass.world.EspLive.gone(pe[1])) continue; // killed: gone this frame
			int pc = i < colorNow.length ? colorNow[i] : RED;
			Vec3 p = pe[0].position();
			AABB box = new AABB(p.x - 0.45, p.y - 1.1, p.z - 0.45, p.x + 0.45, p.y + 0.2, p.z + 0.45);
			if (dev.skyglass.config.GlassConfig.get().espBoxes) Gizmos.cuboid(box, GizmoStyle.strokeAndFill(0xF0000000 | dev.skyglass.mining.Colors.border(pc), 2.6f, 0x45000000 | pc)).setAlwaysOnTop();
			// a beam over each pest, seen across the plot
			Gizmos.line(new Vec3(p.x, p.y + 0.3, p.z), new Vec3(p.x, p.y + 25, p.z), ((int) (0xC0 * pulse) << 24) | pc, 3f).setAlwaysOnTop();
		}
	}

	/** /skyglass pests */
	public static String guide() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return "";
		if (!inGarden()) return "Pest guide: only in the Garden.";
		Vec3 me = mc.player.position();
		Vec3 best = null;
		for (Vec3 p : pests) if (best == null || p.distanceToSqr(me) < best.distanceToSqr(me)) best = p;
		if (best != null) {
			Navigator.go(new Navigator.Target("Pest", best.add(0, -1, 0), RED, 2.0, false));
			return "Guiding to the nearest pest.";
		}
		for (int plot : infested) {
			int[] c = corner(plot);
			if (c == null) continue;
			Vec3 v = new Vec3(c[0] + 48, me.y, c[1] + 48);
			if (best == null || v.distanceToSqr(me) < best.distanceToSqr(me)) best = v;
		}
		if (best != null) {
			Navigator.go(new Navigator.Target("Infested plot", best, RED, 30, false));
			return "Guiding to the nearest infested plot.";
		}
		return "No pests known right now.";
	}
}
