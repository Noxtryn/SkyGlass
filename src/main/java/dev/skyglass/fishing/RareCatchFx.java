package dev.skyglass.fishing;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Anim;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/**
 * The big catch (1.56.30, asked for: "a big catch like Lord Jawbus, with an animation"). A mythic sea creature - Lord Jawbus, Thunder,
 * Ragnarok, Titanoboa, Wiki Tiki and the others - makes an entrance instead of a plain title. It is not one of the archived moments: a
 * fight starts, so it plays with them archived, behind its own switch ({@code fishingCinematic}, "Big entrance for mythic catches").
 * Every other rare catch keeps its title (combat/Alerts.rareTitle), and so does a mythic one with Effects Off.
 *
 * <p>Minimal: the name builds up letter by letter, each letter popping in and flowing from white into the rarity colour; once it stands, a
 * light runs across it once and the line under it ("RARE CATCH · MYTHIC") slides up. Text and colour only. Full: the same, and the edges
 * of the screen beat twice in the colour, two shock waves run out from the name and a soft glow sits behind it. 2.6 seconds, then it fades
 * - in the upper third, where titles stand, so the crosshair stays free.
 */
public final class RareCatchFx {
	private RareCatchFx() {
	}

	private static String name, sub;
	private static int color;
	private static long start;
	private static final long MS = 2600;
	/** Each letter starts this long after the one before it and takes {@link #LETTER_MS} to pop in. */
	private static final int STAGGER_MS = 45, LETTER_MS = 240;
	/** How long the light takes to run across the whole name. */
	private static final float SHINE_MS = 520f;

