package dev.skyglass.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * 5.2 (5.12.2026, the owner: "alle features neu sortieren ... übersichtlicher"): the new order of the settings app - its sections,
 * the categories that hold several pages as tabs, Diana on a page of its own - and the rule that keeps it clear: no page holds more
 * than 60 rows (Items had 85 on one page, Diana 40 inside Events).
 */
class SettingsOrderTest {
	@BeforeAll static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	private static App app(String title) {
		return Catalog.apps().stream().filter(a -> a.title.equals(title)).findFirst().orElseThrow(() -> new AssertionError("no category " + title));
	}

	private static List<String> tabs(String app) {
		return app(app).pages.stream().map(p -> p.title).toList();
	}

	@Test void sectionsInOrder() {
		assertEquals(List.of("SkyGlass", "Items & Money", "Islands & Skills", "Tools", "AI", "You", "More"),
				Catalog.home().stream().map(App.Section::title).toList());
		assertEquals(List.of("General", "Appearance", "HUD", "GIF HUD", "Notifications", "Chat", "Profiles"),
				Catalog.home().getFirst().apps().stream().map(a -> a.title).toList());
	}

	@Test void bigCategoriesHaveTabs() {
		assertEquals(List.of("Look", "Visuals", "Performance"), tabs("Appearance"));
		assertEquals(List.of("HUD & Widgets", "Scoreboard", "Tab List"), tabs("HUD"));
		assertEquals(List.of("Menus", "Tooltips", "Items", "Storage & Sets"), tabs("Items"));
		assertEquals(dev.skyglass.Preview.MAP ? List.of("Navigation", "Minimap", "Waypoints") : List.of("Navigation", "Waypoints"), tabs("Navigation"));
		assertEquals(List.of("Roles", "Chroma"), tabs("Roles"));
		assertEquals(List.of("General", "Packages", "Keys"), tabs("General"));
	}

	@Test void dianaIsAPageOfItsOwnInsideEvents() {
		Page diana = Catalog.page("Diana");
		assertSame(Catalog.page("Events"), diana.parent());
		assertEquals(List.of("", "Burrows", "Rare mobs", "Chat and sound", "Warps", "Party", "Shown when shared"), diana.groups.stream().map(Group::header).toList());
		// its features still follow the main switch of Events
		assertTrue(Catalog.page("Events").features().stream().anyMatch(o -> o.title.equals("Diana card and rare mob titles")));
	}

	@Test void noPageIsTooLong() {
		List<String> tooLong = new ArrayList<>();
		for (Catalog.Entry e : Catalog.sidebar()) check(e.page(), tooLong);
		assertEquals(List.of(), tooLong, "pages with more than 60 rows - split them into tabs or sub pages");
	}

	private static void check(Page p, List<String> out) {
		int n = 0;
		for (Group g : p.groups) {
			if (!g.footer().startsWith("Quiet:")) n += g.opts().size(); // the package itself does not count
			for (Opt o : g.opts()) if (o.kind == Opt.Kind.LINK && o.page() != null) check(o.page(), out);
		}
		if (n > 60) out.add(p.title + " (" + n + ")");
	}

	@Test void aSubPageLinkSaysHowManyOfItsFeaturesAreOn() {
		Opt link = Catalog.all().stream().filter(o -> o.kind == Opt.Kind.LINK && o.title.equals("Particles")).findFirst().orElseThrow();
		assertTrue(link.valueText().matches("\\d+ of 4 on"), link.valueText());
	}
}
