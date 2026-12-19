package dev.skyglass.nav;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.Vec3;

/**
 * The Rift's Enigma Souls (3.2, phase A of docs/PHASES-3X.md): all 52 with their names, from the SkyHanni-REPO's list (MIT,
 * data/enigma_souls.json). {@code /skyglass enigma} in the Rift shows the ones you have not found - a violet ring with its name - and
 * guides you to the nearest; found ones are dim. A soul counts as found when Hypixel says you unlocked one or that you already found
 * it while you stand at it; kept in config/skyglass/enigmasouls.json. Like the fairy souls: off until asked for, nothing drawn outside
 * the Rift.
 */
public final class EnigmaSouls {
	private EnigmaSouls() {
	}

	private record Soul(String name, String area, Vec3 pos) {
	}

	private static final int PURPLE = 0xC77DFF;
	private static final String TARGET = "Enigma Soul";
	private static List<Soul> all;
	private static Set<Long> found = new HashSet<>();
	private static Path file;
	private static boolean guiding;
	private static Soul selected;

	public static List<String> byArea() {
		java.util.Map<String, int[]> areas = new java.util.LinkedHashMap<>();
		for (Soul s : souls()) {
			int[] totals = areas.computeIfAbsent(s.area(), key -> new int[2]);
			totals[1]++;
			if (isFound(s)) totals[0]++;
		}
		List<String> lines = new ArrayList<>();
		lines.add("Enigma Souls · locally recorded");
		areas.forEach((area, n) -> lines.add(area + " · " + n[0] + "/" + n[1]));
		lines.add("/sg enigma find <name> · /sg enigma to stop");
		return lines;
	}

	public static String find(String query) {
		if (!inRift()) return "Enter the Rift to start an Enigma route.";
		String q = query.strip().toLowerCase(java.util.Locale.ROOT);
		if (q.isEmpty()) return "Use /sg enigma find <name>.";
		List<Soul> hits = souls().stream().filter(s -> s.name().toLowerCase(java.util.Locale.ROOT).contains(q)).toList();
		if (hits.isEmpty()) return "No matching Enigma Soul.";
		var exact = hits.stream().filter(s -> s.name().equalsIgnoreCase(q)).toList();
		if (exact.size() == 1) hits = exact;
		if (hits.size() > 1) return "Be more specific: " + String.join(", ", hits.stream().limit(5).map(Soul::name).toList());
		selected = hits.getFirst();
		guiding = true;
		ticks = 0;
		return selected.name() + " · " + selected.area() + (isFound(selected) ? " (already recorded)" : "");
	}
	private static int ticks;

