package dev.skyglass.combat;

import dev.skyglass.SkyGlass;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The SkyGlass Ghost Overlay (4.8): an ordinary resource pack that comes with the mod. Whether it is on is the player's choice in the
 * game's own pack list - never the island's.
 */
public final class GhostAreaPack {
	private GhostAreaPack() {
	}

	/** The answer of {@link #selected} and when it was worked out. */
	private static boolean selected;
	private static long selectedAt;

	public static boolean matches(String id) {
		return id.contains("skyglass:ghost_area") || id.equals("file/SkyGlass Ghost Overlay.zip");
	}

	/**
	 * Whether the pack is among the selected ones. Looked up at most once a second (4.10: it was asked for every item drawn, every frame,
	 * and walked the pack list each time).
	 */
	public static boolean selected() {
		long now = System.currentTimeMillis();
		if (now - selectedAt >= 1000 || now < selectedAt) {
			selectedAt = now;
			boolean on = false;
			Minecraft mc = Minecraft.getInstance();
			if (mc != null && mc.getResourcePackRepository() != null) for (String id : mc.getResourcePackRepository().getSelectedIds()) {
				if (matches(id)) {
					on = true;
					break;
				}
			}
			selected = on;
		}
		return selected;
	}

	/**
	 * Puts the overlay among the packs in use, or takes it out (4.20: its switch in the settings; the game's own pack list still works).
	 * The game then loads its resources anew, as its resource pack screen does.
	 */
	public static void set(boolean on) {
		try {
			var repo = Minecraft.getInstance().getResourcePackRepository();
			boolean changed = false;
			if (!on) {
				for (String id : java.util.List.copyOf(repo.getSelectedIds())) if (matches(id)) changed |= repo.removePack(id);
			} else if (!repo.getSelectedIds().stream().anyMatch(GhostAreaPack::matches)) {
				String id = repo.getAvailableIds().stream().filter(GhostAreaPack::matches).sorted(java.util.Comparator.comparing((String s) -> !s.startsWith("skyglass:")))
						.findFirst().orElse(null);
				if (id != null) changed = repo.addPack(id);
				else SkyGlass.LOGGER.warn("The Ghost overlay pack is not among the resource packs");
			}
			selectedAt = 0;
			if (changed) Minecraft.getInstance().options.updateResourcePacks(repo);
		} catch (RuntimeException e) {
			SkyGlass.LOGGER.warn("Could not switch the Ghost overlay: {}", e.toString());
		}
	}

	public static void init() {
		FabricLoader.getInstance().getModContainer(SkyGlass.MOD_ID).ifPresent(container ->
				ResourceManagerHelper.registerBuiltinResourcePack(Identifier.fromNamespaceAndPath("skyglass", "ghost_area"),
						container, Component.literal("SkyGlass Ghost Overlay"), ResourcePackActivationType.NORMAL));
	}
}
