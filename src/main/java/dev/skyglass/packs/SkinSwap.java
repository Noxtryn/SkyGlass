package dev.skyglass.packs;

import dev.skyglass.board.BoardReader;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * SkyBlock's menu buttons in SkyGlass icons (4.20): "Close", "Go Back", the arrows, the entries of the SkyBlock menu, the market
 * buttons - and the filler panes as quiet glass. Only the picture changes: a copy of the stack with another item model is handed to the
 * renderer; the stack itself, its name, lore and clicks stay the server's.
 * <p>
 * Only items without a SkyBlock id are ever replaced (your own items keep their look), only in inventory pictures, only on Hypixel.
 * The SkyBlock menu's star is the one with an id: it becomes SkyGlass's diamond. Since 4.34 all of it shows over Aetherion too,
 * each part with its switch. What a stack gets is worked out once per stack,
 * not per frame.
 * <p>
 * Each part has its switch; the Ghost overlay is a resource pack of its own ({@link dev.skyglass.combat.GhostAreaPack}).
 */
public final class SkinSwap {
	private SkinSwap() {
	}

	private record Kept(Object name, int parts, ItemStack shown) {
	}

	/** By stack, while its name stays the same object and the same parts are on. */
	private static final Map<ItemStack, Kept> KNOWN = new WeakHashMap<>();
	private static long askedAt;
	private static int parts;

	private static final int ICONS = 1, PANES = 2, STAR = 4, MARKET = 8;
	/** The SkyBlock menu's item. */
	private static final String MENU_ID = "SKYBLOCK_MENU";

	/** Which parts are on right now, asked once a second (the server and the pack list are not looked at for every item). */
	private static int parts() {
		long now = System.currentTimeMillis();
		if (now - askedAt >= 1000 || now < askedAt) {
			askedAt = now;
			GlassConfig cfg = GlassConfig.get();
			// 4.34 (the owner): over Aetherion too - SkyGlass's icons are drawn on top of the pack's, each part with its switch
			int on = (cfg.skinMenuStar ? STAR : 0) | (cfg.skinMarket ? MARKET : 0) | (cfg.skinMenuIcons ? ICONS : 0) | (cfg.skinFiller ? PANES : 0);
			parts = on == 0 || !BoardReader.onHypixel() || !IconPack.selected() ? 0 : on; // 4.35: the pictures are a pack of their own
		}
		return parts;
	}

	/** A switch changed: looked at again at once. */
	public static void changed() {
		askedAt = 0;
	}

	/** The stack as it is drawn: the same one, or a copy that wears a SkyGlass icon. */
	public static ItemStack shown(ItemStack stack) {
		int on = parts();
		if (on == 0 || stack == null || stack.isEmpty()) return stack;
		Object name = stack.get(DataComponents.CUSTOM_NAME);
		if (name == null) return stack; // every menu button carries a name of its own
		Kept k = KNOWN.get(stack);
		if (k == null || k.name() != name || k.parts() != on) {
			String icon = icon(stack, on);
			ItemStack look = stack;
			if (icon != null) {
				look = stack.copy();
				look.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("skyglass", "gui/" + icon));
				// a chosen category shines: that stays the server's
				if (!icon.startsWith("cat_")) look.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
			}
			k = new Kept(name, on, look == stack ? null : look); // null: itself - a value must not hold its own key
			KNOWN.put(stack, k);
		}
		return k.shown() == null ? stack : k.shown();
	}

	/** Whether this is the SkyBlock menu's star and it wears the diamond (also outside inventory pictures, in the hand). */
	public static boolean menuStar(ItemStack stack) {
		return (parts() & STAR) != 0 && stack != null && !stack.isEmpty() && MENU_ID.equals(SbKey.idOf(stack));
	}

	private static String icon(ItemStack stack, int on) {
		String id = SbKey.idOf(stack);
		if (!id.isEmpty()) {
			if ((on & STAR) != 0 && MENU_ID.equals(id)) return "skyblock_menu";
			// 4.40 (the owner): the Booster Cookie itself wears the cookie icon - everywhere, also in the inventory and the markets
			return (on & ICONS) != 0 && "BOOSTER_COOKIE".equals(id) ? "cookie" : null;
		}
		String name = stack.getHoverName().getString();
		if (name.isBlank()) {
			return (on & PANES) != 0 && BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith("stained_glass_pane") ? "filler" : null;
		}
		// 5.2 (the owner): a step of a progress path ("Bestiary Milestone 7", "Level 290") keeps the game's pane - only the main buttons
		// wear icons; the progress menus draw it as a pipe (inventory/ProgressPipes)
		if (dev.skyglass.inventory.ProgressPipes.isStep(stack)) return null;
		String icon = SkinNames.of(name);
		// a skill still at level 0 has no level in its name ("Alchemy"): its lore says so
		if (icon == null) icon = SkinNames.atZero(name, dev.skyglass.data.ItemUtil.lore(stack));
		if (icon == null) return null;
		return (on & ICONS) != 0 || (on & MARKET) != 0 && SkinNames.market(icon) ? icon : null;
	}
}
