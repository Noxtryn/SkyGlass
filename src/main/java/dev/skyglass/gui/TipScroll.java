package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;

/**
 * Long tooltips scroll (1.58): a tooltip taller than the screen starts at its top (Minecraft cuts the top off), and the mouse wheel
 * moves it. Only while such a tooltip shows does the wheel belong to it - otherwise it turns pages as before (inventory/PageFlip asks
 * here first). Another slot starts at the top again. Nothing is measured here: Minecraft's own placing of the tooltip is answered.
 */
public final class TipScroll {
	private TipScroll() {
	}

	/** Leave the tooltip where Minecraft puts it. */
	public static final int VANILLA = Integer.MIN_VALUE;

	private static float scroll;
	private static int max;
	private static long tallAt;
	private static int slot = -1;

	public static void init() {
		// chest menus hand the wheel over through PageFlip; this is for the other item screens (your inventory)
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?>) || screen instanceof ContainerScreen) return;
			ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> !wheel(sy));
		});
	}

	/** Where a tooltip of this height starts on a screen of this height: {@link #VANILLA} unless it is taller than the screen. */
	public static int place(int screenHeight, int height) {
		if (height + 12 <= screenHeight || !GlassConfig.get().tooltipScroll) return VANILLA;
		long now = System.currentTimeMillis();
		if (now - tallAt > 250) scroll = 0; // a new one
		tallAt = now;
		max = height + 12 - screenHeight;
		scroll = Math.max(0, Math.min(max, scroll));
		return 6 - Math.round(scroll);
	}

	/** The slot under the mouse (-1: none): another slot's tooltip starts at its top. */
	public static void hover(int index) {
		if (index == slot) return;
		slot = index;
		scroll = 0;
	}

	/** The mouse wheel: true when a tall tooltip took it. */
	public static boolean wheel(double amount) {
		if (amount == 0 || max <= 0 || System.currentTimeMillis() - tallAt > 250 || !GlassConfig.get().tooltipScroll) return false;
		scroll = (float) Math.max(0, Math.min(max, scroll - amount * 24));
		return true;
	}
}
