package dev.skyglass.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

/** Phase 12 (5.2): an excavation block from the owner's logs as one line. */
class Phase12Test {
	@Test void anExcavationInOneLine() {
		List<Component> lines = new ArrayList<>();
		for (String s : new String[] {"  EXCAVATION COMPLETE ", "  REWARDS", "    Ugly Fossil", "     Flawed Citrine Gemstone x20", "    Fossil Essence x16"})
			lines.add(Component.literal(s));
		assertTrue(ChatBlocks.wants("  EXCAVATION COMPLETE "));
		Component one = ChatBlocks.compact("EXCAVATION COMPLETE", lines);
		String s = one.getString();
		assertTrue(s.startsWith("◆ Excavation  Ugly Fossil • Flawed Citrine Gemstone x20 • Fossil Essence x16"), s);
	}

	@Test void theEntranceCountdown() {
		assertEquals("1:02", dev.skyglass.mining.ShaftTimerAccess.left(0));
		assertEquals("0:42", dev.skyglass.mining.ShaftTimerAccess.left(20_000));
		assertEquals(null, dev.skyglass.mining.ShaftTimerAccess.left(62_000), "caved in");
	}
}
