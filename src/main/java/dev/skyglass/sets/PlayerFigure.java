package dev.skyglass.sets;

import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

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

	private static RemotePlayer dummy;
	private static ClientLevel dummyLevel;
	private static boolean broken;

	private PlayerFigure() {
	}

	/** True when figures can be drawn right now (setting on, in a world, nothing has gone wrong yet). */
	public static boolean available() {
		Minecraft mc = Minecraft.getInstance();
		return !broken && GlassConfig.get().playerModels && mc.level != null && mc.player != null;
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

	/* #mc26.4
	// 26.4's own portrait always turns towards the mouse; this one towards the point it is given, as until 26.3
	private static void figure(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int scale, float lift, float lookX, float lookY, RemotePlayer p) {
		var state = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p).createRenderState(p, 1f);
		state.shadowPieces.clear();
		state.outlineColor = 0;
		float yaw = (float) Math.atan(((x1 + x2) / 2f - lookX) / 40f), pitch = (float) Math.atan(((y1 + y2) / 2f - lookY) / 40f);
		var turn = new org.joml.Quaternionf().rotateZ((float) Math.PI);
		var tilt = new org.joml.Quaternionf().rotateX((float) Math.toRadians(pitch * 20f));
		turn.mul(tilt);
		if (state instanceof net.minecraft.client.renderer.entity.state.LivingEntityRenderState l) {
			l.bodyRot = 180f + yaw * 20f;
			l.yRot = yaw * 20f;
			l.xRot = l.pose == net.minecraft.world.entity.Pose.FALL_FLYING ? 0f : -pitch * 20f;
			l.boundingBoxWidth /= l.scale;
			l.boundingBoxHeight /= l.scale;
			l.scale = 1f;
		}
		g.entity(state, scale, new org.joml.Vector3f(0f, state.boundingBoxHeight / 2f + lift, 0f), turn, tilt, x1, y1, x2, y2);
	}
	#end */

	/**
	 * The size of a figure that stays inside its tile (22.12.2026: it filled the whole card, its arms over the frame and over the rarity bars).
	 * One unit is one pixel per block; dressed, a player is about 0.9 blocks wide and {@link #TALL} high.
	 */
	public static int scale(int tileW, int tileH) {
		// 6.2 (asked for): a touch smaller (was 0.88 of the tile height) so the figure sits normally, not filling the card
		return Math.max(8, Math.min(Math.round(tileW / 1.04f), Math.round(tileH * 0.80f / TALL)));
	}

	/** How high a dressed player is, in blocks. */
	public static final float TALL = 1.88f;

	/**
	 * Draws the figure into the middle of the box, "scale" pixels per block, and turns it towards (lookX, lookY) - pass the box centre for a straight look.
	 * Returns false when nothing was drawn.
	 */
	public static boolean draw(GuiGraphicsExtractor g, List<ItemStack> pieces, int x1, int y1, int x2, int y2, int scale, float lookX, float lookY) {
		if (!available()) return false;
		try {
			Minecraft mc = Minecraft.getInstance();
			RemotePlayer p = dummy(mc);
			for (int i = 0; i < SLOTS.length; i++) {
				p.setItemSlot(SLOTS[i], i < pieces.size() ? COPIES.computeIfAbsent(pieces.get(i), ItemStack::copy) : ItemStack.EMPTY);
			}
			InventoryScreen.extractEntityInInventoryFollowsMouse(g, x1, y1, x2, y2, scale, 0.0625f, lookX, lookY, p); // #mc<26.4
			//#mc26.4 figure(g, x1, y1, x2, y2, scale, 0.0625f, lookX, lookY, p);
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
