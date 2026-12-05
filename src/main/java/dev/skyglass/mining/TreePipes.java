package dev.skyglass.mining;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.data.ItemUtil;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Heart of the Mountain and the Heart of the Forest as pipes (5.0, asked for): every perk of the tree is a dark glass tile with
 * a pipe piece on it, joined to the perks next to it. A perk that is not unlocked is a grey, empty pipe; an unlocked one carries a
 * liquid - pink in the mountain, orange in the forest - and a maxed one another - blue in the mountain, green in the forest. The
 * liquid moves (not with Effects off). The game's coal / emerald / diamond only said the same three things, so nothing is lost; the
 * level number and the tooltip stay.
 * <p>The menu shows five tiers at a time. Rows seen while scrolling are remembered by their tier (the pane in the left column says
 * "Tier 6"), so a pipe that goes on above or below the window ends open at the edge - only where that row was really seen.
 * <p>What a perk is, is read from the menu once per change (the item, else its lore), never per frame. A tile is one GUI element.
 */
public final class TreePipes {
	private TreePipes() {
	}

	private static final byte NONE = 0, LOCKED = 1, OPEN = 2, MAXED = 3;
	private static final byte PERK = 0, ABILITY = 1, CORE = 2;
	private static final int TILE = 0xFF15161B, SHELL = 0xFF3A3E4B, SHELL_HI = 0xFF596074, EMPTY = 0xFF0B0C10;
	private static final int MOUNTAIN_OPEN = 0xFF5CC8, MOUNTAIN_MAX = 0x3FA2FF, FOREST_OPEN = 0xFF9330, FOREST_MAX = 0x45DC7A;

	private static int lastScreen, lastState = Integer.MIN_VALUE, rows;
	private static boolean tree, forest;
	private static final byte[] state = new byte[54], kind = new byte[54];
	private static final boolean[] off = new boolean[54];
	private static final byte[] NEXT = new byte[4];
	/** The tier of each visible row (0: unknown), and every row seen so far by tree and tier: its seven cells' states. */
	private static final int[] tier = new int[6];
	private static final byte[][][] seen = new byte[2][64][];
	private static final java.util.regex.Pattern TIER = java.util.regex.Pattern.compile("^Tier (\\d{1,2})$");

	/** Paints the pipe tile of this slot over its item, when the open menu is one of the two trees. After the item, before its number. */
	public static void paint(GuiGraphicsExtractor g, Screen screen, Slot slot) {
		if (!GlassConfig.get().treePipes || !(screen instanceof ContainerScreen cs)) return;
		try {
			if (!sync(cs)) return;
			int i = slot.index;
			if (i < 0 || i >= rows * 9 || state[i] == NONE || slot.container == Minecraft.getInstance().player.getInventory()) return;
			tile(g, i, slot.x - 1, slot.y - 1);
		} catch (RuntimeException e) {
			Glass.abort();
			dev.skyglass.debug.DebugLog.error("mining.TreePipes", e);
		}
	}

	private static boolean sync(ContainerScreen cs) {
		int id = System.identityHashCode(cs);
		if (id != lastScreen) {
			lastScreen = id;
			lastState = Integer.MIN_VALUE;
			String t = cs.getTitle().getString().strip().toLowerCase(Locale.ROOT);
			forest = t.equals("heart of the forest");
			tree = forest || t.equals("heart of the mountain");
		}
		if (!tree) return false;
		int st = cs.getMenu().getStateId();
		if (st != lastState) {
			lastState = st;
			read(cs);
		}
		return true;
	}

	/** The tree's cells: every row but the last (the menu's buttons), the seven columns between the tier column and the scroll column. */
	private static void read(ContainerScreen cs) {
		java.util.Arrays.fill(state, NONE);
		rows = Math.min(6, cs.getMenu().getRowCount());
		var slots = cs.getMenu().slots;
		for (int r = 0; r < rows - 1; r++) {
			tier[r] = 0;
			for (int c = 1; c <= 7; c++) {
				int i = r * 9 + c;
				if (i >= slots.size() || !slots.get(i).hasItem()) continue;
				classify(i, slots.get(i).getItem());
			}
			if (r * 9 < slots.size() && slots.get(r * 9).hasItem()) {
				var m = TIER.matcher(dev.skyglass.util.Rx.noCodes(ItemUtil.name(slots.get(r * 9).getItem())).strip());
				if (m.matches()) tier[r] = Integer.parseInt(m.group(1));
			}
			if (tier[r] > 0) seen[forest ? 1 : 0][tier[r]] = java.util.Arrays.copyOfRange(state, r * 9, r * 9 + 9);
		}
	}

