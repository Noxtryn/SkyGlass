package dev.skyglass.gui;

import dev.skyglass.mixin.ItemStackRenderStateAccessor;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.Objects;
import java.util.function.LongSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;

/**
 * Items as Minecraft draws them, but without asking in every frame what they look like (26.12.2026: the storage shows more than two hundred at once, and a
 * third of its time went into that). Minecraft looks for an item's model in every frame, and everything enchanted it also paints anew in every frame, as its shine
 * might have moved. Here what Minecraft made of an item is shown again, and asked for anew five times a second - at once when its number or its wear changed, and in
 * every frame while its model keeps changing. A shine moves thirty times a second, and one that nobody can see ("Glint Strength" at zero) costs nothing any more.
 * <p>
 * Whatever another mod draws together with an item stays: such an item goes the game's way in every frame ({@link #added}, {@link #other}).
 */
public final class ItemPictures {
	private ItemPictures() {
	}

	/** So long what Minecraft said about an item counts (a little longer for one than for another: never all in one frame), and so long a changing one is watched. */
	private static final int ASK = 200, WATCH = 5_000;
	/** So often a shine moves. */
	private static final int SHINE = 33;
	/** What was not on the screen for so long is forgotten. */
	private static final int KEEP = 30_000;

	private static final class Face {
		/** What Minecraft made of it; null: it has to be asked in every frame. */
		private TrackingItemStackRenderState state;
		private Object identity;
		private int count, damage, changes;
		private long until, watched, used, beat;
		/** Nothing is written on it: no number, no bar, no cooldown. */
		private boolean bare;
		/** Minecraft would paint it anew in every frame, and only because of its shine; {@code known}: that was looked at for this model. */
		private boolean shines, known;
	}

	private static final Reference2ObjectOpenHashMap<ItemStack, Face> FACES = new Reference2ObjectOpenHashMap<>();
	private static long swept;
	/** Milliseconds; the tests have their own. */
	static LongSupplier clock = () -> System.nanoTime() / 1_000_000L;

	/** An item alone. */
	public static void item(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
		item(g, null, stack, x, y);
	}

	/** An item with what is written on it. */
	public static void item(GuiGraphicsExtractor g, Font font, ItemStack stack, int x, int y) {
		if (stack.isEmpty()) return;
		long now = clock.getAsLong();
		Face f = FACES.get(stack);
		if (f == null) FACES.put(stack, f = new Face());
		f.used = now;
		if (f.state == null || now >= f.until || f.count != stack.getCount() || f.damage != stack.getDamageValue()) {
			ask(g, font, stack, x, y, f, now);
			return;
		}
		if (f.shines) shine(f, now);
		g.guiRenderState.addItem(new GuiItemRenderState(new Matrix3x2f(g.pose()), f.state, x, y, g.scissorStack.peek()));
		if (font != null && !f.bare) g.itemDecorations(font, stack, x, y);
	}

	/** The game draws it, and what it hands on is kept when it is nothing but the item. */
	private static void ask(GuiGraphicsExtractor g, Font font, ItemStack stack, int x, int y, Face f, long now) {
		GuiItemRenderState made;
		boolean alone;
		listen();
		try {
			g.item(stack, x, y);
		} finally {
			made = heard;
			alone = !more;
			listening = false;
		}
		f.state = null;
		if (made != null && alone && made.x() == x && made.y() == y && made.pose().equals(g.pose(), 1e-6f) && Objects.equals(made.scissorArea(), g.scissorStack.peek())) {
			TrackingItemStackRenderState s = made.itemStackRenderState();
			Object identity = s.getModelIdentity();
			if (!identity.equals(f.identity)) {
				if (f.identity != null) f.watched = now + ((long) WATCH << Math.min(4, f.changes++));
				f.identity = identity;
				f.known = false;
			}
			f.count = stack.getCount();
			f.damage = stack.getDamageValue();
			if (now >= f.watched) {
				if (!f.known) f.shines = s.isAnimated() && onlyShines(stack);
				f.known = true;
				if (f.shines || !s.isAnimated()) {
					f.state = s;
					f.until = now + ASK + (System.identityHashCode(stack) & 63);
					if (f.shines) shine(f, now);
				}
			}
		}
		if (font == null) {
			f.bare = false;
			return;
		}
		listen();
		try {
			g.itemDecorations(font, stack, x, y);
		} finally {
			f.bare = heard == null && !more;
			listening = false;
		}
	}

	/** An enchanted item keeps the picture it has, and only every few frames the game is told that it has to be painted anew. All that look the same are at the same time. */
	private static void shine(Face f, long now) {
		if (!((Object) f.state instanceof ItemStackRenderStateAccessor s)) return;
		boolean moved = false;
		if (strength() > 0) {
			long beat = (now + (f.identity.hashCode() & 0xFFFF)) / SHINE;
			moved = beat != f.beat;
			f.beat = beat;
		}
		s.skyglass$animated(moved);
	}

	private static double strength() {
		Minecraft mc = Minecraft.getInstance();
		return mc.options == null ? 1 : mc.options.glintStrength().get();
	}

	/** Whether an item would stand still if it did not shine: then nothing but its shine moves. */
	private static boolean onlyShines(ItemStack stack) {
		if (!stack.hasFoil()) return false;
		Minecraft mc = Minecraft.getInstance();
		ItemStack dull = stack.copy();
		dull.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
		TrackingItemStackRenderState s = new TrackingItemStackRenderState();
		mc.getItemModelResolver().updateForTopItem(s, dull, ItemDisplayContext.GUI, mc.level, mc.player, 0);
		return !s.isAnimated();
	}

	/** In every tick of the game: what was not on the screen for a while is forgotten. */
	public static void tick() {
		if (FACES.isEmpty()) return;
		long now = clock.getAsLong();
		if (now - swept < KEEP / 4 && now >= swept) return;
		swept = now;
		FACES.values().removeIf(f -> now - f.used > KEEP || now < f.used);
		if (FACES.isEmpty()) FACES.trim();
	}

	/** For the tests: as at the start. */
	static void forget() {
		FACES.clear();
	}

	static int kept() {
		return FACES.size();
	}

	// ------------------------------------------------------------------------------------------------ what the game hands on (mixin/GuiRenderStateMixin)

	private static boolean listening, more;
	private static GuiItemRenderState heard;

	private static void listen() {
		listening = true;
		more = false;
		heard = null;
	}

	/** An item was handed to the renderer. */
	public static void added(GuiItemRenderState item) {
		if (!listening) return;
		if (heard != null) more = true;
		heard = item;
	}

	/** Something that is no item was. */
	public static void other() {
		more = true;
	}
}
