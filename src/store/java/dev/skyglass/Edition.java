package dev.skyglass;

import dev.skyglass.config.GlassConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

/**
 * The store edition (Modrinth, CurseForge): no soft cheats, nothing through walls, no updater of its own, and the online features
 * only after a clear question at the first start ({@link StoreWelcome}).
 */
public final class Edition {
	private Edition() {
	}

	public static final String NAME = "Store";
	static final String STUB = "skyglass-store-stub";

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Edition::tick);
	}

	/** What this edition changes about the settings a new player starts with: ghosts look as Hypixel shows them until the player picks a look. */
	public static void start(GlassConfig c) {
		c.ghostLook = 0;
	}

	/** Nothing online of SkyGlass's own before the player has answered. */
	public static boolean online() {
		return GlassConfig.get().storeAsked;
	}

	private static void tick(Minecraft mc) {
		if (GlassConfig.get().storeAsked) return;
		Screen s = mc.gui.screen();
		if (s instanceof TitleScreen || s == null && mc.player != null) mc.gui.setScreen(new StoreWelcome(s));
	}
}
