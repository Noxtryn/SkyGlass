package dev.skyglass.mining;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.hud.HudLayout;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Crystal Hollows treasure chests (powder chests). "You uncovered a treasure chest!" means one new chest next to you: the nearest chest that
 * is not known yet is taken (other players' chests can be seen too, but only your own opens). A chest lasts a minute; it glows through walls
 * (the game's own outline, no box) with the seconds it has left over it, and its lock - the little cloud of critical-hit particles on one
 * face - gets a bright point a pixel above it, where you have to aim; five times in a row opens the chest.
 * <p>
 * 1.59.35, the chest round: a line in the accent colour to the chest with the least time left, chest after chest; how many chests wait,
 * small over the crosshair; when a chest is down to 25 seconds a title with a soft chime - then 30 seconds quiet, the time it takes to open
 * them all and start over. The glow is the opposite of the accent colour unless another one is chosen.
 * <p>
 * Opened chests and the powder in them are counted for the profit tracker; what they gave is on the powder card ({@link PowderLoot}).
 */
public final class PowderChests {
	private PowderChests() {
	}

	private static final long LIFETIME_MS = 62_000;
	/** The title comes when the first chest has this little time left; after it, this long nothing (the round is on). */
	private static final long WARN_LEFT_MS = 25_000, QUIET_MS = 30_000;
	private static final int LOCK = 0x7CFF5A;

	private static final class Chest {
		final BlockPos pos;
		final long spawned;
		Vec3 lock;
		long lockAt;
		/** Its 25 seconds came (with a title, or in the quiet time after one). */
		boolean warned;

		Chest(BlockPos pos, long spawned) {
			this.pos = pos;
			this.spawned = spawned;
		}
	}

	private static final Map<BlockPos, Chest> CHESTS = new LinkedHashMap<>();
	/** Chest blocks that just appeared (position → when): a new chest of yours is one of these, not a chest that stood there before. */
	private static final Map<BlockPos, Long> APPEARED = new HashMap<>();
	private static int scanTicks;
	/** "You uncovered a treasure chest!" lines whose chest was not found yet (each is one chest). */
	private static int uncovered;
	private static long quietUntil;
	private static Object lastLevel;
	/** What the glow shows right now (only sent again when it changes). */
	private static Map<BlockPos, Integer> glowing = Map.of();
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
		String t = dev.skyglass.util.Rx.noCodes(text).strip();
		if (t.equals("You uncovered a treasure chest!")) {
			uncovered = Math.min(uncovered + 1, 4);
			scanTicks = 40;
		}
		if (t.contains("CHEST LOCKPICKED")) opened++;
	}

	/** Every block change (from the mixin): chests that appear are noted for a few seconds. */
	public static void changed(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
		if (!state.is(Blocks.CHEST) || !GlassConfig.get().powderChests || !dev.skyglass.world.Soft.on()) return;
		if (APPEARED.size() > 64) APPEARED.clear();
		APPEARED.put(pos.immutable(), System.currentTimeMillis());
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

	/** The glow: the opposite of the accent colour (its hue turned half way round), or the colour chosen for it. */
	public static int color() {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.powderChestAutoColor) return cfg.powderChestColor & 0xFFFFFF;
		int a = dev.skyglass.ui.Ui.accent();
		int r = a >> 16 & 0xFF, g = a >> 8 & 0xFF, b = a & 0xFF;
		int sum = Math.max(r, Math.max(g, b)) + Math.min(r, Math.min(g, b)); // max + min - c: the same lightness, the other side of the wheel
		int c = (sum - r) << 16 | (sum - g) << 8 | (sum - b);
		return c == a ? 0xFF9D62 : c; // a grey accent has no opposite: the chests' warm orange
	}

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		GlassConfig cfg = GlassConfig.get();
		if (level == null || mc.player == null || !cfg.powderChests || !dev.skyglass.world.Soft.on() || level != lastLevel) { // 2.0: with the soft cheats locked no chest is followed
			lastLevel = level;
			CHESTS.clear();
			uncovered = 0;
			scanTicks = 0;
			glow(Map.of());
			return;
		}
		long now = System.currentTimeMillis();
		if (!APPEARED.isEmpty()) APPEARED.values().removeIf(at -> now - at > 5000);
		if (scanTicks > 0) {
			scanTicks--;
			if (uncovered > 0) find(mc, level, now);
			if (scanTicks == 0) uncovered = 0;
		}
		for (Iterator<Chest> it = CHESTS.values().iterator(); it.hasNext(); ) {
			Chest ch = it.next();
			if (now - ch.spawned > LIFETIME_MS + 8000 || (level.isLoaded(ch.pos) && !level.getBlockState(ch.pos).is(Blocks.CHEST))) it.remove();
		}
		if (cfg.powderChestAlert) warn(mc, now);
		Map<BlockPos, Integer> want = new HashMap<>();
		if (!CHESTS.isEmpty()) {
			int c = color();
			for (BlockPos p : CHESTS.keySet()) want.put(p, c);
		}
		glow(want);
	}

	/**
	 * One chest for each "uncovered" line: the nearest chest around you that just appeared, else (its block came some other way) the
	 * nearest one that is not known yet. Another player's chest that stood there before is not taken for yours.
	 */
	private static void find(Minecraft mc, ClientLevel level, long now) {
		BlockPos c = mc.player.blockPosition();
		Vec3 eye = mc.player.getEyePosition();
		while (uncovered > 0) {
			BlockPos best = null;
			boolean bestFresh = false;
			double bd = Double.MAX_VALUE;
			for (BlockPos p : BlockPos.betweenClosed(c.offset(-7, -5, -7), c.offset(7, 5, 7))) {
				if (CHESTS.containsKey(p) || !level.getBlockState(p).is(Blocks.CHEST)) continue;
				boolean fresh = APPEARED.getOrDefault(p, 0L) > now - 4000;
				double d = eye.distanceToSqr(Vec3.atCenterOf(p));
				if (fresh && !bestFresh || fresh == bestFresh && d < bd) {
					bd = d;
					best = p.immutable();
					bestFresh = fresh;
				}
			}
			if (best == null) return; // not there yet: the next tick looks again
			CHESTS.put(best, new Chest(best, now));
			uncovered--;
		}
	}

	/** At 25 seconds left: a title with a soft chime - unless one came in the last 30 seconds (then you are already on your round). */
	private static void warn(Minecraft mc, long now) {
		for (Chest ch : CHESTS.values()) {
			if (ch.warned || LIFETIME_MS - (now - ch.spawned) > WARN_LEFT_MS) continue;
			ch.warned = true;
			if (now < quietUntil) continue;
			quietUntil = now + QUIET_MS;
			int n = CHESTS.size();
			dev.skyglass.gui.LuckShow.alert("OPEN CHESTS", "25 s left · " + n + (n == 1 ? " chest" : " chests"), color());
			if (mc.player != null) { // a soft major chord, not one of the game's warning sounds
				mc.player.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.7f, 1.0f);
				mc.player.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.55f, 1.26f);
				mc.player.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.45f, 1.5f);
			}
		}
	}

	private static void glow(Map<BlockPos, Integer> want) {
		if (want.equals(glowing)) return;
		glowing = want;
		BlockGlow.show("chests", want);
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

	/** Called once per frame while the gizmos are collected: the seconds, the lock and the line. */
	public static void emit() {
		if (CHESTS.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) return;
		long now = System.currentTimeMillis();
		int color = color();
		Chest first = null;
		for (Chest ch : CHESTS.values()) {
			if (level.getBlockState(ch.pos).isAir()) continue; // opened: gone this frame
			if (first == null || ch.spawned < first.spawned) first = ch;
			long left = Math.max(0, LIFETIME_MS - (now - ch.spawned));
			Gizmos.billboardTextOverBlock((left / 1000) + "s", ch.pos, 0, 0xFF000000 | color, 0.9f).setAlwaysOnTop();
			if (ch.lock != null && now - ch.lockAt < 1600) {
				Vec3 l = ch.lock.add(0, 0.07, 0); // aim a pixel above the particles
				Gizmos.cuboid(new AABB(l.x - 0.07, l.y - 0.07, l.z - 0.07, l.x + 0.07, l.y + 0.07, l.z + 0.07), GizmoStyle.strokeAndFill(0xFF000000 | Colors.border(LOCK), 2.0f, 0xE0000000 | LOCK)).setAlwaysOnTop();
			}
		}
		if (first != null && GlassConfig.get().powderChestLine) line(mc, first);
	}

	/**
	 * The line to the chest with the least time left, from just under the crosshair. Not while you stand at that chest or aim at it: there
	 * it would only cover the lock.
	 */
	private static void line(Minecraft mc, Chest to) {
		Vec3 target = Vec3.atCenterOf(to.pos);
		Vec3 eye = mc.gameRenderer.mainCamera().position();
		if (eye.distanceToSqr(target) < 2.5 * 2.5) return;
		if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(to.pos)) return;
		Vec3 from = eye.add(mc.player.getViewVector(1f).scale(0.6)).add(0, -0.08, 0);
		Gizmos.line(from, target, 0xFF000000 | dev.skyglass.ui.Ui.accent(), 4f).setAlwaysOnTop();
	}

	/** How many chests wait (their block is still there). */
	private static int waiting(ClientLevel level) {
		int n = 0;
		for (Chest ch : CHESTS.values()) if (!level.getBlockState(ch.pos).isAir()) n++;
		return n;
	}

	/** How many chests wait: only the number, small over the crosshair, without a background (1.59.35). */
	public static void renderCount(GuiGraphicsExtractor g) {
		if (CHESTS.isEmpty()) return;
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (!cfg.powderChests || !cfg.powderChestCount || !dev.skyglass.world.Soft.on() || mc.level == null || mc.gui.screen() != null) return;
		int n = waiting(mc.level);
		if (n <= 0) return;
		String s = String.valueOf(n);
		Font font = mc.font;
		int w = Math.max(9, font.width(s)), h = 9;
		int x = (g.guiWidth() - w) / 2, y = g.guiHeight() / 2 - 18;
		HudLayout.begin(g, "chestcount", x, y, w, h);
		try {
			g.text(font, s, x + (w - font.width(s)) / 2, y, 0xFF000000 | dev.skyglass.ui.Ui.accent(), true);
		} finally {
			HudLayout.end(g);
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
