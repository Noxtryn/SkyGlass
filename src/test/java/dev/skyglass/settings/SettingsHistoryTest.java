package dev.skyglass.settings;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.hud.HudLayout;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class SettingsHistoryTest {
	private final GlassConfig c = GlassConfig.get();
	private final boolean dirty = Opt.dirty;

	@BeforeAll static void boot() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		Catalog.all();
	}

	@BeforeEach void isolate() throws Exception {
		dev.skyglass.look.Easel.set(GlassConfig.class, null, "instance", new GlassConfig());
		assertFalse(SettingsHistory.available());
	}

	@AfterEach void restore() {
		dev.skyglass.look.Easel.set(GlassConfig.class, null, "instance", c);
		assertFalse(SettingsHistory.available());
		Opt.dirty = dirty;
	}

	private static Opt option(String title) {
		return Catalog.all().stream().filter(o -> o.title.equals(title)).findFirst().orElseThrow();
	}

	@Test void switchAndHistoryLimit() {
		Opt o = option("SkyGlass's own letters");
		boolean start = o.on();
		for (int i = 0; i < 21; i++) {
			var step = SettingsHistory.begin();
			o.toggle();
			step.finish();
		}
		SettingsHistory.begin().finish();
		for (int i = 0; i < 20; i++) {
			assertTrue(SettingsHistory.available());
			SettingsHistory.undo();
			assertEquals(i % 2 == 0 ? start : !start, o.on());
		}
		assertFalse(SettingsHistory.available());
	}

	@Test void dragIsOneStepAndLaterChangesWin() {
		Opt o = option("Glass density");
		o.set(0.5);
		var step = SettingsHistory.begin();
		o.setFrac(0);
		o.setFrac(0.5f);
		o.setFrac(1);
		step.finish();
		SettingsHistory.undo();
		assertEquals(0.5, o.number());
		assertFalse(SettingsHistory.available());
		step = SettingsHistory.begin();
		o.set(0.25);
		step.finish();
		o.set(1);
		SettingsHistory.undo();
		assertEquals(1, o.number());
	}

	@Test void wholePackageAndCustomSelection() {
		var cfg = GlassConfig.get();
		var p = Packs.all.stream().filter(pack -> pack.switches.size() > 5).findFirst().orElseThrow();
		for (var o : p.switches) o.setOn.accept(cfg, false);
		p.switches.getLast().setOn.accept(cfg, true);
		var before = p.switches.stream().map(Opt::on).toList();
		cfg.packMine.put(p.page.title, List.of("Previous choice"));
		var step = SettingsHistory.begin();
		p.set(cfg, Packs.FULL);
		step.finish();
		assertNotEquals(before, p.switches.stream().map(Opt::on).toList());
		SettingsHistory.undo();
		assertEquals(before, p.switches.stream().map(Opt::on).toList());
		assertEquals(List.of("Previous choice"), cfg.packMine.get(p.page.title));
		assertFalse(SettingsHistory.available());
	}

	@Test void moveAndResizeCard() {
		var cfg = GlassConfig.get();
		var card = HudLayout.ELEMENTS.getFirst();
		cfg.hudPos.remove(card.id());
		var move = SettingsHistory.hud();
		HudLayout.moveTo(card, 32, 60, 800, 500);
		HudLayout.moveTo(card, 90, 85, 800, 500);
		move.finish();
		float x = cfg.hudPos.get(card.id()).fx;
		var resize = SettingsHistory.begin();
		HudLayout.rescale(card, 1.5f, 800, 500);
		resize.finish();
		SettingsHistory.undo();
		assertEquals(x, cfg.hudPos.get(card.id()).fx);
		assertEquals(1f, HudLayout.scale(card));
		SettingsHistory.undo();
		assertFalse(cfg.hudPos.containsKey(card.id()));
	}

	@Test void oldAndNewNamesStaySearchable() {
		var longNames = new java.util.ArrayList<String>();
		for (Opt o : Catalog.all()) {
			String name = ShortNames.of(o);
			if (name.length() > 30) longNames.add(name);
			for (String title : List.of(o.title, name)) {
				String q = title.toLowerCase(Locale.ROOT);
				assertTrue(o.matches(q), title);
				assertEquals(0, SettingsScreen.rank(o, q), title);
			}
		}
		assertTrue(longNames.isEmpty(), longNames.toString());
	}
}