	/** What {@link #read} found of a perk beside its state. */
	static final int OFF = 8, IS_ABILITY = 16;

	/**
	 * A perk's state from the game's item and its lore lines: 0 none (a filler or a button), 1 not unlocked, 2 unlocked, 3 maxed -
	 * with {@link #OFF} added when it is switched off and {@link #IS_ABILITY} when its lore calls it an ability. {@code gem}: what
	 * the item is - 1 coal, 2 emerald, 3 diamond (or their blocks), 0 anything else, which is then judged by its lore alone.
	 */
	static int perk(int gem, Iterable<String> lore) {
		boolean unlocked = false, cost = false, upgrade = false, level = false, levelOf = false, disabled = false, ability = false;
		for (String raw : lore) {
			String l = raw.strip();
			if (l.equals("ENABLED") || l.equals("SELECTED") || l.equals("UNLOCKED") || l.startsWith("Click to select") || l.startsWith("Left-click to upgrade")) unlocked = true;
			else if (l.equals("DISABLED")) unlocked = disabled = true;
			else if (l.equals("Cost") || l.startsWith("Requires ")) cost = true;
			else if (l.contains("[ UPGRADE ]")) upgrade = true;
			else if (l.contains("Ability:")) ability = true;
			if (!level && l.startsWith("Level ")) {
				level = true;
				levelOf = l.indexOf('/') > 0;
			}
		}
		int st;
		if (gem == 1) st = LOCKED;
		else if (gem == 2) st = OPEN;
		else if (gem == 3) st = MAXED;
		else if (unlocked) st = upgrade || levelOf ? OPEN : MAXED; // another item: what its lore says
		else if (cost) st = LOCKED;
		else return NONE; // a filler pane or a button
		return st | (disabled ? OFF : 0) | (ability ? IS_ABILITY : 0);
	}

	private static void classify(int i, ItemStack s) {
		boolean block = s.is(Items.COAL_BLOCK) || s.is(Items.EMERALD_BLOCK) || s.is(Items.DIAMOND_BLOCK);
		int gem = s.is(Items.COAL) || s.is(Items.COAL_BLOCK) ? 1 : s.is(Items.EMERALD) || s.is(Items.EMERALD_BLOCK) ? 2 : s.is(Items.DIAMOND) || s.is(Items.DIAMOND_BLOCK) ? 3 : 0;
		int found = perk(gem, ItemUtil.lore(s));
		if ((found & 7) == NONE) return;
		String name = dev.skyglass.util.Rx.noCodes(ItemUtil.name(s)).strip();
		state[i] = (byte) (found & 7);
		off[i] = (found & OFF) != 0;
		kind[i] = name.startsWith("Core of the") || s.is(Items.REDSTONE_BLOCK) ? CORE : (found & IS_ABILITY) != 0 || block ? ABILITY : PERK;
	}

	private static byte at(int row, int col) {
		if (col < 1 || col > 7) return NONE;
		if (row >= 0 && row < rows - 1) return state[row * 9 + col];
		// one row beyond the window: what was seen of that tier (tiers count down from the top row)
		int t = row < 0 ? tier[0] > 0 ? tier[0] + 1 : 0 : rows >= 2 && tier[rows - 2] > 1 ? tier[rows - 2] - 1 : 0;
		if (row < -1 || row > rows - 1 || t <= 0 || t >= 64) return NONE;
		byte[] beyond = seen[forest ? 1 : 0][t];
		return beyond == null ? NONE : beyond[col];
	}

	private static int liquid(int i) {
		int rgb = state[i] == MAXED ? forest ? FOREST_MAX : MOUNTAIN_MAX : forest ? FOREST_OPEN : MOUNTAIN_OPEN;
		return off[i] ? Glass.lerp(0xFF000000 | rgb, EMPTY, .55f) : 0xFF000000 | rgb; // a switched-off perk: the liquid stands dark
	}

	/** The liquid's colour at a spot: a soft wave that runs up the tree, the same across tiles so the pipes read as one. */
	private static int wave(int base, float px, float py, float t) {
		float w = .5f + .5f * (float) Math.sin(py * .55f + px * .22f + t * 3.2f);
		return Glass.lerp(base, Glass.lerp(base, 0xFFFFFFFF, .5f), w * .55f);
	}

	private static void fill(GuiGraphicsExtractor g, float x, float y, float w, float h, int base, float t) {
		Glass.quad(g, x, y, wave(base, x, y, t), x + w, y, wave(base, x + w, y, t), x + w, y + h, wave(base, x + w, y + h, t), x, y + h, wave(base, x, y + h, t));
	}

