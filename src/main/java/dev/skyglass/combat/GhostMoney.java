package dev.skyglass.combat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.hud.HudLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Money you can see coming in - only for ghosts (1.56.16, asked for). When a drop has turned in the middle of the screen, it bursts
 * into coins: they spray out, hang for a moment and then rush into the money number on the Ghosts card, each landing with a small
 * clink that climbs in pitch - the number counts up as they arrive. The worth of the drop decides how many coins (a Volta a handful,
 * a Sorrow a shower). A rare one (Sorrow, Ghostly Boots, a Bag of Cash) also lets a warm gold glow breathe in from the screen's top
 * and bottom edge.
 * <p>
 * Cheap by design: with Effects Minimal at most eight coins, all of them items; with Full up to thirty, most of them sparkle sprites;
 * with Effects Off nothing at all. No card of its own and nothing that stays.
 */
public final class GhostMoney {
	private GhostMoney() {
	}

	private static final class Coin {
		float angle, speed, size, spin;
		long start;
		boolean item, landed;
		ItemStack piece;
		int rgb;
	}

	private static final List<Coin> COINS = new ArrayList<>();
	private static final Random RND = new Random();
	private static final long BURST = 380, FLY = 760;
	private static ItemStack nugget;
	private static long glowAt, lastClink;
	private static int clinks;

	/** Whether drops burst into coins right now (the setting, and Effects not off). */
	public static boolean on() {
		return !Fx.none() && GlassConfig.get().ghostCoins;
	}

	/** A drop worth {@code value} coins: a burst after {@code delay} ms (when the flying item has turned). {@code rare}: the gold glow too. */
	public static void burst(double value, boolean rare, long delay) {
		burst(value, rare, delay, null, 0xFFC93A);
	}

	/**
	 * The same burst with pieces of something else than coins (1.56.17): a Fine gemstone splinters into small gems of its colour that
	 * fly into the money. {@code piece} null: gold nuggets.
	 */
	public static void burst(double value, boolean rare, long delay, ItemStack piece, int rgb) {
		if (Fx.none() || !GlassConfig.get().ghostCoins) return;
		if (nugget == null) nugget = new ItemStack(Items.GOLD_NUGGET);
		ItemStack what = piece == null ? nugget : piece;
		boolean full = Fx.full();
		int n = (int) Math.round(4 + Math.log10(Math.max(10, value)) * 3); // 1k = 13, 100k = 19, 10M = 25
		n = Math.max(6, Math.min(full ? 30 : 8, n));
		long now = System.currentTimeMillis() + delay;
		if (COINS.size() > 60) COINS.clear();
		for (int i = 0; i < n; i++) {
			Coin c = new Coin();
			c.angle = (float) (RND.nextFloat() * Math.PI * 2);
			c.speed = 28 + RND.nextFloat() * 42;
			c.size = full ? 5 + RND.nextFloat() * 5 : 0;
			c.spin = RND.nextFloat() * 6.28f;
			c.item = !full || i % 3 == 0; // Minimal: all items (few); Full: every third an item, the rest sparkles
			c.start = now + i * (full ? 18 : 30);
			c.piece = what;
			c.rgb = rgb & 0xFFFFFF;
			COINS.add(c);
		}
		clinks = 0;
		if (rare) glowAt = now;
	}

	public static void render(GuiGraphicsExtractor g) {
		long now = System.currentTimeMillis();
		int w = g.guiWidth(), h = g.guiHeight();
		float glow = glowAt == 0 ? 0f : 1f - Math.abs((now - glowAt) - 450f) / 450f; // in and out over 0.9 s
		if (glow > 0.01f) {
			int a = Math.round(0x58 * glow), edge = h / 6;
			g.fillGradient(0, 0, w, edge, (a << 24) | 0xFFC93A, 0x00FFC93A);
			g.fillGradient(0, h - edge, w, h, 0x00FFC93A, (a << 24) | 0xFFC93A);
		}
		if (COINS.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			COINS.clear();
			return;
		}
		float cx = w / 2f, cy = h * 0.40f; // where the drop turned (DropFly)
		HudLayout.Box card = HudLayout.last("ghosts");
		float tx = card == null ? 40 : card.x() + 26, ty = card == null ? 30 : card.y() + 28; // the money number
		for (int i = COINS.size() - 1; i >= 0; i--) {
			Coin c = COINS.get(i);
			long t = now - c.start;
			if (t < 0) continue;
			if (t > BURST + FLY) {
				COINS.remove(i);
				continue;
			}
			float bx = cx + (float) Math.cos(c.angle) * c.speed, by = cy + (float) Math.sin(c.angle) * c.speed * 0.7f;
			float x, y, scale;
			if (t < BURST) { // spraying out, slowing down
				float p = t / (float) BURST, e = 1 - (1 - p) * (1 - p) * (1 - p);
				x = cx + (bx - cx) * e;
				y = cy + (by - cy) * e - (float) Math.sin(p * Math.PI) * 6;
				scale = 0.4f + 0.35f * e;
			} else { // rushing into the number
				float p = (t - BURST) / (float) FLY, e = p * p * p;
				x = bx + (tx - bx) * e;
				y = by + (ty - by) * e - (float) Math.sin(p * Math.PI) * 14;
				scale = 0.75f - 0.4f * e;
				if (p > 0.96f && !c.landed) {
					c.landed = true;
					clink(mc, now);
				}
			}
			if (c.item) {
				g.pose().pushMatrix();
				g.pose().translate(x, y);
				g.pose().scale(scale * Math.abs((float) Math.cos(c.spin + t / 90f)) + 0.05f, scale); // turning like a coin
				g.pose().translate(-8, -8);
				g.item(c.piece, 0, 0);
				g.pose().popMatrix();
			} else Fx.sprite(g, Fx.STAR, x, y, c.size * (0.6f + scale), Glass.lighten(c.rgb, 0.2f), 0.9f);
		}
	}

	/** A coin landed: a small clink, higher with every coin of the burst (at most one every 55 ms). */
	private static void clink(Minecraft mc, long now) {
		if (!GlassConfig.get().luckSounds || now - lastClink < 55) return;
		lastClink = now;
		clinks++;
		mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.18f, Math.min(2f, 1.1f + clinks * 0.06f));
	}
}
