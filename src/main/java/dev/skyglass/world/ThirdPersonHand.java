package dev.skyglass.world;

import dev.skyglass.config.GlassConfig;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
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
