package dev.skyglass.tooltip;

import dev.skyglass.data.Rarity;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Letters;
import dev.skyglass.gui.Theme;
import dev.skyglass.look.Easel;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A tooltip in the pictures of a menu: where the game would put it, right of the mouse. */
public final class Tips {
	private Tips() {
	}

	public static void draw(Easel e, List<Component> lines, ItemStack stack, int mx, int my) {
		if (lines.isEmpty()) return;
		int was = Letters.beginGame();
		try {
			TipCard c = TipCards.make(e.font(), lines.stream().map(TipLine::of).toList(), stack, null, e.guiHeight());
			int w = c.getWidth(e.font()), h = c.getHeight(e.font()) - 2, x = mx + 12, y = Math.max(6, Math.min(my - 12, e.guiHeight() - h - 6));
			if (x + w + 6 > e.guiWidth()) x = Math.max(6, mx - 16 - w);
			if (Theme.classic()) {
				e.fill(x - 4, y - 4, x + w + 4, y + h + 4, 0xF0100010);
				e.outline(x - 4, y - 4, w + 8, h + 8, 0x905000FF);
			} else GlassKit.tooltip(e, x - 4, y - 4, w + 8, h + 8, stack == null || stack.isEmpty() ? -1 : Rarity.colorOf(stack));
			c.extractText(e, e.font(), x, y);
			c.extractImage(e.font(), x, y, w, h, e);
		} finally {
			Letters.end(was);
		}
	}
}
