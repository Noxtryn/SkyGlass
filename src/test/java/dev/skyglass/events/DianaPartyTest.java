package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class DianaPartyTest {
	@Test
	void partyLines() {
		DianaParty.Line l = DianaParty.line("Party > [MVP+] Steve: x: -120, y: 71, z: 33 | Minos Inquisitor");
		assertNotNull(l);
		assertEquals("Steve", l.who());
		assertEquals("Alex_2", DianaParty.line("Party > Alex_2: !burrows").who());
		assertEquals("!since", DianaParty.line("Party > [VIP] Bob ♲: !since").text());
		assertNull(DianaParty.line("Guild > [MVP+] Steve: x: 1, y: 2, z: 3"));
		// Hypixel's short channel names (as in the owner's game): "P >", no rank
		DianaParty.Line p = DianaParty.line("P > FleischwurstUlli: x: -251, y: 91, z: 121 | Sphinx");
		assertEquals("FleischwurstUlli", p.who());
		assertEquals("Sphinx", DianaParty.share(p.text()).mob());
		assertEquals("!playtime", DianaParty.line("P > [MVP+] Nissan_200SX: !playtime").text());
		assertNull(DianaParty.line("G > [JOKER] Steve: x: 1, y: 2, z: 3"));
		assertNull(DianaParty.line("[MVP+] Steve: Party > Eve: !burrows"));
	}

	@Test
	void sharedCoordinates() {
		DianaParty.Share s = DianaParty.share("x: -120, y: 71, z: 33 | Minos Inquisitor");
		assertEquals(-120, s.x());
		assertEquals(71, s.y());
		assertEquals(33, s.z());
		assertEquals("Minos Inquisitor", s.mob());
		assertEquals("Minos Inquisitor", DianaParty.share("A MINOS INQUISITOR has spawned near [Wizard Tower] at Coords 40 110 90").mob());
		assertEquals("King Minos", DianaParty.share("x: 1.5 y: 70 z: -2.5 King Minos!").mob());
		assertEquals(-3, DianaParty.share("x: 1.5 y: 70 z: -2.5 King Minos!").z());
		assertEquals("Minos Inquisitor", DianaParty.share("x: 5, y: 70, z: 5 inq").mob());
		assertEquals("Minos Champion", DianaParty.share("x: 5, y: 70, z: 5 | Minos Champion").mob());
		assertNull(DianaParty.share("x: 5, y: 70, z: 5").mob());
		assertNull(DianaParty.share("come to the wizard tower"));
		assertNull(DianaParty.share("x: 5, y: 7000, z: 5 | Sphinx"));
	}

	@Test
	void healthLines() {
		DianaParty.Share s = DianaParty.share("Minos Inquisitor 12% - 1.2M left | x: 10, y: 70, z: -4");
		assertEquals("Minos Inquisitor", s.mob());
		assertEquals("12%", s.health());
		assertEquals(10, s.x());
		assertEquals("", DianaParty.share("x: -120, y: 71, z: 33 | Minos Inquisitor").health());
		assertEquals("", DianaParty.health("x: 5, y: 70, z: 5 | 450% Magic Find"));
		assertEquals("100%", DianaParty.health("Sphinx 100% | x: 1, y: 2, z: 3"));
		org.junit.jupiter.api.Assertions.assertTrue(DianaParty.down("Sphinx down | x: 1, y: 2, z: 3"));
		assertEquals(8, DianaParty.percent("8%"));
		assertEquals(10, DianaParty.percent("10%"));
		assertEquals(100, DianaParty.percent(""));
		org.junit.jupiter.api.Assertions.assertFalse(DianaParty.down("Sphinx 8% - 5.1M left | x: -254, y: 92, z: 120"));
		org.junit.jupiter.api.Assertions.assertFalse(DianaParty.down("x: -251, y: 91, z: 121 | Sphinx"));
	}

	@Test
	void commands() {
		assertEquals("burrows", DianaParty.command("!burrows"));
		assertEquals("chim", DianaParty.command("!CHIM"));
		assertNull(DianaParty.command("!warp now"));
		assertNull(DianaParty.command("burrows"));
		assertNull(DianaParty.command("!"));
		assertNull(DianaParty.command("!1"));
	}
}
