package dev.skyglass.nav;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.config.GlassConfig;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Named waypoints per island ({@code /skyglass wp add <name>}, {@code list}, {@code del}, {@code go}), kept in config/skyglass/waypoints.json and
 * shown as a slim beam with their name while you are on their island. Coordinates in chat ("x: 12, y: 70, z: -3", the format players share
 * with /sendcoords-like commands) get a [Go] button that starts the navigation there.
 */
public final class Waypoints {
	private Waypoints() {
	}

	public record Wp(String name, String island, int x, int y, int z) {
	}

	private static List<Wp> list = new ArrayList<>();
	private static Path file;
	private static final Pattern COORDS = Pattern.compile("(?i)\\bx:?\\s*(-?\\d{1,5})[,\\s]+y:?\\s*(-?\\d{1,3})[,\\s]+z:?\\s*(-?\\d{1,5})");

	public static void init() {
		file = GlassConfig.dir().resolve("waypoints.json");
		load();
	}

	public static String island() {
		var i = BoardReader.island();
		return i == null || i.display.isEmpty() ? "" : i.display;
	}

	public static List<Wp> here() {
		String is = island();
		List<Wp> out = new ArrayList<>();
		for (Wp w : list) if (w.island().equals(is)) out.add(w);
		return out;
	}

	public static List<Wp> all() {
		return list;
	}

	public static void add(String name, int x, int y, int z) {
		list.removeIf(w -> w.name().equalsIgnoreCase(name) && w.island().equals(island()));
		list.add(new Wp(name, island(), x, y, z));
		save();
	}

	public static boolean remove(String name) {
		boolean r = list.removeIf(w -> w.name().equalsIgnoreCase(name) && w.island().equals(island()));
		if (!r) r = list.removeIf(w -> w.name().equalsIgnoreCase(name));
		if (r) save();
		return r;
	}

	public static Wp find(String name) {
		String low = name.toLowerCase(Locale.ROOT);
		for (Wp w : here()) if (w.name().toLowerCase(Locale.ROOT).equals(low)) return w;
		for (Wp w : here()) if (w.name().toLowerCase(Locale.ROOT).contains(low)) return w;
		for (Wp w : list) if (w.name().toLowerCase(Locale.ROOT).contains(low)) return w;
		return null;
	}

	/** Beams for the waypoints of this island (within 200 blocks). */
	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Vec3 me = mc.player.position();
		int accent = GlassConfig.get().accent;
		for (Wp w : here()) {
			Vec3 p = new Vec3(w.x() + 0.5, w.y(), w.z() + 0.5);
			if (p.distanceTo(me) > 200) continue;
			Gizmos.cuboid(new AABB(p.x - 0.15, p.y, p.z - 0.15, p.x + 0.15, p.y + 3, p.z + 0.15), GizmoStyle.strokeAndFill(0xE0000000 | accent, 1.6f, 0x50000000 | accent)).setAlwaysOnTop();
			Gizmos.billboardText(w.name(), p.add(0, 3.4, 0), TextGizmo.Style.forColorAndCentered(0xFF000000 | accent).withScale(0.55f)).setAlwaysOnTop();
		}
	}

	/** The first coordinates in a text ("x: 12, y: 70, z: -3") as {x, y, z}, or null (1.59.32, for a party member's rare catch). */
	public static int[] coordsIn(String s) {
		Matcher m = COORDS.matcher(s);
		return m.find() ? new int[] {Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))} : null;
	}

	/** A chat line with coordinates in it, plus a [Go] button; null when it has none. */
	public static Component withGoButton(Component line) {
		if (!GlassConfig.get().chatCoords) return null;
		Matcher m = COORDS.matcher(line.getString());
		if (!m.find()) return null;
		String cmd = "/skyglass goto " + m.group(1) + " " + m.group(2) + " " + m.group(3);
		MutableComponent go = Component.literal(" [Go]").withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA).withBold(true)
				.withClickEvent(new ClickEvent.RunCommand(cmd)).withHoverEvent(new HoverEvent.ShowText(Component.literal("Show the way to " + m.group(1) + " " + m.group(2) + " " + m.group(3)))));
		return line.copy().append(go);
	}

	private static void load() {
		if (!Files.exists(file)) return;
		try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			List<Wp> l = new Gson().fromJson(r, new TypeToken<List<Wp>>() { }.getType());
			if (l != null) list = new ArrayList<>(l);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not read waypoints.json: {}", e.toString());
		}
	}

	private static void save() {
		try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			new Gson().toJson(list, w);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not save waypoints.json: {}", e.toString());
		}
	}
}
