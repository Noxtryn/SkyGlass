package dev.skyglass.mining;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The Fossil Excavator, solved (1.55.5): in the excavator's 9 x 6 grid of dirt, the tile most likely to hide a piece of the fossil is
 * marked green (the next best ones lighter, with their chance) - you click yourself, one tile per click as always.
 * <p>
 * The six fossils the excavator gives (Claw and Helix only come from the Crystal Nucleus since May 2026) have fixed shapes - facts of the
 * game, read off the community's shape chart: Tusk 8 tiles, Webbed 10, Clubbed 11, Spine 12, Footprint 13, Ugly 16. A fossil can lie
 * turned anywhere in the grid (the Tusk mirrored as well). Every placement that fits what was dug up so far counts - all six kinds equally
 * likely, each of their placements equally likely - and the dirt tile most of them cover is the best next click. Once a piece is found,
 * "Fossil Excavation Progress: N%" says how many tiles the fossil has, so its kind is known. Should nothing fit (a turn SkyGlass does not
 * know about), mirrored shapes of all six are tried as well.
 */
public final class FossilSolver {
	private FossilSolver() {
	}

	static final int COLS = 9, ROWS = 6;

	/** One fossil: its name and its shape as Hypixel draws it ('#' = a piece). */
	record Fossil(String name, String[] shape, boolean mirrors) {
		int size() {
			int n = 0;
			for (String r : shape) for (char ch : r.toCharArray()) if (ch == '#') n++;
			return n;
		}
	}

	static final List<Fossil> FOSSILS = List.of(
			new Fossil("Tusk", new String[] {"..#..", ".#.#.", "#....", ".#...", "..###"}, true),
			new Fossil("Webbed", new String[] {"...#...", "#..#..#", ".#.#.#.", "..###.."}, false),
			new Fossil("Clubbed", new String[] {".####...", "#....#..", ".#....##", "......##"}, false),
			new Fossil("Spine", new String[] {"#..", "##.", "###", "###", "##.", "#.."}, false),
			new Fossil("Footprint", new String[] {"#.#.#", "#.#.#", ".###.", ".###.", "..#.."}, false),
			new Fossil("Ugly", new String[] {".#..", "###.", "####", "####", "###.", ".#.."}, false));

	/** One way a fossil can lie: which kind, and the grid tiles (row * 9 + column) it covers. */
	record Placement(int kind, int[] cells, double weight) {
	}

	/** Every placement on an empty grid: as the game turns them, and (the fallback) with every fossil mirrored as well. */
	private static List<Placement> strict, loose;

	private static void build() {
		if (strict != null) return;
		strict = placements(false);
		loose = placements(true);
	}

	private static List<Placement> placements(boolean mirrorAll) {
		List<Placement> out = new ArrayList<>();
		for (int k = 0; k < FOSSILS.size(); k++) {
			Fossil f = FOSSILS.get(k);
			List<int[][]> shapes = orientations(f, mirrorAll || f.mirrors());
			List<int[]> spots = new ArrayList<>();
			for (int[][] s : shapes) {
				int h = 0, w = 0;
				for (int[] c : s) {
					h = Math.max(h, c[0] + 1);
					w = Math.max(w, c[1] + 1);
				}
				for (int r0 = 0; r0 + h <= ROWS; r0++) {
					for (int c0 = 0; c0 + w <= COLS; c0++) {
						int[] cells = new int[s.length];
						for (int i = 0; i < s.length; i++) cells[i] = (r0 + s[i][0]) * COLS + c0 + s[i][1];
						spots.add(cells);
					}
				}
			}
			// every kind equally likely, and every placement of a kind equally likely
			double w = spots.isEmpty() ? 0 : 1.0 / (FOSSILS.size() * spots.size());
			for (int[] cells : spots) out.add(new Placement(k, cells, w));
		}
		return out;
	}

