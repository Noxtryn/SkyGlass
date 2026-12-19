package dev.skyglass.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Enchantment colours, with the case of 5.2: an account whose Enchanting level is too low sees some enchantments gray (Hypixel's
 * way of saying "not active for you") - the line is coloured all the same.
 */
class EnchantColorsTest {
	private static final int GRAY = 0xAAAAAA, BLUE = 0x5555FF;

	@BeforeAll static void list() {
		Enchants.bundled();
	}

	private static MutableComponent piece(String text, int rgb) {
		return Component.literal(text).withStyle(Style.EMPTY.withColor(rgb));
	}

	/** Each enchantment of the line with the colour it has after colouring. */
	private static List<String> colours(Component line) {
		List<String> out = new ArrayList<>();
		line.visit((style, text) -> {
			if (!text.isBlank()) {
				TextColor c = style.getColor();
				out.add(text.strip().replace(",", "") + "=" + (c == null ? "none" : String.format("%06X", c.getValue())) + (style.isBold() ? " bold" : ""));
			}
			return Optional.empty();
		}, Style.EMPTY);
		return out;
	}

	@Test void aLineThatStartsGrayIsColouredToo() {
		assertTrue(Enchants.loaded());
		// "Chimera IV, Champion X, Critical VI" as a low Enchanting level sees it: Chimera and Critical gray, Champion blue
		Component line = Component.empty().append(piece("Chimera IV, ", GRAY)).append(piece("Champion X, ", BLUE)).append(piece("Critical VI", GRAY));
		EnchantColors.Recolored r = EnchantColors.parse(line, false, false, false);
		assertNotNull(r, "the line is a line of enchantments, whatever colour it starts with");
		assertEquals(3, r.count());
		List<String> c = colours(r.line());
		assertEquals(3, c.size());
		// the ultimate one: pink and bold, also when Hypixel sent it gray
		assertEquals("Chimera IV=" + String.format("%06X", EnchantColors.PINK) + " bold", c.get(0));
		// the maxed one: pink; the one below the highest level: gold, also when sent gray
		assertEquals("Champion X=" + String.format("%06X", EnchantColors.PINK), c.get(1));
		assertEquals("Critical VI=" + String.format("%06X", EnchantColors.color(EnchantColors.tier(Enchants.byName("Critical"), 6))), c.get(2));
	}

	@Test void aLineOfWorkingEnchantmentsIsAsBefore() {
		Component line = piece("Sharpness VI, Giant Killer VI", BLUE);
		EnchantColors.Recolored r = EnchantColors.parse(line, false, false, false);
		assertNotNull(r);
		int sharp = EnchantColors.color(EnchantColors.tier(Enchants.byName("Sharpness"), 6));
		assertEquals("Sharpness VI=" + String.format("%06X", sharp), colours(r.line()).get(0));
	}

	@Test void grayTextThatIsNoEnchantmentStaysAlone() {
		assertNull(EnchantColors.parse(piece("Grants +1 Strength per Catacombs", GRAY), false, false, false));
		assertNull(EnchantColors.parse(piece("Increases damage dealt by 30%.", GRAY), false, false, false));
		assertNull(EnchantColors.parse(piece("Kills: 13,564", 0xFFFFFF), false, false, false));
	}

	@Test void theGamesOwnEnchantmentLineGoes() {
		// what the game writes for a real Efficiency V (Hypixel gives tools one and does not hide it) - and the lore's own lines stay
		Component game = Component.translatable("enchantment.minecraft.efficiency").append(" ").append(Component.translatable("enchantment.level.5"));
		List<Component> lines = new ArrayList<>(List.of(piece("Moonglade Helix Chopper", 0xFFAA00), game, piece("Damage: +104", GRAY), piece("Efficiency V", BLUE)));
		EnchantColors.dropGameLines(lines);
		assertEquals(3, lines.size());
		assertEquals("Efficiency V", lines.get(2).getString());
		assertTrue(EnchantColors.gameLine(Component.empty().append(Component.translatable("enchantment.minecraft.sharpness"))));
		assertTrue(!EnchantColors.gameLine(piece("Efficiency V", GRAY)), "a line of the lore is no game line");
	}

	@Test void maxedPinkEverythingElseGold() {
		assertEquals(EnchantColors.PINK, EnchantColors.color(EnchantColors.tier(Enchants.byName("Sharpness"), 7)));
		assertEquals(EnchantColors.GOLD, EnchantColors.color(EnchantColors.tier(Enchants.byName("Sharpness"), 6)));
		assertEquals(EnchantColors.GOLD, EnchantColors.color(EnchantColors.tier(Enchants.byName("Sharpness"), 1)));
	}

	@Test void compactUsesNormalTierAndKeepsItsCounter() {
		Component original = Component.empty().append(piece("Compact VIII ", BLUE)).append(piece("254,130", 0x555555));
		var line = EnchantColors.parse(original, false, true, true);
		assertNotNull(line);
		assertEquals(1, line.count());
		assertEquals("Compact 8 · 254,130", line.line().getString());
		assertEquals(EnchantColors.GOLD, EnchantColors.firstColor(line.line()));
		assertEquals("Compact VIII 254,130", original.getString());
	}

	@Test void everyStackingEnchantAcceptsAbbreviatedProgress() {
		for (String name : List.of("Compact", "Cultivating", "Expertise", "Champion", "Hecatomb", "Toxophilite", "Absorb")) {
			var line = EnchantColors.parse(piece(name + " VI 1.4M", BLUE), false, false, false);
			assertNotNull(line, name);
			assertEquals(name + " VI · 1.4M", line.line().getString());
		}
	}

	@Test void mixedListAndMaxChromaKeepNeutralProgress() {
		var line = EnchantColors.parse(piece("Compact X 1,000,000, Efficiency X, Fortune III", BLUE), false, true, true);
		assertNotNull(line);
		assertEquals(3, line.count());
		assertEquals("Compact 10 · 1,000,000, Efficiency 10, Fortune 3", line.line().getString());
		int[] rgb = EnchantColors.colours(line.line(), line.line().getString().length());
		assertTrue(rgb[0] != rgb[1]);
		assertEquals(0x929BAD, rgb[13]);
		assertEquals(EnchantColors.GOLD, rgb[rgb.length - 1]);
	}

	@Test void countersAreNotGeneralEnchantDescriptions() {
		assertNull(EnchantColors.parse(piece("Efficiency V 100", BLUE), false, true, false));
		assertNull(EnchantColors.parse(piece("Compact VII 14,72", BLUE), false, true, false));
		assertNull(EnchantColors.parse(piece("Compact VII 100 blocks", GRAY), false, true, false));
	}
}
