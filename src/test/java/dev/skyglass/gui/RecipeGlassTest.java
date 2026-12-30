package dev.skyglass.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.look.Easel;
import dev.skyglass.gui.RecipePicture.Part;
import dev.skyglass.gui.RecipePicture.Run;
import java.util.Arrays;
import java.util.List;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The pictures of a recipe viewer read into parts. Drawn here in the greys of Minecraft's old windows, copied from nowhere. */
class RecipeGlassTest {
	private static final int GREY = 0xFFC6C6C6, SLOT = 0xFF8B8B8B, EDGE = 0xFF373737, WHITE = 0xFFFFFFFF, BLACK = 0xFF000000, DARK = 0xFF3F3F3F;

	@BeforeAll
	static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	private static final class Sheet {
		final int w, h;
		final int[] px;

		Sheet(int w, int h, int argb) {
			this.w = w;
			this.h = h;
			px = new int[w * h];
			Arrays.fill(px, argb);
		}

		Sheet fill(int x, int y, int fw, int fh, int argb) {
			for (int yy = y; yy < y + fh; yy++) for (int xx = x; xx < x + fw; xx++) px[yy * w + xx] = argb;
			return this;
		}

		/** A slot as the game has them: dark above and on the left, white below and on the right, two corners between. */
		Sheet slot(int x, int y, int sw, int sh) {
			return fill(x, y, sw, sh, SLOT).fill(x, y, sw - 1, 1, EDGE).fill(x, y, 1, sh - 1, EDGE).fill(x + 1, y + sh - 1, sw - 1, 1, WHITE).fill(x + sw - 1, y + 1, 1, sh - 1, WHITE);
		}

		/** A window's frame with cut corners. */
		Sheet frame() {
			fill(0, 0, w, 1, BLACK).fill(0, h - 1, w, 1, BLACK).fill(0, 0, 1, h, BLACK).fill(w - 1, 0, 1, h, BLACK).fill(1, 1, w - 2, 1, WHITE).fill(1, 1, 1, h - 2, WHITE);
			fill(2, h - 2, w - 3, 1, 0xFF555555).fill(w - 2, 2, 1, h - 3, 0xFF555555);
			return fill(0, 0, 2, 1, 0).fill(0, 0, 1, 2, 0).fill(w - 2, h - 1, 2, 1, 0).fill(w - 1, h - 2, 1, 2, 0);
		}

		RecipePicture read() {
			return RecipePicture.read(px, w, h, false);
		}
	}

