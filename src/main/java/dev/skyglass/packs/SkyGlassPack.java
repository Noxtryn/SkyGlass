package dev.skyglass.packs;

import dev.skyglass.SkyGlass;
import java.util.List;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;

/**
 * The SkyGlass Pack, the SkyBlock texture pack that goes with the mod (22.12.2026, asked for, in place of Aetherion): its page in the settings says what
 * it needs - Catharsis, the mod whose pack format it uses - and has a switch that turns it on and off like the game's own resource pack screen.
 * <p>
 * The pack is a file in the resourcepacks folder. A build may carry one and lay it there ({@link PackCarrier}); the full pack never goes into a build for
 * others, because parts of it rest on other artists' packs and are not ours to hand out. The menu icons and the Ghost look are inside it.
 */
public final class SkyGlassPack {
	private SkyGlassPack() {
	}

	public static final String SKYATTRIBUTE = "https://github.com/Noxtryn/SkyAttribute";
	public static final String CATHARSIS_PAGE = "https://modrinth.com/mod/catharsis";
	public static final String QUICK_PACK_PAGE = "https://modrinth.com/mod/quick-pack";

	/** "SkyGlass Pack.zip", also with a version behind it, and the names it had while it was made; not the icons, the ghosts or an add-on. */
	private static final Pattern NAME = Pattern.compile("(?i)^file/skyglass[ _-]*(pack|32x|128x)\\b.*");
	private static final Identifier ICON = Identifier.fromNamespaceAndPath("skyglass", "items/gui/close.json");

	private record Look(String use, boolean on) {
	}

	private static Look look;
	private static long lookAt;

	private static PackRepository repo() {
		Minecraft mc = Minecraft.getInstance();
		return mc == null ? null : mc.getResourcePackRepository();
	}

	public static boolean matches(String id) {
		return NAME.matcher(id).matches();
	}

	/** The page asks several times per frame while it is open: looked up four times a second, and anew after every change here. */
	private static Look look() {
		long now = System.currentTimeMillis();
		Look l = look;
		if (l != null && now - lookAt < 250) return l;
		PackRepository r = repo();
		if (r == null) return new Look(null, false); // no game yet: asked again next time
		String use = null;
		boolean on = false;
		for (Pack p : r.getAvailablePacks()) {
			String id = p.getId();
			if (!matches(id)) continue;
			boolean picked = r.getSelectedIds().contains(id);
			if (use == null || picked && !on || !on && id.toLowerCase(java.util.Locale.ROOT).startsWith("file/skyglass pack")) use = id;
			on |= picked;
		}
		lookAt = now;
		return look = new Look(use, on);
	}

	public static boolean found() {
		return look().use != null;
	}

	public static boolean on() {
		return look().on;
	}

	/** Whether the pack in use brings the modern menu icons itself. */
	static boolean icons() {
		return on() && Minecraft.getInstance().getResourceManager().getResource(ICON).isPresent();
	}

	public static String status() {
		Look l = look();
		return l.use == null ? "Not in the folder yet" : l.on ? "On" : "Off";
	}

	/** On: the pack comes on top of the ones in use. Off: it goes out of them. The game then loads its resources anew. */
	public static void set(boolean on) {
		try {
			PackRepository r = repo();
			if (on && !found()) {
				r.reload(); // put into the folder while the game runs
				look = null;
			}
			String use = look().use;
			boolean changed = false;
			for (String id : List.copyOf(r.getSelectedIds())) if (matches(id) && (!on || !id.equals(use))) changed |= r.removePack(id);
			if (on && use != null && !r.getSelectedIds().contains(use)) changed |= r.addPack(use);
			look = null;
			if (changed) Minecraft.getInstance().options.updateResourcePacks(r);
		} catch (RuntimeException e) {
			SkyGlass.LOGGER.warn("Could not switch the SkyGlass Pack: {}", e.toString());
		}
	}

	public static void openFolder() {
		dev.skyglass.util.Mc.openPath(Minecraft.getInstance().getResourcePackDirectory());
	}

	public static boolean hasCatharsis() {
		return FabricLoader.getInstance().isModLoaded("catharsis");
	}

	public static String catharsis() {
		return hasCatharsis() ? "Installed" : "Missing";
	}

	public static boolean hasQuickPack() {
		return FabricLoader.getInstance().isModLoaded("quick-pack") || FabricLoader.getInstance().isModLoaded("quick_pack");
	}

	public static String quickPack() {
		return hasQuickPack() ? "Installed" : "Not installed";
	}
}
