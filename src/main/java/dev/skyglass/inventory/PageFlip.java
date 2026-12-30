package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.GlassContainers;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Turning pages with the mouse wheel (1.53): over a menu that has "Next Page" / "Previous Page" (the bestiary, collections, the auction
 * house …), one notch down presses "Next Page", one up "Previous Page" - the same single click you would make, at most every 0.3 s.
 */
public final class PageFlip {
	private PageFlip() {
	}

	private static final String NEXT = "Next Page", PREVIOUS = "Previous Page";
	private static long lastAt;

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof ContainerScreen)) return;
			ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> !(dev.skyglass.gui.TipScroll.wheel(sy) || flip(s, mx, my, sy))); // a tooltip taller than the screen takes the wheel first
		});
	}

	private static boolean flip(Screen s, double mx, double my, double amount) {
		if (!GlassConfig.get().pageFlip || amount == 0 || !(s instanceof ContainerScreen cs) || dev.skyglass.overlay.OverlayManager.get(s) != null) return false;
		int[] box = ((GlassContainers.Access) s).skyglass$box();
		if (mx < box[0] || my < box[1] || mx >= box[0] + box[2] || my >= box[1] + box[3]) return false; // only over the menu itself
		ChestMenu menu = cs.getMenu();
		Slot slot = arrow(menu, amount < 0);
		if (slot == null) return false;
		long now = System.currentTimeMillis();
		if (now - lastAt < 300) return true;
		lastAt = now;
		Minecraft mc = Minecraft.getInstance();
		if (dev.skyglass.DemoScreens.isDemo(menu)) dev.skyglass.DemoScreens.onClick(menu, slot.index, 0, s.getTitle().getString());
		else mc.gameMode.handleContainerInput(menu.containerId, slot.index, 0, ContainerInput.PICKUP, mc.player);
		return true;
	}

	/** The menu's own arrow to the next or the previous page, null when it has none. */
	public static Slot arrow(ChestMenu menu, boolean next) {
		for (int i = 0; i < menu.getRowCount() * 9; i++) if (is(menu.getSlot(i).getItem(), next ? NEXT : PREVIOUS)) return menu.getSlot(i);
		return null;
	}

	public static boolean isArrow(ItemStack s) {
		return is(s, NEXT) || is(s, PREVIOUS);
	}

	private static boolean is(ItemStack s, String name) {
		return !s.isEmpty() && dev.skyglass.util.Rx.noCodes(s.getHoverName().getString()).strip().equals(name);
	}
}
