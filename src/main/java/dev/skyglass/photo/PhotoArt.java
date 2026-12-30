package dev.skyglass.photo;

import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Theme;
import dev.skyglass.gui.Tone;
import dev.skyglass.tooltip.TipCards;
import dev.skyglass.ui.Texts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** One photo with everything around it. The small one in the window and the one that is kept are drawn by the same lines, only in another size. */
final class PhotoArt {
	private PhotoArt() {
	}

	static final String[] FRAMES = {"None", "Line", "Print"}, SHAPES = {"Full", "1:1", "4:5"};
	private static final int PAPER = 0xFFF5F2EC, INK = 0xFF2A2B30, FAINT = 0xFF85868C;

	/** How it is to look. */
	static final class Look {
		int look, frame, shape;
		float light;
		boolean card = true, place = true;
	}

	/** The outer size for a screen of this size. */
	static int width(int shape, int sw, int sh) {
		return shape == 0 ? sw : Math.min(sw, Math.round(shape == 1 ? sh : sh * 0.8f));
	}

	/** Draws it at 0, 0, {@code w} × {@code h} large; {@code tw, th}: the texture's size. */
	static void draw(GuiGraphicsExtractor g, Font font, Identifier picture, int tw, int th, int w, int h, Look l, ItemStack item, String place, String date) {
		Tone.pause(); // a photo is no window: the same in both modes
		try {
			boolean print = l.frame == 2;
			int edge = print ? Math.round(h * 0.035f) : 0, foot = print ? Math.round(h * 0.115f) : 0;
			int pw = w - 2 * edge, ph = h - edge - Math.max(edge, foot);
			if (print) g.fill(0, 0, w, h, PAPER);
			// filled, never stretched: what is too much is cut off at both sides alike
			float k = Math.min(tw / (float) pw, th / (float) ph);
			int uw = Math.max(1, Math.round(pw * k)), vh = Math.max(1, Math.round(ph * k));
			g.blit(RenderPipelines.GUI_TEXTURED, picture, edge, edge, (tw - uw) / 2f, (th - vh) / 2f, pw, ph, uw, vh, tw, th, 0xFFFFFFFF);
			boolean words = l.place && !place.isEmpty();
			if (print) {
				if (words) {
					Glass.textScaled(g, font, Texts.fit(font, place, Math.round(pw / 1.3f)), edge + 2, h - foot + (foot - 22) / 2f, 1.3f, INK);
					g.text(font, date, edge + 2, h - foot + (foot - 22) / 2 + 14, FAINT, false);
				}
				String mark = "SkyGlass";
				g.text(font, mark, w - edge - 2 - font.width(mark), h - foot + (foot - 22) / 2 + 14, FAINT, false);
			} else {
				if (words) {
					g.fillGradient(0, h - 64, w, h, 0x00000000, 0x9A000000);
					int in = l.frame == 1 ? 20 : 12;
					Glass.textScaled(g, font, Texts.fit(font, place, Math.round((w - 2 * in) / 1.4f)), in, h - in - 23, 1.4f, 0xFFFFFFFF);
					g.text(font, date, in, h - in - 8, 0xFFD3D8E2, false);
				}
				if (l.frame == 1) Glass.stroke(g, 9, 9, w - 18, h - 18, Theme.classic() ? 0 : 7, 2f, (x, y) -> 0xD8FFFFFF);
			}
			if (l.card && !item.isEmpty()) card(g, font, item, w - edge - (print ? 8 : l.frame == 1 ? 20 : 12), edge + ph - (print ? 8 : l.frame == 1 ? 20 : 12), pw, ph);
		} finally {
			Tone.resume();
		}
	}

	/** An item's tooltip, name first. */
	static java.util.function.Function<ItemStack, List<Component>> lines = s -> Screen.getTooltipFromItem(Minecraft.getInstance(), s);
	private static ItemStack of = ItemStack.EMPTY;
	private static List<ClientTooltipComponent> parts = List.of();

	/** The item as its tooltip tells of it, its lower right corner at {@code right, bottom}: never more than half as wide and three quarters as high as the photo. */
	private static void card(GuiGraphicsExtractor g, Font font, ItemStack item, int right, int bottom, int pw, int ph) {
		if (of != item) {
			of = item;
			List<ClientTooltipComponent> made = new ArrayList<>();
			for (Component c : lines.apply(item)) made.add(ClientTooltipComponent.create(c.getVisualOrderText()));
			parts = made;
		}
		List<ClientTooltipComponent> list = TipCards.swap(parts, item);
		int w = 0, h = list.size() == 1 ? -2 : 0;
		for (ClientTooltipComponent c : list) {
			w = Math.max(w, c.getWidth(font));
			h += c.getHeight(font);
		}
		if (w <= 0 || h <= 0) return;
		float k = Math.min(1f, Math.min(pw * 0.5f / (w + 10), ph * 0.75f / (h + 10)));
		g.pose().pushMatrix();
		try {
			g.pose().translate(right - (w + 5) * k, bottom - (h + 5) * k);
			g.pose().scale(k, k);
			GlassKit.tooltip(g, -4, -4, w + 8, h + 8, rarity(item));
			int y = 0;
			for (ClientTooltipComponent c : list) {
				c.extractText(g, font, 0, y);
				y += c.getHeight(font);
			}
			y = 0;
			for (ClientTooltipComponent c : list) {
				c.extractImage(font, 0, y, w, h, g);
				y += c.getHeight(font);
			}
		} finally {
			g.pose().popMatrix();
		}
	}

	private static int rarity(ItemStack item) {
		return dev.skyglass.data.Rarity.colorOf(item);
	}
}
