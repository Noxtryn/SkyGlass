package dev.skyglass.ai;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** The small sheet behind Settings > AI Tools > SkyGlass AI > "Pet's name": one word (letters, digits), Enter saves, Esc closes. */
public final class PetNameScreen extends Screen {
	private static final int W = 230, H = 104, H_CANCEL = 1, H_SAVE = 2;
	private final Screen parent;
	private final Motion motion = new Motion();
	private final Texts texts = new Texts();
	private final Hits hits = new Hits();
	private String text;
	private String error = "";

	public PetNameScreen(Screen parent) {
		super(Component.literal("Pet's name"));
		this.parent = parent;
		this.text = AgentPet.name();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (GlassConfig.get().blur) g.blurBeforeThisStratum();
		g.fillGradient(0, 0, width, height, 0x5A000000, 0x8A000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		motion.frame();
		hits.clear();
		int x = (width - W) / 2, y = (height - H) / 2 - 10, fw = W - 28;
		boolean caret = (System.currentTimeMillis() / 530) % 2 == 0;
		Glass.begin();
		try {
			Glass.shadow(g, x, y, W, H, 12, 8, 0x90);
			Glass.round(g, x, y, W, H, 12, 0xFA2C2C30, 0xFC242428);
			Glass.outline(g, x, y, W, H, 12, 0x26FFFFFF);
			String title = "The pet's name";
			texts.add(title, x + (W - font.width(title)) / 2, y + 12, Ui.LABEL);
			String hint = error.isEmpty() ? "You call it with \"hey " + (text.isBlank() ? "…" : text) + " …\" in the chat" : error;
			texts.add(Texts.fit(font, hint, fw), x + 14, y + 28, error.isEmpty() ? Ui.SECONDARY : Ui.argb(0xFF, Ui.ORANGE));
			int fy = y + 42;
			Glass.round(g, x + 14, fy, fw, 18, Ui.R_CONTROL, Ui.CONTROL_HOT);
			Glass.outline(g, x + 13, fy - 1, fw + 2, 20, Ui.R_CONTROL + 1, Ui.argb(0x90, Ui.accent()));
			texts.add(text, x + 21, fy + 5, Ui.LABEL);
			if (caret) {
				int cx = x + 21 + font.width(text) + 1;
				Glass.rect(g, cx, fy + 4, cx + 1, fy + 14, Ui.argb(0xD0, Ui.accent()));
			}
			int bw = (W - 30) / 2, by = y + H - 28;
			Controls.button(g, font, texts, x + 12, by, bw, 18, "Cancel", Controls.Style.GRAY, motion.fade("c", in(mx, my, x + 12, by, bw, 18), 10f), 1f);
			hits.add(x + 12, by, bw, 18, H_CANCEL, 0, null);
			Controls.button(g, font, texts, x + W - 12 - bw, by, bw, 18, "Save", Controls.Style.FILLED, motion.fade("s", in(mx, my, x + W - 12 - bw, by, bw, 18), 10f), 1f);
			hits.add(x + W - 12 - bw, by, bw, 18, H_SAVE, 0, null);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		int i = hits.find(e.x(), e.y());
		if (i < 0) return super.mouseClicked(e, doubleClick);
		if (hits.kind(i) == H_SAVE) save();
		else onClose();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (k == InputConstants.KEY_ESCAPE) onClose();
		else if (e.isConfirmation()) save();
		else if (k == InputConstants.KEY_BACKSPACE && !text.isEmpty()) text = e.hasControlDown() ? "" : text.substring(0, text.length() - 1);
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		for (int cp : e.codepointAsString().codePoints().toArray()) {
			if ((Character.isLetterOrDigit(cp) || cp == '_' || cp == '-') && text.length() < 16) text += new String(Character.toChars(cp));
		}
		error = "";
		return true;
	}

	private void save() {
		String n = text.strip();
		if (n.length() < 2) {
			error = "At least two letters.";
			return;
		}
		GlassConfig.get().aiPetName = n;
		GlassConfig.save();
		onClose();
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent instanceof dev.skyglass.settings.SettingsScreen s ? s.reopened() : parent);
	}

	private static boolean in(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}
}
