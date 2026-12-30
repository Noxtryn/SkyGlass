package dev.skyglass.packs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import dev.skyglass.combat.GhostAreaPack;
import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;

/**
 * Settings are asked what they are set to while there is no game: by tests, by the list for the AI. Then no pack is in use - it used to be a crash that only
 * did not show when somebody else had asked less than a second before (25.12.2026: a test that failed on a busy computer only).
 */
class PacksWithoutTheGameTest {
	@Test void noGameNoPackHoweverLongAgoSomebodyAsked() throws Exception {
		forget(IconPack.class, "selectedAt");
		forget(GhostAreaPack.class, "selectedAt");
		forget(SkyGlassPack.class, "lookAt");
		assertFalse(IconPack.selected());
		assertEquals(0, IconPack.theme());
		assertFalse(SkyGlassPack.found());
		assertFalse(SkyGlassPack.icons());
		assertFalse(GhostAreaPack.selected());
	}

	private static void forget(Class<?> in, String when) throws Exception {
		Field f = in.getDeclaredField(when);
		f.setAccessible(true);
		f.setLong(null, 0);
	}
}
