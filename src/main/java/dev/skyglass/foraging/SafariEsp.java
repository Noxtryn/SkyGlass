package dev.skyglass.foraging;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The places of the Critter Safari, boxed through walls (1.54.2):
 * <ul>
 * <li><b>Full beehives</b> (gold, "Full beehive") - punching or clicking one spawns a Honeybug (3-6 per Safari); the other hives faint.</li>
 * <li><b>Floor drops</b> (pink) - the quest items lie on String on the ground: the Orange / Purple / Lime Gem for the Gemzie pedestals,
 * Soothing Incense for the Doomspiral, Shining Coins …</li>
 * <li><b>Bells</b> (blue) - seven are hidden; ringing all of them brings the rainbow.</li>
 * <li><b>Campfires</b> (orange) - only while the board shows Cold (the Icy biome): near one the Cold goes down.</li>
 * <li><b>The Birdfeeder</b> - a beam at -1, 90, 44 (the wiki's place): bait there brings Bluebirds, Parakeets and Macaws.</li>
 * </ul>
 * Looked for once a second, only in the chunk sections that hold one of these blocks at all; a block that is gone (picked up, broken) is
 * not drawn from the next frame on. A short gap in the scoreboard changes nothing.
 */
public final class SafariEsp {
	private SafariEsp() {
	}

	private record Mark(BlockPos pos, int kind) {
	}

	private static final int FULL_HIVE = 0, HIVE = 1, DROP = 2, BELL = 3, FIRE = 4;
	private static final int[] COLOR = {0xFFC94A, 0xC9B27A, 0xFF6EC7, 0x64D2FF, 0xFF9F0A};
	private static final String[] LABEL = {"Full beehive", "", "Floor drop", "Bell", "Campfire"};
	private static final BlockPos FEEDER = new BlockPos(-1, 90, 44);
	private static List<Mark> marks = List.of();
	private static boolean on, cold;
	private static int ticks, away;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(SafariEsp::tick);
	}

	/** What a block is to the Safari (one of the kinds above), or -1. */
	private static int kind(BlockState s) {
		if (s.is(Blocks.BEE_NEST) || s.is(Blocks.BEEHIVE)) return s.getValue(BeehiveBlock.HONEY_LEVEL) >= BeehiveBlock.MAX_HONEY_LEVELS ? FULL_HIVE : HIVE;
		if (s.is(Blocks.TRIPWIRE)) return DROP;
		if (s.is(Blocks.BELL)) return BELL;
		if (s.is(Blocks.CAMPFIRE) || s.is(Blocks.SOUL_CAMPFIRE)) return FIRE;
		return -1;
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || !GlassConfig.get().safariMarkers) {
			on = false;
			marks = List.of();
			return;
		}
		if (HuntingEsp.inSafari()) away = 0;
		else if (++away > 40) { // really left
			on = false;
			marks = List.of();
			return;
		}
		on = true;
		if (++ticks % 20 != 0) return;
		cold = coldOnBoard();
		List<Mark> next = new ArrayList<>();
		dev.skyglass.world.BlockScan.around(mc.level, mc.player.blockPosition(), 64, 32, 48, s -> kind(s) >= 0, (pos, s) -> next.add(new Mark(pos, kind(s))), 400);
		marks = next;
	}

	/** The Icy biome's Cold on the board ("Cold: -12❄"). */
	private static boolean coldOnBoard() {
		BoardState st = BoardReader.state();
		if (st == null) return false;
		for (String l : st.lines) if (l.startsWith("Cold")) return true;
		return false;
	}

	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (!on || level == null || mc.player == null) return;
		Vec3 me = mc.player.position();
		for (Mark m : marks) {
			if (m.kind() == FIRE && !cold) continue;
			if (kind(level.getBlockState(m.pos())) != m.kind()) continue; // picked up, broken, or the hive was emptied: gone this frame
			int c = COLOR[m.kind()];
			if (m.kind() == HIVE) { // a hive without honey: only a faint frame, so the full ones stand out
				Gizmos.cuboid(new AABB(m.pos()).deflate(0.05), GizmoStyle.stroke(0x90000000 | c, 1.5f)).setAlwaysOnTop();
				continue;
			}
			AABB box = m.kind() == DROP ? new AABB(m.pos()).deflate(0.25, 0, 0.25).setMaxY(m.pos().getY() + 0.4) : new AABB(m.pos()).deflate(0.05);
			Gizmos.cuboid(box, GizmoStyle.strokeAndFill(0xFF000000 | c, 2.5f, 0x38000000 | c)).setAlwaysOnTop();
			if (Vec3.atCenterOf(m.pos()).distanceToSqr(me) < 40 * 40) // the name only near you: far away it would only be clutter
				Gizmos.billboardText(LABEL[m.kind()], Vec3.atCenterOf(m.pos()).add(0, 0.9, 0), TextGizmo.Style.forColorAndCentered(0xFF000000 | c).withScale(0.45f)).setAlwaysOnTop();
		}
		// the Birdfeeder: a beam to find it from afar
		Vec3 f = Vec3.atBottomCenterOf(FEEDER);
		if (f.distanceToSqr(me) < 200 * 200) {
			int c = 0x6BE68A;
			Gizmos.cuboid(new AABB(f.x - 0.2, f.y, f.z - 0.2, f.x + 0.2, f.y + 4, f.z + 0.2), GizmoStyle.strokeAndFill(0xE0000000 | c, 1.8f, 0x50000000 | c)).setAlwaysOnTop();
			Gizmos.billboardText("Birdfeeder", f.add(0, 4.4, 0), TextGizmo.Style.forColorAndCentered(0xFF000000 | c).withScale(0.55f)).setAlwaysOnTop();
		}
	}
}
