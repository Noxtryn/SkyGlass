package dev.skyglass.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;

/** Minimal single-line glass text field used for searching. */
public final class SearchField {
	public String text = "";
	public boolean focused;

	public void draw(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, float hover, String placeholder) {
		Glass.pill(g, x, y, w, h, focused, hover);
		int tx = x + 7;
		int ty = y + (h - font.lineHeight) / 2 + 1;
		if (text.isEmpty() && !focused) {
			Glass.text(g, font, placeholder, tx, ty, Glass.argb(0x90, 0xB8C4D6));
			return;
		}
		String fit = font.plainSubstrByWidth(text, w - 18, true);
		Glass.text(g, font, fit, tx, ty, 0xFFFFFFFF);
		if (focused && (System.currentTimeMillis() / 500) % 2 == 0) {
			int cx = tx + font.width(fit) + 1;
			g.fill(cx, ty - 1, cx + 1, ty + font.lineHeight - 1, Glass.argb(0xFF, GlassConfig.get().accent));
		}
	}

	/** Returns true if the key was consumed (always while focused, so hotkeys cannot fire while typing). */
	public boolean key(KeyEvent e) {
		if (!focused) {
			if (e.hasControlDown() && e.key() == InputConstants.KEY_F) {
				focused = true;
				return true;
			}
			return false;
		}
		Minecraft mc = Minecraft.getInstance();
		if (e.isEscape() || e.isConfirmation()) {
			focused = false;
		} else if (e.key() == InputConstants.KEY_BACKSPACE) {
			if (e.hasControlDown()) text = "";
			else if (!text.isEmpty()) text = text.substring(0, text.length() - 1);
		} else if (e.isPaste()) {
			String clip = mc.keyboardHandler.getClipboard();
			if (clip != null) text = (text + clip.replace('\n', ' ').strip());
			if (text.length() > 48) text = text.substring(0, 48);
		} else if (e.isCopy() || e.isCut()) {
			mc.keyboardHandler.setClipboard(text);
			if (e.isCut()) text = "";
		}
		return true;
	}

	public boolean chr(CharacterEvent e) {
		if (!focused) return false;
		if (e.isAllowedChatCharacter() && text.length() < 48) text += e.codepointAsString();
		return true;
	}
}
