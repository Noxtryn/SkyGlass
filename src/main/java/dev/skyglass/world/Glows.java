package dev.skyglass.world;
import dev.skyglass.combat.Alerts;
import dev.skyglass.combat.MobEsp;
import dev.skyglass.data.RarityGlow;
import dev.skyglass.desert.PeltGuide;
import dev.skyglass.dungeon.DungeonEsp;
import dev.skyglass.events.FrozenTreasure;
import dev.skyglass.events.RiftFinds;
import dev.skyglass.foraging.Foraging;
import dev.skyglass.foraging.HuntingEsp;
import dev.skyglass.mining.CommissionMobs;
import dev.skyglass.mining.MineshaftEsp;
import dev.skyglass.mining.MiningFx;
import dev.skyglass.nav.GardenPests;
import dev.skyglass.social.People;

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
		int c = RarityGlow.colorOf(e);
		if (c < 0) {
			which = 1;
			c = MobEsp.glowColor(e);
		}

		if (c < 0) {
			which = 2;
			c = MineshaftEsp.glowColor(e);
		}

		if (c < 0) {
			which = 3;
			c = Alerts.glowColor(e);
		}

		if (c < 0) {
			which = 4;
			c = DungeonEsp.glowColor(e);
		}

		if (c < 0) {
			which = 5;
			c = Foraging.glowColor(e);
		}

		if (c < 0) {
			which = 6;
			c = HuntingEsp.glowColor(e);
		}

		if (c < 0) {
			which = 7;
			c = GardenPests.glowColor(e);
		}

		if (c < 0) {
			which = 8;
			c = MiningFx.glowColor(e);
		}

		if (c < 0) {
			which = 9;
			c = CommissionMobs.glowColor(e);
		}

		if (c < 0) {
			which = 10;
			c = FrozenTreasure.glowColor(e);
		}

		if (c < 0) {
			which = 11;
			c = PeltGuide.glowColor(e);
		}

		if (c < 0) {
			which = 12;
			c = People.glowColor(e);
		}

		if (c < 0) {
			which = 13;
			c = RiftFinds.glowColor(e);
		}

		return c;
	}
}