	/** Starts the entrance; false when it does not play (switched off, Effects Off) - the caller shows the plain title then. */
	public static boolean play(String creature, int rgb, String rarity, boolean doubleHook) {
		if (!GlassConfig.get().fishingCinematic || Fx.none()) return false;
		name = creature.toUpperCase(Locale.ROOT);
		sub = (doubleHook ? "DOUBLE HOOK" : "RARE CATCH") + "  ·  " + rarity;
		color = rgb & 0xFFFFFF;
		start = System.currentTimeMillis();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			dev.skyglass.sound.Tones.play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
			if (Fx.full()) dev.skyglass.sound.Tones.play(SoundEvents.BEACON_ACTIVATE, 0.6f, 1.4f);
		}
		return true;
	}

	private static long doubleAt, capAt;

	/**
	 * The sea creature cap is reached (or they stood five minutes): besides the KILL title (SeaCreatures) the edges pulse red three times,
	 * with Effects Full only. (1.56.30: with Minimal a second big "SEA CREATURE CAP" text came on top of the KILL title, and both hung on
	 * the rare-catch switch.)
	 */
	public static void capWarning() {
		if (Fx.full()) capAt = System.currentTimeMillis();
	}

	private static void renderCap(GuiGraphicsExtractor g) {
		long el = System.currentTimeMillis() - capAt;
		if (capAt == 0 || el > 1800) return;
		float beat = (float) Math.abs(Math.sin(el / 600.0 * Math.PI));
		edges(g, 0xFF3030, (int) (0x90 * beat * (1 - el / 1800f)), 0.1f);
	}

	/**
	 * The edges of the screen in one colour, strongest at the border and fading inwards, {@code part} of the screen deep: one GUI element
	 * (1.56.30: the sides were some seventy fills, each its own element).
	 */
	private static void edges(GuiGraphicsExtractor g, int rgb, int alpha, float part) {
		if (alpha <= 0) return;
		int w = g.guiWidth(), h = g.guiHeight();
		int edge = Math.round(Math.min(w, h) * part);
		Glass.begin();
		try {
			Glass.grad(g, 0, 0, w, edge, (alpha << 24) | rgb, rgb);
			Glass.grad(g, 0, h - edge, w, h, rgb, (alpha << 24) | rgb);
			for (int i = 0; i < edge; i += 2) { // the sides, in strips
				float f = 1f - i / (float) edge;
				int c = ((int) (alpha * f * f) << 24) | rgb;
				Glass.rect(g, i, 0, i + 2, h, c);
				Glass.rect(g, w - i - 2, 0, w - i, h, c);
			}
		} finally {
			Glass.end(g);
		}
	}

	/**
	 * A double hook: "DOUBLE HOOK" pops at the crosshair with two aqua rings. A catch moment: with the moments archived nothing at all -
	 * the catch's own title or entrance says DOUBLE HOOK.
	 */
	public static void doubleHook() {
		if (!GlassConfig.get().fishingMoments || !dev.skyglass.gui.LuckShow.on()) return;
		if (!Fx.full()) {
			dev.skyglass.gui.LuckShow.flash("DOUBLE HOOK", "", 0x55FFFF);
			Minecraft mc0 = Minecraft.getInstance();
			if (mc0.player != null) dev.skyglass.sound.Tones.play(SoundEvents.NOTE_BLOCK_PLING.value(), 0.7f, 1.8f);
			return;
		}
		doubleAt = System.currentTimeMillis();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) dev.skyglass.sound.Tones.play(SoundEvents.NOTE_BLOCK_PLING.value(), 0.7f, 1.8f);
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
		float pop = el < 220 ? Anim.backOut(el / 220f) : 1f;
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
		if (el >= MS || Fx.none()) {
			name = null;
			return;
		}
		Font font = Minecraft.getInstance().font;
		int w = g.guiWidth(), h = g.guiHeight();
		float fade = el > MS - 400 ? (MS - el) / 400f : 1f;
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("hud.RareCatchFx.render");
		float cx = w / 2f, cy = h * 0.34f;
		if (Fx.full()) {
			// the edges beat twice, two shock waves run out from the name, a soft glow sits behind it
			float beat = el < 1200 ? 0.6f + 0.4f * (float) Math.abs(Math.sin(el / 1200.0 * Math.PI * 2)) : 0.6f;
			edges(g, color, (int) (0xB0 * beat * fade), 0.12f);
			for (int k = 0; k < 2; k++) {
				float t = (el - k * 220) / 900f;
				if (t >= 0 && t <= 1) Fx.sprite(g, Fx.RING, cx, cy, 20 + t * Math.max(w, h) * 1.4f, k == 0 ? color : 0xFFFFFF, 0.8f * (1 - t) * fade);
			}
			Fx.sprite(g, Fx.GLOW, cx, cy, 170, color, 0.35f * fade);
		}
		// the name, letter by letter: each one pops in and flows from white into the colour; then a light runs across it once
		int n = name.length();
		float scale = Math.min(3.2f, w * 0.9f / Math.max(1, font.width(name))); // a long name on a narrow screen still fits
		float x = cx - font.width(name) * scale / 2f;
		long built = (long) (n - 1) * STAGGER_MS + LETTER_MS;
		float shine = (el - built) / SHINE_MS;
		for (int i = 0; i < n; i++) {
			String ch = String.valueOf(name.charAt(i));
			float cw = font.width(ch) * scale;
			float t = (el - i * STAGGER_MS) / (float) LETTER_MS;
			if (t > 0) {
				float s = t >= 1 ? 1f : Math.max(0f, Anim.backOut(t));
				float alpha = Math.min(1f, t * 2f) * fade;
				int c = Glass.lerp(0xFFFFFF, color, Math.min(1f, Math.max(0f, t - 0.2f)));
				if (shine > 0 && shine < 1) { // the light is about three letters wide and crosses from the first letter to the last
					float d = Math.abs(shine * (n + 3) - 1.5f - i);
					if (d < 1.5f) c = Glass.lerp(c, 0xFFFFFF, (1.5f - d) / 1.5f * 0.85f);
				}
				g.pose().pushMatrix();
				g.pose().translate(x + cw / 2f, cy);
				g.pose().scale(scale * s, scale * s);
				g.text(font, ch, -font.width(ch) / 2, -4, Glass.mulAlpha(0xFF000000 | c, alpha), true);
				g.pose().popMatrix();
			}
			x += cw;
		}
		// the line under it slides up into place
		float pt = (el - built - 60) / 300f;
		if (pt > 0) {
			float p = Math.min(1f, pt);
			float rise = (1f - Anim.easeOut(p)) * 8f;
			g.text(font, sub, Math.round(cx - font.width(sub) / 2f), Math.round(cy + 20 + rise), Glass.mulAlpha(0xFFFFFFFF, p * fade), true);
		}
	}
}
