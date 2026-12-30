package dev.skyglass.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.look.Easel;
import dev.skyglass.mixin.ItemStackRenderStateAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix3x2f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 26.12.2026: an item is asked for as seldom as possible, and never looks different from what the game would draw. */
class ItemPicturesTest {
	/** What the game makes of an item; {@code animated}: it wants to be painted anew in the next frame. */
	private static final class Shown extends TrackingItemStackRenderState implements ItemStackRenderStateAccessor {
		private boolean animated;

		private Shown(Object model, boolean animated) {
			appendModelIdentityElement(model);
			this.animated = animated;
		}

		@Override
		public void skyglass$animated(boolean b) {
			animated = b;
		}

		@Override
		public boolean isAnimated() {
			return animated;
		}
	}

	/** Takes what is drawn, as the game's own list does with the mixin on it. */
	private static final class Taken extends GuiRenderState {
		private final List<GuiItemRenderState> items = new ArrayList<>();

		@Override
		public void addItem(GuiItemRenderState s) {
			ItemPictures.added(s);
			items.add(s);
		}
	}

	/** Minecraft: every item is asked for its model. */
	private static class Game extends GuiGraphicsExtractor {
		private int asked, written;
		private Object model;
		private boolean animated, along, writes;

		private Game() {
			super(null, null, 0, 0); // never called: see Easel#bare
		}

		@Override
		public void item(ItemStack stack, int x, int y) {
			asked++;
			if (along) ItemPictures.other(); // another mod draws a frame around it
			guiRenderState.addItem(new GuiItemRenderState(new Matrix3x2f(pose()), new Shown(model, animated), x, y, null));
		}

		@Override
		public void itemDecorations(Font font, ItemStack stack, int x, int y) {
			written++;
			if (writes) ItemPictures.other();
		}
	}

	private Game g;
	private Taken taken;
	private Font font;
	private ItemStack stack;
	private long now;
	private static boolean bound;

