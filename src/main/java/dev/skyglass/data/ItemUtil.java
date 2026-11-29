package dev.skyglass.data;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Text helpers for item stacks (names, lore, search). */
public final class ItemUtil {
	private ItemUtil() {
	}

	public static String name(ItemStack s) {
		return s.isEmpty() ? "" : s.getHoverName().getString();
	}

	public static List<String> lore(ItemStack s) {
		ItemLore lore = s.isEmpty() ? null : s.get(DataComponents.LORE);
		if (lore == null) return List.of();
		List<String> out = new ArrayList<>();
		for (Component c : lore.lines()) out.add(c.getString());
		return out;
	}

	/** Empty stacks and unnamed glass panes used as menu decoration. */
	public static boolean isFiller(ItemStack s) {
		if (s.isEmpty()) return true;
		String n = name(s).strip();
		if (!n.isEmpty()) return false;
		return lore(s).isEmpty();
	}

	private static final java.util.Map<ItemStack, String> SEARCH_CACHE = new java.util.WeakHashMap<>();

	/** Like {@link #computeSearchText} but remembered per stack instance (live menu stacks are re-read every frame). */
	public static String searchText(ItemStack s) {
		if (s.isEmpty()) return "";
		String cached = SEARCH_CACHE.get(s);
		if (cached == null) {
			cached = computeSearchText(s);
			SEARCH_CACHE.put(s, cached);
		}
		return cached;
	}

	/** Lower-case "name + lore" blob that the search matches against. */
	public static String computeSearchText(ItemStack s) {
		if (s.isEmpty()) return "";
		StringBuilder sb = new StringBuilder(name(s));
		for (String l : lore(s)) sb.append('\n').append(l);
		return sb.toString().toLowerCase(Locale.ROOT);
	}

	/**
	 * "ARMOR_SETS" -> "Armor Sets", "VERY_SPECIAL" -> "Very Special": every word (split at '_' and spaces) lower case with a capital first
	 * letter. The one title-case helper (1.56.29: there were four), without a regular expression.
	 */
	public static String title(String s) {
		StringBuilder b = new StringBuilder(s.length());
		boolean start = true;
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '_' || c == ' ') {
				start = true;
				continue;
			}
			if (start && !b.isEmpty()) b.append(' ');
			b.append(start ? Character.toUpperCase(c) : Character.toLowerCase(c));
			start = false;
		}
		return b.toString();
	}

	public static String[] terms(String query) {
		String q = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
		return q.isEmpty() ? new String[0] : q.split("\\s+");
	}

	public static boolean matchesAll(String haystack, String[] terms) {
		for (String t : terms) {
			if (!haystack.contains(t)) return false;
		}
		return true;
	}
}
