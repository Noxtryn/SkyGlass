package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 23.12.2026: new loot stays hidden in the hotbar and the panel until it has flown into its slot - and only the new units of it. */
class DianaRollInventoryTest {
	private static final long T0 = 1_000_000;

	@BeforeAll
	static void game() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		HolderLookup.Provider all = net.minecraft.data.registries.VanillaRegistries.createLookup(); // #mc26.2
		//#mc26.3 HolderLookup.Provider all = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
		for (var p : BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(all)) p.apply();
	}

	private static ItemStack of(String id, int count) {
		ItemStack s = new ItemStack(Items.BONE, count);
		CompoundTag tag = new CompoundTag();
		tag.putString("id", id);
		s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		return s;
	}

	private static int shown(DianaRollInventory view, Inventory inv, int slot) {
		return view.visible(inv, slot, inv.getItem(slot)).getCount();
	}

	@Test
	void hiddenUntilItHasLanded() {
		Inventory inv = new Inventory(null, new EntityEquipment());
		DianaRollInventory view = new DianaRollInventory();
		inv.setItem(3, of("ANCIENT_CLAW", 5));
		view.prepare(inv, T0, k -> true);
		assertEquals(5, shown(view, inv, 3));

		// two more come in, a moment before the drop's chat line: hidden at once
		inv.setItem(3, of("ANCIENT_CLAW", 7));
		view.prepare(inv, T0 + 20, k -> true);
		assertEquals(5, shown(view, inv, 3));
		view.hold(inv, "ANCIENT_CLAW", 2, T0 + 60, T0 + 9_000, 77);
		view.prepare(inv, T0 + 400, k -> false);
		assertEquals(5, shown(view, inv, 3), "while the strip rolls");
		assertEquals(3, view.slot("ANCIENT_CLAW"), "it flies to where it lies");

		// the strip stands, the item flies for a second and a half
		view.lands(77, T0 + 4_500);
		view.prepare(inv, T0 + 4_400, k -> false);
		assertEquals(5, shown(view, inv, 3), "still in the air");
		view.prepare(inv, T0 + 4_500, k -> false);
		assertEquals(7, shown(view, inv, 3), "there");
		assertEquals(-1, view.slot("ANCIENT_CLAW"));
	}

	@Test
	void anotherRollsLootStaysHidden() {
		Inventory inv = new Inventory(null, new EntityEquipment());
		DianaRollInventory view = new DianaRollInventory();
		view.prepare(inv, T0, k -> true);
		inv.setItem(9, of("DAEDALUS_STICK", 1));
		inv.setItem(10, of("MINOS_RELIC", 1));
		view.prepare(inv, T0 + 10, k -> true);
		view.hold(inv, "DAEDALUS_STICK", 1, T0 + 20, T0 + 9_000, 1);
		view.hold(inv, "MINOS_RELIC", 1, T0 + 20, T0 + 9_000, 2);
		view.lands(1, T0 + 1_000);
		view.prepare(inv, T0 + 1_100, k -> false);
		assertEquals(1, shown(view, inv, 9));
		assertEquals(0, shown(view, inv, 10), "that one's strip still rolls");
		assertTrue(view.visible(inv, 10, inv.getItem(10)).isEmpty());
		assertEquals(10, view.slot("MINOS_RELIC"));
	}

	/** Nothing else is ever hidden: what you carried before, and what is no loot of Diana's. */
	@Test
	void onlyTheNewLoot() {
		Inventory inv = new Inventory(null, new EntityEquipment());
		DianaRollInventory view = new DianaRollInventory();
		inv.setItem(0, of("ANCESTRAL_SPADE", 1));
		view.prepare(inv, T0, k -> true);
		inv.setItem(1, of("ASPECT_OF_THE_VOID", 1));
		inv.setItem(2, of("GRIFFIN_FEATHER", 1)); // the frequent drops do not roll: only a word at the crosshair
		view.prepare(inv, T0 + 10, k -> true);
		for (int slot : List.of(0, 1, 2)) assertEquals(1, shown(view, inv, slot));
	}
}
