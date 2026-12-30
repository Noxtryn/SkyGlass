package dev.skyglass.foraging;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.hud.HudLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;

/**
 * The lasso: Hypixel shows how far the lasso has pulled as a struck-through bar over the mob, and "REEL" when it is time to reel in. That
 * tag is shown big under the crosshair, without a background, so you can watch it while you aim; "REEL" comes with a sound and, while it
 * lasts, big in a glass capsule at the top of the screen too. Hypixel's own tag over the mob is left out meanwhile - once is enough.
 */
public final class LassoHud {
	private LassoHud() {
	}

	private static Component shown;
	private static boolean reel, wasReel;
	private static long scanAt, heldAt;
	/** Hypixel's tag that the HUD is showing right now (-1: none). */
	private static int tagId = -1;

	/**
	 * Hypixel's own bar (or "REEL") over the mob is not drawn while the HUD shows it under the crosshair (1.56.9, asked for: it was
	 * there twice). Only that one tag, and only while the HUD is really being drawn.
	 */
	public static boolean hides(Entity e) {
		if (tagId < 0 || e.getId() != tagId || shown == null) return false;
		GlassConfig cfg = GlassConfig.get();
		return cfg.lassoHud && cfg.lassoHideTag && System.currentTimeMillis() - scanAt < 250;
	}

	private static boolean struck(Component c) {
		boolean[] any = {false};
		c.visit((style, text) -> {
			if (style.isStrikethrough() && !text.isBlank()) any[0] = true;
			else if (style.isStrikethrough() && text.length() > 0) any[0] = true;
			return java.util.Optional.empty();
		}, net.minecraft.network.chat.Style.EMPTY);
		return any[0];
	}

	/** Hypixel's "REEL" tag, also with marks around it ("REEL!"): only its letters count. */
	static boolean isReel(String plain) {
		int letters = 0;
		StringBuilder b = new StringBuilder(4);
		for (int i = 0; i < plain.length() && letters <= 4; i++) {
			char c = plain.charAt(i);
			if (Character.isLetter(c)) {
				b.append(c);
				letters++;
			}
		}
		return letters == 4 && b.toString().equals("REEL");
	}

	/**
	 * (6.12.2026, the owner: the bar showed, the REEL title hardly ever) "REEL" wins over the bar: it stands over the same mob as the bar,
	 * and the scan used to take the nearer of the two tags - mostly the bar. REEL counts when it is over your mob (within four blocks of
	 * your bar), nearer than your bar, or when there is no bar.
	 */
	static boolean reelWins(boolean hasBar, double barDistSq, boolean hasReel, double reelDistSq, double reelToBarSq) {
		if (!hasReel) return false;
		return !hasBar || reelToBarSq < 4 * 4 || reelDistSq <= barDistSq;
	}

	private static void scan(Minecraft mc) {
		shown = null;
		reel = false;
		tagId = -1;
		Entity bar = null, reelTag = null;
		double bestBar = 16 * 16, bestReel = 16 * 16;
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(16), x -> x instanceof ArmorStand && x.hasCustomName())) {
			String plain = dev.skyglass.world.NameCache.plain(e); // cached per tag, no text work in the scan
			double d = e.distanceToSqr(mc.player);
			if (isReel(plain)) {
				if (d < bestReel) {
					bestReel = d;
					reelTag = e;
				}
				continue;
			}
			Component name = e.getCustomName();
			if (!struck(name) && !name.getString().contains("§m")) continue;
			if (d < bestBar) {
				bestBar = d;
				bar = e;
			}
		}
		double reelToBar = reelTag != null && bar != null ? reelTag.distanceToSqr(bar) : Double.MAX_VALUE;
		if (reelWins(bar != null, bestBar, reelTag != null, bestReel, reelToBar)) {
			shown = Component.literal("REEL").withStyle(net.minecraft.ChatFormatting.YELLOW, net.minecraft.ChatFormatting.BOLD);
			reel = true;
			tagId = reelTag.getId();
		} else if (bar != null) {
			shown = bar.getCustomName();
			tagId = bar.getId();
		}
	}

	/** "REEL" big at the top of the screen in a glass capsule, gently pulsing, while it is time to reel in. */
	private static void reelBanner(GuiGraphicsExtractor g, Font font, long now) {
		String t = "REEL";
		float pulse = dev.skyglass.gui.Fx.none() ? 1f : 1f + 0.06f * (float) Math.sin(now / 90.0);
		float scale = 3f * pulse;
		int tw = Math.round(font.width(t) * scale), th = Math.round(9 * scale);
		int w = tw + 28, h = th + 12, x = (g.guiWidth() - w) / 2, y = Math.round(g.guiHeight() * 0.16f);
		dev.skyglass.gui.Glass.begin();
		try {
			dev.skyglass.gui.GlassKit.pane(g, x, y, w, h, h / 2);
		} finally {
			dev.skyglass.gui.Glass.end(g);
		}
		g.pose().pushMatrix();
		g.pose().translate(x + (w - font.width(t) * scale) / 2f, y + 6 + (th - 9 * scale) / 2f);
		g.pose().scale(scale, scale);
		g.text(font, Component.literal(t).withStyle(net.minecraft.ChatFormatting.BOLD), 0, 0, 0xFFFFD60A, true);
		g.pose().popMatrix();
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (!GlassConfig.get().lassoHud || mc.player == null || mc.level == null || mc.gui.screen() != null) return;
		long now = System.currentTimeMillis();
		if (SbKey.idOf(mc.player.getMainHandItem()).contains("LASSO")) heldAt = now;
		if (now - heldAt > 3000) {
			shown = null;
			tagId = -1;
			return;
		}
		if (now - scanAt > 50) {
			scanAt = now;
			scan(mc);
			if (reel && !wasReel) dev.skyglass.sound.Tones.play(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 1.6f);
			wasReel = reel;
		}
		if (shown == null) return;
		Font font = mc.font;
		if (reel) reelBanner(g, font, now); // time to reel in: big at the top as well, where the eye finds it at once
		float scale = 2f;
		int w = Math.max(40, Math.round(font.width(shown) * scale)), h = Math.round(9 * scale);
		int x = (g.guiWidth() - w) / 2, y = g.guiHeight() / 2 + 14;
		HudLayout.begin(g, "lasso", x, y, w, h);
		try {
			g.pose().pushMatrix();
			g.pose().translate(x + (w - font.width(shown) * scale) / 2f, y);
			g.pose().scale(scale, scale);
			g.text(font, shown, 0, 0, 0xFFFFFFFF, true);
			g.pose().popMatrix();
		} finally {
			HudLayout.end(g);
		}
	}
}
