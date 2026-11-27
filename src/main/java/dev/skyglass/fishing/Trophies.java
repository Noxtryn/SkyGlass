package dev.skyglass.fishing;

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
 */
public final class Trophies {
	private Trophies() {
	}

	private static final Pattern HAVE = Pattern.compile("^(Bronze|Silver|Gold|Diamond) ✔");
	private static Map<String, Set<String>> known = new HashMap<>();
	/** How many of each fish in each tier you caught since SkyGlass counts them. */
	private static Map<String, Map<String, Integer>> counts = new HashMap<>();
	/** When a tier was first caught (this session), for the card's dots to pop. */
	private static final Map<String, Long> NEW_AT = new HashMap<>();
	private static Path file, countFile;

	public static void init() {
		file = FabricLoader.getInstance().getConfigDir().resolve("skyglass").resolve("trophies.json");
		countFile = file.resolveSibling("trophy_counts.json");
		try {
			if (Files.exists(countFile)) {
				Map<String, Map<String, Integer>> m = new Gson().fromJson(Files.readString(countFile, StandardCharsets.UTF_8), new TypeToken<Map<String, Map<String, Integer>>>() { }.getType());
				if (m != null) counts = m;
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Trophy counts could not be read: {}", e.toString());
		}
		try {
			if (Files.exists(file)) {
				Map<String, Set<String>> m = new Gson().fromJson(Files.readString(file, StandardCharsets.UTF_8), new TypeToken<Map<String, Set<String>>>() { }.getType());
				if (m != null) known = m;
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Trophy list could not be read: {}", e.toString());
		}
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
				if (changed) save();
			});
		});
	}

	public static String key(String fish) {
		return fish.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", "").trim();
	}

	/** A catch: true when this tier of this fish is new. */
	public static boolean caught(String fish, String tier) {
		String t = tier.toUpperCase(Locale.ROOT);
		boolean fresh = known.computeIfAbsent(key(fish), k -> new HashSet<>()).add(t);
		if (fresh) {
			save();
			NEW_AT.put(key(fish) + "|" + t, System.currentTimeMillis());
		}
		counts.computeIfAbsent(key(fish), k -> new HashMap<>()).merge(t, 1, Integer::sum);
		try {
			Files.createDirectories(countFile.getParent());
			Files.writeString(countFile, new Gson().toJson(counts), StandardCharsets.UTF_8);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Trophy counts could not be saved: {}", e.toString());
		}
		return fresh;
	}

	public static boolean has(String fish, String tier) {
		Set<String> s = known.get(key(fish));
		return s != null && s.contains(tier);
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
		Long at = NEW_AT.get(key(fish) + "|" + tier);
		return at == null ? -1 : System.currentTimeMillis() - at;
	}

	private static void save() {
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, new Gson().toJson(known), StandardCharsets.UTF_8);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Trophy list could not be saved: {}", e.toString());
		}
	}
}