	private static void tile(GuiGraphicsExtractor g, int i, int x, int y) {
		int row = i / 9, col = i % 9;
		byte me = state[i];
		byte[] next = NEXT; // up, right, down, left - one array for all tiles (only ever drawn on the game's own thread)
		next[0] = at(row - 1, col);
		next[1] = at(row, col + 1);
		next[2] = at(row + 1, col);
		next[3] = at(row, col - 1);
		boolean wet = me != LOCKED;
		int juice = wet ? liquid(i) : 0;
		for (int d = 0; d < 4; d++) {
			LINK[d] = next[d] != NONE;
			ARM[d] = wet && next[d] != LOCKED ? juice : 0; // the channel carries liquid only between two unlocked perks
		}
		pipe(g, x, y, LINK, ARM, juice, kind[i]);
	}

	private static final boolean[] LINK = new boolean[4];
	private static final int[] ARM = new int[4];

	/**
	 * One pipe tile (5.2: also for the progress menus, {@link dev.skyglass.inventory.ProgressPipes}). {@code link}: a neighbour up, right,
	 * down, left (the tile is square toward it and an arm leads there); {@code arm}: each arm's liquid, 0 for an empty channel;
	 * {@code node}: the chamber's liquid, 0 for empty; {@code nodeKind}: 0 a perk, 1 an ability (larger), 2 the core (a circle).
	 */
	public static void pipe(GuiGraphicsExtractor g, int x, int y, boolean[] link, int[] arm, int node, int nodeKind) {
		float t = Fx.none() ? 0f : (System.nanoTime() / 1_000_000 % 1_000_000) / 1000f;
		boolean wet = node != 0;
		Glass.begin();
		try {
			// the tile: round where it stands free, square toward a neighbour so joined perks are one dark plate
			Glass.shape(g, x, y, 18, 18, 5, (px, py) -> TILE);
			if (link[0]) Glass.rect(g, x, y, x + 18, y + 9, TILE);
			if (link[1]) Glass.rect(g, x + 9, y, x + 18, y + 18, TILE);
			if (link[2]) Glass.rect(g, x, y + 9, x + 18, y + 18, TILE);
			if (link[3]) Glass.rect(g, x, y, x + 9, y + 18, TILE);
			// the arms: a shell 8 wide with a channel 4 wide
			for (int d = 0; d < 4; d++) {
				if (!link[d]) continue;
				boolean vertical = d == 0 || d == 2;
				float ax = vertical ? x + 5 : d == 1 ? x + 9 : x, ay = vertical ? d == 0 ? y : y + 9 : y + 5;
				float aw = vertical ? 8 : 9, ah = vertical ? 9 : 8;
				Glass.quad(g, ax, ay, SHELL_HI, ax + aw, ay, vertical ? SHELL : SHELL_HI, ax + aw, ay + ah, SHELL, ax, ay + ah, vertical ? SHELL_HI : SHELL);
				float cx = vertical ? ax + 2 : ax, cy = vertical ? ay : ay + 2, cw = vertical ? 4 : aw, ch = vertical ? ah : 4;
				if (arm[d] != 0) fill(g, cx, cy, cw, ch, arm[d], t);
				else Glass.quad(g, cx, cy, EMPTY, cx + cw, cy, EMPTY, cx + cw, cy + ch, EMPTY, cx, cy + ch, EMPTY);
			}
			// the node: a small round chamber for a perk, a larger one for an ability, a circle for the core
			float size = nodeKind == PERK ? 10 : 14, r = nodeKind == CORE ? 7 : nodeKind == ABILITY ? 4.5f : 3.5f;
			float nx = x + (18 - size) / 2, ny = y + (18 - size) / 2;
			Glass.shape(g, nx, ny, size, size, r, (px, py) -> Glass.lerp(SHELL_HI, SHELL, Math.clamp((py - ny) / size, 0f, 1f)));
			float in = nodeKind == PERK ? 2 : 2.5f;
			if (wet) Glass.shape(g, nx + in, ny + in, size - in * 2, size - in * 2, Math.max(1.5f, r - in), (px, py) -> wave(node, px, py, t));
			else Glass.shape(g, nx + in, ny + in, size - in * 2, size - in * 2, Math.max(1.5f, r - in), (px, py) -> EMPTY);
			// glass: a thin light line around the chamber, and a gleam on the liquid
			Glass.stroke(g, nx, ny, size, size, r, (px, py) -> Glass.argb(wet ? 0x66 : 0x30, 0xFFFFFF));
			if (wet) Glass.shape(g, nx + in + 1, ny + in + .6f, (size - in * 2) * .45f, 1.2f, .6f, (px, py) -> 0x66FFFFFF);
		} finally {
			Glass.end(g);
		}
	}
}
