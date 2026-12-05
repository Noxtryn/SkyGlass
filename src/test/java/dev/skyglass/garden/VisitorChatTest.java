package dev.skyglass.garden;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

/** Phase 7 (5.2): a visitor's thanks in one line - the lines are the ones in the owner's logs. */
class VisitorChatTest {
	@Test void theFirstLine() {
		assertArrayEquals(new String[] {"Xalx", "UNCOMMON"}, VisitorChat.accepted("OFFER ACCEPTED with Xalx (UNCOMMON)"));
		assertArrayEquals(new String[] {"Madame Eleanor Q. Goldsworth III", "LEGENDARY"},
				VisitorChat.accepted("OFFER ACCEPTED with Madame Eleanor Q. Goldsworth III (LEGENDARY)"));
		assertNull(VisitorChat.accepted("Xalx has arrived on your Garden!"));
	}

	@Test void whatBelongsToTheBlock() {
		assertTrue(VisitorChat.part("", 0, false), "an empty line");
		assertTrue(VisitorChat.part("REWARDS", 2, false));
		assertTrue(VisitorChat.part("+15 Garden Experience", 4, true));
		assertTrue(VisitorChat.part("Mysterious Crop", 4, true), "an item reward");
		assertFalse(VisitorChat.part("[NPC] Xalx: Darn humans", 0, true), "the visitor's words end it");
		assertFalse(VisitorChat.part("+15 Garden Experience", 4, false), "no reward before REWARDS");
		assertEquals(4, VisitorChat.indent("    §7§9Biofuel"));
	}

	@Test void rewardsInShort() {
		assertArrayEquals(new Object[] {"+15 Garden XP", 0x00AA00}, VisitorChat.reward("+15 Garden Experience"));
		assertArrayEquals(new Object[] {"+114.3k Farming XP", 0x00AAAA}, VisitorChat.reward("+114.3k Farming XP"));
		assertArrayEquals(new Object[] {"+354 Copper", 0xFF5555}, VisitorChat.reward("+354 Copper"));
		assertArrayEquals(new Object[] {"+9 Bits", 0x55FFFF}, VisitorChat.reward("+9 Bits"));
		assertNull(VisitorChat.reward("Biofuel"));
	}

	@Test void oneLine() {
		List<Component> block = new ArrayList<>();
		for (String s : new String[] {"OFFER ACCEPTED with Jotraeline Greatforge (UNCOMMON)", "", "  REWARDS", "    +15 Garden Experience", "    +15k Farming XP",
				"    +30 Copper", "    +9 Bits", "    Biofuel", ""}) block.add(Component.literal(s));
		Component line = VisitorChat.line(block);
		assertEquals("✔ Jotraeline Greatforge  +15 Garden XP · +15k Farming XP · +30 Copper · +9 Bits · Biofuel", line.getString());
		assertNull(VisitorChat.line(List.of(Component.literal("REWARDS"))));
	}
}
