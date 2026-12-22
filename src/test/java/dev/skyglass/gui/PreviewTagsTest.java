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
}
