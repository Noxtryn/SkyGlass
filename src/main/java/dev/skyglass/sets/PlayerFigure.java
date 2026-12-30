package dev.skyglass.sets;

import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.PreviewTags;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.gui.pip.GuiEntityRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * Draws the player (own skin) wearing a set of armor pieces, like the wardrobe of SkyHanni. One shared dummy entity is
 * re-dressed for every card: the render state copies the equipment at the moment it is extracted, so this is safe.
 * The dummy never enters the world. Any failure switches the figure off and the cards fall back to plain symbols.
 */
public final class PlayerFigure {
	/** The copy the figure wears of each piece (4.15: not copied for every card in every frame). */
	private static final java.util.Map<ItemStack, ItemStack> COPIES = new java.util.WeakHashMap<>();
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	/** Paints the figure in place of the game, which cannot without a world: for the pictures of the overlays (tests only, null in the game). */
	interface Painter {
		void paint(GuiGraphicsExtractor g, List<ItemStack> pieces, int x1, int y1, int x2, int y2, int scale);
	}

	static Painter painter;

	private static RemotePlayer dummy;
	private static ClientLevel dummyLevel;
	private static boolean broken, inventoryBroken;

	private PlayerFigure() {
	}

	/** True when figures can be drawn right now (setting on, in a world, nothing has gone wrong yet). */
	public static boolean available() {
		Minecraft mc = Minecraft.getInstance();
		return painter != null || !broken && GlassConfig.get().playerModels && mc.level != null && mc.player != null;
	}

	private static RemotePlayer dummy(Minecraft mc) {
		if (dummy == null || dummyLevel != mc.level) {
			dummy = new RemotePlayer(mc.level, mc.player.getGameProfile());
			dummy.setId(-4242); // never collides with a server-assigned entity id
			dummyLevel = mc.level;
		}
		return dummy;
	}

	public static boolean hasPieces(List<ItemStack> pieces) {
		for (ItemStack s : pieces) if (!s.isEmpty()) return true;
		return false;
	}

