package dev.skyglass.packs;

import dev.skyglass.pace.Beat;
import dev.skyglass.SkyGlass;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * SkyGlass Icons (4.35, the owner: "its own texture pack, the player puts it above the texture pack"): the menu icons are an ordinary resource
 * pack that comes with the mod (resourcepacks/skyglass_icons), on from the start. It holds the pictures; which button wears which one
 * the mod decides ({@link SkinSwap}), and only while the pack is among the selected ones - so the game's own pack list switches the
 * icons on and off, and a pack above it may bring pictures of its own for them.
 */
public final class IconPack {
	private IconPack() {
	}

	static final String ID = "skyglass:skyglass_icons";
	/** The pack that comes with the mod, or the same pack as a file in the resourcepacks folder (like the Ghost Overlay). */
	public static boolean matches(String id) {
		return id.contains(ID) || id.equals("file/SkyGlass Icons.zip");
	}

	private static boolean selected;
	private static long selectedAt;

	/** The packs in use; none while there is no game yet (a setting asked by a test or very early). */
	private static java.util.Collection<String> inUse() {
		Minecraft mc = Minecraft.getInstance();
		return mc == null || mc.getResourcePackRepository() == null ? java.util.List.of() : mc.getResourcePackRepository().getSelectedIds();
	}

	/** Whether the pack is among the selected ones; looked up at most once a second. */
	public static boolean selected() {
		long now = System.currentTimeMillis();
		if (now - selectedAt >= 1000 || now < selectedAt) {
			selectedAt = now;
			boolean on = false;
			for (String id : inUse()) {
				if (matches(id)) {
					on = true;
					break;
				}
			}
			selected = on || SkyGlassPack.icons(); // the SkyGlass Pack can bring the modern ones itself
		}
		return selected;
	}

	/** (11.12.2026) The second theme: the same icons drawn new - only the symbol, no tile (tools/icons/pack.py). */
	static final String MODERN_ID = "skyglass:skyglass_icons_modern";

	/** Which icons are on: 0 none, 1 Classic (the tiles), 2 Modern (only the symbols). */
	public static int theme() {
		if (!selected()) return 0;
		for (String id : inUse()) if (id.equals(MODERN_ID)) return 2;
		for (String id : inUse()) if (matches(id)) return 1;
		return 2; // from the SkyGlass Pack
	}

	/** Switches to a theme: the other pack goes out, the chosen one goes on top. */
	public static void theme(int t) {
		try {
			var repo = Minecraft.getInstance().getResourcePackRepository();
			boolean changed = false;
			for (String id : java.util.List.copyOf(repo.getSelectedIds())) if (matches(id)) changed |= repo.removePack(id);
			String want = t == 2 ? MODERN_ID : t == 1 ? ID : null;
			if (want != null) {
				if (repo.getAvailableIds().contains(want)) changed |= repo.addPack(want);
				else SkyGlass.LOGGER.warn("The pack {} is not among the resource packs", want);
			}
			selectedAt = 0;
			SkinSwap.changed();
			if (changed) Minecraft.getInstance().options.updateResourcePacks(repo);
		} catch (RuntimeException e) {
			SkyGlass.LOGGER.warn("Could not switch the SkyGlass Icons theme: {}", e.toString());
		}
	}

	/** Puts the pack among the packs in use (on top), or takes it out; the game then loads its resources anew. */
	public static void set(boolean on) {
		try {
			var repo = Minecraft.getInstance().getResourcePackRepository();
			boolean changed = false;
			if (!on) {
				for (String id : java.util.List.copyOf(repo.getSelectedIds())) if (matches(id)) changed |= repo.removePack(id);
			} else if (repo.getSelectedIds().stream().noneMatch(id -> matches(id))) {
				String id = repo.getAvailableIds().stream().filter(IconPack::matches).sorted(java.util.Comparator.comparing((String s) -> !s.equals(ID))).findFirst().orElse(null);
				if (id != null) changed = repo.addPack(id);
				else SkyGlass.LOGGER.warn("The SkyGlass Icons pack is not among the resource packs");
			}
			selectedAt = 0;
			SkinSwap.changed();
			if (changed) Minecraft.getInstance().options.updateResourcePacks(repo);
		} catch (RuntimeException e) {
			SkyGlass.LOGGER.warn("Could not switch the SkyGlass Icons pack: {}", e.toString());
		}
	}

	/** Once, in a world: an installation that had the icons before the pack existed gets it switched on. */
	private static void offer(Minecraft mc) {
		dev.skyglass.config.GlassConfig cfg = dev.skyglass.config.GlassConfig.get();
		if (cfg.iconPackOffered || mc.player == null) return;
		cfg.iconPackOffered = true;
		dev.skyglass.config.GlassConfig.save();
		if (!selected()) set(true);
	}

	public static void init() {
		Beat.end("packs.IconPack", IconPack::offer);
		FabricLoader.getInstance().getModContainer(SkyGlass.MOD_ID).ifPresent(container ->
				ResourceManagerHelper.registerBuiltinResourcePack(Identifier.fromNamespaceAndPath("skyglass", "skyglass_icons"),
						container, Component.literal("SkyGlass Icons"), ResourcePackActivationType.DEFAULT_ENABLED));
		FabricLoader.getInstance().getModContainer(SkyGlass.MOD_ID).ifPresent(container ->
				ResourceManagerHelper.registerBuiltinResourcePack(Identifier.fromNamespaceAndPath("skyglass", "skyglass_icons_modern"),
						container, Component.literal("SkyGlass Icons Modern"), ResourcePackActivationType.NORMAL));
	}
}
