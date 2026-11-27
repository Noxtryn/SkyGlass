package dev.skyglass.board;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;

/** Registers what the board needs from the game besides the sidebar: chat and action bar lines, and the Heart of the Mountain menu. */
public final class BoardHooks {
	private BoardHooks() {
	}

	private static long lastHotm;

	public static void init() {
		BoardTracker.init(GlassConfig.dir().resolve("board-state.json"));
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			try {
				if (!overlay && !BoardReader.isDemo()) BoardTracker.onMessage(message.getString(), false); // action bar lines come through HudMixin
			} catch (Throwable ignored) {
				// a odd message must never break chat
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(BoardHooks::tick);
	}

	/** Maxwell's menu (power, tunings), the bag menu (selected power) and the quiver menu (active arrow). */
	private static void menus(AbstractContainerScreen<?> screen, String title) {
		List<Slot> slots = screen.getMenu().slots;
		int chest = Math.max(0, slots.size() - 36); // the last 36 slots are the player's own inventory
		java.util.Map<Integer, MenuData.Item> items = new java.util.HashMap<>();
		List<String> all = new java.util.ArrayList<>();
		for (int i = 0; i < chest; i++) {
			ItemStack stack = slots.get(i).getItem();
			if (stack.isEmpty()) continue;
			List<String> lore = ItemUtil.lore(stack);
			items.put(i, new MenuData.Item(ItemUtil.name(stack), lore));
			all.addAll(lore);
		}
		if (title.contains("thaumaturgy")) BoardTracker.onThaumaturgy(items);
		else if (title.equals("stats tuning")) BoardTracker.onStatsTuning(items);
		else if (title.equals("quiver")) BoardTracker.onQuiver(all);
		else {
			for (MenuData.Item it : items.values()) {
				if (it.name().toLowerCase(Locale.ROOT).contains("accessory bag")) {
					BoardTracker.onBags(it.lore());
					return;
				}
			}
		}
	}

	private static void tick(Minecraft mc) {
		if (BoardReader.isDemo() || !(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)) return;
		long now = System.currentTimeMillis();
		if (now - lastHotm < 400) return;
		String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
		if (title.contains("accessory bag thaumaturgy") || title.equals("stats tuning") || title.equals("your bags") || title.equals("quiver")) {
			lastHotm = now;
			menus(screen, title);
			return;
		}
		if (!title.contains("heart of the mountain")) return;
		lastHotm = now;
		for (Slot slot : screen.getMenu().slots) {
			ItemStack stack = slot.getItem();
			if (stack.isEmpty() || !ItemUtil.name(stack).toLowerCase(Locale.ROOT).contains("heart of the mountain")) continue;
			List<String> lore = ItemUtil.lore(stack);
			if (!lore.isEmpty()) BoardTracker.onHotmLore(lore);
			return;
		}
	}
}
