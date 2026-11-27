package dev.skyglass.nav;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import com.mojang.authlib.properties.Property;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Fairy souls: the armor stands wearing the fairy soul head (recognised by its skin texture; the list is in the config as
 * {@code fairySoulTextures}) are boxed through walls - pink while you have not found them, a dim grey once you have. A soul counts as found
 * when Hypixel says "You have already found that Fairy Soul!" or that you found one while you stand at it; that is remembered per island in
 * config/skyglass/fairysouls.json. {@code /skyglass souls} guides you to the nearest one you have not found, and on to the next after each.
 */
public final class FairySouls {
	private FairySouls() {
	}

	private static final int PINK = 0xFF7AD9;
	private static List<Vec3> souls = List.of();
	private static Map<String, Set<Long>> found = new HashMap<>();
	private static Path file;
	private static boolean guiding;
	private static int ticks;

	public static void init() {
		file = GlassConfig.dir().resolve("fairysouls.json");
		load();
		ClientTickEvents.END_CLIENT_TICK.register(FairySouls::tick);
		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			String t = msg.getString();
			if (!overlay && (t.contains("You have already found that Fairy Soul") || t.contains("You found a Fairy Soul") || t.startsWith("SOUL!"))) markNearest();
		});
	}

	static String texture(ItemStack head) {
		ResolvableProfile p = head.get(DataComponents.PROFILE);
		if (p == null) return "";
		for (Property prop : p.partialProfile().properties().get("textures")) {
			try {
				JsonObject o = JsonParser.parseString(new String(Base64.getDecoder().decode(prop.value()))).getAsJsonObject();
				String url = o.getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").getAsString();
				return url.substring(url.lastIndexOf('/') + 1);
			} catch (RuntimeException ignored) {
				// not a skin texture
			}
		}
		return "";
	}

	private static Set<Long> foundHere() {
		return found.computeIfAbsent(Waypoints.island(), k -> new HashSet<>());
	}

	private static boolean isFound(Vec3 v) {
		return foundHere().contains(BlockPos.containing(v).asLong());
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null || !GlassConfig.get().fairySouls) {
			souls = List.of();
			return;
		}
		if (ticks++ % 20 == 0) {
			List<Vec3> out = new ArrayList<>();
			for (Entity e : mc.level.entitiesForRendering()) {
				if (!(e instanceof ArmorStand a)) continue;
				ItemStack head = a.getItemBySlot(EquipmentSlot.HEAD);
				if (head.isEmpty() || !GlassConfig.get().fairySoulTextures.contains(texture(head))) continue;
				out.add(a.position().add(0, a.isSmall() ? 0.7 : 1.4, 0));
			}
			souls = out;
		}
		if (guiding) {
			// stays on until switched off: with no unfound soul loaded there is just no path until one comes into view
			Vec3 next = nearestUnfound(mc.player.position());
			Navigator.Target t = Navigator.target();
			if (next == null) {
				if (t != null && t.name().equals("Fairy Soul")) Navigator.stop();
			} else if (t == null || !t.name().equals("Fairy Soul") || t.pos().distanceTo(next) > 0.5) {
				Navigator.go(new Navigator.Target("Fairy Soul", next, PINK, 1.6, true));
			}
		}
	}

	private static Vec3 nearestUnfound(Vec3 me) {
		Vec3 best = null;
		double bd = Double.MAX_VALUE;
		for (Vec3 s : souls) {
			if (isFound(s)) continue;
			double d = s.distanceToSqr(me);
			if (d < bd) {
				bd = d;
				best = s;
			}
		}
		return best;
	}

	private static void markNearest() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Vec3 me = mc.player.position();
		for (Vec3 s : souls) {
			if (s.distanceTo(me) < 6) {
				if (foundHere().add(BlockPos.containing(s).asLong())) save();
				return;
			}
		}
	}

	/** Whether the souls are shown and guided to (switched with /skyglass souls). */
	public static boolean active() {
		return guiding;
	}

	/** /skyglass souls: show the souls and guide to the nearest unfound one - or, the second time, hide both again. */
	public static String toggle() {
		guiding = !guiding;
		if (!guiding) {
			Navigator.Target t = Navigator.target();
			if (t != null && t.name().equals("Fairy Soul")) Navigator.stop();
			return "Fairy soul guide off.";
		}
		long left = souls.stream().filter(s -> !isFound(s)).count();
		return left == 0 ? "No unfound fairy soul is loaded around you - walk around, the guide picks one up as soon as one is." : "Guiding to the nearest of " + left + " unfound fairy souls nearby.";
	}

	public static void emit() {
		if (!guiding || souls.isEmpty()) return; // the boxes belong to the guide: off together with its path
		for (Vec3 s : souls) {
			boolean f = isFound(s);
			int c = f ? 0x8A94A6 : PINK;
			AABB box = new AABB(s.x - 0.3, s.y - 0.3, s.z - 0.3, s.x + 0.3, s.y + 0.3, s.z + 0.3);
			Gizmos.cuboid(box, GizmoStyle.strokeAndFill((f ? 0x90000000 : 0xF0000000) | dev.skyglass.mining.Colors.border(c), 2.4f, (f ? 0x20000000 : 0x50000000) | c)).setAlwaysOnTop();
		}
	}

	private static void load() {
		if (!Files.exists(file)) return;
		try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			Map<String, Set<Long>> m = new Gson().fromJson(r, new TypeToken<Map<String, Set<Long>>>() { }.getType());
			if (m != null) found = new HashMap<>(m);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not read fairysouls.json: {}", e.toString());
		}
	}

	private static void save() {
		try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			new Gson().toJson(found, w);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not save fairysouls.json: {}", e.toString());
		}
	}
}
