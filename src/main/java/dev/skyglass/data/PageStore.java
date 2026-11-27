package dev.skyglass.data;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Session + disk cache of every page that has been opened. Keys look like {@code ec:3}, {@code bp:7},
 * {@code wardrobe:1}, {@code loadout:2}.
 */
public final class PageStore {
	private static final PageStore INSTANCE = new PageStore();
	private static final Gson GSON = new Gson();
	private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "SkyGlass-IO");
		t.setDaemon(true);
		return t;
	});

	private Map<String, PageData> pages = new LinkedHashMap<>();
	private Map<String, PageData> stash;
	private UUID loadedFor;
	private boolean dirty;
	private long lastSave;

	public static PageStore get() {
		return INSTANCE;
	}

	public PageData page(String key) {
		return pages.get(key);
	}

	public PageData getOrCreate(String key, int rows) {
		return pages.computeIfAbsent(key, k -> new PageData(k, rows));
	}

	public Map<String, PageData> all() {
		return pages;
	}

	public void markDirty() {
		if (stash == null) dirty = true;
	}

	/** Demo screens use their own throw-away pages so that fake data never reaches the real cache. */
	public void enterDemo() {
		if (stash != null) return;
		saveNow();
		stash = pages;
		pages = new LinkedHashMap<>();
	}

	public void exitDemo() {
		if (stash == null) return;
		pages = stash;
		stash = null;
	}

	public boolean inDemo() {
		return stash != null;
	}

	public void clear() {
		pages.clear();
		if (stash == null) {
			dirty = true;
			saveNow();
		}
	}

	private Path file(UUID id) {
		return GlassConfig.dir().resolve("cache-" + id + ".json.gz");
	}

	/** Loads the on-disk cache for the current account once per login. */
	public void ensureLoaded() {
		Minecraft mc = Minecraft.getInstance();
		if (stash != null || !GlassConfig.get().persistCache || mc.player == null) return;
		UUID id = mc.player.getUUID();
		if (id.equals(loadedFor)) return;
		loadedFor = id;
		Path f = file(id);
		if (!Files.exists(f)) return;
		try (Reader r = new InputStreamReader(new GZIPInputStream(Files.newInputStream(f)), StandardCharsets.UTF_8)) {
			JsonObject root = GSON.fromJson(r, JsonObject.class);
			RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, mc.player.registryAccess());
			JsonObject pg = root.getAsJsonObject("pages");
			for (Map.Entry<String, JsonElement> e : pg.entrySet()) {
				if (pages.containsKey(e.getKey())) continue; // fresher live data wins
				JsonObject o = e.getValue().getAsJsonObject();
				PageData d = new PageData(e.getKey(), o.get("rows").getAsInt());
				d.title = o.get("title").getAsString();
				d.page = o.get("page").getAsInt();
				d.pages = o.get("pages").getAsInt();
				d.time = o.get("time").getAsLong();
				JsonObject items = o.getAsJsonObject("items");
				for (Map.Entry<String, JsonElement> ie : items.entrySet()) {
					int slot = Integer.parseInt(ie.getKey());
					if (slot < 0 || slot >= d.stacks.length) continue;
					ItemStack.OPTIONAL_CODEC.parse(ops, ie.getValue()).result().ifPresent(s -> d.stacks[slot] = s);
				}
				pages.put(e.getKey(), d);
			}
			SkyGlass.LOGGER.info("Loaded {} cached pages", pages.size());
		} catch (Exception ex) {
			SkyGlass.LOGGER.warn("Could not read page cache", ex);
		}
	}

	/** Saves if something changed and the last save is old enough. */
	public void tick() {
		if (dirty && System.currentTimeMillis() - lastSave > 10_000) saveNow();
	}

	public void saveNow() {
		Minecraft mc = Minecraft.getInstance();
		if (stash != null || !dirty || !GlassConfig.get().persistCache || mc.player == null) return;
		dirty = false;
		lastSave = System.currentTimeMillis();
		UUID id = mc.player.getUUID();
		JsonObject root = new JsonObject();
		root.addProperty("version", 1);
		JsonObject pg = new JsonObject();
		try {
			RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, mc.player.registryAccess());
			for (PageData d : pages.values()) {
				JsonObject o = new JsonObject();
				o.addProperty("title", d.title);
				o.addProperty("rows", d.rows);
				o.addProperty("page", d.page);
				o.addProperty("pages", d.pages);
				o.addProperty("time", d.time);
				JsonObject items = new JsonObject();
				for (int i = 0; i < d.stacks.length; i++) {
					ItemStack s = d.stacks[i];
					if (s.isEmpty()) continue;
					JsonElement enc = ItemStack.OPTIONAL_CODEC.encodeStart(ops, s).result().orElse(null);
					if (enc != null) items.add(String.valueOf(i), enc);
				}
				o.add("items", items);
				pg.add(d.key, o);
			}
		} catch (Exception ex) {
			SkyGlass.LOGGER.warn("Could not encode page cache", ex);
			return;
		}
		root.add("pages", pg);
		final String json = GSON.toJson(root);
		final Path f = file(id);
		IO.execute(() -> {
			try (Writer w = new java.io.OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(f)), StandardCharsets.UTF_8)) {
				w.write(json);
			} catch (IOException ex) {
				SkyGlass.LOGGER.warn("Could not write page cache", ex);
			}
		});
	}

	public void onDisconnect() {
		saveNow();
		pages.clear();
		loadedFor = null;
	}
}