	/** The fossil turned by 0, 90, 180, 270 degrees (and mirrored), each only once (as {row, column} pairs from the top left). */
	private static List<int[][]> orientations(Fossil f, boolean mirror) {
		List<int[]> base = new ArrayList<>();
		for (int r = 0; r < f.shape().length; r++)
			for (int c = 0; c < f.shape()[r].length(); c++) if (f.shape()[r].charAt(c) == '#') base.add(new int[] {r, c});
		List<int[][]> out = new ArrayList<>();
		Set<String> seen = new HashSet<>();
		for (int m = 0; m < (mirror ? 2 : 1); m++) {
			for (int rot = 0; rot < 4; rot++) {
				int[][] cells = new int[base.size()][];
				for (int i = 0; i < base.size(); i++) {
					int r = base.get(i)[0], c = m == 1 ? -base.get(i)[1] : base.get(i)[1];
					for (int t = 0; t < rot; t++) { // a quarter turn: (r, c) -> (c, -r)
						int nr = c, nc = -r;
						r = nr;
						c = nc;
					}
					cells[i] = new int[] {r, c};
				}
				int minR = Integer.MAX_VALUE, minC = Integer.MAX_VALUE;
				for (int[] x : cells) {
					minR = Math.min(minR, x[0]);
					minC = Math.min(minC, x[1]);
				}
				for (int[] x : cells) {
					x[0] -= minR;
					x[1] -= minC;
				}
				java.util.Arrays.sort(cells, (a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]));
				StringBuilder key = new StringBuilder();
				for (int[] x : cells) key.append(x[0]).append(',').append(x[1]).append(';');
				if (seen.add(key.toString())) out.add(cells);
			}
		}
		return out;
	}

	// ------------------------------------------------------------------------------------------------ reading the menu

	private enum Tile { DIRT, FOSSIL, OTHER }

	private static final Pattern PROGRESS = Pattern.compile("Fossil Excavation Progress: ?([\\d.]+)%");

	/** The grid as last read (null: not the excavator), the chance of each tile and the best one; worked out when the grid changed. */
	private static Tile[] grid;
	private static int gridHash;
	private static final double[] CHANCE = new double[COLS * ROWS];
	private static int best = -1;
	private static double bestChance;
	private static String status = "";
	private static final double[] KIND = new double[6];
	private static boolean anyKind;
	private static Widget card;

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof ContainerScreen cs) || !screen.getTitle().getString().toLowerCase(Locale.ROOT).contains("fossil excavator")) return;
			grid = null;
			gridHash = 0;
			lastState = Integer.MIN_VALUE;
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (!GlassConfig.get().fossilSolver) return;
				read(cs);
				if (card == null || grid == null) return;
				int[] box = ((dev.skyglass.gui.GlassContainers.Access) s).skyglass$box();
				int x = box[0] + box[2] + 8; // right of the menu
				if (x + 170 > s.width - 4) x = box[0] - 8 - 170;
				if (x >= 4) card.draw(g, mc.font, x, box[1]);
			});
			ScreenEvents.remove(screen).register(s -> {
				grid = null;
				card = null;
			});
		});
	}

	/** The menu's state when it was read last: only a changed menu is read again (not every frame). */
	private static int lastState = Integer.MIN_VALUE;
	private static long lastReadAt;

	/** Reads the grid; when it changed, everything is worked out again (a few hundred placements, only then). */
	private static void read(ContainerScreen cs) {
		int state = cs.getMenu().getStateId();
		long now = System.currentTimeMillis();
		if (state == lastState && now - lastReadAt < 500) return; // and twice a second anyway, in case a change came without a new state
		lastState = state;
		lastReadAt = now;
		List<Slot> slots = cs.getMenu().slots;
		if (cs.getMenu().getRowCount() < ROWS) {
			grid = null;
			return;
		}
		Tile[] t = new Tile[COLS * ROWS];
		double progress = -1;
		int dirt = 0;
		int hash = 1;
		for (int i = 0; i < COLS * ROWS; i++) {
			ItemStack st = slots.get(i).getItem();
			Tile tile = kind(st);
			t[i] = tile;
			if (tile == Tile.DIRT) dirt++;
			hash = hash * 31 + tile.ordinal();
			if (!st.isEmpty()) {
				for (String l : ItemUtil.lore(st)) {
					Matcher m = PROGRESS.matcher(l);
					if (m.find()) {
						try {
							progress = Math.max(progress, Double.parseDouble(m.group(1)));
						} catch (NumberFormatException ignored) {
							// not a number after all
						}
					}
				}
			}
		}
		if (dirt == 0 && progress < 0) { // not the grid (the screen before you start, or all dug up without a fossil)
			grid = null;
			card = null;
			return;
		}
		hash = hash * 31 + (int) Math.round(progress * 10);
		if (grid != null && hash == gridHash) return;
		grid = t;
		gridHash = hash;
		solve(t, progress);
	}

	private static Tile kind(ItemStack st) {
		if (st.isEmpty()) return Tile.OTHER;
		String id = BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
		String name = st.getHoverName().getString().replaceAll("§.", "").strip();
		// the dirt: a brown pane with a name (a filler pane has none), or anything called Dirt
		if (id.equals("brown_stained_glass_pane") && !name.isBlank() || name.equalsIgnoreCase("Dirt")) return Tile.DIRT;
		String low = name.toLowerCase(Locale.ROOT);
		if (low.equals("fossil") || low.startsWith("fossil ") && !low.contains("essence") && !low.contains("fish") && !low.contains("dye")) return Tile.FOSSIL;
		for (String l : ItemUtil.lore(st)) if (l.contains("Fossil Excavation Progress") && !id.equals("brown_stained_glass_pane")) return Tile.FOSSIL;
		return Tile.OTHER;
	}

	// ------------------------------------------------------------------------------------------------ solving

	private static void solve(Tile[] t, double progress) {
		build();
		java.util.Arrays.fill(CHANCE, 0);
		java.util.Arrays.fill(KIND, 0);
		best = -1;
		bestChance = 0;
		int found = 0;
		for (Tile x : t) if (x == Tile.FOSSIL) found++;
		// how big the fossil is: "Progress: 25%" with 3 pieces found -> 12 tiles
		int size = progress > 0 && found > 0 ? (int) Math.round(found * 100.0 / progress) : -1;
		int kindBySize = -1;
		for (int k = 0; k < FOSSILS.size(); k++) if (FOSSILS.get(k).size() == size) kindBySize = k;
		if (size > 0 && found >= size) {
			status = "Fossil complete - " + (kindBySize >= 0 ? FOSSILS.get(kindBySize).name() : "all pieces found");
			finish(kindBySize, found, 0);
			return;
		}
		int fits = 0;
		double total = 0;
		for (int pass = 0; pass < 2 && fits == 0; pass++) {
			for (Placement p : pass == 0 ? strict : loose) {
				if (kindBySize >= 0 && p.kind() != kindBySize) continue;
				if (!fits(p, t, found)) continue;
				fits++;
				total += p.weight();
				KIND[p.kind()] += p.weight();
				for (int c : p.cells()) if (t[c] == Tile.DIRT) CHANCE[c] += p.weight();
			}
			if (found == 0) break; // no piece yet: the mirrored shapes would only blur the picture
		}
		if (fits == 0) {
			status = found > 0 ? "No known fossil shape fits - dig on by hand" : "No fossil can be here any more - only treasure left";
			finish(kindBySize, found, 0);
			return;
		}
		for (int i = 0; i < CHANCE.length; i++) {
			CHANCE[i] /= total;
			if (t[i] == Tile.DIRT && CHANCE[i] > bestChance) {
				bestChance = CHANCE[i];
				best = i;
			}
		}
		for (int k = 0; k < KIND.length; k++) KIND[k] /= total;
		status = found == 0 ? "No piece yet - if there is a fossil (1 in 10)" : found + " piece" + (found == 1 ? "" : "s") + " found";
		finish(kindBySize, found, fits);
	}

	/** All found pieces lie in the placement, no tile dug up without a piece does. */
	private static boolean fits(Placement p, Tile[] t, int found) {
		int inside = 0;
		for (int c : p.cells()) {
			if (t[c] == Tile.OTHER) return false;
			if (t[c] == Tile.FOSSIL) inside++;
		}
		return inside == found;
	}

	private static void finish(int kindBySize, int found, int fits) {
		anyKind = false;
		Widget w = Widget.of("fossilsolver", Symbols.PICKAXE, 0x9FE7FF, "Fossil solver", 170);
		if (best >= 0) w.hero(Math.round(bestChance * 100) + "%", "best tile");
		w.caption(status);
		for (int k = 0; k < FOSSILS.size(); k++) {
			if (KIND[k] <= 0) continue;
			anyKind = true;
			Fossil f = FOSSILS.get(k);
			w.bar(null, f.name(), Ui.LABEL, Math.round(KIND[k] * 100) + "%", f.size() + " tiles", (float) KIND[k], 0x9FE7FF);
		}
		if (fits > 0) w.foot(fits + (fits == 1 ? " way fits" : " ways fit") + " - the green tile is the best click");
		w.foot("You click; SkyGlass only marks");
		w.layout(Minecraft.getInstance().font);
		card = w;
	}

	// ------------------------------------------------------------------------------------------------ marks on the tiles

	/** Over a slot of the excavator: the best tile green, the next best ones lighter with their chance. */
	public static void paint(GuiGraphicsExtractor g, Slot slot) {
		if (grid == null || !GlassConfig.get().fossilSolver || slot.container instanceof net.minecraft.world.entity.player.Inventory) return;
		int i = slot.index;
		if (i < 0 || i >= grid.length || grid[i] != Tile.DIRT) return;
		double p = CHANCE[i];
		if (p <= 0.0001) return;
		boolean top = i == best || p >= bestChance - 1e-9;
		int c = top ? 0x6BE68A : 0x9FE7FF;
		int a = top ? 0x70 : (int) (0x18 + 0x48 * Math.min(1, p / Math.max(1e-9, bestChance)));
		g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, (a << 24) | c);
		if (top) { // a frame around the best tile
			int fc = 0xFF000000 | c;
			g.fill(slot.x - 1, slot.y - 1, slot.x + 17, slot.y, fc);
			g.fill(slot.x - 1, slot.y + 16, slot.x + 17, slot.y + 17, fc);
			g.fill(slot.x - 1, slot.y, slot.x, slot.y + 16, fc);
			g.fill(slot.x + 16, slot.y, slot.x + 17, slot.y + 16, fc);
		}
		if (p >= 0.05) {
			String s = p >= 0.995 ? "100" : String.valueOf(Math.round(p * 100));
			Minecraft mc = Minecraft.getInstance();
			g.text(mc.font, s, slot.x + 17 - mc.font.width(s), slot.y + 9, 0xFFFFFFFF, true);
		}
	}
}
