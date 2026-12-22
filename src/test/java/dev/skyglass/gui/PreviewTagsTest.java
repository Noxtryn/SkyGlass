package dev.skyglass.gui;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

/** 22.12.2026: the inventory's player without "Name / 3556 ❤" over it, though a mod shows your own name tag. */
class PreviewTagsTest {
	@Test void theFigureLosesItsNameAndScore() {
		EntityRenderState s = new EntityRenderState();
		s.nameTag = Component.literal("WildBerryDy");
		s.scoreText = Component.literal("3556 ❤");
		s.outlineColor = 7;
		assertSame(s, PreviewTags.strip(s));
		assertNull(s.nameTag);
		assertNull(s.scoreText);
		assertEquals(7, s.outlineColor, "nothing else of the figure changes");
	}

	@Test void noStateIsNoProblem() {
		assertDoesNotThrow(() -> PreviewTags.strip(null));
	}

	/** 22.12.2026: ScaleMe set your render scale to 0.44, so the inventory's player came out too big and cut off at the feet. */
	@Test void theFigureGetsItsOwnScaleBack() {
		net.minecraft.client.renderer.entity.state.LivingEntityRenderState s = new net.minecraft.client.renderer.entity.state.LivingEntityRenderState();
		s.scale = 0.44f;
		assertSame(s, PreviewTags.trueScale(s, 1f));
		assertEquals(1f, s.scale);
		PreviewTags.trueScale(s, Float.NaN);
		assertEquals(1f, s.scale, "no nonsense scale");
		assertDoesNotThrow(() -> PreviewTags.trueScale(null, 1f));
	}
}
