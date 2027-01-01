package dev.skyglass.world;

import dev.skyglass.config.GlassConfig;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;

/**
 * The item in your hand in third person, too (25.12.2026, asked for): in the same place as in first person, as big and with the same swing. The game draws it itself.
 * It only asks first whether you look through your own eyes, and with the switch on that question is answered with yes (mixin/VisualGameRendererMixin). So whatever
 * changes the hand counts in both views: Hand Item Tools, the texture pack, and what other mods set for it.
 * <p>
 * With a shader pack on, Iris draws the hand instead of the game, and asks the same (mixin/IrisHandMixin).
 */
public final class ThirdPersonHand {
	private ThirdPersonHand() {
	}

	/** Whether the hand is drawn although the view is behind or in front of you. Then only what it holds: your arm is in the picture already. */
	public static boolean shown() {
		return shown(GlassConfig.get().handThirdPerson, Minecraft.getInstance().options.getCameraType());
	}

	static boolean shown(boolean on, CameraType view) {
		return on && !view.isFirstPerson();
	}

	/** Nearer than this the camera is pushed against you by a wall: what your figure holds would fill the picture. */
	private static final double NEAR = 2.5;

	/**
	 * 1.1.2027, asked for: the swing is not shown twice. While the item is at the edge of the picture your own figure only walks, and with the camera right behind
	 * you it holds nothing. Only the picture of this frame is changed - what the game and the server know of your swing stays.
	 */
	public static void still(Entity e, EntityRenderState state) {
		Minecraft mc = Minecraft.getInstance();
		if (e != mc.player || !(state instanceof ArmedEntityRenderState s) || !GlassConfig.get().figureOnlyWalks || !shown()) return;
		still(s, mc.gameRenderer.mainCamera().position().distanceTo(e.getEyePosition()));
	}

	static void still(ArmedEntityRenderState s, double camera) {
		s.attackTime = 0; // #mc26.2
		//#mc26.3 s.swingAnimation = 0;
		if (camera < NEAR) s.getMainHandItemState().clear();
	}

	/** Looking up further than the first your figure goes, and it comes back below the second: no flicker in between. Degrees, up is negative. */
	private static final float UP = -15, LEVEL = -10;
	/** With the camera this near your head covers the picture. */
	private static final double HEAD = 1.5;
	private static boolean gone;

	/** Whether your own figure is not drawn: the camera behind you looks up at it. In the view from the front it never is. */
	public static boolean gone(Entity e) {
		Minecraft mc = Minecraft.getInstance();
		if (e != mc.player) return false;
		if (!GlassConfig.get().figureGoneUp || mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK || mc.getCameraEntity() != e) return gone = false;
		return gone = gone(gone, e.getXRot(), mc.gameRenderer.mainCamera().position().distanceTo(e.getEyePosition()));
	}

	static boolean gone(boolean was, float pitch, double camera) {
		return pitch < UP || was && (pitch < LEVEL || camera < HEAD);
	}

	/**
	 * What else keeps the game from drawing a hand: a hidden HUD, sleep, no body of your own. The game asks this apart from the view, Iris all in one - so for Iris
	 * it is asked here.
	 */
	public static boolean free() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.getCameraEntity() == mc.player && !mc.player.isSleeping() && !mc.gui.hud.isHidden()
				&& mc.gameMode != null && mc.gameMode.getPlayerMode() != GameType.SPECTATOR;
	}
}
