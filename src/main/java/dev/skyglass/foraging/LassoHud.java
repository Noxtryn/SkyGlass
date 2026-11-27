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
 * tag is shown big under the crosshair, without a background, so you can watch it while you aim; "REEL" comes with a sound.
 */
public final class LassoHud {
	private LassoHud() {
	}

	private static Component shown;
	private static boolean reel, wasReel;
	private static long scanAt, heldAt;

	private static boolean struck(Component c) {
		boolean[] any = {false};
		c.visit((style, text) -> {
			if (style.isStrikethrough() && !text.isBlank()) any[0] = true;
			else if (style.isStrikethrough() && text.length() > 0) any[0] = true;
			return java.util.Optional.empty();
		}, net.minecraft.network.chat.Style.EMPTY);
		return any[0];
	}

	private static void scan(Minecraft mc) {
		shown = null;
		reel = false;
		double best = 16 * 16;
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(16), x -> x instanceof ArmorStand && x.hasCustomName())) {
			Component name = e.getCustomName();
			String plain = name.getString().replaceAll("§.", "").strip();
			boolean isReel = plain.equals("REEL");
			if (!isReel && !struck(name) && !name.getString().contains("§m")) continue;
			double d = e.distanceToSqr(mc.player);
			if (d < best) {
				best = d;
				shown = isReel ? Component.literal("REEL").withStyle(net.minecraft.ChatFormatting.YELLOW, net.minecraft.ChatFormatting.BOLD) : name;
				reel = isReel;
			}
		}
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (!GlassConfig.get().lassoHud || mc.player == null || mc.level == null || mc.gui.screen() != null) return;
		long now = System.currentTimeMillis();
		if (SbKey.idOf(mc.player.getMainHandItem()).contains("LASSO")) heldAt = now;
		if (now - heldAt > 3000) {
			shown = null;
			return;
		}
		if (now - scanAt > 50) {
			scanAt = now;
			scan(mc);
			if (reel && !wasReel) mc.player.playSound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 1.6f);
			wasReel = reel;
		}
		if (shown == null) return;
		Font font = mc.font;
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
