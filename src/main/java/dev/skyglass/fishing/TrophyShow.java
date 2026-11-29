package dev.skyglass.fishing;

import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A trophy fish (or frog) leaps out of the water: from the bottom of the screen it jumps up, shines and drops into your inventory - for
 * every trophy you catch. The show grows with the tier: bronze and silver a small one-second hop with a faint glow (silver with a few
 * glints); gold two seconds, a turn in front of you and golden glitter falling; diamond three seconds, a turn, a big halo, a ring and
 * diamond sparkles.
 */
public final class TrophyShow {
	private TrophyShow() {
	}

	private static final Identifier GLOW = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/fx_glow.png");
	private static final Identifier STAR = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/fx_star.png");
	private static final Identifier DROP = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/fx_drop.png");

	private enum Tier {
		BRONZE(0xD0843E, 1000, 2.6f, false, 0),
		SILVER(0xE2EAF6, 1000, 3.0f, false, 5),
		GOLD(0xFFB82E, 2000, 5.0f, true, 34),
		DIAMOND(0x5CF2FF, 3000, 6.2f, true, 70);

		final int color, ms, sparkles;
		final float scale;
		final boolean spin;

		Tier(int color, int ms, float scale, boolean spin, int sparkles) {
			this.color = color;
			this.ms = ms;
			this.scale = scale;
			this.spin = spin;
			this.sparkles = sparkles;
		}
	}

	private static final class Bit {
		float x, y, vx, vy, size, spin, rot;
		int color;
		long born, life;
		Identifier tex;
	}

	private static ItemStack stack;
	private static Tier tier;
	private static long start;
	private static final List<Bit> BITS = new ArrayList<>();
	private static final Random RND = new Random();
	private static long lastSparkle;

