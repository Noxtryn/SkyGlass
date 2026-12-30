package dev.skyglass.combat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.mmm.MoneyFlight;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Money you can see coming in. When a ghost drop has turned in the middle of the screen, it bursts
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
		boolean item, landed, earned;
		ItemStack piece;
		int rgb;
		/** The card the coins fly into (its id in the HUD layout). */
		String card;
	}

	private static final List<Coin> COINS = new ArrayList<>();
	private static final Random RND = new Random();
	private static final long BURST = 380, FLY = 760;
	private static final long END = BURST + FLY;
	private static final long GHOST_ARRIVAL = BURST + Math.round(FLY * 0.96f);
	private static final int GOLD = 0xFFC93A;
	private static ItemStack nugget;
	private static long glowAt, lastClink;
	private static int clinks;
	// 3.2: every drop breathes its colour in from the screen's edges; a rare one also sends rings out from where it turned
	private static long pulseAt, ringAt;
	private static int pulseRgb = 0x9FE7FF;
	private static boolean pulseBig;

	/**
	 * A drop came in (3.2, asked for: more for the feeling of luck): its colour breathes in from the top and bottom edge for half a
	 * second - softly for a common drop, stronger for a rare one. With Effects: Full a rare one also sends two rings out from the middle
	 * when it bursts. Two gradients, at most two sprites: cheap, and nothing with Effects: Off.
	 */
	public static void pulse(int rgb, boolean big) {
		if (!on()) return;
		earnedPulse(rgb, big);
	}

	/** Reward pulse for other trackers, independent of the Ghosts-only toggle. */
	public static void earnedPulse(int rgb, boolean big) {
		if (Fx.none()) return;
		long now = System.currentTimeMillis();
		pulseAt = now;
		pulseRgb = rgb & 0xFFFFFF;
		pulseBig = big;
		if (big && Fx.full()) ringAt = now + 1000; // when the flying drop has turned and bursts
	}

	/** Whether drops burst into coins right now (the setting, and Effects not off). */
	public static boolean on() {
		return !Fx.none() && GlassConfig.get().ghostCoins;
	}

	/** A drop worth {@code value} coins: a burst after {@code delay} ms (when the flying item has turned). {@code rare}: the gold glow too. */
	public static void burst(double value, boolean rare, long delay) {
		burst(value, rare, delay, null, GOLD);
	}

	/**
	 * The same burst with pieces of something else than coins (1.56.17): a Fine gemstone splinters into small gems of its colour that
	 * fly into the money. {@code piece} null: gold nuggets.
	 */
	public static void burst(double value, boolean rare, long delay, ItemStack piece, int rgb) {
		if (on()) burst(value, rare, delay, piece, rgb, "ghosts", false);
	}

	/** Direct coins or item pieces fly into the requested card, using the Ghost Shard swarm. */
	public static MoneyFlight earnedSwarm(double amount, String card, ItemStack piece, int rgb, long delay) {
		if (Fx.none() || !Double.isFinite(amount) || (amount <= 0 && piece == null)) return null;
		return burst(amount, false, delay, piece, rgb, card, true);
	}

	public static void clearEarnedCoins(String card) {
		COINS.removeIf(coin -> coin.earned && coin.card.equals(card));
	}

	private static MoneyFlight burst(double value, boolean rare, long delay, ItemStack piece, int rgb, String card, boolean earned) {
		if (nugget == null) nugget = new ItemStack(Items.GOLD_NUGGET);
		ItemStack what = piece == null ? nugget : piece;
		boolean full = Fx.full();
		int n = (int) Math.round(4 + Math.log10(Math.max(10, value)) * 3); // 1k = 13, 100k = 19, 10M = 25
		n = Math.max(6, Math.min(full ? 30 : 8, n));
		long now = System.currentTimeMillis() + delay;
		// Bound work without clearing a swarm that is already on its way.
		long current = System.currentTimeMillis();
		COINS.removeIf(c -> current - c.start > END + 120);
		if (COINS.size() + n > 120) n = 120 - COINS.size();
		if (n <= 0) return null;
		int stagger = full ? 18 : 30;
		for (int i = 0; i < n; i++) {
			Coin c = new Coin();
			c.angle = (float) (RND.nextFloat() * Math.PI * 2);
			c.speed = 28 + RND.nextFloat() * 42;
			c.size = full ? 5 + RND.nextFloat() * 5 : 0;
			c.spin = RND.nextFloat() * 6.28f;
			c.item = !full || i % 3 == 0; // Minimal: all items (few); Full: every third an item, the rest sparkles
			c.start = now + (long) i * stagger;
			c.piece = what;
			c.rgb = rgb & 0xFFFFFF;
			c.card = card;
			c.earned = earned;
			COINS.add(c);
		}
		clinks = 0;
		if (rare) glowAt = now;
		return new MoneyFlight(now + (earned ? END : GHOST_ARRIVAL), n, stagger);
	}

	public static void render(GuiGraphicsExtractor g) {
		if (Fx.none()) {
			COINS.clear();
			glowAt = pulseAt = ringAt = 0;
			return;
		}
		long now = System.currentTimeMillis();
		int w = g.guiWidth(), h = g.guiHeight();
		float glow = glowAt == 0 ? 0f : 1f - Math.abs((now - glowAt) - 450f) / 450f; // in and out over 0.9 s
		if (glow > 0.01f) {
			int a = Math.round(0x58 * glow), edge = h / 6;
			g.fillGradient(0, 0, w, edge, (a << 24) | 0xFFC93A, 0x00FFC93A);
			g.fillGradient(0, h - edge, w, h, 0x00FFC93A, (a << 24) | 0xFFC93A);
		}
		float pulse = pulseAt == 0 ? 0f : 1f - Math.abs((now - pulseAt) - 280f) / 280f; // in and out over half a second
		if (pulse > 0.01f) {
			int a = Math.round((pulseBig ? 0x58 : 0x30) * pulse), edge = h / (pulseBig ? 5 : 8);
			g.fillGradient(0, 0, w, edge, (a << 24) | pulseRgb, pulseRgb);
			g.fillGradient(0, h - edge, w, h, pulseRgb, (a << 24) | pulseRgb);
		}
		if (ringAt > 0 && now >= ringAt) {
			float t = (now - ringAt) / 620f;
			if (t >= 1.25f) ringAt = 0;
			else {
				if (t < 1f) Fx.sprite(g, Fx.RING, w / 2f, h * 0.40f, 30 + 150 * (1 - (1 - t) * (1 - t)), Glass.lighten(pulseRgb, 0.25f), 0.85f * (1 - t));
				float t2 = t - 0.25f;
				if (t2 > 0 && t2 < 1f) Fx.sprite(g, Fx.RING, w / 2f, h * 0.40f, 20 + 110 * (1 - (1 - t2) * (1 - t2)), 0xFFFFFF, 0.5f * (1 - t2));
			}
		}
		if (COINS.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			COINS.clear();
			return;
		}
		GlassConfig cfg = GlassConfig.get();
		boolean showEarned = !Fx.none() && mc.gui.screen() == null && (!cfg.hudHideOnTab || !mc.options.keyPlayerList.isDown());
		float cx = w / 2f;
		String aim = null;
		float tx = 40, ty = 30;
		boolean cardVisible = false;
		for (int i = COINS.size() - 1; i >= 0; i--) {
			Coin c = COINS.get(i);
			if (!c.card.equals(aim)) { // the money number of the card these coins belong to
				aim = c.card;
				HudLayout.Box card = HudLayout.last(aim);
				GlassConfig.HudPos position = cfg.hudPos.get(aim);
				float scale = position == null ? 1f : position.scale;
				tx = card == null ? 40 : card.x() + 26 * scale;
				ty = card == null ? 30 : card.y() + 30 * scale;
				cardVisible = showEarned && card != null && HudLayout.visible(aim);
			}
			long t = now - c.start;
			if (t < 0) continue;
			if (t >= (c.earned ? END : GHOST_ARRIVAL) && t <= END + 120 && !c.landed) {
				c.landed = true;
				if (!c.earned || cardVisible) clink(mc, now, c.earned);
			}
			if (t > END) {
				COINS.remove(i);
				continue;
			}
			if (c.earned && !cardVisible) continue;
			float cy = h * (c.earned ? 0.5f : 0.4f);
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
	private static void clink(Minecraft mc, long now, boolean earned) {
		if (!GlassConfig.get().luckSounds || now - lastClink < 55) return;
		lastClink = now;
		clinks++;
		float pitch = Math.min(2f, 1.1f + clinks * 0.06f);
		if (earned) {
			if (clinks == 1) dev.skyglass.sound.Tones.play(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.45f, 1.45f);
			dev.skyglass.sound.Tones.play(SoundEvents.AMETHYST_BLOCK_CHIME, 0.25f, pitch);
		} else dev.skyglass.sound.Tones.play(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.18f, pitch);
	}
}
