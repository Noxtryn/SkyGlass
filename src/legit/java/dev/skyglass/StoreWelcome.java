package dev.skyglass;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

/** The store edition's first start: what SkyGlass would send, and a plain yes or no. Esc means no. */
final class StoreWelcome extends Screen {
	private static final int W = 300, H_OFF = 1, H_ON = 2;
	private static final String[] TEXT = {
			"Online features: Roles, SkyGlass chat and name looks. If you turn them on, the SkyGlass service gets your Minecraft name and id "
					+ "(confirmed by Mojang - your session never leaves the game) and counts your play time with the mod.",
			"SkyGlass AI is separate and asks before your first question.",
			"Item data and prices are downloaded from public sources. Details: PRIVACY.md in the source code.",
			"You can change this any time in the settings under Roles."};
	private final Screen parent;
	private final Motion motion = new Motion();
	private final Texts texts = new Texts();
	private final Hits hits = new Hits();

	StoreWelcome(Screen parent) {
		super(Component.literal("Welcome to SkyGlass"));
		this.parent = parent;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (parent instanceof net.minecraft.client.gui.screens.TitleScreen) extractPanorama(g, partial); // no world behind it: the menu's own picture
		if (GlassConfig.get().blur) g.blurBeforeThisStratum();
		g.fillGradient(0, 0, width, height, 0x5A000000, 0x8A000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		motion.frame();
		hits.clear();
		int w = Math.min(W, width - 24), inner = w - 28;
		List<String> lines = new ArrayList<>();
		for (String t : TEXT) {
			lines.addAll(Texts.wrap(font, t, inner));
			lines.add("");
		}
		int h = 44 + lines.size() * 10 + 28;
		int x = (width - w) / 2, y = Math.max(8, (height - h) / 2);
		Glass.begin();
		try {
			Glass.window(g, x, y, w, h);
			texts.add("Welcome to SkyGlass", x + 14 + 28, y + 19, Ui.LABEL);
			int ty = y + 44;
			for (String l : lines) {
				if (!l.isEmpty()) texts.add(l, x + 14, ty, Ui.SECONDARY);
				ty += 10;
			}
			int bw = (w - 36) / 2, by = y + h - 28;
			Controls.button(g, font, texts, x + 12, by, bw, 18, "Keep them off", Controls.Style.GRAY, motion.fade("off", in(mx, my, x + 12, by, bw, 18), 10f), 1f);
			hits.add(x + 12, by, bw, 18, H_OFF, 0, null);
			Controls.button(g, font, texts, x + w - 12 - bw, by, bw, 18, "Turn them on", Controls.Style.FILLED, motion.fade("on", in(mx, my, x + w - 12 - bw, by, bw, 18), 10f), 1f);
			hits.add(x + w - 12 - bw, by, bw, 18, H_ON, 0, null);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		dev.skyglass.gui.Logo.draw(g, x + 14, y + 13, 20);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		int i = hits.find(e.x(), e.y());
		if (i < 0) return super.mouseClicked(e, doubleClick);
		answer(hits.kind(i) == H_ON);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (e.key() == InputConstants.KEY_ESCAPE) answer(false);
		return true;
	}

	private void answer(boolean on) {
		GlassConfig c = GlassConfig.get();
		c.rolesOnline = on;
		c.storeAsked = true;
		GlassConfig.save();
		minecraft.gui.setScreen(parent);
	}

	private static boolean in(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}
}
