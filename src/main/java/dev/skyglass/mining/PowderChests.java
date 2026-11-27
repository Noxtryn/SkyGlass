package dev.skyglass.mining;

import dev.skyglass.config.GlassConfig;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Crystal Hollows treasure chests (powder chests). When "You uncovered a treasure chest!" comes, the chests next to you are found and boxed
 * through walls with the seconds they have left (they vanish after about a minute). Its lock is the little cloud of critical-hit particles on
 * one face: the newest one is marked with a bright point a pixel above it (where you have to aim), five times in a row opens the chest.
 * Opened chests and the powder in them are counted for the profit tracker.
 */
public final class PowderChests {
	private PowderChests() {
	}

	private static final long LIFETIME_MS = 62_000;
	private static final int GOLD = 0xFFC94A;
	private static final int LOCK = 0x7CFF5A;

	private static final class Chest {
		final BlockPos pos;
		final long spawned;
		Vec3 lock;
		long lockAt;

		Chest(BlockPos pos, long spawned) {
			this.pos = pos;
			this.spawned = spawned;
		}
	}

	private static final Map<BlockPos, Chest> CHESTS = new LinkedHashMap<>();
	private static int scanTicks;
	/** Session counters (shown by the profit tracker). */
	public static int opened;
	public static long gemstone;
	public static long mithril;
	public static long glacite;

	private static final Pattern POWDER = Pattern.compile("(Gemstone|Mithril|Glacite) Powder x?([\\d,]+)", Pattern.CASE_INSENSITIVE);

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) onChat(message.getString());
		});
		ClientTickEvents.END_CLIENT_TICK.register(PowderChests::tick);
	}

	public static void onChat(String text) {
		String t = text.strip();
		if (t.equals("You uncovered a treasure chest!")) scanTicks = 40;
		if (t.contains("CHEST LOCKPICKED")) opened++;
	}

	/** The reward lines of a powder / loot chest (from the chat block): the powder in them is added up. */
	public static void onRewards(List<String> lines) {
		for (String l : lines) {
			Matcher m = POWDER.matcher(l);
			if (!m.find()) continue;
			long n = Long.parseLong(m.group(2).replace(",", ""));
			switch (m.group(1).toLowerCase(java.util.Locale.ROOT)) {
				case "gemstone" -> gemstone += n;
				case "mithril" -> mithril += n;
				default -> glacite += n;
			}
		}
	}

	/** Treasure chests that are still there (for the commission guide's "Chest Looter"). */
	public static java.util.List<BlockPos> chests() {
		return new java.util.ArrayList<>(CHESTS.keySet());
	}

	public static void resetCounters() {
		opened = 0;
		gemstone = 0;
		mithril = 0;
		glacite = 0;
	}

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null || !GlassConfig.get().powderChests) {
			CHESTS.clear();
			return;
		}
		long now = System.currentTimeMillis();
		if (scanTicks > 0) {
			scanTicks--;
			BlockPos c = mc.player.blockPosition();
			for (BlockPos p : BlockPos.betweenClosed(c.offset(-7, -5, -7), c.offset(7, 5, 7))) {
				if (level.getBlockState(p).is(Blocks.CHEST) && !CHESTS.containsKey(p)) {
					BlockPos key = p.immutable();
					CHESTS.put(key, new Chest(key, now));
				}
			}
		}
		for (Iterator<Chest> it = CHESTS.values().iterator(); it.hasNext(); ) {
			Chest ch = it.next();
			if (now - ch.spawned > LIFETIME_MS + 8000 || (level.isLoaded(ch.pos) && !level.getBlockState(ch.pos).is(Blocks.CHEST))) it.remove();
		}
	}

	/** Called for every particle packet: critical-hit particles right at a tracked chest are its lock. */
	public static void onParticle(ClientboundLevelParticlesPacket packet) {
		if (CHESTS.isEmpty() || packet.getParticle().getType() != ParticleTypes.CRIT) return;
		Vec3 p = new Vec3(packet.getX(), packet.getY(), packet.getZ());
		// the chest the particle belongs to is the nearest one - two chests side by side each keep their own lock
		Chest best = null;
		double bd = 1.4 * 1.4;
		for (Chest ch : CHESTS.values()) {
			double d = p.distanceToSqr(Vec3.atCenterOf(ch.pos));
			if (d < bd) {
				bd = d;
				best = ch;
			}
		}
		if (best != null) {
			best.lock = p;
			best.lockAt = System.currentTimeMillis();
		}
	}

	/** Called once per frame while the gizmos are collected. */
	public static void emit() {
		if (CHESTS.isEmpty()) return;
		long now = System.currentTimeMillis();
		net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
		for (Chest ch : CHESTS.values()) {
			if (level != null && level.getBlockState(ch.pos).isAir()) continue; // opened: gone this frame
			long left = Math.max(0, LIFETIME_MS - (now - ch.spawned));
			Gizmos.cuboid(new AABB(ch.pos).inflate(0.02), GizmoStyle.strokeAndFill(0xF0000000 | Colors.border(GOLD), 3.0f, 0x38000000 | GOLD)).setAlwaysOnTop();
			Gizmos.billboardTextOverBlock((left / 1000) + "s", ch.pos, 0, 0xFF000000 | GOLD, 0.9f).setAlwaysOnTop();
			if (ch.lock != null && now - ch.lockAt < 1600) {
				Vec3 l = ch.lock.add(0, 0.07, 0); // aim a pixel above the particles
				Gizmos.cuboid(new AABB(l.x - 0.07, l.y - 0.07, l.z - 0.07, l.x + 0.07, l.y + 0.07, l.z + 0.07), GizmoStyle.strokeAndFill(0xFF000000 | Colors.border(LOCK), 2.0f, 0xE0000000 | LOCK)).setAlwaysOnTop();
			}
		}
	}

	/** For the dev harness: what is tracked right now. */
	public static String debugState() {
		StringBuilder b = new StringBuilder();
		long now = System.currentTimeMillis();
		for (Chest ch : CHESTS.values()) b.append(ch.pos.toShortString()).append(" lock=").append(ch.lock).append(" age=").append(ch.lock == null ? -1 : now - ch.lockAt).append("; ");
		return b.toString();
	}

	/** For the dev harness: pretend a chest appeared here. */
	public static void debugAdd(BlockPos pos) {
		CHESTS.put(pos.immutable(), new Chest(pos.immutable(), System.currentTimeMillis()));
	}
}
