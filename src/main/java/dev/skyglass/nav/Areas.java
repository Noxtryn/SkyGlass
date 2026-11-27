package dev.skyglass.nav;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.config.GlassConfig;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * The areas of an island (the place name on the scoreboard: "Royal Mines", "Lava Springs", ...), learned while you walk through them: each
 * area's point is the middle of where you have been in it. That is what {@code /skyglass area <name>} and the commission guide
 * ({@code /skyglass comm}, while what a commission needs is out of sight) lead to. Kept in config/skyglass/areas.json.
 */
public final class Areas {
	private Areas() {
	}

	/** island -> area -> {sum x, sum y, sum z, count} */
	private static Map<String, Map<String, double[]>> learned = new HashMap<>();
	private static Path file;
	private static int ticks;
	private static boolean dirty;

	public static void init() {
		file = GlassConfig.dir().resolve("areas.json");
		load();
		ClientTickEvents.END_CLIENT_TICK.register(Areas::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || ticks++ % 20 != 0) return;
		BoardState st = BoardReader.state();
		String island = Waypoints.island();
		if (st == null || st.location == null || st.location.isBlank() || island.isEmpty()) return;
		String area = st.location.replaceAll("^[^A-Za-z0-9]+", "").strip();
		if (area.isEmpty() || area.startsWith("Plot")) return;
		double[] a = learned.computeIfAbsent(island, k -> new HashMap<>()).computeIfAbsent(area, k -> new double[4]);
		if (a[3] > 400) return; // enough samples
		a[0] += mc.player.getX();
		a[1] += mc.player.getY();
		a[2] += mc.player.getZ();
		a[3]++;
		dirty = true;
		if (ticks % 600 == 0) save();
	}

	public static Vec3 find(String name) {
		Map<String, double[]> m = learned.get(Waypoints.island());
		if (m == null) return IslandGraph.find(dev.skyglass.board.BoardReader.island(), name); // 1.56.2: the mining islands' known places
		String low = name.toLowerCase(Locale.ROOT);
		for (Map.Entry<String, double[]> e : m.entrySet()) {
			if (e.getKey().toLowerCase(Locale.ROOT).equals(low) || low.contains(e.getKey().toLowerCase(Locale.ROOT)) || e.getKey().toLowerCase(Locale.ROOT).contains(low)) {
				double[] a = e.getValue();
				if (a[3] > 0) return new Vec3(a[0] / a[3], a[1] / a[3], a[2] / a[3]);
			}
		}
		return IslandGraph.find(dev.skyglass.board.BoardReader.island(), name);
	}

	public static String guideTo(String name) {
		String routed = IslandGraph.go(name, 0x7FDBFF); // on a mining island: along its paths (1.56.2)
		if (routed != null) return routed;
		Vec3 v = find(name);
		if (v == null) return "\"" + name + "\" is not known yet on this island - walk through it once and it is.";
		Navigator.go(new Navigator.Target(name, v, 0x7FDBFF, 12, false));
		return "Guiding to " + name + ".";
	}

	public static void save() {
		if (!dirty) return;
		dirty = false;
		try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			new Gson().toJson(learned, w);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not save areas.json: {}", e.toString());
		}
	}

	private static void load() {
		if (!Files.exists(file)) return;
		try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			Map<String, Map<String, double[]>> m = new Gson().fromJson(r, new TypeToken<Map<String, Map<String, double[]>>>() { }.getType());
			if (m != null) learned = new HashMap<>(m);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not read areas.json: {}", e.toString());
		}
	}
}
