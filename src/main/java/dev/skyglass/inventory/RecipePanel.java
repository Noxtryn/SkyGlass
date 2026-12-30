package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.planner.ForgeData;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

/**
 * Recipes beside a menu (1.52): R over an item in any menu shows its {@link RecipeView} next to the menu - as big as the menu - and U
 * shows what it is used in first. Esc closes the panel (a second Esc closes the menu). Not over SkyGlass's own full-screen overlays.
 */
public final class RecipePanel {
	private RecipePanel() {
	}

	/** The screen the panel is open on (null: closed) and the view it shows. */
	private static Screen owner;
	private static final RecipeView VIEW = new RecipeView();

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?>)) return;
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (s != owner) return;
				int[] box = s instanceof GlassContainers.Access ? dev.skyglass.overlay.OverlayManager.box(s) : new int[] {(s.width - 176) / 2, (s.height - 166) / 2, 176, 166};
				int pw = Math.min(200, box[2]), ph = Math.max(150, Math.min(222, box[3])), px = box[0] + box[2] + 8;
				if (px + pw > s.width - 4) px = Math.max(4, box[0] - 8 - pw); // no room on the right: on the left
				VIEW.draw(g, mc.font, px, box[1], pw, ph, mx, my, true, true);
			});
			ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> {
				if (s != owner) return true;
				RecipeView.Click c = VIEW.click(e.x(), e.y());
				if (c == RecipeView.Click.CLOSE) owner = null;
				return c == RecipeView.Click.OUTSIDE;
			});
			ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> s != owner || !VIEW.scrolled(mx, my, sy));
			ScreenKeyboardEvents.allowKeyPress(screen).register((s, e) -> { // Esc closes the panel first, the menu only with the next one
				if (s != owner || e.key() != com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) return true;
				owner = null;
				return false;
			});
			ScreenEvents.remove(screen).register(s -> {
				if (s == owner) owner = null;
			});
		});
	}

	/** (1.57.1) The ingredient under the mouse in the panel beside this menu (with what one craft needs of it), or null. */
	public static ForgeData.Ing hoveredNeed(Screen screen) {
		return screen != null && screen == owner ? VIEW.hoveredNeed() : null;
	}

	/** Shows an item's recipe beside a menu from somewhere else (a click in the accessory panel). */
	public static void open(Screen screen, String item) {
		if (screen == null || item == null || !ForgeData.known(item)) return;
		owner = screen;
		VIEW.show(item, false);
	}

	/** A key in a menu over a slot: R (recipe) or U (uses) opens the panel for that item. True when it was one of them. */
	public static boolean key(Screen screen, int key, Slot hovered) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.recipeView || hovered == null || !hovered.hasItem() || dev.skyglass.overlay.OverlayManager.get(screen) != null) return false;
		Integer recipeKey = cfg.keybinds.get("@recipe"), usesKey = cfg.keybinds.get("@uses");
		boolean recipe = recipeKey != null && key == recipeKey, uses = usesKey != null && key == usesKey;
		if (!recipe && !uses) return false;
		String item = SbKey.idOf(hovered.getItem());
		if (item.isEmpty() || !ForgeData.known(item)) return false;
		owner = screen;
		VIEW.show(item, uses);
		return true;
	}
}
