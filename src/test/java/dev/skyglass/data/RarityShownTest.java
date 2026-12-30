package dev.skyglass.data;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The rarity of what has no rarity line (invented things in the menus' own form). */
class RarityShownTest {
	private static Component pet(ChatFormatting c) {
		return Component.empty().append(Component.literal("[Lvl 100] ").withStyle(ChatFormatting.GRAY)).append(Component.literal("Hamster").withStyle(c)).append(Component.literal(" ✦").withStyle(ChatFormatting.DARK_PURPLE));
	}

	@Test
	void aPetByTheColourOfItsName() {
		assertEquals(Rarity.LEGENDARY, Rarity.other(pet(ChatFormatting.GOLD), List.of("Mining Pet", "", "Click to summon!"), ""));
		assertEquals(Rarity.EPIC, Rarity.other(pet(ChatFormatting.DARK_PURPLE), List.of(), ""));
		assertEquals(Rarity.MYTHIC, Rarity.other(pet(ChatFormatting.LIGHT_PURPLE), List.of(), null));
	}

	@Test
	void anAttributeByItsLine() {
		Component n = Component.literal("Some Elemental VI").withStyle(ChatFormatting.GREEN);
		assertEquals(Rarity.COMMON, Rarity.other(n, List.of("Global", "Source: Some Shard (C1)", "Rarity: COMMON", "Enabled: Yes"), ""));
		assertEquals(Rarity.VERY_SPECIAL, Rarity.other(n, List.of("Rarity: VERY SPECIAL"), ""));
	}

	@Test
	void shardsAndTheContestsThings() {
		Component n = Component.literal("Some Bird").withStyle(ChatFormatting.BLUE);
		assertEquals(Rarity.RARE, Rarity.other(n, List.of("Bird Family", "", "Owned: 1,204 Shards"), ""));
		assertEquals(Rarity.RARE, Rarity.other(n, List.of("Cost", "Agatha's Coupon x20"), ""));
		assertEquals(Rarity.RARE, Rarity.other(n, List.of("Costs", "Miria's Coupon x5"), ""));
		assertEquals(Rarity.EPIC, Rarity.other(n, List.of("Stored: 4/20k"), "EPIC"), "the item list knows it");
	}

	@Test
	void aButtonOfAMenuHasNone() {
		assertNull(Rarity.other(Component.literal("Go Back").withStyle(ChatFormatting.GREEN), List.of("To SkyBlock Menu"), ""));
		assertNull(Rarity.other(Component.literal("Upgrade").withStyle(ChatFormatting.GOLD), List.of("Cost", "5,000 Bits"), ""));
		assertNull(Rarity.other(Component.literal("Your Shards").withStyle(ChatFormatting.GOLD), List.of("Shards: 51"), ""));
		assertNull(Rarity.other(Component.literal("[Lvl 3] Odd").withStyle(ChatFormatting.DARK_GREEN), List.of(), ""), "no colour of a rarity");
	}
}
