package dev.skyglass;

import java.util.ArrayList;
import java.util.List;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

/**
 * Parts that are not in the public SkyGlass (1.59.38): a build of its own can bring them along in its own source folder, and they are
 * found here through {@link ServiceLoader} ({@code META-INF/services/dev.skyglass.Addons$Addon}). The public jar has none - then every
 * hook below does nothing. The rest of SkyGlass only ever talks to these hooks, never to such a part itself.
 */
public final class Addons {
	private Addons() {
	}

	/** One such part. Every method has a do-nothing default. */
	public interface Addon {
		/** Before the settings are read (a part with settings of its own reads them here). */
		default void beforeConfig() {
		}

		/** At start, after the settings (events, keys, HUD places). */
		default void init() {
		}

		/** The settings were saved. */
		default void save() {
		}

		/** A key of the settings' key list ("@name") was pressed: true when this part handled it. */
		default boolean key(String action) {
			return false;
		}

		/** Drawn on the HUD every frame. */
		default void render(GuiGraphicsExtractor g) {
		}

		/** You clicked to attack (left click in the world). */
		default void click() {
		}

		/** A tool is driving the attack key. It gives the key back if it can no longer run. */
		default boolean ownsAttackKey(Minecraft mc) {
			return false;
		}

		/** The server sent how far a block is broken (0 to 9, or out of range when it stopped). */
		default void crack(BlockPos pos, int progress) {
		}

		/** Whether this part needs the fishing bite to be watched although none of the fishing features is on. */
		default boolean watchesBite() {
			return false;
		}

		/** The golden fish of trophy fishing, as the chat tells it: seen, weak, escaped, caught. */
		default void goldenFishSpotted() {
		}

		default void goldenFishWeak() {
		}

		default void goldenFishEscaped() {
		}

		default void goldenFishCaught() {
		}

		/** A glow colour this part wants on an entity, or -1. */
		default int glow(Entity e) {
			return -1;
		}

		/** A page for the settings app (a {@code dev.skyglass.settings.Page}), or null. */
		default Object page() {
			return null;
		}
	}

	private static List<Addon> all = List.of();

	/** Finds the parts (once, first thing at start) and lets them read their own settings. */
	public static void load() {
		List<Addon> found = new ArrayList<>();
		try {
			for (Addon a : ServiceLoader.load(Addon.class, Addons.class.getClassLoader())) found.add(a);
		} catch (RuntimeException | ServiceConfigurationError e) {
			SkyGlass.LOGGER.warn("An extra part of SkyGlass could not be loaded: {}", e.toString());
		}
		all = List.copyOf(found);
		for (Addon a : all) run(a::beforeConfig);
	}

	/** Whether this build has such parts (6.0: the cheat edition for 26.2). */
	public static boolean any() {
		return !all.isEmpty();
	}

	/** What only the owner's own account gets (6.0: the published cheat jar for 26.2 has extra parts, too, so {@link #any} says nothing about it any more). */
	public static boolean owner() {
		return any() && dev.skyglass.roles.RolesCloud.myRole() == dev.skyglass.roles.Role.OWNER;
	}

	public static void init() {
		for (Addon a : all) run(a::init);
	}

	public static void save() {
		for (Addon a : all) run(a::save);
	}

	public static boolean key(String action) {
		for (Addon a : all) {
			try {
				if (a.key(action)) return true;
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("Addons.key", e);
			}
		}
		return false;
	}

	public static void render(GuiGraphicsExtractor g) {
		for (Addon a : all) {
			try {
				a.render(g);
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("Addons.render", e);
			}
		}
	}

	public static void click() {
		for (Addon a : all) run(a::click);
	}

	public static boolean ownsAttackKey(Minecraft mc) {
		for (Addon a : all) if (a.ownsAttackKey(mc)) return true;
		return false;
	}

	public static void crack(BlockPos pos, int progress) {
		for (Addon a : all) run(() -> a.crack(pos, progress));
	}

	public static boolean watchesBite() {
		for (Addon a : all) if (a.watchesBite()) return true;
		return false;
	}

	public static void goldenFishSpotted() {
		for (Addon a : all) run(a::goldenFishSpotted);
	}

	public static void goldenFishWeak() {
		for (Addon a : all) run(a::goldenFishWeak);
	}

	public static void goldenFishEscaped() {
		for (Addon a : all) run(a::goldenFishEscaped);
	}

	public static void goldenFishCaught() {
		for (Addon a : all) run(a::goldenFishCaught);
	}

	public static int glow(Entity e) {
		for (Addon a : all) {
			int c = a.glow(e);
			if (c >= 0) return c;
		}
		return -1;
	}

	/** The settings pages of the parts (each a {@code dev.skyglass.settings.Page}). */
	public static List<Object> pages() {
		List<Object> out = new ArrayList<>();
		for (Addon a : all) {
			try {
				Object p = a.page();
				if (p != null) out.add(p);
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("Addons.page", e);
			}
		}
		return out;
	}

	private static void run(Runnable r) {
		try {
			r.run();
		} catch (RuntimeException e) {
			dev.skyglass.debug.DebugLog.error("Addons", e);
		}
	}
}
