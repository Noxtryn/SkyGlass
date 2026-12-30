package dev.skyglass.gui;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.system.MemoryUtil;

/**
 * Smooth fonts beside Iris (25.12.2026). Minecraft keeps the letters of a TTF font - the one of SkyGlass Pack, or of another pack - as grey pictures and draws them with
 * programs of their own. Iris has none for those: with a shader pack on, name tags, holograms and signs in such a font turn black. As coloured pictures the letters go the
 * way of the game's pixel letters, which Iris knows, and look as before: the game's shader makes the same four values out of a grey one (core/text, IS_GRAYSCALE). Only behind a
 * wall they look better in 26.3, which forgets the soft edge of the grey ones there.
 * <p>
 * Only with Iris in the game, and decided once: a letter may not change its kind while the game holds it.
 */
public final class SmoothLetters {
	private SmoothLetters() {
	}

	public static final boolean COLOURED = FabricLoader.getInstance().isModLoaded("iris");

	/** The same letter as a coloured picture. The grey one is closed; any other picture comes back as it is. */
	public static NativeImage coloured(NativeImage grey) {
		if (grey.format() != NativeImage.Format.LUMINANCE) return grey;
		int w = grey.getWidth(), h = grey.getHeight();
		NativeImage out = new NativeImage(w, h, false);
		long from = grey.getPointer(), to = out.getPointer();
		for (int i = 0, n = w * h; i < n; i++) MemoryUtil.memPutInt(to + 4L * i, (MemoryUtil.memGetByte(from + i) & 0xff) * 0x01010101);
		grey.close();
		return out;
	}

	// ------------------------------------------------------------------------------------------------ soft edges

	/** While a letter of our own font goes into its texture. */
	public static boolean own;
	private static final java.util.Set<Object> OWN = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
	private static Object last;
	private static boolean lastOwn;

	/** Our font's textures: a new one is remembered with its first letter. */
	public static void remember(net.minecraft.client.gui.font.glyphs.BakedSheetGlyph glyph) {
		if (glyph != null) mark(glyph.createGlyph(0, 0, -1, 0, net.minecraft.network.chat.Style.EMPTY, 0, 0).textureView());
	}

	static void mark(Object texture) {
		OWN.add(texture);
		last = null;
	}

	/**
	 * Whether what is in this texture is drawn softly (27.12.2026, asked for: sharper letters, the same font). The game makes letters smaller by leaving out points, which
	 * turns round edges into steps; ours, held twice as large as they are shown at GUI scale 2, are averaged instead. Asked for every letter, so the last answer is kept.
	 */
	public static boolean soft(Object texture) {
		if (texture != last) {
			lastOwn = OWN.contains(texture);
			last = texture;
		}
		return lastOwn;
	}
}
