package dev.skyglass.combat;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.monster.Creeper;

/**
 * How the ghosts of the Mist are drawn (1.56.14, reworked in 1.56.19 after the owner's resource pack). A ghost is an invisible charged
 * creeper: all you see is the charge around it, a shell a little bigger - and wider - than a creeper. With a look chosen (Money Making
 * Methods > Ghosts > Ghosts look like) that shell is drawn solid and fully lit in the look's colour instead of the swirl; the creeper
 * itself stays invisible, so there is no creeper face and no creeper pattern - one wide figure of one colour:
 * <ul>
 * <li><b>Pink</b> (default) - magenta, cyan once it has taken damage, as in the owner's pack;</li>
 * <li><b>Black</b> - black with ice-blue wisps;</li>
 * <li><b>Smoke</b> (blue and pink), <b>Aurora</b> (teal and violet), <b>Ember</b> (dark with fire), <b>Gold</b>, <b>Your accent</b> -
 * smoke that drifts over it in two colours.</li>
 * </ul>
 * Every look has a second colour for a ghost you have hit, so you see at once which one you are on. The textures are small (64 x 32),
 * painted anew ten times a second only for the smoke looks while ghosts are on screen; with Effects: Off they stand still. Only in the
 * Mist; every other creeper stays as it is.
 */
public final class GhostLook {
	private GhostLook() {
	}

	public static final String[] NAMES = {"As Hypixel shows them", "Pink", "Black", "Smoke", "Aurora", "Ember", "Gold", "Your accent"};
	private static final int PINK = 1, BLACK = 2, ACCENT = 7, W = 64, H = 32;
	/** Marks a ghost that has taken damage (in the number on its render state). */
	private static final int HURT = 0x1000;
	/** Per look: the two colours the smoke runs between and the colour of its wisps - whole, and once hit. */
	private static final int[][] COLORS = {null, {0xC0237E, 0xE02C96, 0xFF5CB8}, {0x0A0A10, 0x262636, 0x9FE7FF}, {0x9FC4FF, 0xFFB4EC, 0xFFFFFF},
			{0x8FF2DE, 0xC4A8FF, 0xFFFFFF}, {0xFF8A3D, 0xFFD27A, 0xFFF4D6}, {0xE8B84A, 0xFFF0A8, 0xFFFFFF}, null};
	private static final int[][] HURT_COLORS = {null, {0x1690BE, 0x1FB4EA, 0x7ADFFF}, {0x0A1A26, 0x123A50, 0x9FE7FF}, {0x7AA8FF, 0x9FC4FF, 0xFFFFFF},
			{0x5AE0C8, 0x8FF2DE, 0xFFFFFF}, {0xFF5A2A, 0xFF8A3D, 0xFFD27A}, {0xC8962A, 0xE8B84A, 0xFFF0A8}, null};

	private static final DynamicTexture[] TEXTURES = new DynamicTexture[NAMES.length * 2];
	private static final Identifier[] IDS = new Identifier[NAMES.length * 2];
	private static final long[] PAINTED = new long[NAMES.length * 2];
	private static boolean broken;

	/** The chosen look: 0 = as Hypixel shows them. */
	public static int preset() {
		// The bundled resource pack supplies the Ghost's charged-creeper texture while it is active in the Mist.
		if (GlassConfig.get().ghostAreaPack && Ghosts.inMist()) return 0;
		int p = GlassConfig.get().ghostLook;
		return p < 0 || p >= NAMES.length ? 0 : p;
	}

	/** A creeper's render state was filled: in the Mist, with a look chosen, it is a ghost whose charge shell gets the look. */
	public static void extract(Creeper creeper, CreeperRenderState state) {
		GhostState ghost = (GhostState) (Object) state;
		if (!Ghosts.inMist() || preset() == 0) {
			ghost.skyglass$ghost(0);
			return;
		}
		state.isInvisible = true; // only the shell, never the creeper under it
		state.isInvisibleToPlayer = true;
		state.isPowered = true;
		boolean hurt = creeper.getHealth() < creeper.getMaxHealth() * 0.999f;
		ghost.skyglass$ghost((1 + (creeper.getId() & 0xFF)) | (hurt ? HURT : 0));
	}

	/** The scale a creeper is drawn at: a ghost with a look is a bit bigger, everything else as it is. */
	public static float size(CreeperRenderState state) {
		if (((GhostState) (Object) state).skyglass$ghost() == 0) return 1f;
		return Math.max(1f, Math.min(1.6f, GlassConfig.get().ghostSize));
	}

	/**
	 * A ghost died (its death began this tick): with Effects: Full it bursts into a small puff of dust in its look's colour where it
	 * stood - a dozen particles, nothing that stays. Minimal and Off: nothing (no particles there).
	 */
	public static void died(net.minecraft.world.entity.Entity e) {
		int p = preset();
		Minecraft mc = Minecraft.getInstance();
		if (p == 0 || !Fx.full() || mc.level == null) return;
		int rgb = p == ACCENT ? Ui.accent() & 0xFFFFFF : HURT_COLORS[p][1];
		var dust = new net.minecraft.core.particles.DustParticleOptions(rgb, 1.6f);
		java.util.Random rnd = new java.util.Random();
		for (int i = 0; i < 12; i++) {
			double a = rnd.nextDouble() * Math.PI * 2, s = 0.06 + rnd.nextDouble() * 0.08;
			mc.level.addParticle(dust, e.getX(), e.getY() + 0.4 + rnd.nextDouble() * 1.6, e.getZ(), Math.cos(a) * s, 0.04 + rnd.nextDouble() * 0.05, Math.sin(a) * s);
		}
	}

