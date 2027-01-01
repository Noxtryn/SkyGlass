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
	/**
	 * A saved route. Since 5.1 it knows where it came from: {@code source} is the id of the route in the Waypointer catalog ("" for
	 * your own), {@code author} who made it there, {@code version} the catalog's version it was downloaded at (0: none).
	 * {@code mode}: whether its waypoints have an order - "fixed", "any" (a set of places), or "" to find out.
	 */
	public record Saved(String id, String name, String island, boolean loop, double radius, int color, List<Point> points,
			String source, String author, int version, String mode) {
		public Saved {
			mode = "any".equals(mode) || "fixed".equals(mode) ? mode : ""; // "" - found out when it is followed (RouteBrain.order)
			source = source == null ? "" : source;
			author = author == null ? "" : author;
			points = List.copyOf(points);
			radius = Double.isFinite(radius) ? Math.clamp(radius, 0.5, 24) : 3.2;
			name = name == null || name.isBlank() ? "New route" : name.strip();
			island = island == null ? "" : island.strip();
		}
		/** A route of your own (no catalog behind it). */
		public Saved(String id, String name, String island, boolean loop, double radius, int color, List<Point> points) {
			this(id, name, island, loop, radius, color, points, "", "", 0, "");
		}
		public Saved withPoints(List<Point> replacement) { return new Saved(id, name, island, loop, radius, color, replacement, source, author, version, mode); }
		public Saved withOrigin(String from, String by, int at) { return new Saved(id, name, island, loop, radius, color, points, from, by, at, mode); }
		public Saved withMode(String order) { return new Saved(id, name, island, loop, radius, color, points, source, author, version, order); }
		/** The length of the way through all points, in blocks (a loop: back to the first one too). */
		public long length() {
			double sum = 0;
			for (int i = 1; i < points.size(); i++) sum += dist(points.get(i - 1), points.get(i));
			if (loop && points.size() > 2) sum += dist(points.getLast(), points.getFirst());
			return Math.round(sum);
		}
		private static double dist(Point a, Point b) {
			double x = a.x() - b.x(), y = a.y() - b.y(), z = a.z() - b.z();
			return Math.sqrt(x * x + y * y + z * z);
		}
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
	/**
	 * Puts routes from the catalog into the library; what was installed from the same catalog route before is replaced (an update,
	 * or the same route installed twice), your own routes stay.
	 */
	public static void install(String source, List<Saved> incoming) {
		List<Saved> next = new ArrayList<>(routes);
		if (source != null && !source.isBlank()) next.removeIf(r -> source.equals(r.source()));
		next.addAll(incoming);
		write(next);
	}
	/** Takes out everything that was installed from this catalog route. */
	public static void uninstall(String source) {
		write(routes.stream().filter(r -> source.isBlank() || !r.source().equals(source)).toList());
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
