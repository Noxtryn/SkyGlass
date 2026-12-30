package dev.skyglass.data;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import java.util.Locale;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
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
	private static final String LABEL = "Chest value ";

	/**
	 * What one screen's label shows, worked out again when the menu changes and once a second (for prices) - 1.56.29: every item was
	 * valued and every name read in every frame.
	 */
	private static final class Shown {
		int state = Integer.MIN_VALUE;
		long at;
		/** The value as written ("1.2M"), null when there is no label. */
		String value;
		int width;
	}

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?> cs)) return;
			String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
			boolean wanted = false;
			for (String t : TITLES) wanted |= title.contains(t);
			if (!wanted) return;
			Shown shown = new Shown();
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (!GlassConfig.get().chestValue || mc.player == null) return;
				Font font = mc.font;
				long now = System.currentTimeMillis();
				int st = cs.getMenu().getStateId();
				if (st != shown.state || now - shown.at > 1000) {
					shown.state = st;
					shown.at = now;
					shown.value = value(mc, cs);
					shown.width = shown.value == null ? 0 : font.width(LABEL) + font.width(shown.value) + 14;
				}
				if (shown.value == null) return;
				int tw = shown.width;
				int x = (s.width - tw) / 2, y = 4;
				GlassKit.sheet(g, x, y, tw, 16, 7);
				Glass.text(g, font, LABEL, x + 7, y + 4, 0xFFE4EAF4);
				Glass.text(g, font, shown.value, x + 7 + tw - 14 - font.width(shown.value), y + 4, 0xFFFFC94A);
			});
		});
	}

	/** The chest's value as written, or null: nothing of value, or a reward chest (a dungeon / Kuudra one has its own card). */
	private static String value(Minecraft mc, AbstractContainerScreen<?> cs) {
		if (GlassConfig.get().rewardChestProfit) {
			for (Slot slot : cs.getMenu().slots) {
				if (slot.container != mc.player.getInventory() && slot.hasItem() && slot.getItem().getHoverName().getString().contains("Open Reward Chest")) return null;
			}
		}
		double total = 0;
		for (Slot slot : cs.getMenu().slots) {
			if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
			total += ItemValue.stack(slot.getItem());
		}
		return total < 1 ? null : Prices.fmt(total);
	}
}
