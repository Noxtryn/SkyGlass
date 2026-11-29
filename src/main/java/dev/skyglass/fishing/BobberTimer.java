package dev.skyglass.fishing;

import dev.skyglass.config.GlassConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The bobber timer (1.57.2): how many seconds your own bobber has been in water or lava, small beside it - green from 20 seconds in
 * lava, when the Slugfish can bite. Only your own bobber (the player's own hook); other players' bobbers get nothing.
 * <p>
 * Read in the client tick, the text made once a second; per frame only one label is placed where the bobber is drawn.
 */
public final class BobberTimer {
	private BobberTimer() {
	}

	/** The Slugfish's wait (a trophy fish of the Crimson Isle's lava). */
	private static final int SLUGFISH_S = 20;
	/** Out of the water or lava this many ticks in a row: counted from zero again (a short flicker at the surface does not reset it). */
	private static final int DRY_TICKS = 10;
	private static final TextGizmo.Style WAIT = TextGizmo.Style.forColorAndCentered(0xFFE4EAF4).withScale(0.45f);
	private static final TextGizmo.Style READY = TextGizmo.Style.forColorAndCentered(0xFF6BE68A).withScale(0.45f);

	private static Entity hook;
	/** When the bobber came into the water or lava (0: it is not in it). */
	private static long since;
	private static int dry, shown = -1;
	private static boolean lava;
	private static String text = "";

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(BobberTimer::tick);
	}

	private static void tick(Minecraft mc) {
		Entity h = mc.player == null || !GlassConfig.get().fishingBobberTimer ? null : mc.player.fishing;
		if (h != hook) { // a new cast (or none): nothing of the last one carries over
			hook = h;
			clear();
		}
		if (h == null) return;
		if (h.isInWater() || h.isInLava()) {
			dry = 0;
			lava = h.isInLava();
			if (since == 0) since = System.currentTimeMillis();
		} else if (since != 0 && ++dry > DRY_TICKS) {
			clear();
		}
		if (since == 0) return;
		int secs = (int) ((System.currentTimeMillis() - since) / 1000);
		if (secs != shown) {
			shown = secs;
			text = secs + "s";
		}
	}

	private static void clear() {
		since = 0;
		dry = 0;
		shown = -1;
		text = "";
		lava = false;
	}

	/** Per frame (with the other world labels): the one label, beside the bobber where it is drawn this frame. */
	public static void emit() {
		Entity h = hook;
		if (h == null || since == 0 || text.isEmpty() || h.isRemoved()) return;
		Minecraft mc = Minecraft.getInstance();
		org.joml.Vector3fc left = mc.gameRenderer.mainCamera().leftVector();
		Vec3 at = h.getPosition(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false)).add(-left.x() * 0.35, 0.3 - left.y() * 0.35, -left.z() * 0.35);
		Gizmos.billboardText(text, at, lava && shown >= SLUGFISH_S ? READY : WAIT).setAlwaysOnTop();
	}
}