	public static void init() {
		file = GlassConfig.dir().resolve("enigmasouls.json");
		load();
		ClientTickEvents.END_CLIENT_TICK.register(EnigmaSouls::tick);
		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			if (overlay) return;
			String t = msg.getString();
			if (t.contains("Enigma Soul") && (t.contains("SOUL!") || t.contains("already found"))) markNearest();
		});
	}

	private static boolean inRift() {
		try {
			return BoardReader.island() == Island.RIFT;
		} catch (RuntimeException e) {
			return false;
		}
	}

	private static List<Soul> souls() {
		if (all == null) {
			List<Soul> out = new ArrayList<>();
			try (var in = EnigmaSouls.class.getResourceAsStream("/assets/skyglass/data/enigma_souls.json")) {
				if (in != null) {
					JsonObject areas = JsonParser.parseReader(new java.io.InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("areas");
					for (var e : areas.entrySet()) {
						for (JsonElement s : e.getValue().getAsJsonArray()) {
							JsonObject o = s.getAsJsonObject();
							String[] p = o.get("position").getAsString().split(":");
							if (p.length != 3) continue;
							out.add(new Soul(o.get("name").getAsString(), e.getKey(),
									new Vec3(Double.parseDouble(p[0]) + 0.5, Double.parseDouble(p[1]) + 0.5, Double.parseDouble(p[2]) + 0.5)));
						}
					}
				}
			} catch (Exception e) {
				SkyGlass.LOGGER.warn("Enigma soul list could not be read: {}", e.toString());
			}
			all = out;
		}
		return all;
	}

	private static boolean isFound(Soul s) {
		return found.contains(BlockPos.containing(s.pos()).asLong());
	}

	public static String summary(Vec3 me) {
		if (souls().isEmpty()) return "";
		long count = souls().stream().filter(EnigmaSouls::isFound).count();
		Soul next = selected != null ? selected : nearestUnfound(me);
		return count + "/" + souls().size() + (next == null ? "" : " · " + next.name() + " " + Math.round(next.pos().distanceTo(me)) + "m");
	}

	private static Soul nearestUnfound(Vec3 me) {
		Soul best = null;
		double bd = Double.MAX_VALUE;
		for (Soul s : souls()) {
			if (isFound(s)) continue;
			double d = s.pos().distanceToSqr(me);
			if (d < bd) {
				bd = d;
				best = s;
			}
		}
		return best;
	}

	private static void tick(Minecraft mc) {
		if (!guiding || mc.player == null || ticks++ % 20 != 0) return;
		Navigator.Target t = Navigator.target();
		boolean mine = t != null && t.name().startsWith(TARGET);
		if (!inRift()) {
			if (mine) Navigator.stop();
			return;
		}
		Soul next = selected != null ? selected : nearestUnfound(mc.player.position());
		if (next == null) {
			if (mine) Navigator.stop();
		} else if (!mine || t.pos().distanceTo(next.pos()) > 0.5) {
			var destination = new Navigator.Target(TARGET + ": " + next.name(), next.pos(), PURPLE, 2.0, true);
			Navigator.go(destination);
			Navigator.plain(destination);
		}
	}

	/** The message came while you stand at a soul: the nearest one within 8 blocks is found. */
	private static void markNearest() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !inRift()) return;
		Vec3 me = mc.player.position();
		Soul best = null;
		double bd = 8 * 8;
		for (Soul s : souls()) {
			double d = s.pos().distanceToSqr(me);
			if (d < bd) {
				bd = d;
				best = s;
			}
		}
		if (best != null && best.equals(selected)) selected = null;
		if (best != null && found.add(BlockPos.containing(best.pos()).asLong())) save();
	}

	/** /skyglass enigma: show the souls and guide to the nearest unfound one - or, the second time, hide both again. */
	public static String toggle() {
		if (!guiding && !inRift()) return "Enigma souls are in the Rift - use this there.";
		selected = null;
		guiding = !guiding;
		if (!guiding) {
			Navigator.Target t = Navigator.target();
			if (t != null && t.name().startsWith(TARGET)) Navigator.stop();
			return "Enigma soul guide off.";
		}
		long left = souls().stream().filter(s -> !isFound(s)).count();
		ticks = 0;
		return left == 0 ? "You found all " + souls().size() + " Enigma Souls SkyGlass knows."
				: "Guiding to the nearest of " + left + " Enigma Souls you have not found (of " + souls().size() + "). Found ones are counted when you stand at them.";
	}

	/** /skyglass enigma reset: forget what was found (another profile). */
	public static String reset() {
		found.clear();
		save();
		return "Enigma souls: all marked as not found.";
	}

	public static void emit() {
		if (!guiding || !inRift()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Vec3 me = mc.player.position();
		for (Soul s : souls()) {
			Vec3 p = s.pos();
			double d = p.distanceToSqr(me);
			if (d > 128 * 128) continue; // far ones: the path shows the way
			boolean f = isFound(s);
			if (f && d > 32 * 32) continue;
			int c = f ? 0x8A94A6 : PURPLE;
			var goal = Navigator.target();
			boolean focus = goal != null && goal.name().startsWith(TARGET) && goal.pos().distanceToSqr(p) < .25;
			dev.skyglass.rift.RiftLight.halo(p, focus ? .52 : .29, focus ? 0x69F9D0 : c, focus);
			if (!f && d < 48 * 48) {
				var text = Gizmos.billboardText(s.name(), p.add(0, 0.9, 0), TextGizmo.Style.forColorAndCentered(0xFF000000 | c).withScale(0.5f));
				if (dev.skyglass.world.Soft.on() && !dev.skyglass.world.Soft.sightOnly()) text.setAlwaysOnTop();
			}
		}
	}

	private static void load() {
		if (!Files.exists(file)) return;
		try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			Set<Long> s = new Gson().fromJson(r, new TypeToken<Set<Long>>() { }.getType());
			if (s != null) found = new HashSet<>(s);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not read enigmasouls.json: {}", e.toString());
		}
	}

	private static void save() {
		try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			new Gson().toJson(found, w);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not save enigmasouls.json: {}", e.toString());
		}
	}
}
