package dev.skyglass.foraging;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The places of the Critter Safari, boxed through walls with thick lines (Hunting > ESP line width):
 * <ul>
 * <li><b>Full beehives</b> (gold) - punching or clicking one spawns a Honeybug (3-6 per Safari). Only the ones with honey, and one you
 * punched or clicked once has no box any more (Hypixel may leave the honey on the block).</li>
 * <li><b>Floor drops</b> (pink, with a beam) - the quest items: a player head or a block with three strings on it. The strings of one drop
 * are one box, on the head or block they lie on; strings shown as entities (an item display or a stand holding string) count too. The
 * Orange / Purple / Lime Gem for the Gemzie pedestals, Soothing Incense for the Doomspiral, Shining Coins … The box goes when the
 * strings and the head do.</li>
 * <li><b>Bells</b> (blue) - seven are hidden.</li>
 * <li><b>Campfires</b> (orange) - only while the board shows Cold (the Icy biome): near one the Cold goes down.</li>
 * <li><b>The Birdfeeder</b> - a beam at -1, 90, 44 (the wiki's place).</li>
 * </ul>
 * Looked for once a second, only in the chunk sections that hold one of these blocks at all; a block that is gone is not drawn from the
 * next frame on. A short gap in the scoreboard changes nothing.
 * <p>
 * On Galatea and in the Torrhus Canyon (Hunting > Floor drops through walls) the floor drops are looked for the same way - there a shard
 * lies on the ground - and nothing else: no beehives, bells, campfires or Birdfeeder. Not checked on the server yet: should a drop look
 * different there, nothing is boxed.
 */
public final class SafariEsp {
	private SafariEsp() {
	}

	private record Mark(BlockPos pos, int kind) {
	}

	/** A floor drop: where it lies and what shows it (its string and head blocks, or its entities) - it is gone when they all are. */
	private record Drop(Vec3 at, List<BlockPos> blocks, int[] entities) {
	}

	private static final int HIVE = 0, BELL = 1, FIRE = 2;
	private static final int[] COLOR = {0xFFC94A, 0x64D2FF, 0xFF9F0A};
	private static final String[] LABEL = {"Full beehive", "Bell", "Campfire"};
	private static final int DROP_COLOR = 0xFF6EC7, FEEDER_COLOR = 0x6BE68A;
	private static final BlockPos FEEDER = new BlockPos(-1, 90, 44);
	private static List<Mark> marks = List.of();
	private static List<Drop> drops = List.of();
	/** Beehives you punched or clicked in this Safari: no box any more. */
	private static final Set<BlockPos> USED = new HashSet<>();
	private static boolean on, cold;
	/** Where you were at the last look: in the Safari, or on Galatea / in Torrhus with their floor drops switched on. */
	private static boolean inSafari, inWild;
	/** Outside the Safari (Galatea, Torrhus Canyon): only the floor drops are looked for and drawn. */
	private static boolean wild;
	/** 41: not "just left" at the start - nothing is kept from before. */
	private static int ticks, away = 41;
	private static Object lastLevel;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(SafariEsp::tick);
		AttackBlockCallback.EVENT.register((player, level, hand, pos, dir) -> {
			used(player, level, pos);
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			used(player, level, hit.getBlockPos());
			return InteractionResult.PASS;
		});
	}

	private static void used(net.minecraft.world.entity.player.Player player, Level level, BlockPos pos) {
		if (!on || !level.isClientSide() || player != Minecraft.getInstance().player) return;
		if (hive(level.getBlockState(pos)) && USED.add(pos.immutable())) glow();
	}

	/** 6.0: hives, bells and campfires glow with their own contour (mining/BlockGlow), no boxes. */
	private static void glow() {
		java.util.Map<BlockPos, Integer> want = new java.util.HashMap<>();
		if (!wild && GlassConfig.get().safariMarkers && dev.skyglass.world.Soft.on()) {
			for (Mark m : marks) if ((m.kind() != FIRE || cold) && !USED.contains(m.pos())) want.put(m.pos(), COLOR[m.kind()]);
		}
		dev.skyglass.mining.BlockGlow.show("safari", want);
	}

	private static boolean hive(BlockState s) {
		return s.is(Blocks.BEE_NEST) || s.is(Blocks.BEEHIVE);
	}

	private static boolean fullHive(BlockState s) {
		return hive(s) && s.getValue(BeehiveBlock.HONEY_LEVEL) >= BeehiveBlock.MAX_HONEY_LEVELS;
	}

	private static boolean head(BlockState s) {
		return s.is(Blocks.PLAYER_HEAD) || s.is(Blocks.PLAYER_WALL_HEAD);
	}

	private static boolean wanted(BlockState s) {
		return hive(s) || s.is(Blocks.TRIPWIRE) || head(s) || s.is(Blocks.BELL) || s.is(Blocks.CAMPFIRE) || s.is(Blocks.SOUL_CAMPFIRE);
	}

	/** Strings shown by an entity: an item display or a dropped item of string, a stand holding string, a block display of string. */
	private static boolean stringEntity(Entity e) {
		if (e instanceof Display.ItemDisplay d) return d.itemRenderState() != null && d.itemRenderState().itemStack().is(Items.STRING);
		if (e instanceof Display.BlockDisplay d) return d.blockRenderState() != null && d.blockRenderState().blockState().is(Blocks.TRIPWIRE);
		if (e instanceof ItemEntity i) return i.getItem().is(Items.STRING);
		if (e instanceof ArmorStand a) {
			for (EquipmentSlot slot : EquipmentSlot.values()) {
				ItemStack s = a.getItemBySlot(slot);
				if (!s.isEmpty() && s.is(Items.STRING)) return true;
			}
		}
		return false;
	}

	private static void tick(Minecraft mc) {
		if (mc.level != lastLevel) { // another world: start clean (no Safari boxes in the hub)
			lastLevel = mc.level;
			off();
			away = 41;
			ticks = 0; // where you are is asked again at once
		}
		GlassConfig cfg = GlassConfig.get();
		if (mc.player == null || mc.level == null) {
			off();
			return;
		}
		if (ticks++ % 5 == 0) { // where you are: asked four times a second, not in every tick
			inSafari = HuntingEsp.inSafari();
			inWild = !inSafari && cfg.huntFloorDrops && HuntingEsp.inWild();
		}
		// the Safari (the guide needs the places too), or the hunting grounds outside it - there only the floor drops
		boolean safari = inSafari && (cfg.safariMarkers || cfg.safariGuide);
		boolean out = inWild && cfg.huntFloorDrops;
		if (safari || out) {
			if (wild != out) off(); // from one to the other: nothing of the one before is kept
			away = 0;
			wild = out;
		} else if (++away > 40 || !(wild ? cfg.huntFloorDrops : cfg.safariMarkers || cfg.safariGuide)) { // really left (or switched off): the next one starts clean
			off();
			return;
		}
		on = true;
		if (ticks % 20 != 0) return;
		List<Mark> next = new ArrayList<>();
		List<BlockPos> strings = new ArrayList<>(), heads = new ArrayList<>();
		if (wild) {
			cold = false;
			dev.skyglass.world.BlockScan.around(mc.level, mc.player.blockPosition(), 64, 32, 48, s -> s.is(Blocks.TRIPWIRE) || head(s), (pos, s) -> {
				if (s.is(Blocks.TRIPWIRE)) strings.add(pos);
				else heads.add(pos);
			}, 1200);
		} else {
			cold = coldOnBoard();
			dev.skyglass.world.BlockScan.around(mc.level, mc.player.blockPosition(), 64, 32, 48, SafariEsp::wanted, (pos, s) -> {
				if (s.is(Blocks.TRIPWIRE)) strings.add(pos);
				else if (head(s)) heads.add(pos);
				else if (fullHive(s)) next.add(new Mark(pos, HIVE));
				else if (s.is(Blocks.BELL)) next.add(new Mark(pos, BELL));
				else if (s.is(Blocks.CAMPFIRE) || s.is(Blocks.SOUL_CAMPFIRE)) next.add(new Mark(pos, FIRE));
			}, 1200);
		}
		marks = next;
		glow();
		List<Drop> d = new ArrayList<>(blockDrops(strings, heads, wild));
		d.addAll(entityDrops(mc));
		drops = d;
	}

	private static void off() {
		if (on) dev.skyglass.mining.BlockGlow.clear("safari");
		on = false;
		marks = List.of();
		drops = List.of();
		USED.clear();
	}

	/**
	 * The strings of one drop lie close together: each group is one drop, on the head beside it or the block under it. Outside the Safari
	 * ({@code strict}) only a group of two to six strings counts - a drop lies on three; a lone string or a long row of them is part of
	 * a build there, not a drop.
	 */
	private static List<Drop> blockDrops(List<BlockPos> strings, List<BlockPos> heads, boolean strict) {
		List<Drop> out = new ArrayList<>();
		boolean[] done = new boolean[strings.size()];
		for (int i = 0; i < strings.size(); i++) {
			if (done[i]) continue;
			List<BlockPos> group = new ArrayList<>();
			group.add(strings.get(i));
			done[i] = true;
			for (int g = 0; g < group.size(); g++) { // grow the group with every string within two blocks of one in it
				for (int j = 0; j < strings.size(); j++) {
					if (!done[j] && group.get(g).distManhattan(strings.get(j)) <= 2) {
						done[j] = true;
						group.add(strings.get(j));
					}
				}
			}
			if (strict && (group.size() < 2 || group.size() > 6)) continue;
			BlockPos low = group.get(0);
			for (BlockPos p : group) if (p.getY() < low.getY()) low = p;
			BlockPos anchor = low.below(), hd = null;
			for (BlockPos h : heads) {
				for (BlockPos p : group) {
					if (Math.abs(h.getX() - p.getX()) <= 1 && Math.abs(h.getY() - p.getY()) <= 1 && Math.abs(h.getZ() - p.getZ()) <= 1) {
						hd = h;
						break;
					}
				}
				if (hd != null) break;
			}
			if (hd != null) anchor = hd;
			List<BlockPos> shows = new ArrayList<>(group);
			if (hd != null) shows.add(hd);
			out.add(new Drop(Vec3.atCenterOf(anchor), List.copyOf(shows), new int[0]));
		}
		return out;
	}

	/** Strings that are entities, grouped the same way (within 1.5 blocks). */
	private static List<Drop> entityDrops(Minecraft mc) {
		List<Entity> found = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) if (e.distanceToSqr(mc.player) < 64 * 64 && stringEntity(e)) found.add(e);
		List<Drop> out = new ArrayList<>();
		boolean[] done = new boolean[found.size()];
		for (int i = 0; i < found.size(); i++) {
			if (done[i]) continue;
			List<Entity> group = new ArrayList<>();
			group.add(found.get(i));
			done[i] = true;
			for (int g = 0; g < group.size(); g++) {
				for (int j = 0; j < found.size(); j++) {
					if (!done[j] && group.get(g).distanceToSqr(found.get(j)) <= 1.5 * 1.5) {
						done[j] = true;
						group.add(found.get(j));
					}
				}
			}
			Entity low = group.get(0);
			for (Entity e : group) if (e.getY() < low.getY()) low = e;
			int[] ids = new int[group.size()];
			for (int k = 0; k < ids.length; k++) ids[k] = group.get(k).getId();
			out.add(new Drop(low.position().add(0, 0.3, 0), List.of(), ids));
		}
		return out;
	}

	/** Still there: one of its strings or its head, or one of its entities. */
	private static boolean present(ClientLevel level, Drop d) {
		for (BlockPos p : d.blocks()) {
			BlockState s = level.getBlockState(p);
			if (s.is(Blocks.TRIPWIRE) || head(s)) return true;
		}
		for (int id : d.entities()) {
			Entity e = level.getEntity(id);
			if (e != null && e.isAlive()) return true;
		}
		return false;
	}

	/** The Icy biome's Cold on the board ("Cold: -12❄"). */
	private static boolean coldOnBoard() {
		BoardState st = BoardReader.state();
		if (st == null) return false;
		for (String l : st.lines) if (l.startsWith("Cold")) return true;
		return false;
	}

	// ------------------------------------------------------------------------------------------------ for the guide

	/** The full beehives you have not punched yet. */
	static List<Vec3> fullHives() {
		ClientLevel level = Minecraft.getInstance().level;
		List<Vec3> out = new ArrayList<>();
		if (level == null) return out;
		for (Mark m : marks) if (m.kind() == HIVE && !USED.contains(m.pos()) && fullHive(level.getBlockState(m.pos()))) out.add(Vec3.atCenterOf(m.pos()));
		return out;
	}

	/** The floor drops still lying there. */
	static List<Vec3> floorDrops() {
		ClientLevel level = Minecraft.getInstance().level;
		List<Vec3> out = new ArrayList<>();
		if (level == null) return out;
		for (Drop d : drops) if (present(level, d)) out.add(d.at());
		return out;
	}

	static Vec3 feeder() {
		return Vec3.atBottomCenterOf(FEEDER);
	}

	// ------------------------------------------------------------------------------------------------ drawing

	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (!on || level == null || mc.player == null || !(wild ? GlassConfig.get().huntFloorDrops : GlassConfig.get().safariMarkers)) return;
		float w = Math.max(1, Math.min(12, GlassConfig.get().espLineWidth));
		Vec3 me = mc.player.position();
		for (Mark m : marks) {
			if (m.kind() == FIRE && !cold) continue;
			BlockState s = level.getBlockState(m.pos());
			if (m.kind() == HIVE ? !fullHive(s) || USED.contains(m.pos()) : m.kind() == BELL ? !s.is(Blocks.BELL) : !(s.is(Blocks.CAMPFIRE) || s.is(Blocks.SOUL_CAMPFIRE)))
				continue; // emptied, punched, broken: gone this frame
			int c = COLOR[m.kind()];
			label(LABEL[m.kind()], Vec3.atCenterOf(m.pos()).add(0, 0.95, 0), c, me);
		}
		for (Drop d : drops) {
			if (!present(level, d)) continue; // picked up
			Vec3 a = d.at();
			Gizmos.cuboid(new AABB(a.x - 0.4, a.y - 0.5, a.z - 0.4, a.x + 0.4, a.y + 0.4, a.z + 0.4), GizmoStyle.strokeAndFill(0xFF000000 | DROP_COLOR, w, 0x48000000 | DROP_COLOR)).setAlwaysOnTop();
			Gizmos.line(a.add(0, 0.4, 0), a.add(0, 4, 0), 0xD0000000 | DROP_COLOR, w).setAlwaysOnTop(); // a beam, to see it from afar
			label("Floor drop", a.add(0, 4.4, 0), DROP_COLOR, me);
		}
		if (wild) return; // Galatea, Torrhus: the floor drops only
		// the Birdfeeder: a beam to find it from afar
		Vec3 f = feeder();
		if (f.distanceToSqr(me) < 200 * 200) {
			Gizmos.cuboid(new AABB(f.x - 0.25, f.y, f.z - 0.25, f.x + 0.25, f.y + 4, f.z + 0.25), GizmoStyle.strokeAndFill(0xE0000000 | FEEDER_COLOR, w, 0x50000000 | FEEDER_COLOR)).setAlwaysOnTop();
			Gizmos.billboardText("Birdfeeder", f.add(0, 4.5, 0), TextGizmo.Style.forColorAndCentered(0xFF000000 | FEEDER_COLOR).withScale(0.6f)).setAlwaysOnTop();
		}
	}

	/** A name over a box - only within 40 blocks: far away it would only be clutter. */
	private static void label(String text, Vec3 at, int rgb, Vec3 me) {
		if (at.distanceToSqr(me) < 40 * 40) Gizmos.billboardText(text, at, TextGizmo.Style.forColorAndCentered(0xFF000000 | rgb).withScale(0.5f)).setAlwaysOnTop();
	}
}
