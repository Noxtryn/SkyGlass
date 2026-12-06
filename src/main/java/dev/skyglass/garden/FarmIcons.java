package dev.skyglass.garden;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.ui.Widget;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * SkyGlass's own farming icons (6.12.2026, asked for): the Garden's crops and what the farming cards name, in the style of the
 * commission icons - own drawings, sharp at any GUI scale. One sheet, {@code textures/gui/farming.png}, made from
 * {@code tools/icons/farming.html}: 8 columns of 64 pixels, drawn smooth ({@code blur} in its .mcmeta; they are never bigger than 12 GUI
 * pixels, and from cells of 128 the fine lines broke up). The first cells are the crops in the order of {@link Crop}.
 */
public final class FarmIcons {
	private FarmIcons() {
	}

	private static final Identifier SHEET = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/farming.png");
	static final int CELL = 64, COLS = 8, SHEET_W = 512, SHEET_H = 320;

	// the cells after the crops, in the order of tools/icons/farming.html
	public static final int PEST = 13, VACUUM = 14, VISITOR = 15, COMPOSTER = 16, CONTEST = 17, MILESTONE = 18, LOADOUT = 19, COOLDOWN = 20,
			SPRAY = 21, COPPER = 22, GARDEN = 23, FORTUNE = 24, COINS = 25, HOE = 26, LANE = 27, KEY = 28, TRAP = 29, VINYL = 30, TOOL_LEVEL = 31, WEIGHT = 32, RANKS = 33;
	static final int CELLS = 34;
	private static final Widget.Pic[] PICS = new Widget.Pic[CELLS];

	/** Draws a cell, {@code size} GUI pixels square, at x, y. */
	public static void draw(GuiGraphicsExtractor g, int cell, float x, float y, float size, int argb) {
		int u = (cell % COLS) * CELL, v = (cell / COLS) * CELL;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(size / 32f, size / 32f);
		g.blit(RenderPipelines.GUI_TEXTURED, SHEET, 0, 0, u, v, 32, 32, CELL, CELL, SHEET_W, SHEET_H, argb);
		g.pose().popMatrix();
	}

	/** A cell as a picture; the item is what the Classic theme shows in its place. */
	private record Cell(int cell) implements Widget.Pic {
		@Override
		public void draw(GuiGraphicsExtractor g, float x, float y, float size) {
			FarmIcons.draw(g, cell, x, y, size, -1);
		}

		@Override
		public ItemStack item() {
			return FarmIcons.item(cell);
		}
	}

	private static ItemStack[] items;

	/** The game's own item for a cell (made on first use: no item may be made while the game starts). */
	static ItemStack item(int cell) {
		if (items == null) {
			net.minecraft.world.item.Item[] of = {Items.WHEAT, Items.CARROT, Items.POTATO, Items.MELON_SLICE, Items.PUMPKIN, Items.SUGAR_CANE, Items.COCOA_BEANS, Items.CACTUS,
					Items.RED_MUSHROOM, Items.NETHER_WART, Items.BLUE_ORCHID, Items.SUNFLOWER, Items.ROSE_BUSH, Items.SPIDER_EYE, Items.HOPPER, Items.EMERALD, Items.COMPOSTER, Items.GOLDEN_HOE,
					Items.EXPERIENCE_BOTTLE, Items.IRON_CHESTPLATE, Items.CLOCK, Items.GLASS_BOTTLE, Items.COPPER_INGOT, Items.GRASS_BLOCK, Items.RABBIT_FOOT, Items.GOLD_NUGGET, Items.DIAMOND_HOE,
					Items.RAIL, Items.TRIPWIRE_HOOK, Items.COBWEB, Items.MUSIC_DISC_CAT, Items.ENCHANTED_BOOK, Items.ANVIL, Items.NETHER_STAR};
			ItemStack[] made = new ItemStack[CELLS];
			for (int i = 0; i < CELLS; i++) made[i] = new ItemStack(of[i]);
			items = made;
		}
		return items[cell];
	}

	/** A cell as the picture of a card's header or line. */
	public static Widget.Pic pic(int cell) {
		Widget.Pic p = PICS[cell];
		if (p == null) PICS[cell] = p = new Cell(cell);
		return p;
	}

	/** A crop's picture; the hoe's without a crop. */
	public static Widget.Pic pic(Crop c) {
		return pic(c == null ? HOE : c.ordinal());
	}

	/** Per tool: its crop's cell, -1 for any other item (looked up once per stack). */
	private static final Map<ItemStack, Integer> TOOLS = new WeakHashMap<>();

	/** On a farming tool, in the hotbar and in menus: the crop it is for, small in the top left corner. */
	public static void onTool(GuiGraphicsExtractor g, ItemStack s, int x, int y) {
		if (s.isEmpty() || !GlassConfig.get().toolCropIcon) return;
		Integer cell = TOOLS.get(s);
		if (cell == null) {
			Crop c = Crop.ofTool(SbKey.idOf(s));
			cell = c == null ? -1 : c.ordinal();
			TOOLS.put(s, cell);
		}
		if (cell < 0) return;
		if (dev.skyglass.gui.Theme.classic()) {
			g.pose().pushMatrix();
			g.pose().translate(x - 1, y - 1);
			g.pose().scale(0.5f, 0.5f);
			g.item(item(cell), 0, 0);
			g.pose().popMatrix();
		} else draw(g, cell, x - 1, y - 1, 9, -1);
	}
}