	/** A trophy was caught: its show plays (every time; "NEW DISCOVERY" is a title of its own). */
	public static void play(String fish, String tierName, boolean fresh, boolean frog) {
		if (!GlassConfig.get().trophyShow || !dev.skyglass.gui.LuckShow.on()) return;
		Tier t;
		try {
			t = Tier.valueOf(tierName.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			t = Tier.BRONZE;
		}
		if (!dev.skyglass.gui.Fx.full()) { // minimal: no leap - gold a small line, diamond a bigger one; bronze and silver are in the chat
			Minecraft mc0 = Minecraft.getInstance();
			if (t == Tier.GOLD || t == Tier.DIAMOND) {
				dev.skyglass.gui.LuckShow.line(t.name(), fish, t.color, icon(fish, tierName, frog), 0, t == Tier.DIAMOND, false);
				if (mc0.player != null) mc0.player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, t == Tier.DIAMOND ? 1.2f : 1.6f);
			}
			return;
		}
		tier = t;
		stack = icon(fish, tierName, frog);
		start = System.currentTimeMillis();
		BITS.clear();
		lastSparkle = 0;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			mc.player.playSound(SoundEvents.PLAYER_SPLASH, 0.6f, 1.3f);
			switch (t) {
				case DIAMOND -> mc.player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.6f, 1.2f);
				case GOLD -> mc.player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.6f);
				default -> {
				}
			}
		}
	}

	private static ItemStack icon(String fish, String tierName, boolean frog) {
		String base = fish.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_").replaceAll("_+$", "");
		ItemStack s = dev.skyglass.data.Prices.icon(base + "_" + tierName.toUpperCase(Locale.ROOT));
		if (s == null) s = dev.skyglass.data.Prices.icon(base);
		if (s == null) {
			String id = dev.skyglass.garden.Visitors.idOf(fish);
			if (id != null) s = dev.skyglass.data.Prices.icon(id);
		}
		if (s == null) s = new ItemStack(frog ? Items.LILY_PAD : Items.TROPICAL_FISH);
		return s;
	}

	private static float ease(float t) {
		return 1 - (1 - t) * (1 - t) * (1 - t);
	}

	public static void render(GuiGraphicsExtractor g) {
		if (stack == null || tier == null) return;
		long now = System.currentTimeMillis();
		float p = (now - start) / (float) tier.ms;
		if (p >= 1f) {
			stack = null;
			BITS.clear();
			return;
		}
		int w = g.guiWidth(), h = g.guiHeight();
		float cx = w / 2f, cy = h * 0.48f;
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("hud.TrophyShow.render");
		Tier t = tier;
		// the path: jump, hold (gold and diamond turn once here), drop into the inventory
		boolean small = !t.spin;
		float j = small ? 0.32f : 0.22f, d = small ? 0.62f : 0.72f;
		float x, y, scale, alpha = 1f, flip = 1f;
		if (p < j) {
			float q = ease(p / j);
			x = cx + (1 - q) * w * 0.06f;
			y = h + 20 - (h + 20 - cy) * q;
			scale = t.scale * (0.5f + 0.5f * q);
			if (p < 0.03f && BITS.isEmpty()) splash(cx + w * 0.06f, h - 4, t);
		} else if (p < d) {
			float q = (p - j) / (d - j);
			x = cx;
			y = cy + (float) Math.sin(q * Math.PI * 2) * 2f;
			scale = t.scale * (1f + 0.06f * (float) Math.sin(q * Math.PI));
			if (t.spin) flip = (float) Math.cos(Math.min(1f, q * 1.6f) * Math.PI * 2); // one full turn, then still
		} else {
			float q = (p - d) / (1 - d);
			float e = q * q;
			x = cx;
			y = cy + (h - 14 - cy) * e;
			scale = t.scale * (1 - e) + 1f * e;
			alpha = 1 - Math.max(0, (q - 0.75f) / 0.25f);
		}
		// the shine behind it: from a faint glow (bronze) to a big pulsing halo (diamond)
		float glowIn = Math.min(1f, Math.max(0f, (p - j * 0.6f) / 0.2f)) * alpha;
		float pulse = 0.85f + 0.15f * (float) Math.sin(now / 120.0);
		float halo = switch (t) {
			case BRONZE -> 30;
			case SILVER -> 40;
			case GOLD -> 104;
			case DIAMOND -> 140;
		};
		float glowA = switch (t) {
			case BRONZE -> 0.35f;
			case SILVER -> 0.5f;
			case GOLD -> 0.9f;
			case DIAMOND -> 1f;
		};
		sprite(g, GLOW, x, y, halo * pulse * 2, t.color, glowA * glowIn);
		sprite(g, GLOW, x, y, halo * 1.2f * pulse, t.color, glowA * glowIn);
		sprite(g, GLOW, x, y, halo * 0.7f * pulse, 0xFFFFFF, glowA * 0.55f * glowIn);
		if (t == Tier.DIAMOND && p > 0.22f && p < 0.8f) {
			// a ring that widens
			float r = (p - 0.22f) / 0.58f;
			sprite(g, GLOW, x, y, 40 + r * 220, 0x9CF7FF, (1 - r) * 0.35f);
		}
		// sparkles while it shines
		if (t.sparkles > 0 && p > j && p < d + 0.1f) emitSparkles(x, y, t, now);
		drawBits(g, now, alpha);
		// the fish: turned by squashing it from the side
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		// a negative width would turn the picture's back to you, and the back is not drawn: the turn is shown by its width alone
		float sx = scale * Math.max(0.08f, Math.abs(flip));
		g.pose().scale(sx, scale);
		g.item(stack, -8, -8);
		g.pose().popMatrix();
	}

	private static void splash(float x, float y, Tier t) {
		int n = switch (t) {
			case BRONZE, SILVER -> 4;
			case GOLD -> 12;
			case DIAMOND -> 20;
		};
		for (int i = 0; i < n; i++) {
			Bit b = new Bit();
			b.x = x + (RND.nextFloat() - 0.5f) * 20;
			b.y = y;
			b.vx = (RND.nextFloat() - 0.5f) * 3f;
			b.vy = -2.5f - RND.nextFloat() * 3.5f;
			b.size = 4 + RND.nextFloat() * 4;
			b.color = 0x7FD7FF;
			b.life = 700 + RND.nextInt(400);
			b.born = System.currentTimeMillis();
			b.tex = DROP;
			BITS.add(b);
		}
	}

	private static void emitSparkles(float x, float y, Tier t, long now) {
		long every = Math.max(10, (long) (t.ms * 0.45f) / t.sparkles);
		if (lastSparkle == 0) lastSparkle = now - every;
		// as many as are due since the last frame: the same amount at any frame rate
		while (now - lastSparkle >= every) {
			lastSparkle += every;
			emitOne(x, y, t, lastSparkle);
		}
	}

	private static void emitOne(float x, float y, Tier t, long now) {
		Bit b = new Bit();
		double a = RND.nextDouble() * Math.PI * 2;
		float r = t.scale * 6 + RND.nextFloat() * t.scale * 8;
		b.x = x + (float) Math.cos(a) * r;
		b.y = y + (float) Math.sin(a) * r;
		b.born = now;
		b.tex = STAR;
		switch (t) {
			case DIAMOND -> { // twinkling stars, white and cyan, drifting out
				b.vx = (float) Math.cos(a) * 0.4f;
				b.vy = (float) Math.sin(a) * 0.4f;
				b.size = 7 + RND.nextFloat() * 9;
				b.color = RND.nextBoolean() ? 0xFFFFFF : 0x7FF6FF;
				b.life = 600 + RND.nextInt(400);
				b.spin = (RND.nextFloat() - 0.5f) * 0.2f;
			}
			case GOLD -> { // glitter falling down
				b.vx = (RND.nextFloat() - 0.5f) * 0.4f;
				b.vy = 0.5f + RND.nextFloat() * 0.6f;
				b.size = 4 + RND.nextFloat() * 5;
				b.color = RND.nextInt(3) == 0 ? 0xFFF2B0 : 0xFFC23A;
				b.life = 700 + RND.nextInt(300);
			}
			default -> { // silver: a few soft glints
				b.size = 4 + RND.nextFloat() * 3;
				b.color = 0xEEF4FF;
				b.life = 450 + RND.nextInt(250);
			}
		}
		BITS.add(b);
	}

	private static void drawBits(GuiGraphicsExtractor g, long now, float alpha) {
		for (int i = BITS.size() - 1; i >= 0; i--) {
			Bit b = BITS.get(i);
			float age = (now - b.born) / (float) b.life;
			if (age >= 1f) {
				BITS.remove(i);
				continue;
			}
			float steps = (now - b.born) / 16f;
			float px = b.x + b.vx * steps;
			float py = b.y + b.vy * steps + (b.tex == DROP ? 0.09f * steps * steps : 0);
			float a = (b.tex == STAR ? (float) Math.sin(age * Math.PI) : 1 - age) * alpha;
			float size = b.tex == STAR ? b.size * (0.6f + 0.4f * (float) Math.sin(age * Math.PI)) : b.size;
			sprite(g, b.tex, px, py, size, b.color, a);
		}
	}

	private static void sprite(GuiGraphicsExtractor g, Identifier tex, float x, float y, float size, int rgb, float a) {
		if (a <= 0.01f || size < 1) return;
		int texSize = tex == GLOW ? 128 : tex == STAR ? 32 : 16;
		int s = Math.round(size);
		int argb = ((int) (Math.min(1f, a) * 255) << 24) | (rgb & 0xFFFFFF);
		g.blit(RenderPipelines.GUI_TEXTURED, tex, Math.round(x - s / 2f), Math.round(y - s / 2f), 0f, 0f, s, s, texSize, texSize, texSize, texSize, argb);
	}
}
