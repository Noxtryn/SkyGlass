package dev.skyglass.combat;

import dev.skyglass.SkyGlass;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;

/** The user's Ghost and Vacuum textures, exposed as a regular built-in resource pack and switched by the Mist area. */
public final class GhostAreaPack {
	private GhostAreaPack() {
	}

	private static final Identifier ID = Identifier.fromNamespaceAndPath("skyglass", "ghost_area");
	private static String packId;
	private static boolean registered;
	private static boolean warned;

	public static void init() {
		try {
			var container = FabricLoader.getInstance().getModContainer(SkyGlass.MOD_ID);
			if (container.isEmpty()) return;
			registered = ResourceManagerHelper.registerBuiltinResourcePack(ID, container.get(), ResourcePackActivationType.NORMAL);
			if (registered) {
				PackRepository repo = Minecraft.getInstance().getResourcePackRepository();
				repo.reload();
				packId = findPackId(repo);
			} else {
				SkyGlass.LOGGER.warn("Could not register the built-in Ghost area texture pack");
			}
		} catch (RuntimeException e) {
			SkyGlass.LOGGER.warn("Could not prepare the Ghost area texture pack: {}", e.toString());
		}
	}

	/** Called only when the desired state changes at the Mist boundary or the setting changes. */
	public static void sync(boolean enabled) {
		if (!registered) return;
		PackRepository repo = Minecraft.getInstance().getResourcePackRepository();
		if (packId == null) packId = findPackId(repo);
		if (packId == null) {
			if (!warned) {
				warned = true;
				SkyGlass.LOGGER.warn("The registered Ghost area texture pack is missing from the resource pack list");
			}
			return;
		}

		boolean active = repo.getSelectedIds().contains(packId);
		if (active == enabled) return;
		boolean changed = enabled ? repo.addPack(packId) : repo.removePack(packId);
		if (changed) Minecraft.getInstance().options.updateResourcePacks(repo);
	}

	private static String findPackId(PackRepository repo) {
		for (Pack pack : repo.getAvailablePacks()) {
			if (pack.getId().contains("skyglass:ghost_area") || pack.getId().endsWith("ghost_area")) return pack.getId();
		}
		return null;
	}
}
