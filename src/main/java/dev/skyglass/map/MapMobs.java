package dev.skyglass.map;

import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.mining.MineshaftEsp;
import dev.skyglass.world.EspLive;
import dev.skyglass.world.Soft;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Who is on the maps of a Glacite Mineshaft (26.12.2026, asked for): every mob, in the pink it glows in, the corpses that are not looted yet in the colour of
 * their kind, and the way out. It sees with the eyes of the ESP there ({@link MineshaftEsp}): as far, in streamer mode only what is in sight, and what dies is
 * gone in the same frame. Part of the soft cheats - the legit edition has an empty one (src/legit) - and, like the maps, in test builds only.
 */
final class MapMobs {
	private MapMobs() {
	}

	/** As they glow. */
	static final int RGB = 0xFF5CC8;
	private static final float[] NOBODY = {};

	private static final List<Entity> MOBS = new ArrayList<>();
	private static List<MapData.Mark> marks = List.of();
	private static long looked;

	/** Both maps ask four times a second: who is around you now. */
	static void look(Minecraft mc, Island is) {
		long now = System.currentTimeMillis();
		if (now - looked < 200 && now >= looked) return;
		forget();
		looked = now;
		if (is != Island.MINESHAFT || !Soft.on() || !GlassConfig.get().miniMapMobs || mc.level == null || mc.player == null) return;
		double far = MineshaftEsp.range();
		for (Entity e : mc.level.entitiesForRendering()) if (MineshaftEsp.isMob(e, mc) && e.distanceToSqr(mc.player) <= far * far) MOBS.add(e);
		List<MapData.Mark> found = new ArrayList<>();
		MineshaftEsp.found((what, name, rgb) -> {
			if (seen(what)) found.add(new MapData.Mark(name.equals("Entrance") ? MapData.WARP : MapData.PLACE, name, what.getX(), what.getY(), what.getZ(), rgb));
		});
		marks = found;
	}

	/** Nobody looks at a map any more, or you are elsewhere. */
	static void forget() {
		MOBS.clear();
		marks = List.of();
		looked = 0;
	}

	private static boolean seen(Entity e) {
		return !Soft.sightOnly() || Soft.sees(e);
	}

	/** The corpses and the way out. */
	static List<MapData.Mark> marks() {
		return marks;
	}

	/** Where each mob is in this frame: x, y, z of one after the other. */
	static float[] spots(float partial) {
		if (MOBS.isEmpty()) return NOBODY;
		float[] out = new float[MOBS.size() * 3];
		int n = 0;
		for (Entity e : MOBS) {
			if (EspLive.gone(e) || !seen(e)) continue;
			Vec3 at = e.getPosition(partial);
			out[n++] = (float) at.x;
			out[n++] = (float) at.y;
			out[n++] = (float) at.z;
		}
		return n == out.length ? out : Arrays.copyOf(out, n);
	}
}
