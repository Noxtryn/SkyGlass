package dev.skyglass.seal;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.mixin.SprintTapAccessor;
import dev.skyglass.world.Soft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;

/**
 * The walk to the beach ball (27.12.2026, asked for: a soft cheat, only in the cheat edition): while you hold W, A, S or D yourself and your ball is in the air, your steps
 * go to where it comes down and stop there. It only picks which of the four keys count in a tick - the game walks and tells the server as with every key - and never turns
 * your head, jumps or starts by itself. You sprint only with your own sprint key, and on a long way. Let go and you stand; sneak or jump and your keys are your own again.
 */
public final class BallWalk {
	private BallWalk() {
	}

	/** Further away than this it is not led: something is wrong, or the ball is lost. */
	private static final double FAR = 14;
	/** Whether you stand on the spot, and whether your steps were led in the tick before. */
	private static boolean stands, leads;

	/** The keys that count in this tick, or null: yours, as they are. */
	public static Input steer(Input held) {
		Input to = lead(held);
		leads = to != null;
		return to;
	}

	private static Input lead(Input held) {
		GlassConfig c = GlassConfig.get();
		if (!c.sealWalk || BeachBall.game() == null || !Soft.on()) return null;
		if (!(held.forward() || held.backward() || held.left() || held.right()) || held.shift() || held.jump()) return null;
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.gui.screen() != null || p.isPassenger() || p.getAbilities().flying || p.isInWater() || p.isInLava()) return null;
		if (!p.onGround() && (!leads || p.fallDistance > 1.3)) return null; // off a step on the way it goes on, a jump is yours
		BeachBall.Goal g = BeachBall.goal(mc);
		if (g == null) return null;
		double far = Math.hypot(g.x() - p.getX(), g.z() - p.getZ());
		if (far > FAR || Math.abs(g.y() - p.getY()) > 1.3) return null;
		BallSteps.Body b = body(mc, p);
		boolean sprint = held.sprint() && rush(far, g.ticks(), b.add() / (1 - b.slip()));
		if (sprint) b = b.sprinting();
		int keys = BallSteps.keys(b, g.x(), g.z(), g.ticks(), Math.max(g.near(), BallSteps.near(b.add(), stands)));
		stands = keys == 0;
		if (keys != 0 && !ground(mc, p, g, far)) return null;
		((SprintTapAccessor) p).skyglass$sprintTap(0);
		if (BallLog.on()) BallLog.say((int) BeachBall.now(), "keys " + keys + " to go " + String.format(java.util.Locale.ROOT, "%.2f", far) + " ticks " + g.ticks());
		return new Input((keys & BallSteps.FORWARD) != 0, (keys & BallSteps.BACK) != 0, (keys & BallSteps.LEFT) != 0, (keys & BallSteps.RIGHT) != 0, false, false, sprint);
	}

	/** Sprinting is for a long way, or when walking would be too slow: with every small step it would go on and off, and your view would pump with it. */
	static boolean rush(double far, int ticks, double pace) {
		return far > 0.5 && far > Math.min(2.5, 0.7 * ticks * pace);
	}

	private static BallSteps.Body body(Minecraft mc, LocalPlayer p) {
		boolean runs = p.isSprinting();
		if (!p.onGround()) { // in the air a key does little, and you slide on for long
			var v = p.getDeltaMovement();
			return new BallSteps.Body(p.getX(), p.getZ(), v.x, v.z, p.getYRot(), 0.02 * 0.98, runs ? 1.3 : 1, 0.91);
		}
		float grip = mc.level.getBlockState(p.getBlockPosBelowThatAffectsMyMovement()).getBlock().getFriction();
		double speed = p.getSpeed() * (grip > 0.6f ? 0.216 / (grip * grip * grip) : 1);
		var v = p.getDeltaMovement();
		return new BallSteps.Body(p.getX(), p.getZ(), v.x, v.z, p.getYRot(), (runs ? speed / 1.3 : speed) * 0.98, runs ? 1.3 : 1, grip * 0.91);
	}

	/** Whether there is ground all the way: it never leads you over an edge. */
	private static boolean ground(Minecraft mc, LocalPlayer p, BeachBall.Goal g, double far) {
		int n = Math.max(1, (int) Math.ceil(far / 0.5));
		for (int i = 1; i <= n; i++) {
			double x = p.getX() + (g.x() - p.getX()) * i / n, z = p.getZ() + (g.z() - p.getZ()) * i / n, y = BeachBall.floor(mc.level, x, p.getY(), z);
			if (Double.isNaN(y) || y < p.getY() - 1.3) return false;
		}
		return true;
	}
}
