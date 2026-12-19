package dev.skyglass.rift;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Select the nearest segment, with a bias for the current one at bends and stacked platforms. */
public record MirrorRoute(String name, int size, List<Vec3> points) {
	public record Step(MirrorRoute route, int next, double distance) {
		public String label() { return route.name + " " + (next + 1) + "/" + route.points.size(); }
	}
	static final List<MirrorRoute> ROUTES = List.of(load("Lava maze", "LavaMazeParkour"),
			load("Upside down", "UpsideDownParkour"), load("Tubulator", "Tubulator"));

	private static MirrorRoute load(String name, String file) {
		int size = file.equals("UpsideDownParkour") ? 2 : 1;
		List<Vec3> points = new ArrayList<>();
		try (var input = MirrorRoute.class.getResourceAsStream("/assets/skyglass/data/mirrorverse/" + file + ".txt")) {
			if (input == null) return new MirrorRoute(name, size, List.of());
			try (var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
				for (String line; (line = reader.readLine()) != null;) {
					String[] xyz = line.split(" ");
					if (xyz.length != 3) throw new IOException("Malformed route");
					// Upside-down coordinates describe the centre of 2x2 landings, the others the block below.
					double shift = size == 2 ? 0 : .5;
					points.add(new Vec3(Integer.parseInt(xyz[0]) + shift, Integer.parseInt(xyz[1]) + .05 + 2 * shift,
							Integer.parseInt(xyz[2]) + shift));
				}
			}
		} catch (IOException | NumberFormatException badData) {
			return new MirrorRoute(name, size, List.of());
		}
		return new MirrorRoute(name, size, List.copyOf(points));
	}

	public static Step locate(Vec3 pos, Step previous) {
		Step best = null;
		double score = 36;
		for (MirrorRoute route : ROUTES) {
			List<Vec3> path = route.points;
			for (int i = 1; i < path.size(); i++) {
				Vec3 from = path.get(i - 1), to = path.get(i);
				if (Math.abs(from.x - pos.x) > 16 || Math.abs(from.y - pos.y) > 16) continue;
				Vec3 delta = to.subtract(from);
				double f = Math.clamp(pos.subtract(from).dot(delta) / delta.lengthSqr(), 0, 1);
				double d = pos.distanceToSqr(from.add(delta.scale(f)));
				if (previous != null && previous.route == route && previous.next == i) d -= .15;
				if (d >= score) continue;
				score = d;
				int target = i;
				if (pos.distanceToSqr(to) < .75 && i + 1 < path.size()) target++;
				else if (i == 1 && f == 0 && pos.distanceToSqr(from) > 1) target = 0;
				best = new Step(route, target, pos.distanceTo(path.get(target)));
			}
		}
		return best;
	}
}
