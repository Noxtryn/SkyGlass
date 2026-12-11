package dev.skyglass.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.mixin.MouseHandlerAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/**
 * The mouse stays where it was (1.58): some of SkyBlock's menus close before the next one opens, and Minecraft then puts the mouse
 * back into the middle of the window. When a menu opens within half a second after one closed, the mouse goes back to where it was in
 * the closed one. Nothing is clicked or moved for you beyond that - it is the place your hand already had.
 */
public final class CursorKeep {
	private CursorKeep() {
	}

	private static final long WINDOW_MS = 500;
	private static double x, y;
	private static long closedAt;

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?>)) return;
			restore(mc);
			ScreenEvents.remove(screen).register(s -> {
				x = ((MouseHandlerAccessor) mc.mouseHandler).skyglass$x();
				y = ((MouseHandlerAccessor) mc.mouseHandler).skyglass$y();
				closedAt = System.currentTimeMillis();
			});
		});
	}

	private static void restore(Minecraft mc) {
		long since = System.currentTimeMillis() - closedAt;
		closedAt = 0; // once per closed menu (a resize calls this again)
		if (since > WINDOW_MS || !GlassConfig.get().keepCursor || !mc.isWindowActive()) return;
		if (Math.abs(((MouseHandlerAccessor) mc.mouseHandler).skyglass$x() - x) < 1 && Math.abs(((MouseHandlerAccessor) mc.mouseHandler).skyglass$y() - y) < 1) return; // it never left
		try {
			((MouseHandlerAccessor) mc.mouseHandler).skyglass$setX(x);
			((MouseHandlerAccessor) mc.mouseHandler).skyglass$setY(y);
			dev.skyglass.util.Mc.releaseMouse(x, y);
		} catch (RuntimeException e) {
			dev.skyglass.SkyGlass.LOGGER.warn("The mouse could not be put back: {}", e.toString());
		}
	}
}
