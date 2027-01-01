package dev.skyglass.world;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.VisualShader;
import dev.skyglass.pace.Beat;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The light and the air of an island (1.1.2027, phase 2 of the visual plan). Under the ground, where no sky is seen, the far rock melts into a
 * colour of its own, and light falls a little warmer or cooler - so little that every gemstone keeps its colour. Water is one clear blue
 * everywhere. Two colours per frame, no pass of its own; it rests with an Iris shader pack.
 */
public final class Mood {
	/** What the water of every biome leans to. */
	static final int WATER = 0x3FA3D8;
	/** How far light leans to an island's tint: off, Minimal, Full. */
	static final float[] LEAN = {0f, .4f, 1f};
	private static final Vector3f SKY = new Vector3f(), BLOCK = new Vector3f();

	private Mood() {
	}

	static int level() {
		return VisualShader.externalShader() ? 0 : Math.clamp(GlassConfig.get().mood, 0, 2);
	}

	/** The colour far rock melts into; -1 where there is a sky. */
	static int air(Island island) {
		return switch (island) {
			case GOLD_MINE -> 0x5B4F40;
			case DEEP_CAVERNS -> 0x38424D;
			case DWARVEN -> 0x53687A;
			case HOLLOWS -> 0x4B4466;
			case MINESHAFT -> 0x86A3B8;
			case CATACOMBS -> 0x23262F;
			default -> -1;
		};
	}

	/** What light is multiplied with at Full; never more than a tenth away from white. */
	static int light(Island island) {
		return switch (island) {
			case GOLD_MINE, CRIMSON, KUUDRA -> 0xFFF3E6;
			case DWARVEN, MINESHAFT, WINTER -> 0xEDF6FF;
			case HOLLOWS, END, RIFT -> 0xF6EFFF;
			case PARK, GALATEA, TORRHUS, SAFARI -> 0xF3FFF0;
			case GARDEN, FARMING -> 0xFFF9EC;
			case CATACOMBS -> 0xF0F3FF;
			default -> 0xFFFFFF;
		};
	}

	public static boolean underground() {
		return air(BoardReader.island()) >= 0;
	}

	/** The colour of the air under the ground; -1: leave it as it is. */
	public static int air() {
		return level() == 0 ? -1 : air(BoardReader.island());
	}

	public static void light(LightmapRenderState state) {
		int level = level();
		if (level == 0) return;
		int c = light(BoardReader.island());
		if (c == 0xFFFFFF) return;
		state.skyLightColor = tint(state.skyLightColor, c, LEAN[level], SKY);
		state.blockLightTint = tint(state.blockLightTint, c, LEAN[level], BLOCK);
	}

	static Vector3fc tint(Vector3fc from, int c, float lean, Vector3f to) {
		return to.set(from.x() * (1 - lean * (1 - (c >> 16 & 255) / 255f)), from.y() * (1 - lean * (1 - (c >> 8 & 255) / 255f)),
				from.z() * (1 - lean * (1 - (c & 255) / 255f)));
	}

	/** One biome's water: halfway to the clear blue with Minimal, nearly all the way with Full. Asked while the world is built, from any thread. */
	public static int water(int biome) {
		int level = Math.clamp(GlassConfig.get().mood, 0, 2);
		if (level == 0) return biome;
		float t = level == 1 ? .5f : .85f;
		int out = biome & 0xFF000000;
		for (int s = 0; s <= 16; s += 8) out |= Math.round((biome >> s & 255) * (1 - t) + (WATER >> s & 255) * t) << s;
		return out;
	}

	private static int shown = -1;

	/** Water is built into the world: a changed switch draws it anew. */
	public static void init() {
		Beat.end("world.Mood", mc -> {
			int now = Math.clamp(GlassConfig.get().mood, 0, 2);
			if (now == shown) return;
			if (shown != -1 && mc.level != null) {
				mc.level.clearTintCaches();
				mc.levelRenderer.invalidateCompiledGeometry(mc.level, mc.options, mc.gameRenderer.mainCamera(), mc.getBlockColors());
			}
			shown = now;
		});
	}
}
