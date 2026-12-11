package dev.skyglass.overlay;

import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.PageStore;
import dev.skyglass.gui.Anim;
import dev.skyglass.gui.Glass;
import dev.skyglass.sets.EquipmentOverlay;
import dev.skyglass.sets.SetsOverlay;
import dev.skyglass.storage.StorageOverlay;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;

import java.util.Map;
import java.util.WeakHashMap;

/** Attaches overlays to matching chest screens and routes input / rendering to them. */
public final class OverlayManager {
	private static final Map<Screen, Overlay> ACTIVE = new WeakHashMap<>();
	private static final Map<Screen, Boolean> DUMP_HOOKED = new WeakHashMap<>();

	private OverlayManager() {
	}

	public static void init() {
		dev.skyglass.util.Typing.field(s -> {
			Overlay o = ACTIVE.get(s);
			return o != null && o.typing();
		});
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			boolean own = screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen;
			if (!own && !(screen instanceof ContainerScreen)) return;
			if (DUMP_HOOKED.put(screen, Boolean.TRUE) == null) {
				// the author's builds keep a copy of the market and Crimson menus once they have stood for a second (4.19)
				if (!own) {
					int[] stood = {0};
					ScreenEvents.afterTick(screen).register(s -> {
						if (++stood[0] != 20 || !dev.skyglass.debug.MenuSamples.on()) return;
						dev.skyglass.debug.MenuSamples.offer(s.getTitle().getString(), () -> String.valueOf(dev.skyglass.Dump.describe()));
					});
				}
				// Ctrl+Shift+D on any chest-like menu writes its title and slots to config/skyglass/dumps
				ScreenKeyboardEvents.allowKeyPress(screen).register((s, e) -> {
					if (e.hasControlDown() && e.hasShiftDown() && e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_D) {
						dev.skyglass.Dump.current();
						return false;
					}
					return true;
				});
			}
			if (!(screen instanceof ContainerScreen cs)) return; // the own inventory only gets the dump key
			if (ACTIVE.containsKey(screen)) return; // re-init after a resize
			Overlay overlay = create(cs);
			if (overlay == null) return;
			ACTIVE.put(screen, overlay);

			ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> !intercept(overlay) || !safe(overlay, () -> overlay.mouseClicked(e)));
			ScreenMouseEvents.allowMouseRelease(screen).register((s, e) -> !intercept(overlay) || !safe(overlay, () -> overlay.mouseReleased(e)));
			ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> !intercept(overlay) || !safe(overlay, () -> overlay.mouseScrolled(mx, my, sx, sy)));
			ScreenMouseEvents.allowMouseDrag(screen).register((s, e, dx, dy) -> !intercept(overlay) || !safe(overlay, () -> overlay.mouseDragged(e, dx, dy)));
			ScreenKeyboardEvents.allowKeyPress(screen).register((s, e) -> !intercept(overlay) || !safe(overlay, () -> overlay.keyPressed(e)));
			ScreenKeyboardEvents.allowCharType(screen).register((s, e) -> !intercept(overlay) || !safe(overlay, () -> overlay.charTyped(e)));
			ScreenEvents.remove(screen).register(s -> {
				ACTIVE.remove(s);
				overlay.removed();
				PageStore.get().saveNow();
			});
		});

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.gui.screen() != null) {
				Overlay o = ACTIVE.get(mc.gui.screen());
				if (o != null && !o.broken) {
					try {
						o.tick();
					} catch (Throwable t) {
						dev.skyglass.debug.DebugLog.error("overlay.OverlayManager:68", t);
						o.broken = true;
						SkyGlass.LOGGER.error("Overlay tick failed", t);
					}
				}
			}
			PageStore.get().tick();
		});
	}

	private static Overlay create(ContainerScreen screen) {
		var server = Minecraft.getInstance().getCurrentServer();
		if (GlassConfig.get().marketOverlay && server != null && MarketOverlay.hypixel(server.ip)) {
			String market = MarketOverlay.detect(screen.getTitle().getString());
			if (market != null) return new MarketOverlay(screen, market);
		}
		ScreenKind.Match m = ScreenKind.detect(screen.getTitle().getString());
		if (m == null) return null;
		GlassConfig c = GlassConfig.get();
		PageStore.get().ensureLoaded();
		return switch (m.kind()) {
			case ENDER_CHEST, BACKPACK, STORAGE_OVERVIEW -> c.storageOverlay ? new StorageOverlay(screen, m) : null;
			case WARDROBE -> c.wardrobeOverlay ? new SetsOverlay(screen, m, SetsOverlay.Mode.WARDROBE) : null;
			case EQUIPMENT_SETS -> c.equipmentOverlay ? new SetsOverlay(screen, m, SetsOverlay.Mode.EQUIPMENT_SETS) : null;
			case LOADOUTS -> c.loadoutOverlay ? new SetsOverlay(screen, m, SetsOverlay.Mode.LOADOUTS) : null;
			case EQUIPMENT -> c.equipmentOverlay ? new EquipmentOverlay(screen, m) : null;
		};
	}

	private static boolean intercept(Overlay o) {
		return !o.vanilla && !o.broken;
	}

	private static boolean safe(Overlay o, java.util.function.BooleanSupplier action) {
		try {
			return action.getAsBoolean();
		} catch (Throwable t) {
			dev.skyglass.debug.DebugLog.error("overlay.OverlayManager:99", t);
			o.broken = true;
			SkyGlass.LOGGER.error("Overlay input failed", t);
			return false;
		}
	}

	// ----------------------------------------------------------------------------- hooks used by the mixin ------

	/** Returns true when the overlay drew the screen and vanilla rendering must be skipped. */
	public static boolean render(Screen screen, GuiGraphicsExtractor g, int mx, int my) {
		Overlay o = ACTIVE.get(screen);
		if (o == null || o.broken) return false;
		if (o.vanilla) return false;
		int was = dev.skyglass.gui.Letters.begin(); // 6.12.2026: in SkyGlass's own letters, as on the HUD
		try {
			o.extract(g, mx, my);
			if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("menu.overlay.render");
			dev.skyglass.gui.Sparkles.render(g);
			return true;
		} catch (Throwable t) {
			dev.skyglass.debug.DebugLog.error("overlay.OverlayManager:117", t);
			o.broken = true;
			SkyGlass.LOGGER.error("Overlay render failed", t);
			return false;
		} finally {
			dev.skyglass.gui.Letters.end(was);
		}
	}

	/** True while an overlay owns the screen, so the vanilla chest background must not be drawn. */
	public static boolean hidesVanilla(Screen screen) {
		Overlay o = ACTIVE.get(screen);
		return o != null && !o.vanilla && !o.broken;
	}

	/** In vanilla mode a small glass button lets the player switch back. */
	public static void renderBadge(Screen screen, GuiGraphicsExtractor g, int mx, int my) {
		Overlay o = ACTIVE.get(screen);
		if (o == null || !o.vanilla || o.broken) return;
		Minecraft mc = Minecraft.getInstance();
		int w = 58, h = 16, x = g.guiWidth() - w - 6, y = g.guiHeight() - h - 6;
		boolean hover = Glass.inside(mx, my, x, y, w, h);
		Glass.button(g, mc.font, x, y, w, h, "Glass", false, hover ? 1f : 0f);
		if (!registeredBadge.containsKey(screen)) {
			registeredBadge.put(screen, Boolean.TRUE);
			ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> {
				Overlay ov = ACTIVE.get(s);
				if (ov != null && ov.vanilla && Glass.inside((int) e.x(), (int) e.y(), s.width - w - 6, s.height - h - 6, w, h)) {
					ov.vanilla = false;
					return false;
				}
				return true;
			});
		}
	}

	private static final Map<Screen, Boolean> registeredBadge = new WeakHashMap<>();

	public static Overlay get(Screen screen) {
		return ACTIVE.get(screen);
	}
}
