package dev.skyglass.dungeon;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Three Weirdos puzzle (1.56.5): one of the three tells the truth, and only a truth-teller says one of six sentences - the one who
 * says it has the reward. Its chest is framed green (and the name over it), so you open that one yourself.
 */
public final class Weirdos {
	private Weirdos() {
	}

	/** What only the one with the reward says (with another weirdo's name where there is a {name}). */
	private static final String[] TRUTH = {
			"The reward is not in my chest!",
			"At least one of them is lying, and the reward is not in ",
			"My chest doesn't have the reward. We are all telling the truth.",
			"My chest has the reward and I'm telling the truth!",
			"The reward isn't in any of our chests.",
			"Both of them are telling the truth. Also, "};
	private static final long SHOWN_MS = 5 * 60_000L;

	private static String winner, label = "";
	private static long winnerAt;
	/** The winner's chest, found once in the tick (1.56.29: looked for every frame, an entity search and up to 100 blocks). */
	private static BlockPos chest;
	private static int ticks;

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			if (overlay || BoardReader.island() != Island.CATACOMBS) return;
			try {
				String t = dev.skyglass.util.Rx.noCodes(msg.getString()).strip();
				if (!t.startsWith("[NPC] ")) return;
				int colon = t.indexOf(": ");
				if (colon < 0) return;
				String who = t.substring(6, colon).strip(), said = t.substring(colon + 2).strip();
				for (String truth : TRUTH) {
					if (said.startsWith(truth)) {
						winner = who;
						label = who + "'s chest";
						winnerAt = System.currentTimeMillis();
						chest = null; // a new puzzle: its chest is looked for again
						if (GlassConfig.get().weirdosSolver) dev.skyglass.gui.LuckShow.say(who + " has the reward", 0x6BE68A);
						return;
					}
				}
			} catch (RuntimeException e) {
				dev.skyglass.combat.Alerts.chatError(e); // never out of the chat packet's handler (1.56.29)
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(Weirdos::tick);
	}

	private static boolean showing() {
		return winner != null && GlassConfig.get().weirdosSolver && System.currentTimeMillis() - winnerAt <= SHOWN_MS;
	}

	/** Twice a second until it is found: the chest beside the weirdo who has the reward. */
	private static void tick(Minecraft mc) {
		if (chest != null || ++ticks % 10 != 0 || !showing() || mc.level == null || mc.player == null || BoardReader.island() != Island.CATACOMBS) return;
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(32), x -> x instanceof ArmorStand && x.hasCustomName())) {
			if (!dev.skyglass.world.NameCache.plain(e).contains(winner)) continue;
			BlockPos base = e.blockPosition();
			for (BlockPos p : BlockPos.betweenClosed(base.offset(-2, -2, -2), base.offset(2, 1, 2))) {
				if (!mc.level.getBlockState(p).is(Blocks.CHEST)) continue;
				chest = p.immutable();
				return;
			}
		}
	}

	public static void emit() {
		BlockPos p = chest;
		if (p == null || !showing()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || BoardReader.island() != Island.CATACOMBS) return;
		if (!mc.level.getBlockState(p).is(Blocks.CHEST)) { // gone (another room, another run): looked for again
			chest = null;
			return;
		}
		Gizmos.cuboid(new AABB(p).inflate(0.02), GizmoStyle.strokeAndFill(0xFF6BE68A, 4f, 0x506BE68A)).setAlwaysOnTop();
		Gizmos.billboardText(label, Vec3.atCenterOf(p).add(0, 1, 0), TextGizmo.Style.forColorAndCentered(0xFF6BE68A).withScale(0.5f)).setAlwaysOnTop();
	}
}
