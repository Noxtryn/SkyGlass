package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.SbKey;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * A small number on items that have a level but no stack count: pets ("[Lvl 100] ..."), enchanted books with one enchantment (its level),
 * minions (their tier, from the item id "..._GENERATOR_11"), and in the skill and collection menus the level the item names in roman
 * numerals ("Mining XL" -> 40). Drawn in the corner where vanilla puts the stack size.
 */
public final class SlotText {
	private SlotText() {
	}

	private static final Pattern PET = Pattern.compile("\\[Lvl (\\d+)]");
	private static final Pattern GENERATOR = Pattern.compile("_GENERATOR_(\\d+)$");
	private static final Pattern ROMAN_END = Pattern.compile(" ([IVXLC]+)$");
	/** A perk's level in the Heart of the Mountain / Forest ("Level 12/50", "Level 3"). */
	private static final Pattern PERK_LEVEL = Pattern.compile("^Level (\\d+)(?:/\\d+)?$");

	/** The label for this stack in this screen, or null. */
	private static final java.util.Map<ItemStack, Object[]> CACHE = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
	private static Screen titleScreen;
	private static boolean titleRoman, titlePerks;

	/** The label for this stack in this screen, or null - worked out once per stack (and per screen), drawn every frame. */
	public static String label(ItemStack s, Screen screen) {
		if (s.isEmpty() || s.getCount() > 1) return null;
		if (screen != titleScreen) {
			titleScreen = screen;
			String title = screen == null ? "" : screen.getTitle().getString().toLowerCase(java.util.Locale.ROOT);
			titleRoman = title.contains("skill") || title.contains("collection");
			titlePerks = title.contains("heart of the mountain") || title.contains("heart of the forest"); // 1.56.0: perk levels
		}
		Object nameRef = s.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
		Object dataRef = s.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		Object[] c = CACHE.get(s);
		Boolean mode = titlePerks ? null : titleRoman; // perk menus, skill/collection menus, others
		if (c != null && c[0] == nameRef && c[1] == dataRef && java.util.Objects.equals(c[2], mode)) return (String) c[3];
		String l = titlePerks ? perkLevel(s) : labelNow(s, titleRoman);
		CACHE.put(s, new Object[] {nameRef, dataRef, mode, l});
		return l;
	}

	private static String labelNow(ItemStack s, boolean roman) {
		SbKey key = SbKey.of(s);
		String name = ItemUtil.name(s);
		Matcher m = PET.matcher(name);
		if (m.find()) return m.group(1);
		if (key != null) {
			if (key.id().equals("ENCHANTED_BOOK")) {
				CompoundTag t = SbKey.data(s);
				CompoundTag ench = t.getCompoundOrEmpty("enchantments");
				if (ench.keySet().size() == 1) return String.valueOf(ench.getIntOr(ench.keySet().iterator().next(), 0));
			}
			Matcher g = GENERATOR.matcher(key.id());
			if (g.find()) return g.group(1);
		}
		if (roman) {
			Matcher r = ROMAN_END.matcher(name.strip());
			if (r.find()) {
				int v = roman(r.group(1));
				if (v > 0) return String.valueOf(v);
			}
		}
		return null;
	}

	/** In the Heart of the Mountain / Forest: the perk's level from its lore, or null. */
	private static String perkLevel(ItemStack s) {
		for (String l : ItemUtil.lore(s)) {
			Matcher m = PERK_LEVEL.matcher(l.strip());
			if (m.find()) return m.group(1);
		}
		return null;
	}

	static int roman(String s) {
		int total = 0;
		int prev = 0;
		for (int i = s.length() - 1; i >= 0; i--) {
			int v = switch (s.charAt(i)) {
				case 'I' -> 1;
				case 'V' -> 5;
				case 'X' -> 10;
				case 'L' -> 50;
				case 'C' -> 100;
				default -> 0;
			};
			if (v == 0) return 0;
			total += v < prev ? -v : v;
			prev = Math.max(prev, v);
		}
		return total;
	}

	/** Draws the label of a slot at (x, y) - the slot's top-left corner, in the current pose. */
	public static void draw(GuiGraphicsExtractor g, ItemStack s, Screen screen, int x, int y) {
		if (!GlassConfig.get().slotText) return;
		String l = label(s, screen);
		if (l == null) return;
		Font font = Minecraft.getInstance().font;
		float sc = l.length() > 2 ? 0.75f : 1f;
		g.pose().pushMatrix();
		g.pose().translate(x + 17 - font.width(l) * sc, y + 17 - 8 * sc);
		g.pose().scale(sc, sc);
		g.text(font, l, 0, 0, 0xFFFFD76B, true);
		g.pose().popMatrix();
	}
}