	/**
	 * Hands the figure to the renderer itself (25.12.2026). Until then the inventory's own method did it before 26.4, and ScaleMe 4 shrinks what goes
	 * through that one to "Your Size": at 0.44 the figures stood less than half as tall in their cards. In a card the card says how big you are, in the
	 * world ScaleMe does. Seen from the front and turned towards the point it is given; 26.4's own portrait always turns towards the mouse.
	 */
	private static Shown figure(int x1, int y1, int x2, int y2, float lift, float lookX, float lookY, LivingEntity p) {
		var state = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p).createRenderState(p, 1f);
		PreviewTags.strip(state);
		state.shadowPieces.clear();
		state.outlineColor = 0;
		float yaw = (float) Math.atan(((x1 + x2) / 2f - lookX) / 40f), pitch = (float) Math.atan(((y1 + y2) / 2f - lookY) / 40f);
		var turn = new Quaternionf().rotateZ((float) Math.PI);
		var tilt = new Quaternionf().rotateX((float) Math.toRadians(pitch * 20f));
		turn.mul(tilt);
		if (state instanceof LivingEntityRenderState l) {
			l.bodyRot = 180f + yaw * 20f;
			l.yRot = yaw * 20f;
			l.xRot = l.pose == Pose.FALL_FLYING ? 0f : -pitch * 20f;
			PreviewTags.trueScale(l, p.getScale()); // the hitbox is measured with the entity's own scale, whatever a mod wrote into the state
			l.boundingBoxWidth /= l.scale;
			l.boundingBoxHeight /= l.scale;
			l.scale = 1f;
		}
		return new Shown(state, new Vector3f(0f, state.boundingBoxHeight / 2f + lift, 0f), turn, tilt);
	}

	/** What the renderer gets of a figure. */
	private record Shown(EntityRenderState state, Vector3f at, Quaternionf turn, Quaternionf tilt) {
		private void draw(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, float scale) {
			g.entity(state, scale, at, turn, tilt, x1, y1, x2, y2);
		}
	}

	// ------------------------------------------------------------------------------------------------ a figure that stays as it is

	/** So long a figure counts as it is, in milliseconds (a little longer for one than for another: never all in one frame) - and so long where a shine moves on it. */
	private static final int AGAIN = 100, SHINE = 33;
	/** The figures that are handed on again and again: for these the renderer may keep the picture it has. */
	private static final java.util.Set<EntityRenderState> KEPT = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

	/**
	 * What a card remembers of its figure (26.12.2026). A full wardrobe is 27 players with all they wear, and each was dressed, posed and painted anew in every frame, by
	 * far the most of the time the wardrobe took. Looking straight ahead a figure is the same for as long as it wears the same: it is handed on again as it was, and
	 * then its picture is kept too ({@link #same}). Ten times a second it is looked at anew, for armour that moves.
	 */
	public static final class Kept {
		private final ItemStack[] pieces = new ItemStack[SLOTS.length];
		private Shown shown;
		private int w, h, scale;
		private long until;

		private boolean fits(List<ItemStack> now, int w, int h, int scale) {
			if (shown == null || this.w != w || this.h != h || this.scale != scale || System.nanoTime() / 1_000_000L >= until) return false;
			for (int i = 0; i < pieces.length; i++) if (pieces[i] != piece(now, i)) return false;
			return true;
		}

		private void keep(Shown s, List<ItemStack> now, int w, int h, int scale) {
			boolean shines = false;
			for (int i = 0; i < pieces.length; i++) shines |= (pieces[i] = piece(now, i)).hasFoil();
			shown = s;
			this.w = w;
			this.h = h;
			this.scale = scale;
			until = System.nanoTime() / 1_000_000L + (shines && Minecraft.getInstance().options.glintStrength().get() > 0 ? SHINE : AGAIN + (System.identityHashCode(this) & 31));
			KEPT.add(s.state);
		}
	}

	/** Whether a picture that was painted for one of our figures still shows it: the very same figure, the same size and turn. Where it stands does not matter. */
	public static boolean same(GuiEntityRenderState was, GuiEntityRenderState now) {
		return was.renderState() == now.renderState() && was.scale() == now.scale() && was.translation().equals(now.translation()) && was.rotation().equals(now.rotation())
				&& java.util.Objects.equals(was.overrideCameraAngle(), now.overrideCameraAngle()) && KEPT.contains(now.renderState());
	}

	private static ItemStack piece(List<ItemStack> pieces, int i) {
		return i < pieces.size() ? pieces.get(i) : ItemStack.EMPTY;
	}

	/**
	 * You in your own inventory (26.12.2026, asked for): as big as Minecraft means it there, like in the cards, whatever "Your Size" ScaleMe has for the world.
	 * Same place, same size and same turn as the game's own call; false when it could not be drawn, then the game does it itself.
	 */
	public static boolean inventory(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, float scale, float lift, float lookX, float lookY, LivingEntity you) {
		if (inventoryBroken || you == null) return false;
		try {
			figure(x1, y1, x2, y2, lift, lookX, lookY, you).draw(g, x1, y1, x2, y2, scale);
			return true;
		} catch (Throwable t) {
			dev.skyglass.debug.DebugLog.error("sets.PlayerFigure:inventory", t);
			inventoryBroken = true;
			SkyGlass.LOGGER.warn("SkyGlass: could not draw the inventory's figure, the game draws it", t);
			return false;
		}
	}

	/**
	 * The size of a figure that stays inside its tile (22.12.2026: it filled the whole card, its arms over the frame and over the rarity bars).
	 * One unit is one pixel per block; dressed, a player is about 0.9 blocks wide and {@link #TALL} high.
	 */
	public static int scale(int tileW, int tileH) {
		// 6.2 (asked for): a touch smaller (was 0.88 of the tile height) so the figure sits normally, not filling the card
		return Math.max(8, Math.min(Math.round(tileW / 1.04f), Math.round(tileH * 0.80f / TALL)));
	}

	/** How many pixels high the figure of {@link #scale} stands in its tile. */
	static int tall(int tileW, int tileH) {
		return Math.min(tileH, Math.round(scale(tileW, tileH) * TALL));
	}

	/** How high a dressed player is, in blocks. */
	public static final float TALL = 1.88f;

	/**
	 * Draws the figure into the middle of the box, "scale" pixels per block, and turns it towards (lookX, lookY) - pass the box centre for a straight look.
	 * {@code kept}: what the card remembers of it, for one that always looks the same way; null while it follows the mouse. Returns false when nothing was drawn.
	 */
	public static boolean draw(GuiGraphicsExtractor g, Kept kept, List<ItemStack> pieces, int x1, int y1, int x2, int y2, int scale, float lookX, float lookY) {
		if (!available()) return false;
		if (painter != null) {
			painter.paint(g, pieces, x1, y1, x2, y2, scale);
			return true;
		}
		try {
			if (kept == null || !kept.fits(pieces, x2 - x1, y2 - y1, scale)) {
				RemotePlayer p = dummy(Minecraft.getInstance());
				for (int i = 0; i < SLOTS.length; i++) p.setItemSlot(SLOTS[i], COPIES.computeIfAbsent(piece(pieces, i), ItemStack::copy));
				Shown s = figure(x1, y1, x2, y2, 0.0625f, lookX, lookY, p);
				if (kept == null) {
					s.draw(g, x1, y1, x2, y2, scale);
					return true;
				}
				kept.keep(s, pieces, x2 - x1, y2 - y1, scale);
			}
			kept.shown.draw(g, x1, y1, x2, y2, scale);
			return true;
		} catch (Throwable t) {
			dev.skyglass.debug.DebugLog.error("sets.PlayerFigure:67", t);
			broken = true;
			dummy = null;
			SkyGlass.LOGGER.warn("SkyGlass: could not draw the player figure, falling back to symbols", t);
			return false;
		}
	}
}
