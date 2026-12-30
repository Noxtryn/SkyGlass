package dev.skyglass.teleport;

import dev.skyglass.config.GlassConfig;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The camera glides to where a teleport put you instead of jumping there. A teleport the server does within two seconds of you using a
 * teleporting item (Aspect of the End / Void, Etherwarp, Wither Impact) is not applied to the camera at once: the camera starts where it was
 * and glides the distance in about an eighth of a second, fast at first and slowing down, so you keep track of where you are.
 * <p>
 * In third person your figure glides along with the camera (24.12.2026): both are held back by the same amount in every frame, so it stays
 * where it is on the screen and dashes through the world. What counts there is where your figure was drawn - the camera hangs four blocks
 * behind it, and measured from there the glide began that much too far back.
 */
public final class SmoothTeleport {
	private SmoothTeleport() {
	}

	private static final long WINDOW_MS = 2000;
	private static long glideNanos;

	private static long usedAt;
	private static Vec3 before;
	private static Vec3 offset = Vec3.ZERO;
	/** What the last frame was drawn with: camera and figure are held back by the very same amount. */
	private static Vec3 shown = Vec3.ZERO;
	/** Third person: your eyes in the last frame, without the glide. {@code null} in first person, where the camera is your eye. */
	private static Vec3 eye;

	public static void init() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			Minecraft mc = Minecraft.getInstance();
			if (level.isClientSide() && player == mc.player) {
				ItemStack held = player.getItemInHand(hand);
				if (TeleportItems.teleports(held)) noteUse();
			}
			return InteractionResult.PASS;
		});
	}

	public static void noteUse() {
		usedAt = System.currentTimeMillis();
	}

	/** Right before the server's position packet is applied: where your eyes are on the screen now. */
	public static void beforeMove() {
		Minecraft mc = Minecraft.getInstance();
		if (!mc.isSameThread()) return; // the packet comes by on the network's thread first, only to be handed over
		before = null;
		GlassConfig cfg = GlassConfig.get();
		if ((!cfg.tpSmooth && !cfg.tpBurst) || mc.player == null || System.currentTimeMillis() - usedAt > WINDOW_MS) return;
		if (mc.getCameraEntity() != mc.player) return; // you look through someone else
		before = eye != null ? eye.add(shown) : mc.gameRenderer.mainCamera().position();
	}

	/** Right after it: how far you would have jumped. */
	public static void afterMove() {
		Minecraft mc = Minecraft.getInstance();
		Vec3 b = before;
		before = null;
		if (b == null || mc.player == null) return;
		Vec3 now = mc.player.getEyePosition(1.0f);
		Vec3 d = b.subtract(now);
		double len = d.length();
		if (len < 0.05 || len > 160) return; // nothing moved; a world change is no glide
		if (GlassConfig.get().tpBurst && len >= 1) { // the pulse, apart from the glide - not for a hop on the spot (Wither Impact at your feet)
			// its middle: in first person it hangs on your eye, in third person it stands on the ground around the figure
			double mid = eye == null ? -0.9 : 0.9 - mc.player.getEyeHeight();
			TeleportFx.warp(b.add(0, mid, 0), now.add(0, mid, 0), System.currentTimeMillis());
		}
		if (!GlassConfig.get().tpSmooth) return; // only the smooth camera from here on
		// "before" is the camera with what it was still behind by, so this carries a running glide on: its speed is kept, and a chain of
		// teleports (fast clicking) or the server setting you back (no mana) is one motion without a start or a stop in it
		step();
		offset = d;
		// every use within the window counts, not only the first: usedAt is left alone
	}

	private static Vec3 velocity = Vec3.ZERO;

	/** Moves the glide on to now: a critically damped spring pulling the camera to the player, exact for any frame time. */
	private static void step() {
		long t = System.nanoTime();
		double dt = Math.min(0.25, (t - glideNanos) / 1e9);
		glideNanos = t;
		if (offset == Vec3.ZERO || dt <= 0) return;
		Glide g = glide(new Glide(offset, velocity), dt, GlassConfig.get().tpSmoothMs);
		offset = g.left();
		velocity = g.speed();
	}

	/** What is left of the way, and how fast it shrinks. */
	record Glide(Vec3 left, Vec3 speed) {
	}

	/** The glide {@code dt} seconds later, {@code ms} being its chosen length: within it, it has all but arrived. */
	static Glide glide(Glide g, double dt, int ms) {
		double w = 5.5 / (Math.max(80, Math.min(500, ms)) / 1000.0);
		double e = Math.exp(-w * dt);
		Vec3 c = g.speed().add(g.left().scale(w));
		Vec3 left = g.left().add(c.scale(dt)).scale(e), speed = g.speed().subtract(c.scale(w * dt)).scale(e);
		return left.lengthSqr() < 1.0e-5 && speed.lengthSqr() < 1.0e-3 ? new Glide(Vec3.ZERO, Vec3.ZERO) : new Glide(left, speed);
	}

	/**
	 * Once per frame, when the camera was put on {@code on}: what it is still behind by (added to its position).
	 * @param behind third person, the camera is not in the entity's eye
	 */
	public static Vec3 frame(Entity on, boolean behind, float partialTick) {
		eye = behind && on != null && on == Minecraft.getInstance().player ? on.getEyePosition(partialTick) : null;
		if (offset != Vec3.ZERO) step();
		shown = offset;
		return shown;
	}

	/** Whether this is your own figure while it glides: it is drawn even where the teleport put it out of the picture. */
	public static boolean carries(Entity e) {
		return shown != Vec3.ZERO && e == Minecraft.getInstance().player;
	}

	/** Your figure as it is drawn in this frame: held back by what the camera is. */
	public static void carry(Entity e, EntityRenderState state) {
		if (!carries(e) || state == null) return;
		state.x += shown.x;
		state.y += shown.y;
		state.z += shown.z;
	}
}
