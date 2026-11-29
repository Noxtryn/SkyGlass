package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * "Your XP: 213 levels" (1.58): one line at the end of a menu item's tooltip whose text names a cost in experience levels ("45 Exp
 * Levels" - the anvil's combine button, the enchantments of the enchanting table, the Hex) - green when you have enough, red when not.
 * No list of menus: the cost line itself decides, so it shows wherever SkyBlock asks for levels. The cost is read once per item.
 */
public final class XpLine {
	private XpLine() {
	}

	private static final Pattern COST = Pattern.compile("([\\d,]+) Exp(?:erience)? Levels?\\b");
	/** Per stack: {lore, cost or -1}. */
	private static final Map<ItemStack, Object[]> CACHE = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
	private static int lineCost = -1, lineHave = -1;
	private static Component line;

	public static void add(ItemStack stack, List<Component> lines) {
		if (!GlassConfig.get().xpCostLine || stack.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !(mc.gui.screen() instanceof AbstractContainerScreen<?>)) return;
		Object loreRef = stack.get(net.minecraft.core.component.DataComponents.LORE);
		if (loreRef == null) return;
		Object[] c = CACHE.get(stack);
		if (c == null || c[0] != loreRef) {
			int cost = -1;
			for (String l : ItemUtil.lore(stack)) {
				Matcher m = COST.matcher(l);
				if (!m.find()) continue;
				try {
					cost = Integer.parseInt(m.group(1).replace(",", ""));
				} catch (NumberFormatException ignored) {
					cost = -1;
				}
				break;
			}
			c = new Object[] {loreRef, cost};
			CACHE.put(stack, c);
		}
		int cost = (Integer) c[1];
		if (cost < 0) return;
		int have = mc.player.experienceLevel;
		if (line == null || cost != lineCost || have != lineHave) {
			lineCost = cost;
			lineHave = have;
			line = Component.literal("Your XP: ").withStyle(ChatFormatting.GRAY)
					.append(Component.literal(String.format(java.util.Locale.ROOT, "%,d", have) + (have == 1 ? " level" : " levels")).withStyle(have >= cost ? ChatFormatting.GREEN : ChatFormatting.RED));
		}
		lines.add(line);
	}
}
