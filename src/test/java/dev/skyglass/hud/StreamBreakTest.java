package dev.skyglass.hud;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.look.Easel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StreamBreakTest {
	@Test void eightMinutesOrUntilPressedAgain() {
		var timer = new StreamBreak.Timer();
		assertEquals(0, timer.left(10));
		timer.toggle(100);
		assertEquals("Bin in 8 Minuten wieder da.", StreamBreak.returnTime(timer.left(100)));
		assertEquals("Ich bin gleich wieder da.", StreamBreak.returnTime(60000));
		assertEquals("8:00", StreamBreak.clock(timer.left(100)));
		assertEquals("7:59", StreamBreak.clock(timer.left(1100)));
		assertEquals("0:01", StreamBreak.clock(timer.left(480099)));
		assertEquals(0, timer.left(480100));
		timer.toggle(400000);
		timer.toggle(400040);
		assertEquals(0, timer.left(400041));
		timer.toggle(500000);
		timer.toggle(990000);
		assertEquals(480000, timer.left(990000));
	}

	@Test void hashKeyIsGivenOnceAndRespectsExistingBindings() throws Exception {
		var cfg = new GlassConfig();
		cfg.rev = 26;
		var sanitize = GlassConfig.class.getDeclaredMethod("sanitize");
		sanitize.setAccessible(true);
		sanitize.invoke(cfg);
		assertEquals(92, cfg.keybinds.remove(StreamBreak.KEY));
		sanitize.invoke(cfg);
		assertFalse(cfg.keybinds.containsKey(StreamBreak.KEY));
		cfg.rev = 26;
		cfg.keybinds.put("@other", 92);
		sanitize.invoke(cfg);
		assertFalse(cfg.keybinds.containsKey(StreamBreak.KEY));
	}

	@Test void smokeMovesOnlyWithEffects() throws Exception {
		var cfg = GlassConfig.get();
		String old = cfg.theme;
		int effects = cfg.effects;
		try {
			cfg.theme = "glassy";
			for (int level : new int[]{0, 1}) {
				cfg.effects = level;
				var a = Easel.of(480, 270);
				a.world();
				StreamBreak.draw(a, a.font(), 480000);
				var b = Easel.of(480, 270);
				b.world();
				StreamBreak.draw(b, b.font(), 479200);
				int changed = 0;
				for (int y = 31; y < 62; y++) for (int x = 106; x < 150; x++)
					if (a.at(x, y) != b.at(x, y)) changed++;
				if (level == 0) assertEquals(0, changed);
				else assertTrue(changed > 20);
			}
			if ("1".equals(System.getenv("SKYGLASS_STREAM_FRAMES"))) {
				var e = Easel.of(480, 270);
				for (int i = 0; i < 80; i++) {
					e.world();
					StreamBreak.draw(e, e.font(), 480000 - i * 50);
					e.save("stream-frame-" + i);
				}
			}
		} finally {
			cfg.theme = old;
			cfg.effects = effects;
			Easel.leave();
		}
	}

	@Test void goldTitleAboveCentre() throws Exception {
		var cfg = GlassConfig.get();
		String old = cfg.theme;
		try {
			for (String theme : new String[]{"glassy", "classic"}) {
				cfg.theme = theme;
				var e = Easel.of(480, 270);
				e.world();
				int sky = e.at(354, 66), clear = e.at(240, 44), middle = e.at(240, 135);
				StreamBreak.draw(e, e.font(), 480000);
				assertNotEquals(sky, e.at(354, 66));
				assertEquals(clear, e.at(240, 44), "no backdrop above the title");
				assertEquals(middle, e.at(240, 135));
				assertEquals(0f, e.pose().m20());
				assertEquals(1f, e.pose().m00());
				e.save("stream-break-" + theme);
			}
		} finally {
			cfg.theme = old;
			Easel.leave();
		}
	}
}
