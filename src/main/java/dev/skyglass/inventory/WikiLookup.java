package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.data.SbKey;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The wiki key (1.52, F4 unless changed under Keys): over an item in any menu it opens the item's page on the official Hypixel SkyBlock
 * wiki in your browser. The item's own name from Hypixel's item list is looked up (no reforge, no stars), so "Heroic Hyperion ✪✪✪✪✪"
 * finds "Hyperion". Only the name goes to the wiki, and only when you press the key.
 */
public final class WikiLookup {
	private WikiLookup() {
	}

	/** The community wiki (Hypixel closed its official wiki in July 2026). */
	private static final String SEARCH = "https://hypixelskyblock.minecraft.wiki/index.php?title=Special%3ASearch&go=Go&search=";
	private static long openedAt;

	/** A key in a menu: true when it was the wiki key over an item (the page opens; nothing else should use the key). */
	public static boolean key(int key, Slot hovered) {
		GlassConfig cfg = GlassConfig.get();
		Integer bind = cfg.keybinds.get("@wiki");
		if (!cfg.wikiLookup || bind == null || bind < 0 || key != bind || hovered == null || !hovered.hasItem()) return false;
		long now = System.currentTimeMillis();
		if (now - openedAt < 1000) return true; // held down: one page, not ten
		String name = nameOf(hovered.getItem());
		if (name.isEmpty()) return false;
		openedAt = now;
		dev.skyglass.util.Mc.openUri(SEARCH + URLEncoder.encode(name, StandardCharsets.UTF_8));
		return true;
	}

	/** The item's plain name: Hypixel's name for its SkyBlock id, else the shown name without colours, stars and the reforge in front. */
	static String nameOf(ItemStack stack) {
		String id = SbKey.idOf(stack);
		if (!id.isEmpty()) {
			String known = Prices.names().get(id);
			if (known != null && !known.isBlank()) return dev.skyglass.util.Rx.noCodes(known).strip();
		}
		return dev.skyglass.util.Rx.noCodes(stack.getHoverName().getString()).replaceAll("[✪➊➋➌➍➎⚚]", "").strip();
	}
}
