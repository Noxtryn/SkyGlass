package dev.skyglass.fishing;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;

/**
 * (Off unless switched on; the bell on the bite works without it.) A ring around the crosshair while the bobber is out: a slow spinner while you wait, a yellow arc that closes as Hypixel counts down to
 * the bite, and on the bite ("!!!") a bright full ring that pulses, with a shock wave - you see it from the corner of your eye.
 */
public final class BiteRing {
	private BiteRing() {
	}

	private static float countdownMax = -1;
	private static long biteAt, castAt;
	private static Entity lastHook;
	private static final Fx.Smooth FILL = new Fx.Smooth();

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		boolean ring = GlassConfig.get().fishingBiteRing;
		if (!ring && !GlassConfig.get().fishingBiteSound || mc.player == null || mc.level == null || mc.gui.screen() != null) return;
		Entity hook = mc.player.fishing;
		if (hook == null) {
			countdownMax = -1;
			biteAt = 0;
			lastHook = null;
			return;
		}
		if (hook != lastHook) {
			lastHook = hook;
			castAt = System.currentTimeMillis();
		}
		// Hypixel's tag over the bobber: "1.2" while a fish comes, "!!!" on the bite
		float value = -1;
		boolean bite = false;
		for (Entity e : mc.level.getEntities(hook, hook.getBoundingBox().inflate(3), x -> x instanceof ArmorStand && x.hasCustomName())) {
			String t = dev.skyglass.world.NameCache.plain(e).strip();
			if (t.equals("!!!")) bite = true;
			else if (t.matches("\\d+(\\.\\d+)?")) value = Float.parseFloat(t);
		}
		long now = System.currentTimeMillis();
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f;
		float r = 34f;
		int accent = GlassConfig.get().accent & 0xFFFFFF;
		if (bite) {
			if (biteAt == 0) {
				biteAt = now;
				if (GlassConfig.get().fishingBiteSound) mc.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), 1f, 1.6f);
			}
			if (!ring) return;
			float t = (now - biteAt) / 1000f;
			float pulse = 0.5f + 0.5f * (float) Math.sin(t * Math.PI * 6);
			Fx.sprite(g, Fx.GLOW, cx, cy, r * 3.2f, 0xFFE14A, 0.35f + 0.25f * pulse);
			Fx.arc(g, cx, cy, r + pulse * 2f, 3f, 0, 360, 0xFFFFE14A);
			Fx.arc(g, cx, cy, r + 4 + pulse * 2f, 1f, 0, 360, 0x80FFFFFF);
			float wave = (t % 0.6f) / 0.6f;
			Fx.sprite(g, Fx.RING, cx, cy, r * 2.3f + wave * 90f, 0xFFE14A, 0.7f * (1 - wave));
			return;
		}
		biteAt = 0;
		if (!ring) return;
		if (value >= 0) {
			if (value > countdownMax) countdownMax = value;
			float fill = FILL.to(1f - value / Math.max(0.1f, countdownMax), 10f);
			Fx.arc(g, cx, cy, r, 2f, 0, 360, 0x30FFFFFF);
			Fx.arc(g, cx, cy, r, 2.5f, 0, fill * 360f, 0xFFFFE14A);
			return;
		}
		countdownMax = -1;
		// waiting: a quiet spinner in the accent colour, and the seconds since the cast under it
		float spin = (now % 2400L) / 2400f * 360f;
		Fx.arc(g, cx, cy, r, 1.5f, 0, 360, 0x18FFFFFF);
		Fx.arc(g, cx, cy, r, 2f, spin, 70f, 0x90000000 | accent);
		String secs = (now - castAt) / 1000 + "s";
		Fx.textCentered(g, mc.font, secs, cx, cy + r + 8, 0.8f, 0x90FFFFFF);
	}
}