	static void filled(Easel e) {
		e.pose().pushMatrix();
		try {
			e.pose().translate(42, 102);
			if (RecipeGlass.on()) RecipeGlass.draw(e, recipe().read(), 0, 0, 130, 58);
			else e.fill(0, 0, 130, 58, GREY);
			for (int i = 0; i < 8; i++) e.item(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND), 4 + i % 4 * 18, 4 + i / 4 * 18);
			e.item(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_BLOCK), 105, 12);
		} finally {
			e.pose().popMatrix();
		}
	}

	private static Sheet recipe() {
		Sheet s = new Sheet(130, 58, GREY).frame();
		for (int i = 0; i < 8; i++) s.slot(3 + i % 4 * 18, 3 + i / 4 * 18, 18, 18);
		s.slot(100, 7, 26, 26);
		for (int i = 0; i < 7; i++) s.fill(80 + i, 13 + i, 1, 13 - 2 * i, SLOT); // a sign: a triangle that points to the result
		return s;
	}

	@Test
	void aRecipesPictureIsReadIntoItsParts() {
		RecipePicture p = recipe().read();
		assertTrue(p.card);
		assertEquals(9, p.slots.size());
		assertTrue(p.slots.containsAll(List.of(new Part(3, 3, 18, 18), new Part(57, 21, 18, 18), new Part(100, 7, 26, 26))), p.slots.toString());
		assertEquals(13, p.runs.size(), "thirteen lines of the triangle, nothing of a frame");
		assertTrue(p.runs.contains(new Run(80, 19, 7, SLOT)), p.runs.toString());
		assertTrue(p.windows.isEmpty());
	}

	@Test
	void aWindowForAMobIsFoundAndAFlatPictureIsNoCard() {
		RecipePicture p = new Sheet(160, 100, GREY).fill(5, 5, 62, 62, BLACK).fill(7, 7, 58, 58, WHITE).fill(8, 8, 56, 56, DARK).slot(90, 20, 18, 18).read();
		assertFalse(p.card);
		assertEquals(List.of(new Part(8, 8, 56, 56)), p.windows);
		assertEquals(List.of(new Part(90, 20, 18, 18)), p.slots);
		assertTrue(p.runs.isEmpty(), p.runs.toString());
		assertEquals(List.of(new Part(0, 0, 18, 18)), new Sheet(18, 18, 0).slot(0, 0, 18, 18).read().slots, "a slot of its own");
	}

	/** A pipe that runs into a slot (a brewing stand's) breaks its frame: it is a slot all the same. */
	@Test
	void aSlotWithSomethingJoinedToItIsFound() {
		RecipePicture p = new Sheet(60, 40, GREY).slot(30, 10, 18, 18).fill(14, 12, 18, 3, SLOT).read();
		assertEquals(List.of(new Part(30, 10, 18, 18)), p.slots);
		assertEquals(List.of(new Run(14, 12, 16, SLOT), new Run(14, 13, 16, SLOT), new Run(14, 14, 16, SLOT)), p.runs);
	}

	@Test
	void aTexturePacksOwnPictureStays() {
		assertNull(new Sheet(130, 58, 0xFF202531).fill(10, 10, 18, 18, 0xFF3A4152).read());
		assertNull(new Sheet(20, 20, 0).read());
	}

	/** A flame or a filling arrow is art: white and colours are part of it, only its grey ground goes. */
	@Test
	void ofASignWithColoursOnlyTheGroundGoes() {
		RecipePicture p = RecipePicture.read(new Sheet(16, 16, GREY).fill(4, 4, 3, 2, WHITE).fill(7, 4, 2, 2, 0xFFFFB600).px, 16, 16, true);
		assertNotNull(p);
		assertEquals(List.of(new Run(4, 4, 3, WHITE), new Run(7, 4, 2, 0xFFFFB600), new Run(4, 5, 3, WHITE), new Run(7, 5, 2, 0xFFFFB600)), p.runs);
	}

	@Test
	void signsKeepTheirShapeAndLoseTheirOutline() {
		int[] dark = new Sheet(14, 14, 0).fill(3, 3, 8, 8, BLACK).fill(4, 4, 6, 6, 0xFF2B2B2B).px;
		int[][] runs = RecipeGlass.dark(dark, 14);
		assertEquals(6, runs.length);
		assertTrue(Arrays.equals(new int[] {4, 4, 6, 255}, runs[0]), Arrays.toString(runs[0]));
		int[] pressed = new Sheet(16, 16, 0xFF282828).fill(0, 0, 16, 1, 0xFF030303).fill(0, 0, 1, 16, 0xFF030303).fill(5, 6, 4, 2, 0xFF090909).px;
		runs = RecipeGlass.pressed(pressed, 16);
		assertEquals(2, runs.length);
		assertTrue(Arrays.equals(new int[] {5, 6, 4, 255}, runs[0]), Arrays.toString(runs[0]));
	}

	/** Dark letters turn light, a colour keeps its hue, what is light already stays: each can be read on the dark window. */
	@Test
	void wordsCanBeReadOnDarkGlass() {
		assertEquals(0xFFFFFFFF, RecipeGlass.words(0xFFFFFFFF));
		assertEquals(0xFFFFAA00, RecipeGlass.words(0xFFFFAA00));
		for (int c : new int[] {0x404040, 0x000000, 0x555555, 0x0000AA, 0xAA0000, 0x00AA00, 0xAA00AA, 0xAA7305, 0x808080, 0x5555FF}) {
			int to = RecipeGlass.words(0xFF000000 | c);
			assertTrue(contrast(to, 0x1A2030) >= 4.5, Integer.toHexString(c) + " -> " + Integer.toHexString(to));
		}
		int[] seen = new int[3];
		FormattedCharSequence line = FormattedCharSequence.composite(FormattedCharSequence.forward("a", Style.EMPTY), FormattedCharSequence.forward("b", Style.EMPTY.withColor(0x0000AA)));
		RecipeGlass.words(line).accept((i, style, cp) -> {
			seen[0]++;
			if (cp == 'b') seen[1] = style.getColor().getValue();
			else seen[2] = style.getColor() == null ? 1 : 0;
			return true;
		});
		assertEquals(2, seen[0]);
		assertEquals(RecipeGlass.words(0xFF0000AA) & 0xFFFFFF, seen[1]);
		assertEquals(1, seen[2]);
	}

	private static double contrast(int a, int b) {
		double x = light(a) + 0.05, y = light(b) + 0.05;
		return Math.max(x, y) / Math.min(x, y);
	}

	private static double light(int rgb) {
		double[] c = {(rgb >> 16 & 255) / 255.0, (rgb >> 8 & 255) / 255.0, (rgb & 255) / 255.0};
		for (int i = 0; i < 3; i++) c[i] = c[i] <= 0.03928 ? c[i] / 12.92 : Math.pow((c[i] + 0.055) / 1.055, 2.4);
		return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
	}

	/** The parts drawn as glass on a window. The picture lies in build/look. */
	@Test
	void aRecipeInGlass() throws Exception {
		GlassConfig c = GlassConfig.get();
		String theme = c.theme;
		try {
			c.theme = "glassy";
			assertTrue(RecipeGlass.on());
			Easel e = Easel.of(480, 300);
			e.world();
			assertTrue(RecipeGlass.sprite(e, net.minecraft.resources.Identifier.fromNamespaceAndPath("rrv", "recipe_screen"), 150, 60, 176, 150, -1));
			e.pose().pushMatrix();
			e.pose().translate(173, 84);
			RecipeGlass.draw(e, recipe().read(), 0, 0, 130, 58);
			e.pose().popMatrix();
			e.save("recipe-glass");
			c.theme = "classic";
			assertFalse(RecipeGlass.on(), "Classic keeps Minecraft's own windows");
		} finally {
			c.theme = theme;
		}
	}
}
