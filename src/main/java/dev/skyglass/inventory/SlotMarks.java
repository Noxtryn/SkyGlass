package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.SbKey;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Small marks over item slots (1.53), drawn after the item:
 * <ul>
 * <li><b>Fuel bar</b> - a drill's "Fuel: 2,946/3,000" as a thin bar at the bottom of its slot, like Minecraft's durability (hotbar too).</li>
 * <li><b>Anvil</b> - in SkyBlock's anvil, enchanted books in your inventory that combine (same enchantment, same level) get a green frame.</li>
 * <li><b>Menu search</b> - see {@link MenuSearch}.</li>
 * </ul>
 * Everything is worked out once per item (or once per menu state), not every frame.
 */
public final class SlotMarks {
	private SlotMarks() {
	}

	private static final Pattern FUEL = Pattern.compile("^Fuel: ([\\d,]+)/([\\d,.]+)([kK]?)");
	/** A stack's fuel share, or -1 when it has no fuel line. */
	private static final Map<ItemStack, Float> FUEL_CACHE = new WeakHashMap<>();

	/** Over a menu slot: the menu search, the anvil frame, the fuel bar. */
	public static void paint(GuiGraphicsExtractor g, Screen s, Slot slot) {
		MenuSearch.dim(g, s, slot);
		if (!slot.hasItem()) return;
		anvil(g, s, slot);
		fuel(g, slot.getItem(), slot.x, slot.y);
	}

	// ------------------------------------------------------------------------------------------------ fuel

	public static void fuel(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
		if (stack.isEmpty() || !GlassConfig.get().fuelBar) return;
		Float f = FUEL_CACHE.get(stack);
		if (f == null) {
			f = -1f;
			for (String l : ItemUtil.lore(stack)) {
				Matcher m = FUEL.matcher(l.strip());
				if (!m.find()) continue;
				double have = Double.parseDouble(m.group(1).replace(",", "")), max = Double.parseDouble(m.group(2).replace(",", "")) * (m.group(3).isEmpty() ? 1 : 1000);
				if (max > 0) f = (float) Math.max(0, Math.min(1, have / max));
				break;
			}
			FUEL_CACHE.put(stack, f);
		}
		if (f < 0) return;
		int w = Math.round(13 * f), rgb = f > 0.5f ? 0x6BE68A : f > 0.2f ? 0xFFC94A : 0xFF5A4E;
		g.fill(x + 2, y + 13, x + 15, y + 15, 0xFF000000);
		if (w > 0) g.fill(x + 2, y + 13, x + 2 + w, y + 14, 0xFF000000 | rgb);
	}

	// ------------------------------------------------------------------------------------------------ anvil

	private static Screen anvilScreen;
	private static int anvilState = -1;
	private static final Set<Integer> PAIRS = new HashSet<>();

	private static void anvil(GuiGraphicsExtractor g, Screen s, Slot slot) {
		if (!GlassConfig.get().anvilHelper || !(s instanceof ContainerScreen cs) || !s.getTitle().getString().replaceAll("§.", "").strip().equals("Anvil")) return;
		int state = cs.getMenu().getStateId();
		if (s != anvilScreen || state != anvilState) { // which inventory books pair up, once per change of the menu
			anvilScreen = s;
			anvilState = state;
			PAIRS.clear();
			Map<String, java.util.List<Integer>> byKey = new HashMap<>();
			Minecraft mc = Minecraft.getInstance();
			for (Slot sl : cs.getMenu().slots) {
				if (sl.container != mc.player.getInventory() || !sl.hasItem()) continue;
				SbKey k = SbKey.of(sl.getItem());
				if (k == null || !"ENCHANTED_BOOK".equals(k.id()) || k.bazaar() == null) continue; // a book with one enchantment: "ENCHANTMENT_SHARPNESS_5"
				byKey.computeIfAbsent(k.bazaar(), x -> new java.util.ArrayList<>()).add(sl.index);
			}
			for (java.util.List<Integer> l : byKey.values()) if (l.size() >= 2) PAIRS.addAll(l);
		}
		if (!PAIRS.contains(slot.index)) return;
		int c = 0xFF6BE68A, x = slot.x - 1, y = slot.y - 1;
		g.fill(x, y, x + 18, y + 1, c);
		g.fill(x, y + 17, x + 18, y + 18, c);
		g.fill(x, y + 1, x + 1, y + 17, c);
		g.fill(x + 17, y + 1, x + 18, y + 17, c);
	}
}
