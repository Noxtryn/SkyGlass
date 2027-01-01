package dev.skyglass.packs;

import net.minecraft.client.Minecraft;

/**
 * The menu icons: pictures inside the SkyGlass Pack since 1.1.2027 (before, two packs of the mod's own). Which button wears which one the mod decides
 * ({@link SkinSwap}), and only while there are pictures. The icons as a file of their own in the resourcepacks folder still work.
 */
public final class IconPack {
	private IconPack() {
	}

	private static boolean selected;
	private static long selectedAt;

	static boolean matches(String id) {
		return id.equals("file/SkyGlass Icons.zip");
	}

	/** Whether a pack in use brings them; looked up at most once a second. */
	public static boolean selected() {
		long now = System.currentTimeMillis();
		if (now - selectedAt >= 1000 || now < selectedAt) {
			selectedAt = now;
			Minecraft mc = Minecraft.getInstance();
			selected = mc != null && mc.getResourcePackRepository() != null && mc.getResourcePackRepository().getSelectedIds().stream().anyMatch(IconPack::matches) || SkyGlassPack.icons();
		}
		return selected;
	}
}
