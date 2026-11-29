package dev.skyglass.packs;

import dev.skyglass.SkyGlass;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.util.Util;

/**
 * Aetherion, the SkyBlock resource pack by Freelocs (2.0, asked for): its own page in the settings says what it needs - the mods
 * Catharsis (the pack is a Catharsis pack) and Entity Texture Features - and has a switch that turns the pack on and off like the game's
 * own resource pack screen does. It is off until you turn it on.
 * <p>
 * The pack is looked for among the game's resource packs (the resourcepacks folder): the one whose file name says "aetherion". It is
 * not inside SkyGlass's jar; it is installed like any resource pack.
 */
public final class Aetherion {
	private Aetherion() {
	}

	public static final String SKYATTRIBUTE = "https://github.com/Noxtryn/SkyAttribute";

	private static PackRepository repo() {
		return Minecraft.getInstance().getResourcePackRepository();
	}

	/** The id of the pack among the game's resource packs ("file/AETHERION.zip"), or null when it is not there. */
	private static String id() {
		for (Pack p : repo().getAvailablePacks()) {
			if (p.getId().toLowerCase(Locale.ROOT).contains("aetherion")) return p.getId();
		}
		return null;
	}

	public static boolean found() {
		return id() != null;
	}

	public static boolean on() {
		String id = id();
		return id != null && repo().getSelectedIds().contains(id);
	}

	/** Turns the pack on or off and lets the game load its resources anew (as the resource pack screen does). */
	public static void set(boolean on) {
		try {
			String id = id();
			if (id == null) return;
			PackRepository r = repo();
			if (on ? r.addPack(id) : r.removePack(id)) Minecraft.getInstance().options.updateResourcePacks(r);
		} catch (RuntimeException e) {
			SkyGlass.LOGGER.warn("Could not switch the Aetherion pack: {}", e.toString());
		}
	}

	/** Reads the resourcepacks folder again (a pack put there while the game runs). */
	public static void lookAgain() {
		try {
			repo().reload();
		} catch (RuntimeException e) {
			SkyGlass.LOGGER.warn("Could not read the resource packs again: {}", e.toString());
		}
	}

	public static void openFolder() {
		Util.getPlatform().openPath(Minecraft.getInstance().getResourcePackDirectory());
	}

	public static String status() {
		return !found() ? "Not in your resource packs" : on() ? "On" : "Off";
	}

	private static String mod(String id) {
		return FabricLoader.getInstance().isModLoaded(id) ? "Installed" : "Missing";
	}

	public static String catharsis() {
		return mod("catharsis");
	}

	public static String etf() {
		return mod("entity_texture_features");
	}
}
