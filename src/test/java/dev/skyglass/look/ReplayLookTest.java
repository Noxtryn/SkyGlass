package dev.skyglass.look;

import dev.skyglass.config.GlassConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ReplayLookTest {
	private final String theme = GlassConfig.get().theme;

	@AfterEach
	void back() {
		GlassConfig.get().theme = theme;
	}

	@Test
	void theWindowAndTheGhostsNumber() throws Exception {
		for (String t : new String[] {"glassy", "classic"}) {
			GlassConfig.get().theme = t;
			Easel e = Easel.of(640, 360);
			e.world();
			dev.skyglass.replay.ReplaySample.draw(e, e.font());
			e.save("replay-" + t);
			e = Easel.of(320, 60);
			e.world();
			dev.skyglass.race.GhostSample.draw(e, e.font());
			e.save("ghost-" + t);
		}
	}
}
