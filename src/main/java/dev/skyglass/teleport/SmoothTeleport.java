package dev.skyglass.teleport;

import dev.skyglass.config.GlassConfig;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The camera glides to where a teleport put you instead of jumping there. A teleport the server does within a second of you using a
 * teleporting item (Aspect of the End / Void, Etherwarp) is not applied to the camera at once: the camera starts where it was and glides
 * the distance in about an eighth of a second, fast at first and slowing down, so you keep track of where you are.
 */
public final class SmoothTeleport {
	private SmoothTeleport() {
	}

	private static final long WINDOW_MS = 2000;
	private static long glideNanos;

	private static long usedAt;
	private static Vec3 before;
	private static Vec3 offset = Vec3.ZERO;
	/** Whether the last teleport used was an Etherwarp (for the pulse's colour). */
	private static boolean lastEther;

	public static void init() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			Minecraft mc = Minecraft.getInstance();
			if (level.isClientSide() && player == mc.player) {
				ItemStack held = player.getItemInHand(hand);
				if (TeleportItems.teleports(held)) noteUse(TeleportItems.modeOf(held, player.isShiftKeyDown()).kind() == TeleportItems.Kind.ETHER);
			}
			return InteractionResult.PASS;
		});
	}

	public static void noteUse(boolean ether) {
		usedAt = System.currentTimeMillis();
		lastEther = ether;
	}

	/** Right before the server's position packet is applied: where the camera is now. */
	public static void beforeMove() {
		Minecraft mc = Minecraft.getInstance();
		before = null;
		GlassConfig cfg = GlassConfig.get();
		if ((!cfg.tpSmooth && !cfg.tpBurst) || mc.player == null || System.currentTimeMillis() - usedAt > WINDOW_MS) return;
		before = mc.gameRenderer.mainCamera().position();
	}

	/** Right after it: how far the camera would have jumped. */
	public static void afterMove() {
		Minecraft mc = Minecraft.getInstance();
		Vec3 b = before;
		before = null;
		if (b == null || mc.player == null) return;
		Vec3 now = mc.player.getEyePosition(1.0f);
		Vec3 d = b.subtract(now);
		double len = d.length();
		if (len < 0.05 || len > 160) return; // nothing moved; a world change is no glide
		if (GlassConfig.get().tpBurst) TeleportFx.warp(b, now, lastEther, System.currentTimeMillis()); // the pulse, apart from the glide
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
		int base = Math.max(80, Math.min(500, GlassConfig.get().tpSmoothMs));
		double w = 5.5 / (base / 1000.0); // within the chosen length it has all but arrived
		double e = Math.exp(-w * dt);
		Vec3 c = velocity.add(offset.scale(w));
		Vec3 x = offset.add(c.scale(dt)).scale(e);
		velocity = velocity.subtract(c.scale(w * dt)).scale(e);
		offset = x;
		if (offset.lengthSqr() < 1.0e-5 && velocity.lengthSqr() < 1.0e-3) {
			offset = Vec3.ZERO;
			velocity = Vec3.ZERO;
		}
	}

	/** What the camera is still behind the player by, right now (added to the camera position). */
	public static Vec3 current() {
		if (offset == Vec3.ZERO) return Vec3.ZERO;
		step();
		return offset;
	}
}
