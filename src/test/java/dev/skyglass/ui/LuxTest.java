package dev.skyglass.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Theme;
import dev.skyglass.look.Easel;
import dev.skyglass.overlay.OverlayStyle;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 26.12.2026: the calm light in every card, and "Flowing light": off until asked for, nothing at all while it is off, cheap while it is on. */
class LuxTest {
	private static final int[] HUES = {0xFFD24A, 0x4FD8FF, 0xFF5A4E, 0x7CE08A, 0xB79CFF, 0xFF9F43, 0x62D6F5, 0xFF8AD8, 0x6BE68A, 0xFF7AB6};
	private static GlassConfig cfg;
	private static String theme;
	private static int tint, accent, effects;
	private static float density;
	private static java.util.function.LongSupplier clock;

	@BeforeAll
	static void game() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		cfg = GlassConfig.get();
		theme = cfg.theme;
		tint = cfg.tint;
		accent = cfg.accent;
		effects = cfg.effects;
		density = cfg.glassOpacity;
		clock = Lux.clock;
	}

	@BeforeEach
	void look() throws Exception {
		cfg.theme = "glassy";
		cfg.tint = 0x120C1C;
		cfg.accent = 0xFF7AB6;
		cfg.glassOpacity = 0.75f;
		cfg.effects = 1;
		streams().clear();
	}

	@AfterEach
	void still() {
		cfg.flowingLight = false;
		Theme.hud = false;
		Lux.clock = clock;
	}

	@AfterAll
	static void back() {
		cfg.theme = theme;
		cfg.tint = tint;
		cfg.accent = accent;
		cfg.effects = effects;
		cfg.glassOpacity = density;
		Easel.leave();
	}

	@Test
	void settledMetersMatchDirectDrawingThroughChanges() {
		Theme.hud = true;
		for (String style : new String[] {"glassy", "classic"}) {
			cfg.theme = style;
			Spring bar = new Spring(0.35f);
			for (int step = 0; step < 6; step++) {
				if (step == 2) bar.target(0.8f);
				if (step == 3) bar.snap(0.8f);
				int color = step < 4 ? 0 : 0x46CEAB;
				float width = step == 5 ? 63 : 104;
				Easel direct = Easel.of(480, 270);
				Bands.meter(direct, 8, 15, width, bar.value(), color == 0 ? dev.skyglass.gui.Glass.progress(bar.value()) : color, 1f);
				Easel card = Easel.of(480, 270);
				BandFace.meter(card, 8, 15, width, bar, color);
				assertEquals(0, direct.differs(card), style + " step " + step);
			}
		}
	}

	private static Map<?, ?> streams() throws Exception {
		var f = Lux.class.getDeclaredField("STREAMS");
		f.setAccessible(true);
		return (Map<?, ?>) f.get(null);
	}

	/** Ten cards of the HUD, a tooltip and an overlay's window, as they are all on the screen at once at the very most. */
	private static void everything(Easel e) {
		Theme.hud = true;
		for (int i = 0; i < 10; i++) GlassKit.pane(e, 6 + i % 3 * 190, 6 + i / 3 * 120, 170, 60 + i * 5, 8, 1f, HUES[i]);
		Theme.hud = false;
		OverlayStyle.card(e, 120, 60, 700, 420, 0, true, 0); // the light of an overlay wanders in its chosen card
		GlassKit.tooltip(e, 560, 40, 290, 390, 0xFF55FF);
	}

	@Test
	void offUntilAskedFor() throws Exception {
		assertFalse(new GlassConfig().flowingLight);
		try (var in = new InputStreamReader(GlassConfig.class.getResourceAsStream("/assets/skyglass/default-config.json"), StandardCharsets.UTF_8)) {
			assertFalse(JsonParser.parseReader(in).getAsJsonObject().get("flowingLight").getAsBoolean());
		}
	}

	@Test
	void nothingIsWorkedOutWhileItIsOff() throws Exception {
		Easel e = Easel.of(960, 540);
		everything(e);
		assertEquals(0, streams().size(), "switched off");
		cfg.flowingLight = true;
		cfg.effects = 0;
		everything(e);
		assertEquals(0, streams().size(), "with Effects: Off nothing moves");
		cfg.effects = 1;
		cfg.theme = "classic";
		everything(e);
		assertEquals(0, streams().size(), "Classic stands still");
		cfg.theme = "glassy";
		everything(e);
		assertEquals(12, streams().size(), "ten cards, the chosen card of an overlay and a tooltip");
	}

	/** It never jumps: from one step to the next no point of the picture changes by more than the eye takes as one movement. */
	@Test
	void itGlides() throws Exception {
		cfg.flowingLight = true;
		Easel was = null;
		for (int i = 0; i < 12; i++) {
			long now = 100_000L + i * 33L;
			Lux.clock = () -> now;
			Easel e = Easel.of(480, 270);
			Theme.hud = true;
			GlassKit.pane(e, 20, 20, 170, 120, 8, 1f, 0xFFD24A);
			Theme.hud = false;
			GlassKit.tooltip(e, 220, 20, 200, 200, 0xFF55FF);
			int most = 0;
			if (was != null) for (int y = 0; y < 270; y += 3) for (int x = 0; x < 480; x += 3) {
				int a = was.at(x, y), b = e.at(x, y);
				for (int s = 0; s < 24; s += 8) most = Math.max(most, Math.abs((a >> s & 255) - (b >> s & 255)));
			}
			assertTrue(most <= 4, "step " + i + ": " + most);
			was = e;
		}
	}

	/** Words stay readable: at its brightest the light takes little from the contrast of white on the card. */
	@Test
	void whiteStaysReadableOnIt() throws Exception {
		cfg.flowingLight = true;
		for (int i = 0; i < 24; i++) {
			long now = i * 1_700L;
			Lux.clock = () -> now;
			Easel e = Easel.of(480, 270);
			Theme.hud = true;
			GlassKit.pane(e, 20, 20, 170, 120, 8, 1f, HUES[i % HUES.length]);
			Theme.hud = false;
			GlassKit.tooltip(e, 220, 20, 200, 200, i % 2 == 0 ? 0xFFAA00 : 0x55FF55);
			double least = 99;
			for (int y = 24; y < 216; y += 3) for (int x = 24; x < 416; x += 3) if ((x < 186 && y < 136) || x > 224) least = Math.min(least, 1.05 / (bright(e.at(x, y)) + 0.05));
			assertTrue(least >= 7, "contrast " + least + " at " + now);
		}
	}

	private static double bright(int rgb) {
		double l = 0;
		double[] part = {0.2126, 0.7152, 0.0722};
		for (int i = 0; i < 3; i++) {
			double c = (rgb >> 16 - 8 * i & 255) / 255d;
			l += part[i] * (c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4));
		}
		return l;
	}

	/** What it costs, counted instead of timed: a card's light is a couple of hundred small pieces, worked out anew thirty times a second and no more. */
	@Test
	void itCostsNextToNothing() throws Exception {
		cfg.flowingLight = true;
		Easel e = Easel.of(960, 540);
		e.blind = true;
		Map<Object, Object> steps = new java.util.IdentityHashMap<>();
		int[] made = {0};
		for (int frame = 0; frame < 240; frame++) { // one second at 240 frames a second
			long now = 200_000L + frame * 1000L / 240;
			Lux.clock = () -> now;
			everything(e);
			for (Object stream : streams().values()) {
				Object mesh = field(stream, "mesh");
				if (steps.put(stream, mesh) != mesh) made[0]++;
				int corners = ((int[]) field(mesh, "col")).length;
				assertTrue(corners <= 4 * 280, corners / 4 + " pieces in one light");
			}
		}
		assertEquals(12, steps.size());
		assertTrue(made[0] <= 12 * 32, "worked out " + made[0] + " times in a second");
	}

	private static Object field(Object of, String name) throws Exception {
		var f = of.getClass().getDeclaredField(name);
		f.setAccessible(true);
		return f.get(of);
	}
}
