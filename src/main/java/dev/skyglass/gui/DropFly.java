package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.hud.HudLayout;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/**
 * A drop that flies into your inventory: it pops up in the middle of the screen, turns once around itself while "+1 Sorrow" appears
 * under it, then swings in an arc down into the inventory panel (or the hotbar) and shrinks into it. Several drops follow each other a
 * moment apart. Effects Minimal: only that motion (one item and its text, next to nothing for the frame rate); Full: a glow behind it,
 * sparkles on its way and a ring where it lands; Off: nothing.
 */
public final class DropFly {
	private DropFly() {
	}

	private static final class Fly {
		final ItemStack stack;
		final String label;
		final String sub;
		final int rgb;
		final boolean big;
		final long start;
		/** The slot it flies into, asked for while it flies (0-8 the hotbar, 9-35 the panel), and the last answer; null and -1: into the middle. */
		final IntSupplier into;
		int slot = -1;
		boolean popped, landed;

		Fly(ItemStack stack, String label, String sub, int rgb, boolean big, long start, IntSupplier into) {
			this.stack = stack;
			this.label = label;
			this.sub = sub;
			this.rgb = rgb;
			this.big = big;
			this.start = start;
			this.into = into;
		}

		long total() {
			return big ? 2300 : 1550;
		}
	}

	private static final List<Fly> FLIES = new ArrayList<>();
	private static long nextStart;
	private static HudLayout.Element inventory;

	/** A drop to fly in: its picture, "+1 Sorrow", a smaller line under it (may be empty), its colour; {@code big} for the rare ones. */
	public static void show(ItemStack stack, String label, String sub, int rgb, boolean big) {
		show(stack, label, sub, rgb, big, null);
	}

	/**
	 * (23.12.2026) The same, into the very slot of your inventory that {@code into} names (-1: not known yet). Returns when it is there: the
	 * inventory shows the item from that moment on, as the flying one fades into it. Now, when nothing flies.
	 */
	public static long show(ItemStack stack, String label, String sub, int rgb, boolean big, IntSupplier into) {
		long now = System.currentTimeMillis();
		if (Fx.none()) return now;
		if (stack == null || stack.isEmpty()) { // no picture of it: the words alone float up from the crosshair
			LuckShow.say(label, rgb);
			return now;
		}
		long start = Math.max(now, nextStart); // one after the other, a moment apart
		nextStart = start + (big ? 650 : 380);
		if (FLIES.size() >= 8) FLIES.remove(0);
		Fly fly = new Fly(stack, label, sub == null ? "" : sub, rgb & 0xFFFFFF, big, start, into);
		FLIES.add(fly);
		return start + fly.total() - 110;
	}

	/** The middle of a slot on the screen: of the hotbar, or of the inventory panel ({@code panel} null: not shown); null for any other. */
	static float[] slotAt(int slot, int w, int h, HudLayout.Box panel) {
		if (slot >= 0 && slot < 9) return new float[] {w / 2f - 80 + slot * 20, h - 11};
		if (slot < 9 || slot > 35 || panel == null) return null;
		float scale = panel.w() / 182f;
		return new float[] {panel.x() + (11 + (slot - 9) % 9 * 20) * scale, panel.y() + (11 + (slot - 9) / 9 * 20) * scale};
	}

	public static void render(GuiGraphicsExtractor g) {
		if (FLIES.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			FLIES.clear();
			return;
		}
		long now = System.currentTimeMillis();
		int w = g.guiWidth(), h = g.guiHeight();
		// where it goes: the inventory panel when it is shown, else the hotbar
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("hud.DropFly.render");
		HudLayout.Box panel = null;
		if (HudBars.inventoryShown()) {
			if (inventory == null) for (HudLayout.Element e : HudLayout.ELEMENTS) if (e.id().equals("inventory")) inventory = e;
			if (inventory != null && HudLayout.visible("inventory")) panel = HudLayout.shown(inventory, w, h);
		}
		float tx = panel == null ? w / 2f : panel.x() + panel.w() / 2f, ty = panel == null ? h - 20 : panel.y() + panel.h() / 2f;
		Iterator<Fly> it = FLIES.iterator();
		while (it.hasNext()) {
			Fly f = it.next();
			long t = now - f.start;
			if (t < 0) continue;
			if (t > f.total()) {
				it.remove();
				continue;
			}
			int slot = f.into == null ? -1 : f.into.getAsInt();
			if (slot >= 0) f.slot = slot;
			float[] at = slotAt(f.slot, w, h, panel);
			draw(g, mc.font, f, t, w, h, at == null ? tx : at[0], at == null ? ty : at[1]);
		}
	}

