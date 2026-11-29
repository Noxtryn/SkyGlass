package dev.skyglass.fishing;

import dev.skyglass.config.GlassConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /skyglass debug hook} (1.56.26): a recorder for your own bobber, to find out why a cast "stops" or "hangs in the ground". For
 * every cast it writes one file (config/skyglass/hooklog) with one line per client tick: where your client has the bobber, its speed,
 * whether it touches ground or water, where the server pulls it to (the interpolation target - only the server sets that), how far the
 * two are apart, and how long the tick took (a stutter shows as a big number). A summary at the top says where your client thought it
 * landed and where the server put it.
 * <p>
 * It reads only; nothing about the bobber is changed. Off after a restart.
 */
public final class HookLog {
	private HookLog() {
	}

	private static boolean on;
	private static FishingHook hook;
	private static final List<String> LINES = new ArrayList<>();
	private static int tick;
	private static long lastTickNanos;
	private static double maxApart;
	private static Vec3 clientLanded, lastTarget;
	private static int clientLandedTick = -1;
	private static String landedIn = "";
	private static int stutters;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(HookLog::tick);
	}

	/** The command: on or off; the answer line. */
	public static String toggle() {
		on = !on;
		if (!on) finish();
		return on ? "Bobber log on: cast a few times, each cast is written to config/skyglass/hooklog. /skyglass debug hook again to stop."
				: "Bobber log off.";
	}

	private static void tick(Minecraft mc) {
		long now = System.nanoTime();
		double ms = lastTickNanos == 0 ? 0 : (now - lastTickNanos) / 1e6;
		lastTickNanos = now;
		if (!on || mc.player == null || mc.level == null) return;
		FishingHook h = mc.player.fishing;
		if (h != hook) { // a cast ended or began
			finish();
			hook = h;
			if (h != null) start(mc, h);
		}
		if (hook == null) return;
		tick++;
		Vec3 p = hook.position(), v = hook.getDeltaMovement();
		InterpolationHandler ih = hook.getInterpolation();
		boolean lerp = ih != null && ih.hasActiveInterpolation();
		Vec3 target = ih != null ? ih.position() : null;
		double apart = target == null ? 0 : target.distanceTo(p);
		if (lerp && target != null) {
			lastTarget = target;
			maxApart = Math.max(maxApart, apart);
		}
		if (ms > 120) stutters++;
		if (clientLandedTick < 0 && (hook.onGround() || hook.isInWater() || hook.horizontalCollision)) {
			clientLandedTick = tick;
			clientLanded = p;
			landedIn = hook.isInWater() ? "water" : hook.onGround() ? "ground" : "a wall";
		}
		if (!HookFix.lastIgnored.isEmpty()) { // 1.56.27: the companion Hypixel hooked the bobber into, left out by "Smooth bobber"
			LINES.add("      server said: hooked into " + HookFix.lastIgnored + "  -> left out by SkyGlass (Smooth bobber)");
			HookFix.lastIgnored = "";
		}
		net.minecraft.world.entity.Entity in = hook.getHookedIn();
		LINES.add(String.format(Locale.ROOT, "%4d  pos %s  v %s  %s%s%s  %s  tick %5.1f ms%s%s", tick, at(p), at(v), hook.onGround() ? "G" : "-",
				hook.isInWater() ? "W" : "-", hook.horizontalCollision ? "C" : "-",
				lerp ? "server pulls to " + at(target) + String.format(Locale.ROOT, " (%.2f apart)", apart) : "no server pull",
				ms, ms > 120 ? "  << STUTTER" : "", in == null ? "" : "  HOOKED INTO " + HookFix.describe(in)));
		if (LINES.size() > 2400) finish(); // a very long cast: written in parts
	}

	private static void start(Minecraft mc, FishingHook h) {
		LINES.clear();
		tick = 0;
		maxApart = 0;
		clientLanded = lastTarget = null;
		clientLandedTick = -1;
		landedIn = "";
		stutters = 0;
		GlassConfig c = GlassConfig.get();
		LINES.add("cast at " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "   you at " + at(mc.player.getEyePosition())
				+ String.format(Locale.ROOT, "   look yaw %.1f pitch %.1f", mc.player.getYRot(), mc.player.getXRot()));
		LINES.add("bobber spawned at " + at(h.position()) + "  speed " + at(h.getDeltaMovement()) + "  island " + dev.skyglass.board.BoardReader.island()
				+ "  other players within 16 blocks: " + (mc.level.getEntitiesOfClass(net.minecraft.world.entity.player.Player.class, mc.player.getBoundingBox().inflate(16)).size() - 1));
		LINES.add("SkyGlass: smooth bobber " + c.fishingSmoothBobber + ", hide other hooks " + c.fishingHideHooks + ", hide players near bobber "
				+ c.fishingHidePlayersNearBobber + ", hide timer tag " + c.fishingHideTag);
		LINES.add("columns: tick, client position, client speed, G=on ground W=in water C=hit a wall, the server's position for it, tick length");
	}

	private static void finish() {
		if (hook == null || LINES.size() <= 4) {
			hook = null;
			return;
		}
		hook = null;
		HookFix.lastIgnored = ""; // what came after the cast belongs to the next one
		List<String> out = new ArrayList<>();
		out.add("SUMMARY: " + (clientLanded == null ? "your client never saw it land" : "your client: landed in " + landedIn + " at " + at(clientLanded) + " (tick " + clientLandedTick + ")")
				+ "   server last put it at " + (lastTarget == null ? "(no server position came)" : at(lastTarget))
				+ String.format(Locale.ROOT, "   client and server at most %.2f blocks apart   stutters %d", maxApart, stutters));
		out.addAll(LINES);
		LINES.clear();
		try {
			Path dir = GlassConfig.dir().resolve("hooklog");
			Files.createDirectories(dir);
			Path f = dir.resolve("cast-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + ".txt");
			Files.write(f, out);
			try (var files = Files.list(dir)) { // the last 20 casts are kept
				List<Path> all = files.sorted().toList();
				for (int i = 0; i < all.size() - 20; i++) Files.deleteIfExists(all.get(i));
			}
		} catch (Exception e) {
			dev.skyglass.SkyGlass.LOGGER.warn("Bobber log could not be written: {}", e.toString());
		}
	}

	private static String at(Vec3 p) {
		return p == null ? "-" : String.format(Locale.ROOT, "(%.2f, %.2f, %.2f)", p.x, p.y, p.z);
	}
}
