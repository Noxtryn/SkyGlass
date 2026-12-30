package dev.skyglass.dungeon;

import dev.skyglass.Preview;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.util.Saver;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Only in a test build ({@link Preview}): what Livid does in your runs, tick by tick - where he and his shadows stand, the ceiling, the blindness, what flies about.
 * Nobody has measured that, and SkyGlass's rules for him are to be held against it. It goes into {@code config/skyglass/debug/livid-<time>.log} on this computer, the
 * last twelve fights; no player is named in it, and nothing is sent.
 */
final class LividLog {
	private LividLog() {
	}

	private static final int KEEP = 12, LONGEST = 2_000_000;
	private static final Set<Integer> KNOWN = new HashSet<>();
	private static StringBuilder out;
	private static double start;

	static void begin(double at, boolean master) {
		if (!Preview.MAP) return;
		out = new StringBuilder(1 << 16).append(master ? "M5\n" : "F5\n");
		start = at;
		KNOWN.clear();
	}

	static void say(double now, String line) {
		if (out != null && out.length() < LONGEST) out.append(String.format(Locale.ROOT, "%.1f %s%n", now - start, line));
	}

	static void tick(Minecraft mc, double now, Collection<Livid.Body> bodies, int ticks) {
		if (out == null) return;
		for (Livid.Body b : bodies) {
			if (KNOWN.add(b.entity.getId())) say(now, "body " + b.entity.getId() + " " + b.who + " " + at(b.first) + " " + type(b.entity));
			else if (ticks % 4 == 0) say(now, "at " + b.entity.getId() + " " + b.who + " " + at(b.at) + String.format(Locale.ROOT, " %.0f", b.health));
		}
		if (ticks % 4 == 0) say(now, "me " + at(mc.player.position()));
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof Player || e instanceof ItemEntity || e.distanceToSqr(mc.player) > 48 * 48 || !KNOWN.add(e.getId())) continue;
			say(now, "new " + e.getId() + " " + type(e) + " " + at(e.position()) + " moves " + at(e.getDeltaMovement()));
		}
	}

	static void end() {
		if (out == null) return;
		Path dir = GlassConfig.dir().resolve("debug");
		String text = out.toString();
		out = null;
		try {
			Files.createDirectories(dir);
			try (Stream<Path> s = Files.list(dir)) {
				List<Path> old = s.filter(p -> p.getFileName().toString().startsWith("livid-")).sorted().toList();
				for (int i = 0; i <= old.size() - KEEP; i++) Files.deleteIfExists(old.get(i));
			}
			Saver.write(dir.resolve("livid-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".log"), text);
		} catch (IOException e) {
			SkyGlass.LOGGER.warn("The fight could not be written down: {}", e.toString());
		}
	}

	private static String type(Entity e) {
		return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
	}

	private static String at(Vec3 p) {
		return String.format(Locale.ROOT, "%.2f %.2f %.2f", p.x, p.y, p.z);
	}
}
