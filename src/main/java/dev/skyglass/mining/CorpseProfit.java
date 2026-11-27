package dev.skyglass.mining;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.garden.Visitors;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * What a frozen corpse was worth: the loot it gave (Bazaar / lowest BIN prices) minus the key it cost - Tungsten, Umber and Skeleton
 * keys; a Lapis corpse needs none, and a key the Resourceful perk saved costs nothing. One chat line after the loot list, and a running
 * total for the session.
 */
public final class CorpseProfit {
	private CorpseProfit() {
	}

	private static final Pattern START = Pattern.compile("^(\\w+) CORPSE LOOT!$");
	private static final Pattern TIMES = Pattern.compile("^(.+?) x([\\d,]+)$");
	private static final Pattern PLUS = Pattern.compile("^\\+?([\\d,]+)x? (.+)$");

	private static String kind;
	private static double loot;
	private static int items, unknown;
	private static long startedAt;
	private static boolean keySaved;
	private static long savedAt;
	private static double sessionNet;
	private static int sessionCount;
	/** What the keys of this session cost, and how many were used: the profit card takes it off the mining profit. */
	public static double keysSpent;
	public static int keysUsed;

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay || !GlassConfig.get().corpseProfit) return;
			String raw = message.getString();
			String t = raw.trim();
			if (t.startsWith("LUCKY! Your Resourceful perk saved your key")) {
				savedAt = System.currentTimeMillis();
				if (kind != null) keySaved = true;
				return;
			}
			Matcher m = START.matcher(t);
			if (m.matches()) {
				kind = m.group(1).toUpperCase(Locale.ROOT);
				loot = 0;
				items = 0;
				unknown = 0;
				startedAt = System.currentTimeMillis();
				keySaved = startedAt - savedAt < 3000;
				return;
			}
			if (kind == null) return;
			if (t.startsWith("▬▬▬")) { // the closing line
				finish();
				return;
			}
			if (t.isEmpty() || !raw.startsWith("  ")) return;
			String name = t;
			long count = 1;
			Matcher x = TIMES.matcher(t);
			Matcher p = PLUS.matcher(t);
			if (x.matches()) {
				name = x.group(1);
				count = Long.parseLong(x.group(2).replace(",", ""));
			} else if (p.matches()) {
				name = p.group(2);
				count = Long.parseLong(p.group(1).replace(",", ""));
			}
			name = name.replaceAll("^[^\\p{L}\\d]+", "").trim(); // symbols in front of the name
			double price = Visitors.price(name);
			if (price <= 0 && !name.toLowerCase(Locale.ROOT).contains("powder") && !name.toLowerCase(Locale.ROOT).contains(" xp")) unknown++;
			loot += price * count;
			items++;
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (kind != null && System.currentTimeMillis() - startedAt > 2500) finish(); // the closing line did not come
		});
	}

	private static void finish() {
		String k = kind;
		kind = null;
		if (k == null || items == 0) return;
		String keyId = switch (k) {
			case "TUNGSTEN" -> "TUNGSTEN_KEY";
			case "UMBER" -> "UMBER_KEY";
			case "VANGUARD" -> "SKELETON_KEY";
			default -> null;
		};
		double key = 0;
		if (keyId != null && !keySaved) {
			double[] bz = Prices.bazaar(keyId);
			if (bz != null && bz[0] > 0) key = bz[0];
			else {
				Double bin = Prices.bin(keyId);
				if (bin != null) key = bin;
			}
		}
		if (key > 0) {
			keysSpent += key;
			keysUsed++;
		}
		double net = loot - key;
		sessionNet += net;
		sessionCount++;
		// no chat line (asked for): what the corpse brought floats up from the crosshair instead
		String nice = k.charAt(0) + k.substring(1).toLowerCase(Locale.ROOT);
		dev.skyglass.gui.LuckShow.pop(nice + " corpse " + (net >= 0 ? "+" : "-") + Prices.fmt(Math.abs(net)), net >= 0 ? 0x6BE68A : 0xFF6A5C, null);
	}
}
