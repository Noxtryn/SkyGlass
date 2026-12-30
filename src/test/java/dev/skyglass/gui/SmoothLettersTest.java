package dev.skyglass.gui;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.RenderPipelines; // #mc<26.4
import org.junit.jupiter.api.Test;
import org.lwjgl.system.MemoryUtil;

/** Smooth letters beside Iris: a coloured picture of the same letter, which the game draws just like the grey one. */
class SmoothLettersTest {
	@Test
	void aGreyLetterBecomesTheSameInColour() {
		int[] strength = {0, 1, 26, 127, 128, 255};
		var grey = new NativeImage(NativeImage.Format.LUMINANCE, 3, 2, false);
		for (int i = 0; i < strength.length; i++) MemoryUtil.memPutByte(grey.getPointer() + i, (byte) strength[i]);
		try (var out = SmoothLetters.coloured(grey)) {
			assertEquals(NativeImage.Format.RGBA, out.format());
			assertEquals(3, out.getWidth());
			assertEquals(2, out.getHeight());
			for (int i = 0; i < strength.length; i++) assertEquals(strength[i] * 0x01010101, out.getPixel(i % 3, i / 3), "point " + i);
		}
	}

	@Test
	void anyOtherPictureStaysAsItIs() {
		try (var colour = new NativeImage(2, 2, true)) {
			assertSame(colour, SmoothLetters.coloured(colour));
		}
	}

	/**
	 * The one difference between the two kinds is IS_GRAYSCALE, which spreads the grey over all four values. With more than that the letters would look different. (26.4 has
	 * no list of its text pipelines any more.)
	 */
	@Test
	void theGameDrawsBothKindsAlike() {
		var pairs = new Object[][] {
				{RenderPipelines.GUI_TEXT, RenderPipelines.GUI_TEXT_GRAYSCALE}, // #mc<26.4
				{RenderPipelines.TEXT, RenderPipelines.TEXT_GRAYSCALE}, // #mc<26.4
				{RenderPipelines.TEXT_SEE_THROUGH, RenderPipelines.TEXT_GRAYSCALE_SEE_THROUGH}, // #mc<26.4
				{RenderPipelines.TEXT_POLYGON_OFFSET, RenderPipelines.TEXT_GRAYSCALE_POLYGON_OFFSET}, // #mc<26.4
		};
		for (var pair : pairs) {
			var colour = all(pair[0]);
			var grey = all(pair[1]);
			// behind a wall 26.3 draws grey letters without blending; as coloured ones they keep the soft edge they have everywhere else
			if (pair[0].toString().endsWith("text_see_through") && grey.toString().contains("blendFunction=Optional.empty")) assertNotNull(grey.put("getColorTargetStates", colour.get("getColorTargetStates")));
			assertEquals(colour.toString(), grey.toString().replace("IS_GRAYSCALE", "").replaceAll("[, ]+(?=[]}])|(?<=[\\[{])[, ]+", ""), pair[0].toString());
		}
	}

	/** Only the textures of our own font are drawn softly, whichever was asked for before. */
	@Test void onlyOurOwnLettersAreSoft() {
		Object ours = new Object(), games = new Object();
		assertFalse(SmoothLetters.soft(ours));
		SmoothLetters.mark(ours);
		assertTrue(SmoothLetters.soft(ours));
		assertFalse(SmoothLetters.soft(games));
		assertTrue(SmoothLetters.soft(ours));
	}

	/** Everything a pipeline says about itself, but its name and its place in the order. */
	private static java.util.Map<String, String> all(Object pipeline) {
		var out = new java.util.TreeMap<String, String>();
		for (var m : pipeline.getClass().getMethods()) {
			if (m.getParameterCount() > 0 || !m.getName().matches("(get|is|wants).+") || m.getName().matches("getLocation|getSortKey|getClass")) continue;
			try {
				Object said = m.invoke(pipeline);
				out.put(m.getName(), said instanceof Object[] many ? java.util.Arrays.deepToString(many) : String.valueOf(said));
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(m.getName(), e);
			}
		}
		assertTrue(out.size() >= 8, out.keySet().toString());
		return out;
	}
}