	@BeforeEach
	void start() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		if (!bound) {
			var all = net.minecraft.data.registries.VanillaRegistries.createLookup(); // #mc26.2
			//#mc26.3 var all = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
			for (var p : net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(all)) p.apply();
			bound = true;
		}
		Easel e = Easel.of(100, 100);
		font = Minecraft.getInstance().font;
		g = Easel.bare(Game.class);
		taken = new Taken();
		Easel.set(GuiGraphicsExtractor.class, g, "pose", new org.joml.Matrix3x2fStack(32));
		Easel.set(GuiGraphicsExtractor.class, g, "guiRenderState", taken);
		Easel.set(GuiGraphicsExtractor.class, g, "scissorStack", e.scissorStack);
		g.model = "sword";
		stack = new ItemStack(Items.DIAMOND_SWORD);
		now = 1_000_000;
		ItemPictures.clock = () -> now;
		ItemPictures.forget();
	}

	@AfterEach
	void end() {
		ItemPictures.forget();
		ItemPictures.clock = () -> System.nanoTime() / 1_000_000L;
		Easel.leave();
	}

	/** So many frames, eight milliseconds each; what the last one handed to the game. */
	private GuiItemRenderState frames(int n) {
		for (int i = 0; i < n; i++, now += 8) ItemPictures.item(g, font, stack, 0, 0);
		return taken.items.getLast();
	}

	@Test
	void anItemIsAskedFiveTimesASecond() {
		frames(125); // a second
		assertEquals(125, taken.items.size(), "it is there in every frame");
		assertTrue(g.asked >= 4 && g.asked <= 5, "asked " + g.asked + " times");
		assertEquals(g.asked, g.written, "and nothing is written on it");
	}

	@Test
	void itStandsWhereItIsDrawnNow() {
		frames(1);
		g.pose().pushMatrix().translate(40, 30);
		var s = frames(1);
		assertEquals(40, s.pose().m20());
		assertEquals(30, s.pose().m21());
		assertEquals(1, g.asked);
		ItemPictures.item(g, stack, 5, 6);
		assertEquals(5, taken.items.getLast().x());
		assertEquals(6, taken.items.getLast().y());
	}

	@Test
	void anotherNumberIsSeenAtOnce() {
		g.writes = true;
		frames(3);
		assertEquals(3, g.written, "what is written on it is written in every frame");
		assertEquals(1, g.asked);
		stack.setCount(12);
		frames(1);
		assertEquals(2, g.asked);
		frames(5);
		assertEquals(2, g.asked);
	}

	@Test
	void anotherModelIsSeenAfterAMomentAndOneThatKeepsChangingInEveryFrame() {
		frames(1);
		g.model = "sword, broken";
		var s = frames(40); // a third of a second
		assertEquals(List.of("sword, broken"), s.itemStackRenderState().getModelIdentity());
		int asked = g.asked;
		for (int i = 0; i < 100; i++) {
			g.model = "sword " + i;
			assertEquals(List.of("sword " + i), frames(1).itemStackRenderState().getModelIdentity());
		}
		assertEquals(asked + 100, g.asked);
		frames(100_000 / 8); // it is calm again
		asked = g.asked;
		frames(20);
		assertTrue(g.asked <= asked + 1);
	}

	@Test
	void whatAnotherModDrawsAlongStays() {
		g.along = true;
		frames(50);
		assertEquals(50, g.asked, "the game's own way, in every frame");
	}

	@Test
	void whatMovesByItselfMoves() {
		g.animated = true; // no shine: its texture moves
		frames(50);
		assertEquals(50, g.asked);
		assertTrue(taken.items.getLast().itemStackRenderState().isAnimated());
	}

	/** Enchanted: only the shine moves, thirty times a second, and not at all when nobody can see it. */
	@Test
	void aShineMovesThirtyTimesASecond() {
		stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		g.animated = true;
		var resolver = Easel.bare(Resolver.class);
		Easel.set(Minecraft.class, Minecraft.getInstance(), "itemModelResolver", resolver);
		int anew = 0;
		for (int i = 0; i < 125; i++) if (frames(1).itemStackRenderState().isAnimated()) anew++;
		assertTrue(g.asked <= 5);
		assertEquals(1, resolver.asked, "looked at once whether anything but the shine moves");
		assertTrue(anew >= 28 && anew <= 32, "painted anew " + anew + " times");
		strength(0);
		frames(1);
		for (int i = 0; i < 125; i++) assertFalse(frames(1).itemStackRenderState().isAnimated());
	}

	private static void strength(double to) {
		var o = Easel.bare(net.minecraft.client.Options.class);
		Easel.set(net.minecraft.client.Options.class, o, "glintStrength", new net.minecraft.client.OptionInstance<>("options.glintStrength", net.minecraft.client.OptionInstance.noTooltip(), (c, v) -> c,
				net.minecraft.client.OptionInstance.UnitDouble.INSTANCE, to, v -> { }));
		Easel.set(Minecraft.class, Minecraft.getInstance(), "options", o);
	}

	private static class Resolver extends net.minecraft.client.renderer.item.ItemModelResolver {
		private int asked;

		private Resolver() {
			super(null); // never called
		}

		@Override
		public void updateForTopItem(net.minecraft.client.renderer.item.ItemStackRenderState s, ItemStack stack, net.minecraft.world.item.ItemDisplayContext c, net.minecraft.world.level.Level l,
				net.minecraft.world.entity.ItemOwner o, int seed) {
			asked++;
			assertFalse(stack.hasFoil());
		}
	}

	@Test
	void whatIsGoneIsForgotten() {
		frames(1);
		assertEquals(1, ItemPictures.kept());
		now += 29_000;
		ItemPictures.tick();
		assertEquals(1, ItemPictures.kept(), "a menu opened again after a moment has all of them");
		now += 10_000;
		ItemPictures.tick();
		assertEquals(0, ItemPictures.kept());
	}

	@Test
	void eachStackIsItsOwn() {
		var one = frames(1).itemStackRenderState();
		assertSame(one, frames(1).itemStackRenderState());
		stack = new ItemStack(Items.DIAMOND_SWORD);
		assertNotSame(one, frames(1).itemStackRenderState());
	}
}
