package dev.skyglass.look;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import dev.skyglass.nav.RouteCatalog;
import dev.skyglass.nav.RouteCatalog.Listing;
import dev.skyglass.nav.RouteScreen;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 1.1.2027: the three lines as you come into a mineshaft, and the routes window with its shelves. */
class ShaftLook {
	@BeforeAll static void boot() {
		LookTest.boot();
	}

	@AfterEach void clean() throws Exception {
		Titles.TURN.drop(c -> true);
		LookTest.back();
	}

	@Test void theTitle() throws Exception {
		Object[][] all = {{"ONYX 2", 0x4A4A55, "3 CORPSES TO OPEN", "MONEY", 0x55FF6A}, {"RUBY CRYSTAL", 0xE8454F, "4 CORPSES TO OPEN", "NO MONEY", 0xFF4B4B},
				{"LITTLEFOOT'S DEN", 0x3A6BE0, "1 CORPSE TO OPEN", "NO MONEY", 0xFF4B4B}, {"TOPAZ 1", 0xFFD83D, "1 CORPSE TO OPEN", "GRIND", 0xFFC83D}};
		for (int[] size : new int[][] {{640, 360}, {427, 240}}) for (int i = 0; i < all.length; i++) {
			Easel e = Easel.of(size[0], size[1]);
			e.world = "cave";
			e.world();
			Titles.arrival((String) all[i][0], (int) all[i][1], (String) all[i][2], (String) all[i][3], (int) all[i][4]);
			Titles.show("READY", "Mining Speed Boost", 0x6CB8FF); // comes in the same moment: never shown
			Thread.sleep(700);
			Easel before = Easel.of(size[0], size[1]);
			before.world = "cave";
			before.world();
			Titles.render(e);
			assertTrue(e.differs(before) > 300);
			e.save("shaft-title-" + size[0] + "-" + i);
		}
	}

	@Test void theCatalog() throws Exception {
		List<Listing> site = List.of(new Listing("a1", "Simple Fig Route", "Somebody", "galatea", 22, 276, "", 2, "Twenty-two trees."),
				new Listing("a2", "Magma Field Gemstone Routes", "Somebody", "crystal_hollows", 260, 489, "", 1, "x"), new Listing("a3", "Spider's Den Relics", "Somebody", "spiders_den", 28, 27, "", 1, "x"),
				new Listing("a4", "Automaton Spawns", "Somebody", "crystal_hollows_structure_lost_precursor_city", 32, 336, "", 1, "x"));
		for (String theme : new String[] {"glassy", "classic"}) {
			GlassConfig.get().theme = theme;
			for (RouteCatalog.Shelf shelf : new RouteCatalog.Shelf[] {RouteCatalog.Shelf.ALL, RouteCatalog.Shelf.MINING}) {
				LookTest.window(theme, "route-catalog-" + shelf.ordinal(), () -> {
					RouteScreen s = new RouteScreen(null);
					try {
						put(s, "page", 2);
						put(s, "site", site);
						put(s, "shelf", shelf);
					} catch (ReflectiveOperationException e) {
						throw new IllegalStateException(e);
					}
					s.tick();
					return s;
				});
			}
		}
	}

	private static void put(Object to, String name, Object v) throws ReflectiveOperationException {
		var f = to.getClass().getDeclaredField(name);
		f.setAccessible(true);
		f.set(to, v);
	}
}
