package dev.skyglass.world;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.SkyGlass;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * The colour a mob shows most (6.12.2026, the owner: "die farbe des mob esp soll die sein die das mob in % am meisten hat" - a mob 80 %
 * red, 10 % white, 8 % blue and 2 % grey glows red, exactly that red). Its texture is read once - from the resource packs in use, so a
 * pack's look counts - its pixels go into colour groups (twelve hues, and black, grey and white for the colourless ones), the biggest
 * group wins, and its colour is the average of the pixels in it. Kept per texture and per mob; -1 when a mob's texture cannot be read
 * (a downloaded skin).
 */
public final class MobColor {
	private MobColor() {
	}

	private static final Map<Identifier, Integer> BY_TEXTURE = new HashMap<>();
	private static final Int2IntOpenHashMap BY_MOB = new Int2IntOpenHashMap();
	private static Level level;

	static {
		BY_MOB.defaultReturnValue(Integer.MIN_VALUE);
	}

	/** The mob's main colour (0xRRGGBB), or {@code fallback} when it is not known. */
	public static int of(Entity e, int fallback) {
		if (e.level() != level) { // another world: the ids belong to other mobs
			BY_MOB.clear();
			level = e.level();
		}
		int c = BY_MOB.get(e.getId());
		if (c == Integer.MIN_VALUE) {
			c = -1;
			Identifier tex = texture(e);
			if (tex != null) c = BY_TEXTURE.computeIfAbsent(tex, MobColor::read);
			if (BY_MOB.size() > 4096) BY_MOB.clear();
			BY_MOB.put(e.getId(), c);
		}
		return c < 0 ? fallback : c;
	}

	/** The texture the game draws the mob with (its variant: a cold frog, a blue axolotl), or null. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	private static Identifier texture(Entity e) {
		try {
			EntityRenderer r = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e);
			if (!(r instanceof LivingEntityRenderer lr)) return null;
			EntityRenderState st = r.createRenderState(e, 0f);
			return st instanceof LivingEntityRenderState ls ? lr.getTextureLocation(ls) : null;
		} catch (RuntimeException ex) {
			return null;
		}
	}

	private static int read(Identifier tex) {
		try {
			Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(tex);
			if (res.isEmpty()) return -1;
			try (InputStream in = res.get().open(); NativeImage img = NativeImage.read(in)) {
				int w = img.getWidth(), h = img.getHeight();
				int[] px = new int[w * h];
				for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = img.getPixel(x, y);
				return dominant(px);
			}
		} catch (Exception ex) {
			SkyGlass.LOGGER.debug("Mob colour of {} could not be read: {}", tex, ex.toString());
			return -1;
		}
	}

	/** Twelve hues (red in the middle of the first), then black, grey and white. */
	static final int GROUPS = 15;

	/** The group of one colour: by its hue, or - nearly without colour - by how bright it is. */
	static int group(int rgb) {
		float[] hsb = java.awt.Color.RGBtoHSB(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF, null);
		if (hsb[2] < 0.13f) return 12; // black (a dark colour shows as black)
		if (hsb[1] < 0.2f) return hsb[2] < 0.62f ? 13 : 14; // grey, white
		return (int) (hsb[0] * 12 + 0.5f) % 12;
	}

	/**
	 * The colour of the biggest group of the pixels ARGB; see-through pixels do not count. A hue's group gets half of its two neighbours
	 * as well when the groups are compared (a red spread over both sides of the line between two groups is still one red), but only
	 * its own pixels make the colour. -1 when there is nothing to see.
	 */
	static int dominant(int[] argb) {
		long[] n = new long[GROUPS], r = new long[GROUPS], g = new long[GROUPS], b = new long[GROUPS];
		for (int p : argb) {
			if ((p >>> 24) < 128) continue;
			int k = group(p & 0xFFFFFF);
			n[k]++;
			r[k] += p >> 16 & 0xFF;
			g[k] += p >> 8 & 0xFF;
			b[k] += p & 0xFF;
		}
		int best = -1;
		double bestScore = 0;
		for (int k = 0; k < GROUPS; k++) {
			if (n[k] == 0) continue;
			double score = k < 12 ? n[k] + 0.5 * (n[(k + 11) % 12] + n[(k + 1) % 12]) : n[k];
			if (score > bestScore) {
				bestScore = score;
				best = k;
			}
		}
		if (best < 0) return -1;
		return (int) (r[best] / n[best]) << 16 | (int) (g[best] / n[best]) << 8 | (int) (b[best] / n[best]);
	}
}
