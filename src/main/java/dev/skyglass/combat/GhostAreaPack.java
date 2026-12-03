package dev.skyglass.combat;

import dev.skyglass.SkyGlass;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;

/** Optional normal resource pack. Selection belongs to the player, never to the current island. */
public final class GhostAreaPack {
    private GhostAreaPack() {}
    public static boolean matches(String id) { return id.contains("skyglass:ghost_area") || id.equals("file/SkyGlass Ghost Overlay.zip"); }
    public static boolean selected() {
        return Minecraft.getInstance().getResourcePackRepository().getSelectedIds().stream().anyMatch(GhostAreaPack::matches);
    }
    public static void init() {
        FabricLoader.getInstance().getModContainer(SkyGlass.MOD_ID).ifPresent(container ->
            ResourceManagerHelper.registerBuiltinResourcePack(Identifier.fromNamespaceAndPath("skyglass", "ghost_area"),
                container, Component.literal("SkyGlass Ghost Overlay"), ResourcePackActivationType.NORMAL));
    }
}
