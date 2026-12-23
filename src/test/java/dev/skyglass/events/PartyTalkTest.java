package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** What a chat line says about Diana's mobs, in every way it is written (all names made up). */
class PartyTalkTest {
	private static void line(String chat, String who, String text, int channel) {
		PartyTalk.Line l = PartyTalk.line(chat);
		assertNotNull(l, chat);
		assertEquals(who, l.who(), chat);
		assertEquals(text, l.text(), chat);
		assertEquals(channel, l.channel(), chat);
	}

	@Test
	void whoWroteItAndWhere() {
		line("Party > [MVP+] Steve: x: -120, y: 71, z: 33 | Minos Inquisitor", "Steve", "x: -120, y: 71, z: 33 | Minos Inquisitor", PartyTalk.PARTY);
		line("Party > Alex_2: !burrows", "Alex_2", "!burrows", PartyTalk.PARTY);
		line("Party > [VIP] Bob ♲: !since", "Bob", "!since", PartyTalk.PARTY);
		line("P > [MVP++] Mira: hi", "Mira", "hi", PartyTalk.PARTY);
		line("Co-op > Steve: x: 1, y: 70, z: 3 | Sphinx", "Steve", "x: 1, y: 70, z: 3 | Sphinx", PartyTalk.COOP);
		line("Coop > [VIP+] Steve: inq dead", "Steve", "inq dead", PartyTalk.COOP);
		// public: level, emblem, rank, sign and guild tag, each may be missing
		line("[280] ⚔ [MVP+] Steve ♲ [TAG]: x: 1, y: 70, z: 3 | Sphinx", "Steve", "x: 1, y: 70, z: 3 | Sphinx", PartyTalk.PUBLIC);
		line("[42] Alex: hello", "Alex", "hello", PartyTalk.PUBLIC);
		line("[280] ☠ [VIP] Mira: x: 1, y: 70, z: 3 | King Minos", "Mira", "x: 1, y: 70, z: 3 | King Minos", PartyTalk.PUBLIC);
		line("[MVP+] Steve: hello", "Steve", "hello", PartyTalk.PUBLIC);
		line("Steve: hello", "Steve", "hello", PartyTalk.PUBLIC);
	}

	@Test
	void linesThatAreNoPlayersOrNoneOfOurs() {
		assertNull(PartyTalk.line(null));
		assertNull(PartyTalk.line("Guild > [MVP+] Steve: x: 1, y: 2, z: 3"));
		assertNull(PartyTalk.line("G > [JOKER] Steve: x: 1, y: 2, z: 3"));
		assertNull(PartyTalk.line("[NPC] Diana: The Griffin will help you find the burrows!"));
		assertNull(PartyTalk.line("[BOSS] Somebody: x: 1, y: 2, z: 3 | Sphinx"));
		assertNull(PartyTalk.line("RARE DROP! Daedalus Stick (+300% ✯ Magic Find)"));
		assertNull(PartyTalk.line("You dug out a Griffin Burrow! (2/8)"));
		PartyTalk.Line quoted = PartyTalk.line("[MVP+] Steve: Party > Eve: !burrows"); // somebody quoting: his own public line
		assertEquals("Steve", quoted.who());
		assertEquals(PartyTalk.PUBLIC, quoted.channel());
	}

	@Test
	void theMobInWholeWords() {
		assertEquals("Minos Inquisitor", PartyTalk.mob("INQ here"));
		assertEquals("Minos Inquisitor", PartyTalk.mob("a minos inquisitor!"));
		assertEquals("Sphinx", PartyTalk.mob("sphinx"));
		assertEquals("King Minos", PartyTalk.mob("king at castle"));
		assertEquals("Manticore", PartyTalk.mob("manti up"));
		assertEquals("Minos Champion", PartyTalk.mob("Minos Champion"));
		assertEquals("Minotaur", PartyTalk.mob("minotaur"));
		assertEquals("Gaia Construct", PartyTalk.mob("Gaia Construct"));
		assertNull(PartyTalk.mob("InquisKing"), "a player's name");
		assertNull(PartyTalk.mob("I got a Manti-core"), "an item");
		assertNull(PartyTalk.mob("making something"));
		assertNull(PartyTalk.mob("x: 1, y: 70, z: 3"));
	}

