package dev.skyglass.settings;

import java.util.List;
import java.util.HashSet;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CatalogNavigationTest {
	@Test void showsBestiaryAndWaypointsInTheirSectionsAndIndexesTheirSettings() {
		assertEquals(List.of("HUD & Widgets", "Bestiary"), apps("HUDs & Overlays"));
		assertEquals(List.of("Waypoints", "Navigation", "Maxwell", "Roles", "Chroma"), apps("Tools"));
		assertEquals("More", Catalog.sectionOf(Catalog.page("Aetherion")));
		assertEquals("SkyGlass", Catalog.sectionOf(Catalog.page("Events")));
		assertEquals("SkyGlass", Catalog.sectionOf(Catalog.page("Trackers & Planner")));
		assertEquals("SkyGlass", Catalog.sectionOf(Catalog.page("Money Making Methods")));
		assertEquals("HUDs & Overlays", Catalog.sectionOf(Catalog.page("Notifications")));
		checkSetting("HUDs & Overlays", "Bestiary", "Bestiary HUD");
		checkSetting("HUDs & Overlays", "Bestiary", "Bestiary level-up title");
		checkSetting("HUDs & Overlays", "Bestiary", "Choose mobs");
		checkSetting("HUDs & Overlays", "HUD & Widgets", "Route progress HUD");
		checkSetting("HUDs & Overlays", "HUD & Widgets", "Navigation target capsule");
		checkSetting("Tools", "Waypoints", "Waypoint library");
		checkSetting("Tools", "Maxwell", "Maxwell Simulator");
		checkSetting("Tools", "Waypoints", "Automatically skip missed waypoints");
	}

	@Test void everyTopLevelPageAppearsOnceInTheSidebar() {
		var pages = Catalog.apps().stream().flatMap(app -> app.pages.stream()).toList();
		assertEquals(pages.size(), new HashSet<>(pages).size());
		assertEquals(pages, Catalog.sidebar().stream().map(Catalog.Entry::page).toList());
	}

	private static void checkSetting(String section, String page, String title) {
		var matches = Catalog.all().stream().filter(opt -> opt.title.equals(title)).toList();
		assertEquals(1, matches.size(), title);
		assertEquals(page, matches.getFirst().owner().title);
		assertEquals(section, Catalog.sectionOf(matches.getFirst().owner()));
	}

	private static List<String> apps(String section) {
		return Catalog.home().stream().filter(group -> group.title().equals(section)).findFirst().orElseThrow()
				.apps().stream().map(app -> app.title).toList();
	}
}
