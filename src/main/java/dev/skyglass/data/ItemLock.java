package dev.skyglass.data;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Locked items: press L over an item in the inventory or a menu to lock or unlock it. A locked item shows a small diamond in its corner.
 * It can be moved, swapped and put into storage like any other - it just cannot be thrown away: not with the drop key, not by clicking
 * it out of the window, and when a menu closes while it hangs on the cursor it is put back first.
 *
 * <p>An item is known by its own SkyBlock id (uuid) when it has one, else by its kind: locking one stack of a kind then locks all of it.
 */
public final class ItemLock {
	private ItemLock() {
	}

	private static final Set<String> LOCKED = new HashSet<>();
	private static Path file;

	public static void init() {
		file = FabricLoader.getInstance().getConfigDir().resolve("skyglass").resolve("locks.json");
		try {
			if (Files.exists(file)) {
				Set<String> s = new Gson().fromJson(Files.readString(file, StandardCharsets.UTF_8), new TypeToken<Set<String>>() { }.getType());
				if (s != null) LOCKED.addAll(s);
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Item locks could not be read: {}", e.toString());
		}
	}

	private static String key(ItemStack s) {
		if (s == null || s.isEmpty()) return null;
		CompoundTag t = SbKey.data(s);
		if (t != null) {
			String uuid = t.getStringOr("uuid", "");
			if (!uuid.isEmpty()) return "u:" + uuid;
			String id = t.getStringOr("id", "");
			if (!id.isEmpty()) return "i:" + id;
		}
		return "n:" + s.getItem() + "|" + s.getHoverName().getString();
	}

	public static boolean locked(ItemStack s) {
		if (!GlassConfig.get().itemLock) return false;
		if (inLockedSlot(s)) return true;
		if (LOCKED.isEmpty()) return false;
		String k = key(s);
		return k != null && LOCKED.contains(k);
	}

	/** Whether hotbar slot {@code index} (0-8) is locked: whatever lies in it cannot be thrown away or sold (5.2). */
	public static boolean slotLocked(int index) {
		return index >= 0 && index < 9 && (GlassConfig.get().hotbarLocks >> index & 1) != 0;
	}

	/** Ctrl + L over a hotbar slot: lock the slot itself, or unlock it. */
	public static void toggleSlot(int index) {
		if (index < 0 || index >= 9) return;
		GlassConfig c = GlassConfig.get();
		c.hotbarLocks ^= 1 << index;
		GlassConfig.save();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) dev.skyglass.sound.Tones.play(slotLocked(index) ? net.minecraft.sounds.SoundEvents.IRON_DOOR_CLOSE : net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN, 0.8f, 1.2f);
	}

	/** Whether this very stack lies in a locked hotbar slot. */
	private static boolean inLockedSlot(ItemStack s) {
		int locks = GlassConfig.get().hotbarLocks;
		if (locks == 0 || s == null || s.isEmpty()) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return false;
		var inventory = mc.player.getInventory();
		for (int i = 0; i < 9; i++) if ((locks >> i & 1) != 0 && inventory.getItem(i) == s) return true;
		return false;
	}

	/** The mark of a locked hotbar slot: a short line under it, also while the slot is empty. */
	public static void markSlot(GuiGraphicsExtractor g, int x, int y) {
		dev.skyglass.gui.Glass.rect(g, x + 4, y + 16, x + 12, y + 17, 0xFFE8F4FF);
	}

	/** L over an item: lock it, or unlock it. */
	public static void toggle(ItemStack s) {
		String k = key(s);
		if (k == null) return;
		boolean now = LOCKED.add(k);
		if (!now) LOCKED.remove(k);
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, new Gson().toJson(LOCKED), StandardCharsets.UTF_8);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Item locks could not be saved: {}", e.toString());
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			if (now) dev.skyglass.sound.Tones.play(net.minecraft.sounds.SoundEvents.IRON_DOOR_CLOSE, 0.9f, 1.5f); // a lock clicking shut
			else dev.skyglass.sound.Tones.play(net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN, 0.7f, 1.7f);
		}
	}

	/** Told once in a while why nothing happened. */
	/**
	 * A menu where a click on an item of your inventory gives it away (1.56.4): an NPC shop (its "Click items in your inventory to sell"
	 * line), a salvage menu or an auction. A locked item is not clicked there. 5.2 (the owner): not in a trade with a player any more -
	 * you must be able to trade, and a trade is only done when both sides accept it.
	 */
	public static boolean sellingMenu(net.minecraft.client.gui.screens.Screen s) {
		if (!(s instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> cs)) return false;
		String t = s.getTitle().getString();
		if (t.startsWith("You ")) return false; // 5.2: a trade - nothing is held back there
		if (t.contains("Salvage") || t.equals("Create Auction") || t.equals("Create BIN Auction")) return true; // 5.2: auctions too
		for (net.minecraft.world.inventory.Slot sl : cs.getMenu().slots) {
			if (sl.container instanceof net.minecraft.world.entity.player.Inventory || !sl.hasItem()) continue;
			for (String l : ItemUtil.lore(sl.getItem())) if (l.contains("Click items in your inventory to sell")) return true;
		}
		return false;
	}

	public static void refused() {
		Minecraft mc = Minecraft.getInstance();
		long t = System.currentTimeMillis();
		if (mc.player == null || t - lastNote < 1500) return;
		lastNote = t;
		mc.gui.hud.setOverlayMessage(Component.literal("◆ Locked item - press L over it to unlock"), false);
	}

	private static long lastNote;

	/** The mark: a small cut diamond in the upper right corner of the slot (x, y are the slot's corner): dark rim, light crown, deeper point. */
	public static void mark(GuiGraphicsExtractor g, int x, int y) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("slot.ItemLock.mark");
		int ox = x + 9, oy = y;
		int[][] rows = {{1, 5}, {0, 6}, {1, 5}, {2, 4}, {3, 3}}; // from column .. to column, per line
		for (int i = 0; i < rows.length; i++) g.fill(ox + rows[i][0] - 1, oy + i - 1, ox + rows[i][1] + 2, oy + i + 2, 0xE0061C2A); // rim
		int[] shade = {0xFFD6FBFF, 0xFF7FE9FA, 0xFF45C6E8, 0xFF2A9FCC, 0xFF1C7FB0};
		for (int i = 0; i < rows.length; i++) g.fill(ox + rows[i][0], oy + i, ox + rows[i][1] + 1, oy + i + 1, shade[i]);
		g.fill(ox + 3, oy + 1, ox + 4, oy + 4, 0x70FFFFFF); // the middle facet
		g.fill(ox + 1, oy + 1, ox + 3, oy + 2, 0xFFFFFFFF); // a glint
		g.fill(ox + 5, oy + 2, ox + 6, oy + 3, 0xFF1C7FB0);
	}
}
