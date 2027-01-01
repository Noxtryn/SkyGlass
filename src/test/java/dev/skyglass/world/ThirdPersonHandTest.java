package dev.skyglass.world;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.client.CameraType;
import org.junit.jupiter.api.Test;

/** The item in your hand in third person: when SkyGlass says yes in the game's place. */
class ThirdPersonHandTest {
	@Test
	void bothViewsFromOutsideHaveIt() {
		assertTrue(ThirdPersonHand.shown(true, CameraType.THIRD_PERSON_BACK));
		assertTrue(ThirdPersonHand.shown(true, CameraType.THIRD_PERSON_FRONT));
	}

	/** In first person the game answers itself, and its arm for an empty hand stays. */
	@Test
	void firstPersonIsLeftToTheGame() {
		assertFalse(ThirdPersonHand.shown(true, CameraType.FIRST_PERSON));
	}

	/** 1.1.2027: gone while you look up, back once the head is out of the way, and never gone ahead or down. */
	@Test
	void lookingUpHidesYou() {
		for (float pitch : new float[] {0, -8, 30, 90}) for (double camera : new double[] {0.4, 4}) assertFalse(ThirdPersonHand.gone(false, pitch, camera));
		for (float pitch : new float[] {-16, -45, -90}) assertTrue(ThirdPersonHand.gone(false, pitch, 4));
		assertTrue(ThirdPersonHand.gone(true, -12, 4)); // between the two it stays as it was
		assertFalse(ThirdPersonHand.gone(false, -12, 4));
		assertTrue(ThirdPersonHand.gone(true, 0, 0.8)); // still right behind the head
		assertFalse(ThirdPersonHand.gone(true, 0, 4));
	}

	/** 1.1.2027: the figure's swing ends in the picture, and whatever way it walks stays. */
	@Test
	void theFigureWalksWithoutASwing() {
		var s = new net.minecraft.client.renderer.entity.state.AvatarRenderState();
		s.attackTime = 0.6f; // #mc26.2
		//#mc26.3 s.swingAnimation = 0.6f;
		s.walkAnimationPos = 3;
		s.walkAnimationSpeed = 0.8f;
		ThirdPersonHand.still(s, 4);
		assertTrue(s.attackTime == 0); // #mc26.2
		//#mc26.3 assertTrue(s.swingAnimation == 0);
		assertTrue(s.walkAnimationPos == 3 && s.walkAnimationSpeed == 0.8f);
		ThirdPersonHand.still(s, 0.5);
		assertTrue(s.getMainHandItemState().isEmpty());
	}

	@Test
	void switchedOffNothingChanges() {
		for (CameraType view : CameraType.values()) assertFalse(ThirdPersonHand.shown(false, view), view.name());
	}
}
