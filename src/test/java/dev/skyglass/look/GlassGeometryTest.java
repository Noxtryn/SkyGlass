package dev.skyglass.look;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Theme;
import dev.skyglass.gui.QuadBatch;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlassGeometryTest {
	@Test
	void cachedGlassMatchesFirstDrawAndRespondsToThemeAndPose() {
		GlassConfig cfg = GlassConfig.get();
		String theme = cfg.theme;
		int tint = cfg.tint;
		float density = cfg.glassOpacity;
		boolean hud = Theme.hud;
		try {
			cfg.theme = "glassy";
			cfg.tint = 0x112233;
			cfg.glassOpacity = .71f;
			Theme.hud = true;
			Easel first = Easel.of(180, 120);
			GlassKit.pane(first, 22, 21, 100, 55, 9);
			Easel cached = Easel.of(180, 120);
			GlassKit.pane(cached, 22, 21, 100, 55, 9);
			assertEquals(0, first.differs(cached));
			Easel moved = Easel.of(180, 120);
			moved.pose().translate(12, 0);
			GlassKit.pane(moved, 22, 21, 100, 55, 9);
			assertTrue(first.differs(moved) > 0);
			cfg.tint = 0xCC8844;
			Easel recolored = Easel.of(180, 120);
			GlassKit.pane(recolored, 22, 21, 100, 55, 9);
			assertTrue(first.differs(recolored) > 0);
			Easel empty = Easel.of(180, 120);
			Easel hidden = Easel.of(180, 120);
			hidden.pose().translate(-100000, -100000);
			GlassKit.pane(hidden, 22, 21, 100, 55, 9);
			assertEquals(0, empty.differs(hidden));
		} finally {
			cfg.theme = theme;
			cfg.tint = tint;
			cfg.glassOpacity = density;
			Theme.hud = hud;
			Glass.abort();
			Easel.leave();
		}
	}

	private static final class Deferred extends GuiRenderState implements QuadBatch.Frame {
		final List<GuiElementRenderState> elements = new ArrayList<>();
		final List<QuadBatch> retained = new ArrayList<>();

		@Override public void addGuiElement(GuiElementRenderState element) { elements.add(element); }
		@Override public void skyglass$retain(QuadBatch batch) { retained.add(batch); }

		void paintAndReset(GuiRenderState painter) {
			for (GuiElementRenderState element : elements) painter.addGuiElement(element);
			elements.clear();
			for (QuadBatch batch : retained) batch.recycle();
			retained.clear();
		}
	}

	@Test
	void submittedBatchesKeepTheirVerticesUntilReset() {
		try {
			for (int frame = 0; frame < 2; frame++) {
				Easel immediate = Easel.of(180, 120);
				Glass.round(immediate, 10, 10, 80, 40, 8, 0xFFE03020);
				Glass.round(immediate, 90, 50, 70, 50, 10, 0xFF40A0E0);
				Easel delayed = Easel.of(180, 120);
				GuiRenderState painter = delayed.guiRenderState;
				Deferred state = new Deferred();
				Easel.set(GuiGraphicsExtractor.class, delayed, "guiRenderState", state);
				Glass.round(delayed, 10, 10, 80, 40, 8, 0xFFE03020);
				Glass.round(delayed, 90, 50, 70, 50, 10, 0xFF40A0E0);
				assertEquals(2, state.retained.size());
				state.paintAndReset(painter);
				assertEquals(0, immediate.differs(delayed));
			}
		} finally {
			Glass.abort();
			Easel.leave();
		}
	}

}
