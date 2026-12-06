package dev.skyglass.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/**
 * Drawing beside a menu that has to stay under the item tooltip (1.55.3): the quick buttons above the menu, the cards and panels
 * next to it. Minecraft draws the tooltip in a layer of its own at the very end of the screen, and Fabric's
 * {@code ScreenEvents.afterExtract} only runs after that - whatever was drawn there covered the tooltip. These run just before it
 * ({@code ScreenMixin}, before {@code extractDeferredElements}). Like Fabric's own screen events they are dropped when the screen is set
 * up again (resizing), so registering in {@code AFTER_INIT} stays the right place.
 */
public final class UnderTooltip {
	private UnderTooltip() {
	}

	@FunctionalInterface
	public interface Draw {
		void draw(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick);
	}

	private static final Map<Screen, List<Draw>> BY_SCREEN = new WeakHashMap<>();
	/** The mixin ran at least once; until then (or if it never applies) Fabric's later event draws, as before. */
	private static boolean hooked;

	public static void init() {
		ScreenEvents.BEFORE_INIT.register((mc, screen, w, h) -> BY_SCREEN.remove(screen));
	}

	public static void register(Screen screen, Draw draw) {
		List<Draw> list = BY_SCREEN.get(screen);
		if (list == null) {
			list = new ArrayList<>();
			BY_SCREEN.put(screen, list);
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> {
				if (!hooked) run(s, g, mx, my, pt); // only when the mixin did not apply
			});
			// gone with the screen (1.56.29): the drawers hold their screen, so the weak map alone never let a closed menu go - every
			// chest ever opened stayed in memory with its items
			ScreenEvents.remove(screen).register(BY_SCREEN::remove);
		}
		list.add(draw);
	}

	/** From {@code ScreenMixin}, right before the tooltip. */
	public static void fire(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		hooked = true;
		run(screen, g, mouseX, mouseY, partialTick);
	}

	private static void run(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		List<Draw> list = BY_SCREEN.get(screen);
		if (list == null) return;
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("menu.UnderTooltip.card");
		boolean was = Letters.begin(); // 6.12.2026: in SkyGlass's own letters, as on the HUD
		try {
			for (int i = 0; i < list.size(); i++) list.get(i).draw(screen, g, mouseX, mouseY, partialTick);
		} finally {
			Letters.end(was);
		}
	}
}
