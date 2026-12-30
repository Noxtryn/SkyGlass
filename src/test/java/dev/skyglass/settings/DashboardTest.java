package dev.skyglass.settings;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.DashWidget;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The widgets of the settings' first page: where they stand, and which settings one can put on them. */
class DashboardTest {
	@BeforeAll static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	private static DashWidget w(int size) {
		return new DashWidget("own", "", 0, size);
	}

	@Test
	void eachWidgetTakesTheFirstPlaceItFits() {
		int[][] at = Dashboard.place(List.of(w(2), w(1), w(0), w(0), w(1)), 4);
		assertArrayEquals(new int[] {0, 0}, at[0], "large: two by two");
		assertArrayEquals(new int[] {2, 0}, at[1], "wide: beside it");
		assertArrayEquals(new int[] {2, 1}, at[2]);
		assertArrayEquals(new int[] {3, 1}, at[3]);
		assertArrayEquals(new int[] {0, 2}, at[4], "no room above: the next row");
		assertEquals(3, at[5][1], "how many rows there are");
	}

	@Test
	void anOwnWidgetKeepsWhatItKnowsAndNoMoreThanSix() {
		List<String> ids = AiSettings.ids().entrySet().stream().filter(e -> Dashboard.fits(e.getValue())).map(java.util.Map.Entry::getKey).limit(8).toList();
		assertEquals(8, ids.size());
		DashWidget d = w(2);
		d.opts.add("Nowhere / Nothing");
		d.opts.addAll(ids);
		assertEquals(6, Dashboard.settings(d).size());
		assertEquals(AiSettings.ids().get(ids.get(0)), Dashboard.settings(d).get(0), "one that is gone is left out");
		DashWidget copy = d.copy();
		copy.opts.clear();
		assertFalse(d.opts.isEmpty(), "a copy has its own list");
	}

	@Test
	void everyCategoryStandsOnTheFirstPage() {
		List<App> shown = Front.areas().stream().flatMap(a -> a.apps().stream()).toList();
		for (App a : Catalog.apps()) assertTrue(a.profiles() || shown.contains(a), a.title);
	}

	@Test
	void everyCardOfTheHudLeadsToItsSettings() {
		for (var e : dev.skyglass.hud.HudLayout.ELEMENTS) if (!e.id().startsWith("gif")) assertTrue(HudPicture.opt(e.id()) != null || dev.skyglass.Edition.NAME.equals("Legit"), e.id() + ": " + HudPicture.SWITCH.get(e.id()));
	}

	@Test
	void aShortNameBelongsToASettingAndIsShorter() {
		var titles = Catalog.all().stream().map(o -> o.title).collect(java.util.stream.Collectors.toSet());
		var shown = new java.util.HashMap<Page, java.util.Set<String>>();
		for (Opt o : Catalog.all()) if (o.owner() != null && ShortNames.SHORT.containsKey(o.title)) {
			assertTrue(ShortNames.of(o).length() < o.title.length(), o.title);
			assertTrue(shown.computeIfAbsent(o.owner(), p -> new java.util.HashSet<>()).add(ShortNames.of(o)), o.owner().title + " has two: " + ShortNames.of(o));
		}
		assertTrue(titles.containsAll(ShortNames.SHORT.keySet()) || dev.skyglass.Edition.NAME.equals("Legit"), () -> ShortNames.SHORT.keySet().stream().filter(t -> !titles.contains(t)).toList().toString());
	}
}
