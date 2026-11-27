package dev.skyglass.fishing;

import dev.skyglass.config.GlassConfig;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

/**
 * Catch lines in chat, compact and with numbers: "◆ Sea Witch ×2  #12  4.1%" for a sea creature (the Double Hook line folds into it),
 * "★ THUNDER  #3  after 142" for a rare one, and "♔ FIRST Gusher SILVER  #1  (37)" for a trophy fish. Hovering shows Hypixel's line.
 */
public final class FishingChat {
	private FishingChat() {
	}

	/** Returned for a line that is left out (the Double Hook line: the catch line says ×2). */
	public static final Component HIDE = Component.literal("");

	private static final Pattern TROPHY = Pattern.compile("^TROPHY (FISH|FROG)! You caught (?:an? )?(.+?) (BRONZE|SILVER|GOLD|DIAMOND)[!.]?$");

	public static Component rewrite(String plain, Component original) {
		if (!GlassConfig.get().fishingCompactChat) return null;
		if (plain.startsWith("It's a Double Hook!")) return HIDE;
		Object[] c = dev.skyglass.combat.Alerts.creatureInfo(plain);
		if (c != null) {
			String name = (String) c[0];
			int col = (Integer) c[1];
			boolean rare = (Boolean) c[3];
			boolean dh = SeaCreatures.wasDouble(name);
			int n = SeaCreatures.count(name, false), total = Math.max(1, SeaCreatures.total(false));
			MutableComponent line = Component.literal(rare ? "★ " : "◆ ").withStyle(s -> s.withColor(col));
			line.append(Component.literal(rare ? name.toUpperCase(Locale.ROOT) : name).withStyle(s -> s.withColor(col).withBold(rare)));
			if (dh) line.append(Component.literal(" ×2").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
			line.append(Component.literal("  #" + n).withStyle(ChatFormatting.GRAY));
			if (rare) line.append(Component.literal("  after " + SeaCreatures.prevSinceRare()).withStyle(ChatFormatting.YELLOW));
			else line.append(Component.literal(String.format(Locale.ROOT, "  %.1f%%", 100.0 * n / total)).withStyle(ChatFormatting.DARK_GRAY));
			return hover(line, original);
		}
		Matcher m = TROPHY.matcher(plain);
		if (m.matches()) {
			String fish = m.group(2), tier = m.group(3);
			int tc = switch (tier) {
				case "DIAMOND" -> 0x5CF2FF;
				case "GOLD" -> 0xFFB82E;
				case "SILVER" -> 0xE2EAF6;
				default -> 0xD0843E;
			};
			int n = Trophies.count(fish, tier);
			MutableComponent line = Component.literal("♔ ").withStyle(ChatFormatting.GOLD);
			if (n <= 1) line.append(Component.literal("FIRST ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
			line.append(Component.literal(fish + " ").withStyle(ChatFormatting.WHITE));
			line.append(Component.literal(tier).withStyle(s -> s.withColor(tc).withBold(true)));
			line.append(Component.literal("  #" + Math.max(1, n)).withStyle(ChatFormatting.GRAY));
			line.append(Component.literal("  (" + Math.max(1, Trophies.count(fish)) + " " + (m.group(1).equals("FROG") ? "frogs" : "caught") + ")").withStyle(ChatFormatting.DARK_GRAY));
			return hover(line, original);
		}
		return null;
	}

	private static Component hover(MutableComponent line, Component original) {
		return line.withStyle(s -> s.withHoverEvent(new HoverEvent.ShowText(original)));
	}
}
