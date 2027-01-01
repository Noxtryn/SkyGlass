package dev.skyglass.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.mining.GemFocus;
import dev.skyglass.mining.GemRush;
import net.minecraft.client.Minecraft;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 1.1.2027: the chain of gemstones at the crosshair, with every step of the effects. */
class GemRushLook {
	@BeforeAll static void boot() {
		LookTest.boot();
	}

	@AfterEach void clean() throws Exception {
		set(GemFocus.class, "gem", "");
		set(field(GemRush.class, "CHAIN"), "n", 0);
		LookTest.back();
	}

	@Test void theChain() throws Exception {
		set(GemFocus.class, "gem", "Jasper");
		Object chain = field(GemRush.class, "CHAIN");
		var shards = GemRush.class.getDeclaredMethod("shards", long.class, int.class);
		shards.setAccessible(true);
		for (int effects = 0; effects <= 2; effects++) for (int n : new int[] {37, 150}) {
			GlassConfig.get().theme = "glassy";
			GlassConfig.get().effects = effects;
			((java.util.List<?>) field(GemRush.class, "SHARDS")).clear();
			long now = System.currentTimeMillis();
			set(chain, "n", n);
			set(chain, "at", now);
			set(GemRush.class, "marked", n == 150 ? 150 : 25);
			set(GemRush.class, "markAt", n == 150 ? now : 0L);
			set(GemRush.class, "emptyAt", n == 150 ? now : 0L);
			if (n == 150) shards.invoke(null, now, 10);
			assertEquals(n == 150 && effects == 2 ? 10 : 0, ((java.util.List<?>) field(GemRush.class, "SHARDS")).size());
			Easel e = Easel.of(427, 240), before = Easel.of(427, 240);
			e.world = before.world = "cave";
			e.world();
			before.world();
			Thread.sleep(120);
			GemRush.render(e, Minecraft.getInstance().font);
			assertTrue(e.differs(before) > 40, "effects " + effects);
			e.save("gem-rush-" + effects + "-" + n);
		}
	}

	private static Object field(Class<?> c, String name) throws ReflectiveOperationException {
		var f = c.getDeclaredField(name);
		f.setAccessible(true);
		return f.get(null);
	}

	private static void set(Object on, String name, Object v) throws ReflectiveOperationException {
		Class<?> c = on instanceof Class<?> k ? k : on.getClass();
		var f = c.getDeclaredField(name);
		f.setAccessible(true);
		f.set(on instanceof Class<?> ? null : on, v);
	}
}
