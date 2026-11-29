package dev.skyglass.world;

import net.minecraft.world.entity.Entity;

/**
 * The one chain that says which outline colour an entity gets (2.0: it stood twice - in mixin/EntityMixin for the colour and in
 * mixin/MinecraftMixin for "does it glow" - and the second list missed Trevor's animal in 1.59.39). The order decides who wins; it is
 * the order of {@code DebugLog.GLOW}.
 */
public final class Glows {
	private Glows() {
	}

	/** Which feature gave the last colour: its place in {@code DebugLog.GLOW} (for the debug recording). */
	public static int which;

	/** The outline colour SkyGlass gives this entity, or -1. */
	public static int color(Entity e) {
		which = 0;
		int c = dev.skyglass.data.RarityGlow.colorOf(e);
		if (c < 0) {
			which = 1;
			c = dev.skyglass.combat.MobEsp.glowColor(e); // your own list first (Littlefoot stays black in a mineshaft)
		}
		if (c < 0) {
			which = 2;
			c = dev.skyglass.mining.MineshaftEsp.glowColor(e);
		}
		if (c < 0) {
			which = 3;
			c = dev.skyglass.combat.Alerts.glowColor(e);
		}
		if (c < 0) {
			which = 4;
			c = dev.skyglass.dungeon.DungeonEsp.glowColor(e);
		}
		if (c < 0) {
			which = 5;
			c = dev.skyglass.foraging.Foraging.glowColor(e);
		}
		if (c < 0) {
			which = 6;
			c = dev.skyglass.foraging.HuntingEsp.glowColor(e);
		}
		if (c < 0) {
			which = 7;
			c = dev.skyglass.nav.GardenPests.glowColor(e);
		}
		if (c < 0) {
			which = 8;
			c = dev.skyglass.mining.MiningFx.glowColor(e);
		}
		if (c < 0) {
			which = 9;
			c = dev.skyglass.mining.CommissionMobs.glowColor(e); // 1.57.1: after the Golden / Diamond Goblins
		}
		if (c < 0) {
			which = 10;
			c = dev.skyglass.events.FrozenTreasure.glowColor(e); // 1.59.34: frozen treasures in the Glacial Cave
		}
		if (c < 0) {
			which = 11;
			c = dev.skyglass.desert.PeltGuide.glowColor(e); // 1.59.39: your animal of Trevor's hunt
		}
		return c;
	}
}
