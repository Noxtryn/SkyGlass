package dev.skyglass.settings;

import java.util.List;
import java.util.HashSet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CatalogNavigationTest {
	/** The settings name blocks and items: the game's registries first, whichever test runs before this one (6.12.2026). */
	@BeforeAll
	static void boot() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	@Test void showsBestiaryAndWaypointsInTheirSectionsAndIndexesTheirSettings() {
		// 5.2 (re-sorted, asked for): Roles and Chroma one category, Waypoints a tab of Navigation, Events with the islands
		assertEquals(List.of("Roles"), apps("You"));
		assertEquals(List.of("Navigation", "Bestiary"), apps("Tools"));
		assertEquals("SkyGlass", Catalog.sectionOf(Catalog.page("Visuals")));
		assertEquals("More", Catalog.sectionOf(Catalog.page("SkyGlass Pack")));
		assertEquals("Islands & Skills", Catalog.sectionOf(Catalog.page("Events")));
		assertEquals("Items & Money", Catalog.sectionOf(Catalog.page("Trackers & Planner")));
		assertEquals("Items & Money", Catalog.sectionOf(Catalog.page("Money Making Methods")));
		assertEquals("SkyGlass", Catalog.sectionOf(Catalog.page("Notifications")));
		checkSetting("Tools", "Bestiary", "Bestiary HUD");
		checkSetting("Tools", "Bestiary", "Bestiary level-up title");
		checkSetting("Tools", "Bestiary", "Choose mobs");
		checkSetting("SkyGlass", "HUD & Widgets", "Route progress HUD");
		checkSetting("SkyGlass", "HUD & Widgets", "Navigation target capsule");
		checkSetting("SkyGlass", "Visuals", "Motion blur");
		checkSetting("SkyGlass", "Performance", "Render optimizer");
		checkSetting("SkyGlass", "Hand Item Tools", "Item scale");
		checkSetting("Tools", "Waypoints", "Waypoint library");
		checkSetting("Tools", "Waypoints", "Automatically skip missed waypoints");
	}

	@Test void keepsCrimsonIsleSettingsTogether() {
		assertEquals("Islands & Skills", Catalog.sectionOf(Catalog.page("Crimson Isle")));
		for (String title : List.of("Reputation Helper", "Dojo progress", "Crimson Reputation HUD", "Quest and boss success animations",
				"Vanquisher alert", "Heavy Pearls: the shortest round and the way out", "Trophy collection card", "Golden fish timer",
				"Hide repeat trophies")) {
			checkSetting("Islands & Skills", "Crimson Isle", title);
		}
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
