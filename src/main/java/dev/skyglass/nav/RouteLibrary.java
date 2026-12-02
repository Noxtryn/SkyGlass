package dev.skyglass.nav;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.SkyGlass;
import dev.skyglass.ai.RouteText.Point;
import dev.skyglass.config.GlassConfig;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class RouteLibrary {
	public record Saved(String id, String name, String island, boolean loop, double radius, int color, List<Point> points) {
		public Saved {
			points = List.copyOf(points);
			radius = Double.isFinite(radius) ? Math.clamp(radius, 0.5, 24) : 3.2;
			name = name == null || name.isBlank() ? "New route" : name.strip();
			island = island == null ? "" : island.strip();
		}
		public Saved withPoints(List<Point> replacement) { return new Saved(id, name, island, loop, radius, color, replacement); }
	}

	private static final Gson JSON = new Gson();
	private static List<Saved> routes = List.of();
	private static Path file;
	private RouteLibrary() { }

	public static void init() {
		file = GlassConfig.dir().resolve("routes.json");
		if (!Files.isRegularFile(file)) return;
		try (var reader = Files.newBufferedReader(file)) {
			List<Saved> loaded = JSON.fromJson(reader, new TypeToken<List<Saved>>() { }.getType());
			if (loaded != null) routes = List.copyOf(loaded);
		} catch (IOException | RuntimeException e) {
			SkyGlass.LOGGER.warn("Could not load route library", e);
			file = null;
		}
	}

	public static List<Saved> all() { return routes; }
	public static Saved create(String name, String island, List<Point> points) {
		return new Saved(UUID.randomUUID().toString(), name, island, true, 3.2, -1, points);
	}
	public static Saved marker(String name, String island, List<Point> points) {
		return new Saved(UUID.randomUUID().toString(), name, island, false, 1.5, -1, points);
	}
	public static Saved lookup(String id) { return routes.stream().filter(r -> r.id().equals(id)).findFirst().orElse(null); }
	public static String export(Saved route) { return JSON.toJson(route); }

	public static void put(Saved route) { putAll(List.of(route)); }
	public static void putAll(List<Saved> incoming) {
		List<Saved> next = new ArrayList<>(routes);
		for (Saved route : incoming) {
			int index = -1;
			for (int i = 0; i < next.size(); i++) if (route.id().equals(next.get(i).id())) { index = i; break; }
			if (index < 0) next.add(route);
			else next.set(index, route);
		}
		write(next);
	}
	public static void remove(String id) {
		write(routes.stream().filter(r -> !r.id().equals(id)).toList());
	}
	private static void write(List<Saved> next) {
		if (file == null) throw new IllegalStateException("Route library is unavailable.");
		try {
			Files.createDirectories(file.getParent());
			Path staged = Files.createTempFile(file.getParent(), "routes-", ".tmp");
			try {
				Files.writeString(staged, JSON.toJson(next));
				try {
					Files.move(staged, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
				} catch (AtomicMoveNotSupportedException e) {
					Files.move(staged, file, StandardCopyOption.REPLACE_EXISTING);
				}
			} finally {
				Files.deleteIfExists(staged);
			}
			routes = List.copyOf(next);
		} catch (IOException e) {
			throw new IllegalStateException("Could not save the route library.", e);
		}
	}
}
