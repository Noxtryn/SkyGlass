package dev.skyglass.gui;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;

/**
 * The arrows card's live count (13.12.2026, asked for: it lagged behind). Hypixel tells the quiver's count only now and then (the item in
 * the last hotbar slot), so every own shot is counted down at once; as soon as Hypixel's own number comes, it takes over again - a wrong
 * guess (Infinite Quiver) lasts only until then. The bait is not guessed (14.12.2026: a cast or a catch does not always use one) - it
 * comes straight from the sack ({@link HudBars#baitTotal}).
 */
public final class AmmoCount {
	private AmmoCount() {
	}

	/** Own shots since the quiver item's number last changed; arrows from one tick are one shot (a bow with several arrows). */
	private static int shot;
	private static long shotTick = -1;
	private static long lastShot;
	private static String arrowKind = "";
	private static long arrowShown = -1;
	/** Goes up whenever a count changes: the cards work their text out again only then. */
	private static int version;

	public static void init() {
		ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			try {
				onSpawn(entity);
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("gui.AmmoCount", e);
			}
		});
	}

	private static void onSpawn(Entity e) {
		if (!(e instanceof AbstractArrow a)) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		Entity owner = a.getOwner();
		boolean mine = owner == mc.player
				|| owner == null && a.distanceToSqr(mc.player.getEyePosition()) < 9 && mc.player.getMainHandItem().getItem() instanceof net.minecraft.world.item.BowItem;
		if (!mine) return;
		long t = mc.level.getGameTime();
		if (t == shotTick) return;
		shotTick = t;
		shot++;
		lastShot = System.currentTimeMillis();
		version++;
	}

	public static int version() {
		return version;
	}

	/** The arrows left: the quiver item's number ({@code shown}) less the own shots since it last changed. */
	static long arrows(String kind, long shown) {
		if (!kind.equals(arrowKind)) {
			arrowKind = kind;
			shot = 0;
		} else if (shown != arrowShown && arrowShown >= 0) {
			// Hypixel's number moved: the shots it took off are counted already; long after the last shot it is simply right
			shot = shown < arrowShown && System.currentTimeMillis() - lastShot < 1500 ? Math.max(0, shot - (int) (arrowShown - shown)) : 0;
		}
		arrowShown = shown;
		return Math.max(0, shown - shot);
	}
}
