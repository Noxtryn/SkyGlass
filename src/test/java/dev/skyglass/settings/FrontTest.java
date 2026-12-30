package dev.skyglass.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** SkyGlass 7 (docs/CONFIG-7.md): Now says nothing of its own, and every category has its area. */
class FrontTest {
	@BeforeAll static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	@Test void everyNameIsASettingAndNoPlaceHasMoreThanSix() {
		for (var e : Front.TOP.entrySet()) {
			App a = Front.app(e.getKey());
			assertNotNull(a, e.getKey());
			List<String> known = a.pages.get(0).features().stream().map(o -> o.title).toList();
			for (String n : e.getValue()) assertTrue(known.contains(n.split("\\|")[0]), e.getKey() + ": " + n);
			assertTrue(e.getValue().size() <= Front.MOST, e.getKey());
		}
		for (Island i : Island.values()) {
			List<Front.Row> rows = Front.at(i);
			assertEquals(Front.area(i) == null, rows.isEmpty(), i.name());
			assertTrue(rows.size() <= Front.MOST, i.name());
			assertEquals(rows.size(), new HashSet<>(rows.stream().map(Front.Row::opt).toList()).size(), i.name());
			for (Front.Row r : rows) {
				assertTrue(r.name().length() <= 28, r.name());
				assertFalse(r.opt().soft, r.name() + ": what shines through walls stays inside");
			}
		}
		assertEquals(Front.MOST, Front.at(Island.HOLLOWS).size());
		assertEquals(Front.MOST, Front.at(Island.MINESHAFT).size());
		assertEquals(Front.MOST, Front.at(Island.DWARVEN).size());
	}

	@Test void everyIslandAreaIsOnNow() {
		assertEquals(new HashSet<>(Front.areas().get(1).apps().stream().map(a -> a.title).toList()), Front.TOP.keySet());
	}

	@Test void everyCategoryHasOneArea() {
		List<App> reached = new ArrayList<>();
		for (Front.Area a : Front.areas()) reached.addAll(a.apps());
		reached.remove(Front.NOW);
		Set<App> all = new HashSet<>(Catalog.apps());
		all.removeIf(App::profiles);
		assertEquals(all.size(), reached.size());
		assertEquals(all, new HashSet<>(reached));
		assertEquals(List.of("Now", "Islands", "Screen", "Items", "Tools", "System"), Front.areas().stream().map(Front.Area::title).toList());
		assertEquals("Islands", Front.areaOf(Front.app("Mining")).title());
		assertNull(Front.areaOf(Front.app("Profiles")));
	}

	/** Its rows are the settings themselves: they still belong to their own page, and a page keeps every row it had. */
	@Test void nowBorrowsAndTakesNothing() {
		GlassConfig c = GlassConfig.get();
		Page mining = Catalog.page("Mining");
		int groups = mining.groups.size();
		boolean on = mining.master.on();
		try {
			if (!on) mining.master.setOn.accept(c, true);
			Page now = Front.now(Island.DWARVEN);
			assertSame(now, Front.now(Island.DWARVEN));
			assertEquals("Dwarven Mines", now.title);
			assertEquals(3 * Front.MOST, Front.nowRows.size());
			for (Front.Row r : Front.nowRows) {
				assertTrue(r.opt().owner() != now);
			}
			assertEquals(groups, mining.groups.size());
			mining.master.setOn.accept(c, false);
			Page off = Front.now(Island.DWARVEN);
			assertTrue(off != now);
			assertEquals(2 * Front.MOST, Front.nowRows.size());
			assertSame(mining.master, off.groups.get(0).opts().get(0));
		} finally {
			if (mining.master.on() != on || !on) mining.master.setOn.accept(c, on);
		}
	}

	@Test void theSearchKnowsWhatWasMeant() {
		Opt o = Front.at(Island.GOLD_MINE).get(0).opt();
		assertEquals("Commission HUD", o.title);
		assertTrue(SettingsScreen.rank(o, "commission hud") < SettingsScreen.rank(o, "commission"));
		assertTrue(SettingsScreen.rank(o, "commission") < SettingsScreen.rank(o, "hud"));
		assertTrue(SettingsScreen.rank(o, "hud") < SettingsScreen.rank(o, "ommis"));
		assertTrue(SettingsScreen.rank(o, "ommis") < SettingsScreen.rank(o, "dwarven"));
	}
}
