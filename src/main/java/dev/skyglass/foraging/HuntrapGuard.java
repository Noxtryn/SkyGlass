package dev.skyglass.foraging;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Glass;
import dev.skyglass.util.Rx;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The Huntrap misclick guard (Hunting > Empty Huntrap: no click in the toolkit): in the Hunting Toolkit menu your own click on a Huntrap
 * whose text says it is empty is not sent, and that trap gets a red frame - so emptying the full traps never takes an empty one along.
 * Holding Ctrl clicks it anyway. It only ever stops a click of yours: nothing is clicked, placed or used by SkyGlass.
 * <p>
 * A trap is known by its SkyBlock id (RETIA_…, the five Huntraps) or its name. <b>Not checked on the server yet:</b> how the menu words
 * an empty trap is not known, so only plain wordings count ("Empty", "Status: Empty", "Caught: Nothing" …). Any other text: nothing is
 * stopped, nothing is framed. Read once per item, the menu asked once per screen.
 */
public final class HuntrapGuard {
	private HuntrapGuard() {
	}

	/**
	 * A text line of the trap that says nothing is in it: "Empty" alone, "Status: Empty" / "Caught: Nothing" (the key in front must be
	 * about what it caught - "Bait: None" is not one), or "Nothing caught yet" / "No shard captured".
	 */
	private static final Pattern EMPTY = Pattern.compile("(?i)^(?:empty"
			+ "|(?:status|state|contents?|captured|caught|trapped|holding|shard)\\s*:\\s*(?:empty|nothing|none|no shard)"
			+ "|(?:nothing|no shard) (?:captured|caught|trapped|inside)(?: yet)?)[.!]?$");
	private static final Map<ItemStack, Boolean> CACHE = new WeakHashMap<>();
	private static Screen screen;
	private static boolean toolkit;
	private static long notedAt;

	/** An empty Huntrap in one of the Hunting Toolkit's own slots (not your inventory below it). */
	private static boolean emptyTrap(Screen s, Slot slot) {
		if (s != screen) { // asked once per screen (the frame asks for every slot in every frame)
			screen = s;
			toolkit = s.getTitle().getString().contains("Hunting Toolkit");
		}
		if (!toolkit || slot == null || !slot.hasItem() || slot.container instanceof Inventory) return false;
		ItemStack st = slot.getItem();
		Boolean empty = CACHE.get(st);
		if (empty == null) {
			empty = read(st);
			CACHE.put(st, empty);
		}
		return empty;
	}

	private static boolean read(ItemStack st) {
		if (!SbKey.idOf(st).startsWith("RETIA_") && !Rx.noCodes(st.getHoverName().getString()).contains("Huntrap")) return false;
		for (String l : ItemUtil.lore(st)) if (EMPTY.matcher(Rx.noCodes(l).strip()).matches()) return true;
		return false;
	}

	/** Your click on this slot is not sent: an empty Huntrap in the toolkit, and Ctrl is not held. Says once in a while why. */
	public static boolean blocks(Screen s, Slot slot) {
		if (!GlassConfig.get().huntrapGuard || !emptyTrap(s, slot)) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.hasControlDown()) return false;
		long now = System.currentTimeMillis();
		if (now - notedAt > 1500) {
			notedAt = now;
			mc.gui.hud.setOverlayMessage(Component.literal("◆ Empty Huntrap - not clicked (hold Ctrl to click it)"), false);
		}
		return true;
	}

	/** The red frame around an empty Huntrap in the toolkit, after the item. */
	public static void paint(GuiGraphicsExtractor g, Screen s, Slot slot) {
		if (!GlassConfig.get().huntrapGuard || !emptyTrap(s, slot)) return;
		int c = 0xFFFF6A5C;
		Glass.begin(); // one element
		try {
			Glass.rect(g, slot.x - 1, slot.y - 1, slot.x + 17, slot.y, c);
			Glass.rect(g, slot.x - 1, slot.y + 16, slot.x + 17, slot.y + 17, c);
			Glass.rect(g, slot.x - 1, slot.y, slot.x, slot.y + 16, c);
			Glass.rect(g, slot.x + 16, slot.y, slot.x + 17, slot.y + 16, c);
		} finally {
			Glass.end(g);
		}
	}
}