	private static void share(String text, int x, int y, int z, String mob) {
		PartyTalk.Share s = PartyTalk.share(text);
		assertNotNull(s, text);
		assertEquals(x + " " + y + " " + z, s.x() + " " + s.y() + " " + s.z(), text);
		assertEquals(mob, s.mob(), text);
	}

	@Test
	void aPlaceHoweverItIsWritten() {
		share("x: -120, y: 71, z: 33 | Minos Inquisitor", -120, 71, 33, "Minos Inquisitor");
		share("[SBO] x: -120, y: 71, z: 33 | Minos Inquisitor", -120, 71, 33, "Minos Inquisitor");
		share("[SBO] x: -120, y: 71, z: 33 | Sphinx ~k3wq", -120, 71, 33, "Sphinx");
		share("A MINOS INQUISITOR has spawned near [Wizard Tower] at Coords 40 110 90", 40, 110, 90, "Minos Inquisitor");
		share("x: 1.5 y: 70 z: -2.5 King Minos!", 1, 70, -3, "King Minos");
		share("X:12 Y:70 Z:-3 inq", 12, 70, -3, "Minos Inquisitor");
		share("x12 y70 z-3 manti", 12, 70, -3, "Manticore");
		share("x=12;y=70;z=-3 sphinx", 12, 70, -3, "Sphinx");
		share("Sphinx 12 70 -3", 12, 70, -3, "Sphinx");
		share("inq (12, 70, -3) come", 12, 70, -3, "Minos Inquisitor");
		share("king 12/70/-3", 12, 70, -3, "King Minos");
		share("x: 5, y: 70, z: 5", 5, 70, 5, null);
		share("Coords: 5 70 5", 5, 70, 5, null);
	}

	@Test
	void numbersThatAreNoPlace() {
		assertNull(PartyTalk.share(null));
		assertNull(PartyTalk.share("come to the wizard tower"));
		assertNull(PartyTalk.share("12 70 -3"), "three bare numbers need a mob's name");
		assertNull(PartyTalk.share("sphinx 2 in 10 burrows, 3 left"));
		assertNull(PartyTalk.share("i did 3 inq 1 king 2 sphinx"));
		assertNull(PartyTalk.share("inq 1 2 3"), "no height of the Hub");
		assertNull(PartyTalk.share("inq 1200 70 3"));
		assertNull(PartyTalk.share("x: 5, y: 7000, z: 5 | Sphinx"));
	}

	@Test
	void healthOwnerAndServer() {
		PartyTalk.Share s = PartyTalk.share("Minos Inquisitor 12% - 1.2M left | x: 10, y: 70, z: -4");
		assertEquals("12%", s.health());
		assertEquals("Minos Inquisitor", s.mob());
		assertEquals("", PartyTalk.share("x: -120, y: 71, z: 33 | Minos Inquisitor").health());
		assertEquals("", PartyTalk.health("x: 5, y: 70, z: 5 | 450% Magic Find"));
		assertEquals("100%", PartyTalk.health("Sphinx 100% | x: 1, y: 2, z: 3"));
		String line = "Sphinx down | x: 10, y: 70, z: -4 | owner: InquisKing | server: mini12A";
		assertEquals("InquisKing", PartyTalk.owner(line));
		assertEquals("mini12A", PartyTalk.server(line));
		assertEquals("Sphinx", PartyTalk.share(line).mob());
		assertNull(PartyTalk.owner("x: 1, y: 70, z: 1 | Sphinx"));
		assertEquals("", PartyTalk.server("x: 1, y: 70, z: 1 | Sphinx"));
	}

