package dev.skyglass.seal;

import dev.skyglass.Preview;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.util.Saver;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.world.phys.Vec3;

/**
 * Only in a test build ({@link Preview}): where the beach ball and you were in every tick of your last games, and which keys SkyGlass held for you. Nobody has measured how
 * the ball flies; SkyGlass's sums are held against this. It goes into {@code config/skyglass/debug/beach-<time>.log} on this computer, the last twelve games; no player is
 * named in it, places are counted from where the game began, and nothing is sent.
 */
final class BallLog {
	private BallLog() {
	}

	private static final int KEEP = 12, LONGEST = 1_500_000;
	private static StringBuilder out;
	private static int start;
	private static Vec3 zero;

	static void begin(int tick, String what) {
		if (!Preview.MAP) return;
		end();
		out = new StringBuilder(1 << 16).append(what).append('\n');
		start = tick;
		zero = null;
	}

	static boolean on() {
		return out != null;
	}

	static void say(int tick, String line) {
		if (out != null && out.length() < LONGEST) out.append(tick - start).append(' ').append(line).append('\n');
	}

	static void step(int tick, Vec3 ball, Vec3 me, float yaw) {
		if (out == null) return;
		if (zero == null) zero = me;
		say(tick, "ball " + at(ball.subtract(zero)) + " me " + at(me.subtract(zero)) + String.format(Locale.ROOT, " yaw %.0f", Math.floorMod(Math.round(yaw), 360) * 1f));
	}

	static void end() {
		if (out == null) return;
		String text = out.toString();
		out = null;
		Path dir = GlassConfig.dir().resolve("debug");
		try {
			Files.createDirectories(dir);
			try (Stream<Path> s = Files.list(dir)) {
				List<Path> old = s.filter(p -> p.getFileName().toString().startsWith("beach-")).sorted().toList();
				for (int i = 0; i <= old.size() - KEEP; i++) Files.deleteIfExists(old.get(i));
			}
			Saver.write(dir.resolve("beach-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".log"), text);
		} catch (IOException e) {
			SkyGlass.LOGGER.warn("The beach ball game could not be written down: {}", e.toString());
		}
	}

	static String at(Vec3 p) {
		return String.format(Locale.ROOT, "%.3f %.3f %.3f", p.x, p.y, p.z);
	}
}
