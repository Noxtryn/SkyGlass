package dev.skyglass.overlay;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A storage window out of the pieces every overlay is made of, for the pictures of the themes (look/LookTest). */
public final class OverlaySample {
	private OverlaySample() {
	}

	public static void paint(GuiGraphicsExtractor g, Font font) {
		Item[] items = {Items.DIAMOND, Items.ENDER_PEARL, Items.WHEAT, Items.CARROT, Items.IRON_INGOT, Items.GOLD_INGOT, Items.BONE, Items.STRING, Items.EMERALD, Items.REDSTONE, Items.COAL, Items.FEATHER};
		int w = 372, h = 252, x = 60, y = 60, cell = 18;
		OverlayStyle.window(g, x, y, w, h);
		OverlayStyle.header(g, font, x, y, w, new ItemStack(Items.ENDER_CHEST), "Storage", "18 pages · 1,024 items", false);
		int top = OverlayStyle.controlY(y);
		OverlayStyle.field(g, x + w - 122, top, 112, OverlayStyle.CONTROL, true, 0f);
		g.text(font, "drill", x + w - 105, top + 4, 0xFFFFFFFF, dev.skyglass.gui.Theme.classic());
		for (int c = 0; c < 4; c++) {
			int cx = x + 10 + c % 2 * 178, cy = y + 42 + c / 2 * 84;
			OverlayStyle.card(g, cx, cy, 172, 78, c == 1 ? 1f : 0f, c == 0, 0);
			g.text(font, OverlayStyle.words("Ender Chest " + (c + 1), c == 0, dev.skyglass.config.GlassConfig.get().accent & 0xFFFFFF), cx + 6, cy + 6, 0xFFFFFFFF, false);
			for (int i = 0; i < 27; i++) {
				int sx = cx + 5 + i % 9 * cell, sy = cy + 19 + i / 9 * cell;
				OverlayStyle.slot(g, sx, sy, cell - 1, cell - 1, c == 1 && i == 4 ? 1f : 0f);
				if ((i * 7 + c * 5) % 3 != 0) g.item(new ItemStack(items[(i + c * 3) % items.length]), sx + 1, sy + 1);
			}
		}
		OverlayStyle.button(g, font, x + 96, y + h - 30, 50, 16, "Edit", false, 0f);
		OverlayStyle.button(g, font, x + 150, y + h - 30, 70, 16, "Sacks", true, 0f);
		OverlayStyle.button(g, font, x + 224, y + h - 30, 50, 16, "Bank", false, 1f);
		OverlayStyle.scrollbar(g, x + w - 6, y + 42, 162, y + 60, 50, false);
	}
}
