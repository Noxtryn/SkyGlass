package dev.skyglass.fishing;

import dev.skyglass.config.GlassConfig;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

/**
 * Catch lines in chat, compact and with numbers: "◆ Sea Witch ×2  #12  4.1%" for a sea creature (the Double Hook line folds into it),
 * "★ THUNDER  #3  after 142" for a rare one, and "♔ FIRST Gusher SILVER  #1  (37)" for a trophy fish. Hovering shows Hypixel's line.
 * <p>
 * 1.57.2: a rare one counts "after" since the last one of the same creature (over all sessions), a sea creature's rare drop gets "· after
 * 23 Jawbus" at its end, Hypixel's line for a bronze (or silver) trophy you already had is left out when chosen, and the hover of a
 * trophy line names what that fish needs to bite.
 */
public final class FishingChat {
	private FishingChat() {
	}

	/** Returned for a line that is left out (the Double Hook line: the catch line says ×2). */
	public static final Component HIDE = Component.literal("");

	private static final Pattern TROPHY = Pattern.compile("^TROPHY (FISH|FROG)! You caught (?:an? )?(.+?) (BRONZE|SILVER|GOLD|DIAMOND)[!.]?$");

	/**
	 * What a trophy fish needs to bite, by its {@link Trophies#key} (1.57.2) - only conditions that are sure (SkyBlock wiki); the other fish
	 * are left out until they are.
	 */
	private static final Map<String, String> NEEDS = Map.of(
			Trophies.key("Slugfish"), "bobber in lava for 20 s or more",
			Trophies.key("Steaming-Hot Flounder"), "bobber in a geyser",
			Trophies.key("Sulphur Skitter"), "close to Sulphur Ore",
			Trophies.key("Obfuscated Fish 1"), "Corrupted Bait",
			Trophies.key("Obfuscated Fish 2"), "Obfuscated Fish 1 as bait",
			Trophies.key("Obfuscated Fish 3"), "Obfuscated Fish 2 as bait",
			Trophies.key("Vanille"), "Starter Lava Rod without enchantments");

	public static Component rewrite(String plain, Component original) {
		GlassConfig cfg = GlassConfig.get();
		// a sea creature's rare drop (1.57.2): "· after 23 Jawbus" at its end - not when it flies into the inventory (its line is left out)
		if (cfg.fishingSinceEach && plain.contains(" DROP!")) {
			String note = SeaCreatures.dropNote(plain);
			if (note != null && !dev.skyglass.combat.Alerts.dropLineHidden(plain)) {
				return original.copy().append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY)).append(Component.literal(note).withStyle(ChatFormatting.YELLOW));
			}
		}
		if (!cfg.fishingCompactChat) return null;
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
			String extra = null;
			if (rare) {
				// since the last one of this creature (1.57.2; nothing for the first one SkyGlass sees), or since any rare one with the switch off
				int after = cfg.fishingSinceEach ? SeaCreatures.sinceLast(name) : SeaCreatures.prevSinceRare();
				if (after >= 0) {
					line.append(Component.literal("  after " + after).withStyle(ChatFormatting.YELLOW));
					if (cfg.fishingSinceEach) extra = after + (after == 1 ? " catch" : " catches") + " since your last " + name;
				}
			} else line.append(Component.literal(String.format(Locale.ROOT, "  %.1f%%", 100.0 * n / total)).withStyle(ChatFormatting.DARK_GRAY));
			return hover(line, original, extra);
		}
		Matcher m = TROPHY.matcher(dev.skyglass.util.Glyphs.none(plain)); // it begins with a sign of Hypixel's now
		if (m.matches()) {
			String fish = m.group(2), tier = m.group(3);
			// FIRST only when this catch made the tier new - not when SkyGlass merely had not counted it yet (1.57.0: a tier known from
			// Odger's menu showed FIRST again); the catch was counted a moment ago, before the line reaches the chat
			long since = Trophies.sinceNew(fish, tier);
			boolean fresh = since >= 0 && since < 5000;
			// a bronze (or silver) tier you already had: Hypixel's line is left out when chosen (1.57.2) - never a new tier, gold or diamond.
			// Only while the catches are counted (fishingAlerts): without that every tier would look old
			if (!fresh && cfg.fishingAlerts && Trophies.has(fish, tier)
					&& (tier.equals("BRONZE") && cfg.fishingTrophyHide >= 1 || tier.equals("SILVER") && cfg.fishingTrophyHide >= 2)) {
				return HIDE;
			}
			int tc = switch (tier) {
				case "DIAMOND" -> 0x5CF2FF;
				case "GOLD" -> 0xFFB82E;
				case "SILVER" -> 0xE2EAF6;
				default -> 0xD0843E;
			};
			int n = Trophies.count(fish, tier);
			MutableComponent line = Component.literal("♔ ").withStyle(ChatFormatting.GOLD);
			if (fresh) line.append(Component.literal("FIRST ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
			line.append(Component.literal(fish + " ").withStyle(ChatFormatting.WHITE));
			line.append(Component.literal(tier).withStyle(s -> s.withColor(tc).withBold(true)));
			line.append(Component.literal("  #" + Math.max(1, n)).withStyle(ChatFormatting.GRAY));
			line.append(Component.literal("  (" + Math.max(1, Trophies.count(fish)) + " " + (m.group(1).equals("FROG") ? "frogs" : "caught") + ")").withStyle(ChatFormatting.DARK_GRAY));
			String needs = NEEDS.get(Trophies.key(fish));
			return hover(line, original, needs == null ? null : "Needs: " + needs);
		}
		return null;
	}

	/** The compact line with Hypixel's line as its hover, and one grey line of SkyGlass's under it when there is one. */
	private static Component hover(MutableComponent line, Component original, String extra) {
		Component text = extra == null ? original : Component.empty().append(original).append("\n").append(Component.literal(extra).withStyle(ChatFormatting.GRAY));
		return line.withStyle(s -> s.withHoverEvent(new HoverEvent.ShowText(text)));
	}
}
