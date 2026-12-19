package dev.skyglass.rift;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.gui.SlotText;
import dev.skyglass.util.Rx;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class RiftMenus {
	private RiftMenus() {}
	public static boolean draw(Screen screen, GuiGraphicsExtractor g, Slot slot) {
		if (screen == null || !slot.hasItem() || !dev.skyglass.board.BoardReader.onHypixel()) return false;
		String menu = Rx.noCodes(screen.getTitle().getString()).strip();
		var c = GlassConfig.get();
		int id = slot.getContainerSlot();
		boolean player = slot.container instanceof Inventory;
		if (c.riftHack && !player && (menu.equals("Hacking") || menu.equals("Hacking (As seen on CSI)"))) {
			int target = RiftLogic.hackTarget(id);
			if (target < 0 || slot.container.getContainerSize() <= target) return false;
			String key = name(slot.container.getItem(target));
			if (key.isBlank() || !key.equals(name(slot.getItem()))) return false;
			frame(g, slot, id == 11 + 10 * (target - 2) ? 0xFF66F6AC : 0xFFFFCF61);
			return true;
		}
		// #full
		if (!player && c.riftTerminals && dev.skyglass.world.Soft.on() && menu.equals("Hacked Terminal Color Picker")) {
			String color = RiftMarks.closestColor();
			if (!color.isEmpty() && ItemUtil.lore(slot.getItem()).stream().anyMatch(line -> Rx.noCodes(line).contains(color))) {
				frame(g, slot, 0xFF66F6AC);
				return true;
			}
		}
		// #end
		boolean transfer = c.riftTransfer && menu.contains("Rift Transfer");
		boolean guide = c.riftGuide && !player && (menu.contains("Rift Guide") || RiftRun.here() && menu.contains("Guide"));
		if (!transfer && !guide) return false;
		var lore = ItemUtil.lore(slot.getItem()).stream().map(Rx::noCodes).toList();
		if (transfer) {
			if (lore.stream().noneMatch(RiftLogic::transferable)) return false;
			frame(g, slot, 0xFF78DFFF);
			return true;
		}
		String badge = RiftLogic.guide(lore);
		if (badge.isEmpty()) return false;
		int color = badge.equals("GET") || badge.equals("OK") ? 0xFF68EFB6 : 0xFFFFCB67;
		frame(g, slot, color);
		SlotText.drawLabel(g, badge, color, slot.x - 1, slot.y - 1);
		return true;
	}
	private static String name(ItemStack stack) { return Rx.noCodes(ItemUtil.name(stack)).strip(); }
	private static void frame(GuiGraphicsExtractor g, Slot slot, int color) {
		int x = slot.x, y = slot.y;
		g.fill(x - 1, y - 1, x + 17, y, color);
		g.fill(x - 1, y + 16, x + 17, y + 17, color);
		g.fill(x - 1, y, x, y + 16, color);
		g.fill(x + 16, y, x + 17, y + 16, color);
	}
}
