package dev.skyglass.data;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import java.util.Locale;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

/**
 * The value of what a chest holds, in a small glass label at the top of the screen: storage (chests, backpacks, ender chest), minions, loot
 * and reward chests, sacks. Every item is counted at its estimated value ({@link ItemValue}); your own inventory below it is not.
 */
public final class ChestValue {
	private ChestValue() {
	}

	private static final String[] TITLES = {"chest", "backpack", "minion", "loot", "sack", "storage", "rewards", "vault"};

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?> cs)) return;
			String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
			boolean wanted = false;
			for (String t : TITLES) wanted |= title.contains(t);
			if (!wanted) return;
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (!GlassConfig.get().chestValue || mc.player == null) return;
				// a dungeon / Kuudra reward chest has its own card (value, cost, profit)
				if (GlassConfig.get().rewardChestProfit) {
					for (Slot slot : cs.getMenu().slots) {
						if (slot.container != mc.player.getInventory() && slot.hasItem() && slot.getItem().getHoverName().getString().contains("Open Reward Chest")) return;
					}
				}
				double total = 0;
				for (Slot slot : cs.getMenu().slots) {
					if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
					total += ItemValue.stack(slot.getItem());
				}
				if (total < 1) return;
				Font font = mc.font;
				String a = "Chest value ", b = Prices.fmt(total);
				int tw = font.width(a) + font.width(b) + 14;
				int x = (s.width - tw) / 2, y = 4;
				GlassKit.pane(g, x, y, tw, 16, 7);
				Glass.text(g, font, a, x + 7, y + 4, 0xFFE4EAF4);
				Glass.text(g, font, b, x + 7 + font.width(a), y + 4, 0xFFFFC94A);
			});
		});
	}
}
