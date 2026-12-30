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

	@Test
	void switchedOffNothingChanges() {
		for (CameraType view : CameraType.values()) assertFalse(ThirdPersonHand.shown(false, view), view.name());
	}
}
