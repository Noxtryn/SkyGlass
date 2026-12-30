package dev.skyglass.teleport;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.skyglass.teleport.TeleportItems.Kind;
import dev.skyglass.teleport.TeleportItems.Mode;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;

/** Which held item teleports, and how far - read from the item's data alone. */
class TeleportItemsTest {
	private static final String[] WITHER = {"IMPLOSION_SCROLL", "SHADOW_WARP_SCROLL", "WITHER_SHIELD_SCROLL"};

	private static CompoundTag item(String id, String... scrolls) {
		CompoundTag t = new CompoundTag();
		t.putString("id", id);
		if (scrolls.length > 0) {
			ListTag l = new ListTag();
			for (String s : scrolls) l.add(StringTag.valueOf(s));
			t.put("ability_scroll", l);
		}
		return t;
	}

	private static void both(Mode expected, CompoundTag t) {
		assertEquals(expected, TeleportItems.read(t, false), "standing");
		assertEquals(expected, TeleportItems.read(t, true), "sneaking");
	}

	/** 24.12.2026: Wither Impact glides like every other teleport - on each of the blades, sneaking or not, the scrolls in any order. */
	@Test void witherImpact() {
		for (String blade : new String[] {"HYPERION", "ASTRAEA", "SCYLLA", "VALKYRIE", "NECRON_BLADE"}) both(new Mode(Kind.SHORT, 10), item(blade, WITHER));
		both(new Mode(Kind.SHORT, 10), item("HYPERION", WITHER[2], WITHER[0], WITHER[1]));
	}

	/** Without all three scrolls there is no Wither Impact, and no other sword has it. */
	@Test void noWitherImpact() {
		both(Mode.NONE, item("HYPERION"));
		both(Mode.NONE, item("HYPERION", WITHER[0]));
		both(Mode.NONE, item("HYPERION", WITHER[0], WITHER[1]));
		both(Mode.NONE, item("ASPECT_OF_THE_DRAGON", WITHER));
	}

	/** The way finder plans with INSTANT and ETHER: what a blade does must never count as a way to travel. */
	@Test void noWayToTravel() {
		assertEquals(Kind.SHORT, TeleportItems.read(item("HYPERION", WITHER), false).kind());
		assertEquals(Kind.SHORT, TeleportItems.read(item("ASPECT_OF_THE_LEECH_3"), false).kind());
	}

	@Test void leech() {
		both(new Mode(Kind.SHORT, 3), item("ASPECT_OF_THE_LEECH_1"));
		both(new Mode(Kind.SHORT, 4), item("ASPECT_OF_THE_LEECH_2"));
		both(new Mode(Kind.SHORT, 5), item("ASPECT_OF_THE_LEECH_3"));
	}

	@Test void aspects() {
		CompoundTag end = item("ASPECT_OF_THE_END"), dark = item("ASPECT_OF_THE_VOID");
		assertEquals(new Mode(Kind.INSTANT, 8), TeleportItems.read(end, false));
		assertEquals(Mode.NONE, TeleportItems.read(end, true));
		assertEquals(new Mode(Kind.INSTANT, 12), TeleportItems.read(dark, false));
		assertEquals(Mode.NONE, TeleportItems.read(dark, true));
		dark.putInt("tuned_transmission", 4);
		dark.putInt("ethermerge", 1);
		assertEquals(new Mode(Kind.INSTANT, 16), TeleportItems.read(dark, false));
		assertEquals(new Mode(Kind.ETHER, 61), TeleportItems.read(dark, true));
		both(new Mode(Kind.ETHER, 57), item("ETHERWARP_CONDUIT"));
		both(Mode.NONE, item("DIAMOND_SWORD"));
		both(Mode.NONE, new CompoundTag());
	}
}
