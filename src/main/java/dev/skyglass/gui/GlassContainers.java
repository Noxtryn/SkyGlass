package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.overlay.OverlayManager;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.world.inventory.Slot;

/**
 * The player inventory, chests (and every SkyBlock menu, which is a chest) and a few other plain item grids as a rounded glass card:
 * vanilla's panel texture is skipped, the card and one rounded tile per slot are drawn instead. Screens with their own widgets
 * painted into the background (furnace flames, enchanting table, creative tabs, ...) keep their look.
 */
public final class GlassContainers {
	private GlassContainers() {
	}

	/** What the container screen mixin offers (the fields are protected). */
	public interface Access {
		/** {left, top, width, height} of the panel. */
		int[] skyglass$box();

		List<Slot> skyglass$slots();

		/** The slot under the mouse, for a menu that draws itself (sets/LoadoutMenu): so the keys of every menu work there, too. Null: none. */
		void skyglass$hover(Slot slot);
	}

	/** While true, every texture blit is dropped: that is how vanilla's panel texture disappears without touching the screens' code. */
	public static boolean skipBlits;

	/** The player model of the inventory is drawn inside the background, so it has to wait until the card is there. */
	private static Runnable pending;

	public static boolean enabled(Screen s) {
		if (!GlassConfig.get().glassInventory || Theme.classic() || !(s instanceof Access)) return false; // Classic: Minecraft's own chests
		boolean known = s instanceof InventoryScreen || s instanceof ContainerScreen || s instanceof ShulkerBoxScreen || s instanceof HopperScreen
				|| s instanceof DispenserScreen || s instanceof CraftingScreen;
		return known && OverlayManager.get(s) == null;
	}

	public static void defer(Runnable r) {
		pending = r;
	}

	/** Draws the card, the wells and the slot tiles; called right after the (texture-less) vanilla background. */
	public static void draw(Screen s, GuiGraphicsExtractor g) {
		GlassConfig cfg = GlassConfig.get();
		Access acc = (Access) s;
		int[] b = acc.skyglass$box();
		Glass.begin(); // the card, the wells and the arrow as one element
		try {
			drawShapes(s, g, cfg, acc, b);
		} finally {
			Glass.end(g);
		}
		Runnable r = pending;
		pending = null;
		if (r != null) r.run();
	}

	private static void drawShapes(Screen s, GuiGraphicsExtractor g, GlassConfig cfg, Access acc, int[] b) {
		GlassKit.sheet(g, b[0], b[1], b[2], b[3], cfg.cornerRadius + 3);
		if (s instanceof InventoryScreen) GlassKit.tile(g, b[0] + 26, b[1] + 8, 49, 70, 5); // the player view
		int resultX = -1;
		int resultY = -1;
		List<Slot> slots = acc.skyglass$slots();
		for (int i = 0; i < slots.size(); i++) {
			Slot sl = slots.get(i);
			GlassKit.tile(g, b[0] + sl.x - 1, b[1] + sl.y - 1, 18, 18, 3);
			if (i == 0) {
				resultX = sl.x;
				resultY = sl.y;
			}
		}
		if (s instanceof InventoryScreen || s instanceof CraftingScreen) {
			// the little arrow between the crafting grid and its result
			int ax = b[0] + (s instanceof InventoryScreen ? 138 : 98);
			int ay = b[1] + resultY + 4;
			if (resultX > 0) {
				int c = 0x88FFFFFF;
				Glass.rect(g, ax, ay + 3, ax + 9, ay + 5, c);
				Glass.rect(g, ax + 9, ay + 1, ax + 10, ay + 7, c);
				Glass.rect(g, ax + 10, ay + 2, ax + 11, ay + 6, c);
				Glass.rect(g, ax + 11, ay + 3, ax + 12, ay + 5, c);
			}
		}
	}

	/** The labels are dark grey on vanilla's light panel; on glass they are light. */
	public static int label(Screen s, int original) {
		return enabled(s) ? 0xFFDCE6F2 : original;
	}
}
