package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * The crafting table in SkyBlock's "Craft Item" menu, visible again (20.12.2026, asked for: "mache das der table sichtbar ist mit den 9
 * slots"): with the empty panes quiet, its nine slots looked like every other one. Now they sit on a framed plate of their own, a little
 * lighter than the menu, and the result slot beside them (23) wears the accent colour. Drawn under the items.
 */
public final class CraftGrid {
	private CraftGrid() {
	}

	/** The nine slots of the grid (rows 2 to 4, columns 2 to 4 of the menu) and the result. */
	static final int[] GRID = {10, 11, 12, 19, 20, 21, 28, 29, 30};
	static final int RESULT = 23;

	private static Screen askedFor;
	private static boolean craft;

	static boolean grid(int index) {
		for (int g : GRID) if (g == index) return true;
		return false;
	}

	private static boolean craftMenu() {
		Screen s = Minecraft.getInstance().gui.screen();
		if (s != askedFor) {
			askedFor = s;
			craft = s != null && dev.skyglass.util.Rx.noCodes(s.getTitle().getString()).strip().equals("Craft Item");
		}
		return craft;
	}

	/** Before a slot's item: the plate (with the top left slot), the slot's own cell, the result's accent. */
	public static void under(GuiGraphicsExtractor g, Slot slot) {
		if (!GlassConfig.get().craftGrid || slot.container instanceof Inventory || !craftMenu()) return;
		int accent = GlassConfig.get().accent;
		int x = slot.x - 1, y = slot.y - 1;
		if (slot.index == GRID[0]) {
			// one plate under all nine, framed in the accent colour
			Glass.round(g, x - 3, y - 3, 18 * 3 + 6, 18 * 3 + 6, 5, Glass.argb(0x3C, 0xFFFFFF), Glass.argb(0x22, 0xFFFFFF));
			Glass.outline(g, x - 3, y - 3, 18 * 3 + 6, 18 * 3 + 6, 5, Glass.argb(0xB0, accent));
		}
		if (grid(slot.index)) {
			Glass.round(g, x + 1, y + 1, 16, 16, 2, Glass.argb(0x30, 0xFFFFFF));
			Glass.outline(g, x, y, 18, 18, 3, Glass.argb(0x50, 0xFFFFFF));
		} else if (slot.index == RESULT) {
			Glass.round(g, x - 3, y - 3, 24, 24, 5, Glass.argb(0x50, accent), Glass.argb(0x28, accent));
			Glass.outline(g, x - 3, y - 3, 24, 24, 5, Glass.argb(0xE0, accent));
		}
	}
}
