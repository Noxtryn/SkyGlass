package dev.skyglass.fishing;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/**
 * A rare sea creature makes an entrance: the edges of the screen glow in its rarity colour, two shock waves run out from the middle, and
 * its name builds up letter by letter, each one popping in, over a "RARE CATCH" pill. Two and a half seconds, then it fades.
 */
public final class RareCatchFx {
	private RareCatchFx() {
	}

	private static String name, sub;
	private static int color;
	private static long start;
	private static final long MS = 2600;

	public static boolean play(String creature, int rgb, String rarity, boolean doubleHook) {
		if (!GlassConfig.get().fishingCinematic || !dev.skyglass.gui.LuckShow.on()) return false; // archived: the plain title says it
		if (!dev.skyglass.gui.Fx.full()) { // minimal: the name as one line, no glowing edges or shock waves
			dev.skyglass.gui.LuckShow.line(creature.toUpperCase(Locale.ROOT), (doubleHook ? "Double hook  ·  " : "") + rarity, rgb, null, 0, true, false);
			Minecraft mc0 = Minecraft.getInstance();
			if (mc0.player != null) mc0.player.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1f);
			return true;
		}
		name = creature.toUpperCase(Locale.ROOT);
		sub = (doubleHook ? "DOUBLE HOOK  ·  " : "") + rarity;
		color = rgb & 0xFFFFFF;
		start = System.currentTimeMillis();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			mc.player.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
			mc.player.playSound(SoundEvents.BEACON_ACTIVATE, 0.6f, 1.4f);
		}
		return true;
	}

	private static float backOut(float t) {
		float c1 = 1.70158f, c3 = c1 + 1;
		return 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
	}

	private static long doubleAt, capAt;

	/** The sea creature cap is reached (or they stood five minutes): the edges pulse red three times. */
	public static void capWarning() {
		if (!GlassConfig.get().fishingCinematic || dev.skyglass.gui.Fx.none()) return;
		if (!dev.skyglass.gui.Fx.full()) {
			dev.skyglass.gui.LuckShow.alert("SEA CREATURE CAP", "", 0xFF5555);
			return;
		}
		capAt = System.currentTimeMillis();
	}

	private static void renderCap(GuiGraphicsExtractor g) {
		long el = System.currentTimeMillis() - capAt;
		if (capAt == 0 || el > 1800) return;
		int w = g.guiWidth(), h = g.guiHeight();
		float beat = (float) Math.abs(Math.sin(el / 600.0 * Math.PI));
		int a = (int) (0x90 * beat * (1 - el / 1800f));
		int edge = Math.round(Math.min(w, h) * 0.1f);
		g.fillGradient(0, 0, w, edge, (a << 24) | 0xFF3030, 0x00FF3030);
		g.fillGradient(0, h - edge, w, h, 0x00FF3030, (a << 24) | 0xFF3030);
		for (int i = 0; i < edge; i += 2) {
			int sa = (int) (a * (1f - i / (float) edge) * (1f - i / (float) edge));
			g.fill(i, 0, i + 2, h, (sa << 24) | 0xFF3030);
			g.fill(w - i - 2, 0, w - i, h, (sa << 24) | 0xFF3030);
		}
	}

	/** A double hook: "DOUBLE HOOK" pops at the crosshair with two aqua rings. */
	public static void doubleHook() {
		if (!GlassConfig.get().fishingCinematic || dev.skyglass.gui.Fx.none()) return;
		if (!dev.skyglass.gui.Fx.full()) {
			dev.skyglass.gui.LuckShow.flash("DOUBLE HOOK", "", 0x55FFFF);
			Minecraft mc0 = Minecraft.getInstance();
			if (mc0.player != null) mc0.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.7f, 1.8f);
			return;
		}
		doubleAt = System.currentTimeMillis();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) mc.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.7f, 1.8f);
	}

	private static void renderDouble(GuiGraphicsExtractor g) {
		long el = System.currentTimeMillis() - doubleAt;
		if (doubleAt == 0 || el > 1100) return;
		Font font = Minecraft.getInstance().font;
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f;
		float t = el / 1100f;
		for (int k = 0; k < 2; k++) {
			float q = (el - k * 150) / 700f;
			if (q > 0 && q < 1) Fx.sprite(g, Fx.RING, cx, cy, 30 + q * 120, 0x55FFFF, 0.8f * (1 - q));
		}
		float pop = el < 220 ? backOut(el / 220f) : 1f;
		float a = t > 0.75f ? (1 - t) / 0.25f : 1f;
		g.pose().pushMatrix();
		g.pose().translate(cx, cy - 34 - t * 10);
		g.pose().scale(2.4f * pop, 2.4f * pop);
		String s = "DOUBLE HOOK";
		g.text(font, s, -font.width(s) / 2, -4, Glass.mulAlpha(0xFF55FFFF, a), true);
		g.pose().popMatrix();
	}

	public static void render(GuiGraphicsExtractor g) {
		renderCap(g);
		renderDouble(g);
		if (name == null) return;
		long el = System.currentTimeMillis() - start;
		if (el >= MS) {
			name = null;
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		int w = g.guiWidth(), h = g.guiHeight();
		float fade = el > MS - 400 ? (MS - el) / 400f : 1f;
		// the edges glow, beating twice
		float beat = el < 1200 ? 0.6f + 0.4f * (float) Math.abs(Math.sin(el / 1200.0 * Math.PI * 2)) : 0.6f;
		int edge = Math.round(Math.min(w, h) * 0.12f);
		int a = (int) (0xB0 * beat * fade);
		int strong = (a << 24) | color, none = color;
		g.fillGradient(0, 0, w, edge, strong, none);
		g.fillGradient(0, h - edge, w, h, none, strong);
		for (int i = 0; i < edge; i += 2) { // the sides, in strips
			int sa = (int) (a * (1f - i / (float) edge) * (1f - i / (float) edge));
			g.fill(i, 0, i + 2, h, (sa << 24) | color);
			g.fill(w - i - 2, 0, w - i, h, (sa << 24) | color);
		}
		// two shock waves from the middle
		float cx = w / 2f, cy = h * 0.36f;
		for (int k = 0; k < 2; k++) {
			float t = (el - k * 220) / 900f;
			if (t < 0 || t > 1) continue;
			Fx.sprite(g, Fx.RING, cx, cy, 20 + t * Math.max(w, h) * 1.4f, k == 0 ? color : 0xFFFFFF, 0.8f * (1 - t) * fade);
		}
		Fx.sprite(g, Fx.GLOW, cx, cy, 170, color, 0.35f * fade);
		// the name, letter by letter
		float scale = 3.2f;
		float total = font.width(name) * scale;
		float x0 = cx - total / 2f;
		float acc = 0;
		for (int i = 0; i < name.length(); i++) {
			String ch = String.valueOf(name.charAt(i));
			float cw = font.width(ch) * scale;
			float t = (el - i * 45) / 240f;
			if (t > 0) {
				float s = t >= 1 ? 1f : Math.max(0f, backOut(Math.min(1f, t)));
				float alpha = Math.min(1f, t * 2f) * fade;
				g.pose().pushMatrix();
				g.pose().translate(x0 + acc + cw / 2f, cy);
				g.pose().scale(scale * s, scale * s);
				int c = Glass.lerp(0xFFFFFF, color, Math.min(1f, Math.max(0f, t - 0.2f)));
				g.text(font, ch, -font.width(ch) / 2, -4, Glass.mulAlpha(0xFF000000 | c, alpha), true);
				g.pose().popMatrix();
			}
			acc += cw;
		}
		// the pill under it
		float pt = (el - name.length() * 45 - 150) / 300f;
		if (pt > 0) {
			float pa = Math.min(1f, pt) * fade;
			String label = "RARE CATCH  ·  " + sub;
			int lw = font.width(label) + 14;
			int ly = Math.round(cy + 22);
			Glass.round(g, Math.round(cx - lw / 2f), ly, lw, 14, 7, Glass.mulAlpha(0xC0000000 | color, pa * 0.6f), Glass.mulAlpha(0xC0000000 | Glass.lerp(color, 0x000000, 0.4f), pa * 0.6f));
			g.text(font, label, Math.round(cx - font.width(label) / 2f), ly + 3, Glass.mulAlpha(0xFFFFFFFF, pa), true);
		}
	}
}