	private static PartyTalk.Down down(String text, String mob) {
		PartyTalk.Down d = PartyTalk.down(text);
		assertNotNull(d, text);
		assertEquals(mob, d.mob(), text);
		return d;
	}

	@Test
	void aMobIsDown() {
		assertEquals("12.3s", down("[SBO] Took 12.3s to kill the Sphinx!", "Sphinx").took());
		assertEquals("1m 4s", down("[SBO] Took 1m 4s to kill the Minos Inquisitor! (cocoon hatch: 3.1s)", "Minos Inquisitor").took());
		assertEquals("12.3s", down("[SBO] King Minos killed in 12.3s", "King Minos").took());
		assertTrue(down("[SBO] Manticore died", "Manticore").quiet());
		assertTrue(down("[SBO] Manticore died ~k3wq", "Manticore").quiet());
		assertFalse(down("Sphinx down | x: 1, y: 72, z: 3", "Sphinx").quiet());
		assertEquals(72, down("Sphinx down | x: 1, y: 72, z: 3", "Sphinx").at().y());
		PartyTalk.Down told = down("Sphinx down | x: 10, y: 70, z: -4 | owner: InquisKing | server: mini12A", "Sphinx");
		assertEquals("InquisKing", told.owner());
		assertEquals("mini12A", told.server());
		down("inq dead", "Minos Inquisitor");
		down("the sphinx is down gg", "Sphinx");
		down("King died", "King Minos");
		down("manti killed", "Manticore");
	}

	@Test
	void aMobIsNotDown() {
		for (String text : new String[] {"Sphinx 8% - 5.1M left | x: -254, y: 92, z: 120", "x: -251, y: 91, z: 121 | Sphinx", "x: 10, y: 70, z: -4 | Sphinx | server: down", "inq is almost dead",
				"inq dead?", "killed 3 sphinx today", "sphinx down to 20%", "king killed by Steve", "is inq dead", "not dead sphinx", "gg", "[SBO] Harpy died"})
			assertNull(PartyTalk.down(text), text);
		assertNull(PartyTalk.down(null));
	}

	@Test
	void aPlayerDied() {
		assertEquals("You", PartyTalk.fallen("☠ You were killed by Empyrean Sphinx."));
		assertEquals("Steve", PartyTalk.fallen("☠ Steve was killed by Exalted Minos Inquisitor."));
		assertEquals("Steve", PartyTalk.fallen("☠ Steve fell into the void."));
		assertNull(PartyTalk.fallen("☠ Steve reconnected."));
		assertNull(PartyTalk.fallen("[280] ☠ [VIP] Steve: hi"));
		assertNull(PartyTalk.fallen("Steve was killed"));
		assertNull(PartyTalk.fallen(""));
	}

	@Test
	void whomYouHelped() {
		assertEquals("Steve", PartyTalk.assisted("LOOT SHARE You received loot for assisting Steve!"));
		assertEquals("Alex_2", PartyTalk.assisted("LOOT SHARE! You received 1 Enchanted Book for assisting [MVP+] Alex_2!"));
		assertNull(PartyTalk.assisted("RARE DROP! Daedalus Stick"));
		assertNull(PartyTalk.assisted("Party > Steve: LOOT SHARE You received loot for assisting Eve!"));
	}

	@Test
	void commands() {
		assertEquals("burrows", PartyTalk.command("!burrows").name());
		assertNull(PartyTalk.command("!burrows").arg());
		assertEquals("chim", PartyTalk.command("!CHIM").name());
		assertEquals("chim", PartyTalk.command("!since chim").arg());
		assertEquals("Steve", PartyTalk.command("!stats Steve").arg());
		assertEquals("looting7ls", PartyTalk.command("!looting7ls").name());
		assertNull(PartyTalk.command("burrows"));
		assertNull(PartyTalk.command("!"));
		assertNull(PartyTalk.command("! hey"));
		assertNull(PartyTalk.command("!!!"));
		assertNull(PartyTalk.command(null));
	}
}
