package dev.skyglass.fishing;

import dev.skyglass.pace.Beat;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.SkyGlass;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.component.ItemLore;

/**
 * Which trophy fish (and trophy frogs) you have caught in which tier, so a tier you get for the first time - a bronze one after you only
 * had silver, say - is called out as a new discovery. The list is kept in config/skyglass/trophies.json; opening Odger's Trophy Fish menu
 * fills it with what you already have, without calling anything out.
 * <p>
 * Saved at most every 30 seconds and when the game closes (1.56.29: every catch wrote both files on the spot, inside the chat packet).
 */
public final class Trophies {
	private Trophies() {
	}

	private static final Pattern HAVE = Pattern.compile("^(Bronze|Silver|Gold|Diamond) ✔");
	private static final Gson GSON = new Gson();
	private static final long SAVE_EVERY_MS = 30_000;
	private static Map<String, Set<String>> known = new HashMap<>();
	/** How many of each fish in each tier you caught since SkyGlass counts them. */
	private static Map<String, Map<String, Integer>> counts = new HashMap<>();
	/** When a tier was first caught (this session), for the card's dots to pop. */
	private static final Map<String, Long> NEW_AT = new HashMap<>();
	private static Path file, countFile;
	private static boolean knownDirty, countsDirty;
	private static long savedAt, newestAt;
	/** Goes up whenever the list of caught tiers changes: the card works its dots out again only then. */
	private static int version;

	public static void init() {
		file = FabricLoader.getInstance().getConfigDir().resolve("skyglass").resolve("trophies.json");
		countFile = file.resolveSibling("trophy_counts.json");
		try {
			if (Files.exists(countFile)) {
				Map<String, Map<String, Integer>> m = GSON.fromJson(Files.readString(countFile, StandardCharsets.UTF_8), new TypeToken<Map<String, Map<String, Integer>>>() { }.getType());
				if (m != null) counts = m;
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Trophy counts could not be read: {}", e.toString());
		}
		try {
			if (Files.exists(file)) {
				Map<String, Set<String>> m = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), new TypeToken<Map<String, Set<String>>>() { }.getType());
				if (m != null) known = m;
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Trophy list could not be read: {}", e.toString());
		}
		version++;
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?> cs) || !screen.getTitle().getString().contains("Trophy F")) return;
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (mc.player == null || mc.player.tickCount % 20 != 0) return;
				boolean changed = false;
				for (Slot slot : cs.getMenu().slots) {
					if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
					ItemLore lore = slot.getItem().get(DataComponents.LORE);
					if (lore == null) continue;
					String fish = slot.getItem().getHoverName().getString().trim();
					for (Component line : lore.lines()) {
						Matcher m = HAVE.matcher(line.getString().trim());
						if (m.find()) changed |= known.computeIfAbsent(key(fish), k -> new HashSet<>()).add(m.group(1).toUpperCase(Locale.ROOT));
					}
				}
				if (changed) {
					knownDirty = true;
					version++;
				}
			});
		});
		Beat.end("fishing.Trophies", mc -> {
			if ((knownDirty || countsDirty) && System.currentTimeMillis() - savedAt > SAVE_EVERY_MS) flush();
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> flush());
	}

	/**
	 * A fish's name as a key: lower case, only letters, digits and spaces, trimmed. A loop instead of a regular expression (1.56.29): the
	 * trophy card asks for it per fish and tier every frame. Gives exactly what the old {@code replaceAll("[^a-z0-9 ]", "")} gave.
	 */
	public static String key(String fish) {
		String low = fish.toLowerCase(Locale.ROOT);
		StringBuilder b = new StringBuilder(low.length());
		for (int i = 0; i < low.length(); i++) {
			char c = low.charAt(i);
			if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == ' ') b.append(c);
		}
		return b.toString().trim();
	}

	/** A catch: true when this tier of this fish is new. */
	public static boolean caught(String fish, String tier) {
		String t = tier.toUpperCase(Locale.ROOT);
		String k = key(fish);
		boolean fresh = known.computeIfAbsent(k, x -> new HashSet<>()).add(t);
		if (fresh) {
			knownDirty = true;
			version++;
			newestAt = System.currentTimeMillis();
			NEW_AT.put(k + "|" + t, newestAt);
		}
		counts.computeIfAbsent(k, x -> new HashMap<>()).merge(t, 1, Integer::sum);
		countsDirty = true;
		return fresh;
	}

	public static boolean has(String fish, String tier) {
		Set<String> s = known.get(key(fish));
		return s != null && s.contains(tier);
	}

	/** The tiers caught of a fish (by its {@link #key}) as bits: 1 bronze, 2 silver, 4 gold, 8 diamond. */
	static int tiers(String key) {
		Set<String> s = known.get(key);
		if (s == null) return 0;
		return (s.contains("BRONZE") ? 1 : 0) | (s.contains("SILVER") ? 2 : 0) | (s.contains("GOLD") ? 4 : 0) | (s.contains("DIAMOND") ? 8 : 0);
	}

	/** How many of the 18 trophy fish you have in this tier ("GOLD"; "BRONZE" counts every fish caught in any tier); -1 while the list is empty. */
	public static int tally(String tier) {
		if (known.isEmpty()) return -1;
		int n = 0;
		for (String[] f : TrophyCard.FISH) {
			Set<String> s = known.get(key(f[0]));
			if (s != null && !s.isEmpty() && (tier.equals("BRONZE") || s.contains(tier))) n++;
		}
		return n;
	}

	static int version() {
		return version;
	}

	/** When the last new tier came (0: none this session). */
	static long newestAt() {
		return newestAt;
	}

	/** Caught of this fish in this tier (counted by SkyGlass), and of this fish in all tiers. */
	public static int count(String fish, String tier) {
		Map<String, Integer> m = counts.get(key(fish));
		return m == null ? 0 : m.getOrDefault(tier.toUpperCase(Locale.ROOT), 0);
	}

	public static int count(String fish) {
		Map<String, Integer> m = counts.get(key(fish));
		int n = 0;
		if (m != null) for (int v : m.values()) n += v;
		return n;
	}

	/** Milliseconds since this tier was first caught in this session; -1 when it was not. */
	public static long sinceNew(String fish, String tier) {
		return sinceNewKey(key(fish), tier);
	}

	/** The same for a fish by its {@link #key}. */
	static long sinceNewKey(String key, String tier) {
		Long at = NEW_AT.get(key + "|" + tier);
		return at == null ? -1 : System.currentTimeMillis() - at;
	}

	/** Writes what changed since the last time (both files only when they changed). */
	public static void flush() {
		savedAt = System.currentTimeMillis();
		if (knownDirty && file != null) {
			knownDirty = false;
			write(file, GSON.toJson(known), "Trophy list");
		}
		if (countsDirty && countFile != null) {
			countsDirty = false;
			write(countFile, GSON.toJson(counts), "Trophy counts");
		}
	}

	private static void write(Path to, String json, String what) {
		try {
			Files.createDirectories(to.getParent());
			Files.writeString(to, json, StandardCharsets.UTF_8);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("{} could not be saved: {}", what, e.toString());
		}
	}
}