	/** The texture of a ghost's shell, or null to leave the swirl as it is. */
	public static Identifier shell(int ghost) {
		int p = preset();
		if (p == 0 || broken) return null;
		try {
			return painted(p, (ghost & HURT) != 0, System.currentTimeMillis());
		} catch (Exception e) {
			dev.skyglass.debug.DebugLog.error("combat.GhostLook:97", e);
			broken = true; // once is enough: Hypixel's swirl from now on
			SkyGlass.LOGGER.warn("Ghost look could not be painted: {}", e.toString());
			return null;
		}
	}

	/** The colour the shell is drawn with: a little breathing in its brightness, each ghost at its own pace (none with Effects: Off). */
	public static int tint(int ghost) {
		if (preset() == BLACK || Fx.none()) return 0xFFFFFFFF;
		float k = 0.88f + 0.12f * (float) Math.sin((System.currentTimeMillis() % 1_000_000L) / 650.0 + (ghost & 0xFF) * 0.7);
		int v = Math.round(255 * k);
		return 0xFF000000 | v << 16 | v << 8 | v;
	}

	// ------------------------------------------------------------------------------------------------ painting

	private static Identifier painted(int p, boolean hurt, long now) {
		int k = p * 2 + (hurt ? 1 : 0);
		if (TEXTURES[k] == null) {
			NativeImage image = new NativeImage(W, H, false);
			paint(image, p, hurt, 0f);
			TEXTURES[k] = new DynamicTexture(() -> "skyglass ghost look", image);
			TEXTURES[k].upload();
			IDS[k] = Identifier.fromNamespaceAndPath("skyglass", "ghost_look_" + k);
			Minecraft.getInstance().getTextureManager().register(IDS[k], TEXTURES[k]);
			PAINTED[k] = now;
		} else if (p > BLACK && now - PAINTED[k] >= 100 && !Fx.none()) { // the smoke drifts: ten pictures a second
			PAINTED[k] = now;
			paint(TEXTURES[k].getPixels(), p, hurt, (now % 3_600_000L) / 1000f);
			TEXTURES[k].upload();
		}
		return IDS[k];
	}

	/**
	 * Paints the shell on the creeper's texture layout (head 0-32 x 0-16, legs 0-16 x 16-32, body 16-40 x 16-32): one colour, the
	 * smoke looks with drifting smoke in it, a little lighter at the head, a little darker towards the feet, the legs a lighter hem.
	 */
	private static void paint(NativeImage image, int p, boolean hurt, float time) {
		int[] col = p == ACCENT
				? hurt ? new int[] {mix(Ui.accent(), 0xFFFFFF, 0.55f), mix(Ui.accent(), 0xFFFFFF, 0.85f), 0xFFFFFF}
						: new int[] {mix(Ui.accent(), 0x000000, 0.1f), mix(Ui.accent(), 0xFFFFFF, 0.3f), 0xFFFFFF}
				: (hurt ? HURT_COLORS : COLORS)[p];
		boolean even = p == PINK;
		for (int y = 0; y < H; y++) {
			for (int x = 0; x < W; x++) {
				float n = cloud(x * 0.16f + time * 0.30f, y * 0.16f - time * 0.55f, p); // smoke that drifts upwards
				n = Math.max(0f, Math.min(1f, (n - 0.2f) / 0.6f));
				if (even) n = 0.4f + n * 0.2f; // Pink: one even colour, the smoke only a breath in it
				int c = mix(col[0], col[1], n * n * (3 - 2 * n));
				float wisp = cloud(x * 0.35f - time * 0.45f, y * 0.35f + time * 0.2f, p + 11);
				if (wisp > 0.6f && !even) c = mix(c, col[2], (wisp - 0.6f) / 0.4f * (p == BLACK ? 0.45f : 0.6f));
				if (y < 16) c = mix(c, col[2], 0.12f); // the head a little lighter
				else if (x < 16) c = mix(c, col[2], 0.25f); // the legs: a lighter hem
				else c = mix(c, 0x000000, (y - 16) / 16f * 0.25f); // the body darker towards the feet
				image.setPixel(x, y, 0xFF000000 | c);
			}
		}
	}

	/** Soft noise between 0 and 1: three layers of it, each finer and fainter. */
	private static float cloud(float x, float y, int seed) {
		return noise(x, y, seed) * 0.6f + noise(x * 2.1f, y * 2.1f, seed + 1) * 0.3f + noise(x * 4.3f, y * 4.3f, seed + 2) * 0.1f;
	}

	private static float noise(float x, float y, int seed) {
		int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
		float fx = x - xi, fy = y - yi;
		fx = fx * fx * (3 - 2 * fx);
		fy = fy * fy * (3 - 2 * fy);
		float a = hash(xi, yi, seed), b = hash(xi + 1, yi, seed), c = hash(xi, yi + 1, seed), d = hash(xi + 1, yi + 1, seed);
		return a + (b - a) * fx + (c + (d - c) * fx - (a + (b - a) * fx)) * fy;
	}

	private static float hash(int x, int y, int seed) {
		int h = x * 374761393 + y * 668265263 + seed * 1442695041;
		h = (h ^ (h >>> 13)) * 1274126177;
		return ((h ^ (h >>> 16)) & 0xFFFF) / 65535f;
	}

	/** A colour between two (0xRRGGBB), t from 0 to 1. */
	private static int mix(int a, int b, float t) {
		float k = Math.max(0f, Math.min(1f, t));
		int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * k);
		int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * k);
		int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * k);
		return r << 16 | g << 8 | bl;
	}
}
