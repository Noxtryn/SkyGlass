package dev.skyglass.board;

import dev.skyglass.combat.SlayerHelper.Kind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BestiaryHudTest {
	@BeforeAll static void loadRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test void hubChangesWithActivityAndSlayerTakesPrecedence() {
		assertTrue(BestiaryHud.include("Graveyard Zombie", Island.HUB, Kind.OTHER, false));
		assertFalse(BestiaryHud.include("Shiny Pig", Island.HUB, Kind.OTHER, false));
		assertFalse(BestiaryHud.include("Crypt Ghoul", Island.HUB, Kind.OTHER, false));
		assertFalse(BestiaryHud.include("Minos Hunter", Island.HUB, Kind.OTHER, false));
		assertTrue(BestiaryHud.include("Minos Hunter", Island.HUB, Kind.OTHER, true));
		assertFalse(BestiaryHud.include("Graveyard Zombie", Island.HUB, Kind.OTHER, true));
		assertTrue(BestiaryHud.include("Crypt Ghoul", Island.HUB, Kind.REVENANT, true));
		assertTrue(BestiaryHud.include("Old Wolf", Island.HUB, Kind.SVEN, true));
		assertFalse(BestiaryHud.include("Minos Hunter", Island.HUB, Kind.SVEN, true));
		assertFalse(BestiaryHud.include("Minos Hunter", Island.END, Kind.OTHER, true));
	}

	@Test void progressUsesRemainingKillsAndMovesCompletedTiersDown() {
		var near = BestiaryHud.parse("§aZealot XII: 2,498/2,500");
		var farther = BestiaryHud.parse("Wolf 2: 5/20");
		var complete = BestiaryHud.parse("Crypt Ghoul III: 20/20");
		var maxed = BestiaryHud.parse("Minos Hunter 10: MAX");
		assertEquals("Zealot", near.name());
		assertEquals(2, near.left());
		var rows = new ArrayList<>(List.of(maxed, farther, complete, near));
		rows.sort(BestiaryHud.PRIORITY);
		assertEquals(List.of(near, farther, complete, maxed), rows);
		assertTrue(BestiaryHud.PRIORITY.compare(BestiaryHud.parse("Zealot XIII: 0/3,000"), farther) > 0);
		assertNull(BestiaryHud.parse("Zealot XII: 3"));
	}
}
