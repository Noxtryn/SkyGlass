package dev.skyglass.map;

import dev.skyglass.board.Island;
import java.util.List;
import net.minecraft.client.Minecraft;

/** Legit edition: nobody is on the maps. */
final class MapMobs {
	static final String STUB = "skyglass-store-stub";
	static final int RGB = 0;
	private static final float[] NOBODY = {};

	private MapMobs() {
	}

	static void look(Minecraft mc, Island is) {
	}

	static void forget() {
	}

	static List<MapData.Mark> marks() {
		return List.of();
	}

	static float[] spots(float partial) {
		return NOBODY;
	}
}
