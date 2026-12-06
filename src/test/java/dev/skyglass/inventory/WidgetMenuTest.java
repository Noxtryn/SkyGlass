package dev.skyglass.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 6.12.2026 (docs/PHASES-53.md phase 1): /widget as recorded ("(1/2) Widgets in Dwarven Mines"). */
class WidgetMenuTest {
	@Test
	void theMenuAndAWidgetsState() {
		assertTrue(WidgetMenu.menu("(1/2) Widgets in Dwarven Mines"));
		assertTrue(WidgetMenu.menu("Widgets in Dwarven Mines"));
		assertFalse(WidgetMenu.menu("Widgets"), "not recorded: left alone");
		assertEquals(WidgetMenu.ON, WidgetMenu.state(List.of("Currently: ENABLED", "Shows your powder when in the", "Left-click to disable this widget!")));
		assertEquals(WidgetMenu.ON, WidgetMenu.state(List.of("Currently: ALWAYS ENABLED")));
		assertEquals(WidgetMenu.OFF, WidgetMenu.state(List.of("Currently: DISABLED", "Left-click to enable this widget!")));
		assertEquals(WidgetMenu.NONE, WidgetMenu.state(List.of("Change the order of the widgets", " ▶ Profile Widget (EDITING)")), "the priority changer");
	}

	@Test
	void whatSkyGlassReads() {
		assertEquals("forge", WidgetMenu.base("✔ Forge Widget"));
		assertEquals("powder", WidgetMenu.base("Powders"));
		assertEquals("pickaxe ability", WidgetMenu.base("✔ Pickaxe Ability Widget"));
		Set<String> asked = Set.of("powders", "forges", "pickaxe ability", "sb level", "active effects");
		assertTrue(WidgetMenu.read("✔ Powder Widget", asked));
		assertTrue(WidgetMenu.read("✔ Forge Widget", asked));
		assertTrue(WidgetMenu.read("✔ Pickaxe Ability Widget", asked));
		assertTrue(WidgetMenu.read("✔ Profile Widget", asked), "SB Level stands in the Profile widget");
		assertTrue(WidgetMenu.read("✖ Effects Widget", asked), "the Effects widget is Active Effects");
		assertFalse(WidgetMenu.read("✖ Election Widget", asked));
		assertFalse(WidgetMenu.read("✔ Pet Widget", asked), "asked for nothing of it");
	}
}