	private static void draw(GuiGraphicsExtractor g, Font font, Fly f, long t, int w, int h, float tx, float ty) {
		boolean full = Fx.full();
		float popEnd = f.big ? 320 : 260, spinEnd = f.big ? 1300 : 760, total = f.total();
		float s0 = f.big ? 3.0f : 2.2f; // how big it is in the middle (an item is 16 pixels)
		float cx = w / 2f, cy = h * 0.40f;
		float x, y, scale, flip = 1f, alpha = 1f;
		if (!f.popped) {
			f.popped = true;
			sound(f.big ? 1.35f : 1.6f, f.big);
		}
		if (t < popEnd) { // pops up
			float p = t / popEnd;
			scale = s0 * backOut(p);
			x = cx;
			y = cy + (1 - p) * 10;
			alpha = Math.min(1f, p * 2.2f);
		} else if (t < spinEnd) { // turns once around itself, with a little hop
			float p = (t - popEnd) / (spinEnd - popEnd);
			float e = p < 0.5f ? 2 * p * p : 1 - (float) Math.pow(-2 * p + 2, 2) / 2;
			flip = (float) Math.cos(e * Math.PI * 2);
			scale = s0;
			x = cx;
			y = cy - (float) Math.sin(p * Math.PI) * 4;
		} else { // swings in an arc into the inventory and shrinks into it
			float p = (t - spinEnd) / (total - spinEnd);
			float e = p * p * (3 - 2 * p);
			float mx = cx + (tx - cx) * 0.25f, my = Math.min(cy, ty) - 34;
			x = bez(cx, mx, tx, e);
			y = bez(cy, my, ty, e);
			scale = s0 + (1.0f - s0) * e;
			alpha = p < 0.82f ? 1f : Math.max(0f, (1 - p) / 0.18f);
			if (full) for (int k = 1; k <= 3; k++) { // a few sparkles on its way
				float pe = Math.max(0f, e - k * 0.07f);
				Fx.sprite(g, Fx.STAR, bez(cx, mx, tx, pe), bez(cy, my, ty, pe), 7 - k, Glass.lighten(f.rgb, 0.4f), alpha * (0.7f - k * 0.18f));
			}
			if (p > 0.92f && !f.landed) {
				f.landed = true;
				sound(1.9f, false);
			}
		}
		if (full) Fx.sprite(g, Fx.GLOW, x, y, 16 * scale * 2.4f, f.rgb, alpha * (f.big ? 0.6f : 0.4f));
		if (full && t > total - 160) Fx.sprite(g, Fx.RING, tx, ty, 24 + (t - (total - 160)) * 0.2f, f.rgb, (total - t) / 160f * 0.7f);
		if (Math.abs(flip) > 0.04f && alpha > 0.02f) { // edge-on there is nothing to draw
			g.pose().pushMatrix();
			g.pose().translate(x, y);
			// a mirrored quad is culled in the GUI (it would vanish for half the turn), so the back shows the front again, like a coin
			g.pose().scale(scale * Math.abs(flip), scale);
			g.pose().translate(-8, -8);
			g.item(f.stack, 0, 0);
			g.pose().popMatrix();
		}
		// "+1 Sorrow" under it, from the pop until it has left
		float la = t < popEnd - 80 ? 0f : t < popEnd + 120 ? (t - (popEnd - 80)) / 200f : t < spinEnd + 220 ? 1f : Math.max(0f, 1 - (t - spinEnd - 220) / 260f);
		if (la > 0.02f) {
			float ls = f.big ? 1.5f : 1.2f;
			float ly = cy + 8 * s0 + 6;
			float lw = font.width(f.label) * ls;
			float sw = f.sub.isEmpty() ? 0 : font.width(f.sub) * 0.9f;
			// the words stand free, without a pill behind them (1.56.10, asked for); their shadow keeps them readable
			int col = Glass.argb(Math.round(255 * la), Glass.lighten(f.rgb, 0.5f));
			Glass.textScaled(g, font, f.label, cx - lw / 2f, ly, ls, col);
			if (!f.sub.isEmpty()) Glass.textScaled(g, font, f.sub, cx - sw / 2f, ly + 9 * ls + 2, 0.9f, Glass.argb(Math.round(230 * la), 0xE4EAF4));
		}
	}

	private static float bez(float a, float b, float c, float t) {
		float u = 1 - t;
		return u * u * a + 2 * u * t * b + t * t * c;
	}

	private static float backOut(float t) {
		float c1 = 1.70158f, c3 = c1 + 1;
		return 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
	}

	private static void sound(float pitch, boolean big) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !GlassConfig.get().luckSounds) return;
		dev.skyglass.sound.Tones.play(big ? SoundEvents.PLAYER_LEVELUP : SoundEvents.EXPERIENCE_ORB_PICKUP, big ? 0.35f : 0.4f, pitch);
	}
}
