package dev.skyglass.garden;
import dev.skyglass.board.BoardParser;
import dev.skyglass.board.Rates;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The level of a farming tool as its lore says it (6.12.2026; from the owner's own tools): "Level 45 -> 46   (2.8M/3.5M)" over "80.53%",
 * "Level 50 (MAX!)   (39.4k/200k)" over "19.7%", and "OVERCLOCK REQUIRED!" when a full level waits for an Overclock.
 */
public record ToolLevel(int level, boolean max, double pct, boolean overclock, long xpLeft) {
	private static final Pattern LEVEL = Pattern.compile("^Level (\\d{1,3})( -> \\d{1,3}| \\(MAX!\\))\\s+\\(([^/()]+)/([^/()]+)\\)$");
	private static final Pattern PERCENT = Pattern.compile("^(\\d{1,3}(?:\\.\\d+)?)%$");

	/** The tool's level, or null when the lore has none. */
	static ToolLevel of(List<String> lore) {
		for (int i = 0; i < lore.size(); i++) {
			Matcher m = LEVEL.matcher(lore.get(i).strip());
			if (m.matches()) {
				double pct = -1.0;
				boolean overclock = false;

				for (int k = i + 1; k < lore.size() && k <= i + 2; k++) {
					String l = lore.get(k).strip();
					Matcher p = PERCENT.matcher(l);
					if (p.matches()) {
						pct = Double.parseDouble(p.group(1));
					} else if (l.equals("OVERCLOCK REQUIRED!")) {
						overclock = true;
					}
				}

				double have = BoardParser.number(m.group(3));
				double total = BoardParser.number(m.group(4));
				long xpLeft = Double.isFinite(have) && Double.isFinite(total) && have >= 0.0 && total > 0.0 ? Math.max(0L, Math.round(total - have)) : -1L;
				return new ToolLevel(Integer.parseInt(m.group(1)), m.group(2).contains("MAX"), pct, overclock, xpLeft);
			}
		}

		return null;
	}

	/** "45 · 81%"; "Overclock" when the level is full and waits for one. */
	String label() {
		return this.overclock ? "Overclock for " + (this.level + 1) : (this.pct < 0.0 ? String.valueOf(this.level) : this.level + " · " + Math.round(this.pct) + "%");
	}

	static String nextStep(ToolLevel tool) {
		if (tool == null || tool.max || tool.level < 40 || tool.level >= 50) {
			return null;
		} else if (tool.overclock) {
			return "Overclocker 3000 needed for level " + (tool.level + 1);
		} else {
			return tool.xpLeft > 0L ? "≈ " + Rates.compact(tool.xpLeft) + " Tool XP to level " + (tool.level + 1) : null;
		}
	}

	public static void tooltip(ItemStack stack, String id, List<Component> out) {
		if (GlassConfig.get().farmingTool && Crop.ofTool(id) != null) {
			String next = nextStep(of(ItemUtil.lore(stack)));
			if (next != null) {
				out.add(Component.literal(next).withStyle(ChatFormatting.GOLD));
			}
		}
	}
}
