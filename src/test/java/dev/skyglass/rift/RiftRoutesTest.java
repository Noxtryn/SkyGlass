package dev.skyglass.rift;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonParser;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class RiftRoutesTest {
	@Test void completeRoutesAndRecovery() {
		int[] counts = {42, 66, 33};
		for (int i = 0; i < 3; i++) {
			var route = MirrorRoute.ROUTES.get(i);
			assertEquals(counts[i], route.points().size());
			MirrorRoute.Step step = null;
			for (int n = 0; n < counts[i]; n++) {
				var pos = route.points().get(n);
				step = MirrorRoute.locate(pos, step);
				assertNotNull(step);
				assertSame(route, step.route());
				assertEquals(Math.min(n + 1, counts[i] - 1), step.next(), route.name() + " at " + n);
			}
			assertNull(MirrorRoute.locate(Vec3.ZERO, step));
			assertEquals(1, MirrorRoute.locate(route.points().getFirst(), step).next());
		}
	}
	@Test void localChecksAreSeparateFromConfirmedProgress() {
		var empty = new RiftGallery.View(null,null,-1);
		assertFalse(empty.editable()); assertEquals("?/8",empty.count());
		var manual = new RiftGallery.View("a/p",null,129);
		assertTrue(manual.editable()); assertTrue(manual.checked(RiftGallery.Charm.MOUNTAIN));
		assertEquals("2/8", manual.count());
		var confirmed = new RiftGallery.View("a/p",new RiftGallery.Snapshot("a","p",java.util.Map.of()),129);
		assertFalse(confirmed.editable()); assertEquals("0/8",confirmed.count());
		assertFalse(confirmed.checked(RiftGallery.Charm.MOUNTAIN));
	}
	@Test void noProfileIsNotZeroProgress() {
		assertNull(RiftGallery.parse("a", "p", JsonParser.parseString("{}").getAsJsonObject()));
		assertNull(RiftGallery.parse("a", "p", JsonParser.parseString("{\"rift\":{\"gallery\":{}}}").getAsJsonObject()));
	}
	@Test void deduplicateAndSeparateProfiles() {
		var me = JsonParser.parseString("""
			{"rift":{"gallery":{"secured_trophies":[{"type":"wyldly_supreme","visits":4},
			{"type":"RIFT_TROPHY_WYLDLY_SUPREME"},"mirrored",null,{"type":"unknown"}]}}}
			""").getAsJsonObject();
		var s = RiftGallery.parse("a","p",me);
		assertEquals("2/8",s.summary());
		assertEquals(4,s.secured().get(RiftGallery.Charm.WYLDLY_SUPREME));
		assertTrue(s.matches("a","P"));
		assertFalse(s.matches("a","q"));
		assertFalse(s.matches("b","p"));
		assertFalse(s.matches("a",null));
	}
}
