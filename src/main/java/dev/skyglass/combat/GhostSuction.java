package dev.skyglass.combat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Fx;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;

/**
 * The Vacuum pulls a dying ghost in (4.10): for a third of a second a few of the game's own trail particles run from where the ghost
 * died into the Gemstone Gauntlet in your hand. Looks only - nothing is clicked or sent.
 * <p>
 * Particles, so only with Effects on Full (Minimal has none), only with the gauntlet in a hand, at most eight pulls and 48 particles a
 * tick. Where no pull starts the ghost keeps its usual puff ({@link Ghosts}). No world render pass, no texture uploads.
 */
public final class GhostSuction {
	private GhostSuction() {
	}

	private static final String GAUNTLET = "GEMSTONE_GAUNTLET";
	private static final int MAX_PULLS = 8, TICKS = 7, PER_TICK = 48, STRANDS = 3;
	private static final double RANGE_SQ = 18 * 18;

	private record Pull(Vec3 origin, int id, int age) {
	}

	private static final ArrayList<Pull> PULLS = new ArrayList<>(MAX_PULLS);
	/** The world the pulls belong to (they go with it). */
	private static Object level;

	/** Whether a pull may start at all right now: its switch, and Effects on Full. */
	public static boolean on() {
		return GlassConfig.get().ghostSuction && Fx.full();
	}

	/** A ghost near you began to die. True when its pull started - then it gets no puff. */
	public static boolean died(Minecraft mc, Creeper ghost) {
		if (!on() || mc.player == null || ghost.distanceToSqr(mc.player) > RANGE_SQ || hand(mc) == 0) return false;
		if (level != mc.level) clear();
		level = mc.level;
		if (PULLS.size() >= MAX_PULLS) PULLS.remove(0);
		PULLS.add(new Pull(ghost.position().add(0, ghost.getBbHeight() * 0.55, 0), ghost.getId(), 0));
		return true;
	}

	/** 1: the gauntlet is in the main hand, -1: in the other, 0: in neither. */
	private static int hand(Minecraft mc) {
		if (GAUNTLET.equals(SbKey.idOf(mc.player.getMainHandItem()))) return 1;
		return GAUNTLET.equals(SbKey.idOf(mc.player.getOffhandItem())) ? -1 : 0;
	}

	/** Nothing runs any more (you left the world). */
	public static void clear() {
		PULLS.clear();
		level = null;
	}

	/** Once a tick: every running pull sends its next particles. Costs nothing while none runs. */
	public static void tick(Minecraft mc) {
		if (PULLS.isEmpty()) return;
		int hand = mc.level == null || mc.player == null || mc.level != level || !on() ? 0 : hand(mc);
		if (hand == 0) {
			clear();
			return;
		}
		int budget = PER_TICK;
		Vec3 forward = mc.player.getLookAngle();
		Vec3 right = new Vec3(-forward.z, 0, forward.x).normalize();
		float side = (mc.player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1) * hand;
		Vec3 target = mc.player.getEyePosition().add(forward.scale(0.65)).add(right.scale(side * 0.28)).add(0, -0.38, 0);
		for (int i = PULLS.size() - 1; i >= 0; i--) {
			Pull pull = PULLS.get(i);
			if (pull.age >= TICKS) {
				PULLS.remove(i);
				continue;
			}
			for (int strand = 0; strand < STRANDS && budget > 0; strand++) {
				// a helix that shrinks feeds the particles into the nozzle in your hand
				double angle = strand * Math.PI * 2 / STRANDS + pull.age * 0.72 + pull.id * 0.31;
				double radius = 0.55 * (1 - pull.age / 9.0);
				mc.level.addParticle(new TrailParticleOption(target, strand == 0 ? 0xD4F6FF : 0x8CE7FA, 13 - pull.age),
						pull.origin.x + Math.cos(angle) * radius, pull.origin.y + Math.sin(angle) * radius * 0.8, pull.origin.z + Math.sin(angle) * radius, 0, 0, 0);
				budget--;
			}
			PULLS.set(i, new Pull(pull.origin, pull.id, pull.age + 1));
		}
		if (PULLS.isEmpty()) level = null;
	}
}
