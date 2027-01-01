package dev.skyglass.packs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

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
		assertFalse(SkyGlassPack.found());
		assertFalse(SkyGlassPack.icons());
		assertFalse(GhostAreaPack.selected());
	}

	/** The vacuum look was always on: it asked for a file that lies in the mod. What it asks for may lie in the pack's Ghost look only. */
	@Test void theGhostLookIsKnownByAPictureOfItsOwn() throws Exception {
		Field f = GhostAreaPack.class.getDeclaredField("SIGN");
		f.setAccessible(true);
		var sign = (net.minecraft.resources.Identifier) f.get(null);
		String path = "assets/" + sign.getNamespace() + "/" + sign.getPath();
		assertNull(GhostAreaPack.class.getClassLoader().getResource(path), "neither the mod nor the game may bring it");
		org.junit.jupiter.api.Assumptions.assumeTrue(PackCarrier.carries(), "this build carries no pack (-Ppack)");
		var at = new java.util.ArrayList<String>();
		try (var in = PackCarrier.class.getResourceAsStream(PackCarrier.ZIP); var zip = new java.util.zip.ZipInputStream(in)) {
			for (var e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) if (e.getName().endsWith(path)) at.add(e.getName());
		}
		assertEquals(java.util.List.of("skyglass_mist/" + path), at);
	}

	private static void forget(Class<?> in, String when) throws Exception {
		Field f = in.getDeclaredField(when);
		f.setAccessible(true);
		f.setLong(null, 0);
	}
}
