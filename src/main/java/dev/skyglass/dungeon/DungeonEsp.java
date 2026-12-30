package dev.skyglass.dungeon;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

/**
 * Dungeon secrets through walls: chests (gold), levers (yellow), wither essence (purple) and the redstone key (red) as boxes, bats as a
 * glowing outline. A chest you opened and a lever you flipped are no longer marked. Only in the Catacombs.
 */
public final class DungeonEsp {
	private DungeonEsp() {
	}

	/** The skins Hypixel gives the secret skulls: wither essence and the redstone key. */
	private static final UUID ESSENCE = UUID.fromString("e0f3e929-869e-3dca-9504-54c666ee6f23");
	private static final UUID KEY = UUID.fromString("fed95410-aba1-39df-9b95-1d4f361eb66e");

	private record Mark(BlockPos pos, int color, AABB box, Entity src) {
	}

	private static volatile List<Mark> marks = List.of();
	/** Starred mobs and minibosses (their bodies) and the keys lying around. */
	private static it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap starred = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();
	private static volatile List<Mark> keys = List.of();
	private static final String[] MINIBOSSES = {"Shadow Assassin", "Lost Adventurer", "Angry Archaeologist", "Frozen Adventurer", "King Midas"};
	private static final Set<BlockPos> DONE = new HashSet<>();
	private static Object level;
	private static int ticks = dev.skyglass.pace.Beat.phase();

	public static void init() {
		Beat.end("dungeon.DungeonEsp", DungeonEsp::tick);
		Beat.end("dungeon.BossEsp", BossEsp::tick);
		UseBlockCallback.EVENT.register((player, lvl, hand, hit) -> {
			if (lvl.isClientSide() && active()) {
				BlockState st = lvl.getBlockState(hit.getBlockPos());
				if (st.getBlock() instanceof net.minecraft.world.level.block.ChestBlock || st.is(Blocks.LEVER)) DONE.add(hit.getBlockPos().immutable());
			}
			return InteractionResult.PASS;
		});
	}

	private static boolean active() {
		return BoardReader.island() == Island.CATACOMBS && dev.skyglass.world.Soft.on(); // locked: nothing is looked for
	}

	/** 6.0: chests, levers and skulls glow with their own contour (mining/BlockGlow), no boxes. */
	private static void show(List<Mark> next) {
		if (next.isEmpty() && marks.isEmpty()) return;
		marks = next;
		java.util.Map<BlockPos, Integer> want = new java.util.HashMap<>();
		for (Mark m : next) want.put(m.pos, m.color);
		dev.skyglass.mining.BlockGlow.show("dungeon", want);
	}

	private static void tick(Minecraft mc) {
		if (mc.level != level) {
			level = mc.level;
			DONE.clear();
			show(List.of());
		}
		if (mc.player == null || mc.level == null || !active()) {
			show(List.of());
			keys = List.of();
			starred = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();
			return;
		}
		if (!GlassConfig.get().dungeonSecretEsp) {
			show(List.of());
			if (++ticks % 5 == 0) mobs(mc);
			return;
		}
		if (ticks % 5 == 0) mobs(mc);
		if (++ticks % 10 != 0) return;
		List<Mark> next = new ArrayList<>();
		BlockPos me = mc.player.blockPosition();
		int cx = me.getX() >> 4, cz = me.getZ() >> 4;
		// chests and skulls are block entities: only those are looked at, chunk by chunk
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				LevelChunk ch = mc.level.getChunkSource().getChunk(cx + dx, cz + dz, false);
				if (ch == null) continue;
				for (BlockEntity be : ch.getBlockEntities().values()) {
					BlockPos p = be.getBlockPos();
					if (DONE.contains(p) || p.distSqr(me) > 48 * 48) continue;
					if (be instanceof ChestBlockEntity) next.add(new Mark(p, 0xFFC94A, new AABB(p).deflate(0.06), null));
					else if (be instanceof SkullBlockEntity sk && sk.getOwnerProfile() != null) {
						UUID id = sk.getOwnerProfile().partialProfile().id();
						if (ESSENCE.equals(id)) next.add(new Mark(p, 0xB45CFF, new AABB(p).deflate(0.25), null));
						else if (KEY.equals(id)) next.add(new Mark(p, 0xFF4040, new AABB(p).deflate(0.25), null));
					}
				}
			}
		}
		// levers are plain blocks: a box around you, a second apart
		if (ticks % 20 == 0) { // once a second, and only through the chunk sections that hold a lever at all
			dev.skyglass.world.BlockScan.around(mc.level, me, 20, 10, 10, st -> st.is(Blocks.LEVER), (pos, st) -> {
				if (!DONE.contains(pos)) next.add(new Mark(pos, 0xFFF25C, new AABB(pos).deflate(0.3), null));
			}, 200);
		} else {
			for (Mark m : marks) if (m.color == 0xFFF25C && mc.level.getBlockState(m.pos).is(Blocks.LEVER) && !DONE.contains(m.pos)) next.add(m);
		}
		show(next);
	}

	/** Starred mobs ("✯" in their tag) glow orange, minibosses purple; keys on the floor ("Wither Key", "Blood Key") get a box and a beam. */
	private static void mobs(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap next = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();
		List<Mark> found = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof net.minecraft.world.entity.decoration.ArmorStand) || !e.hasCustomName() || e.distanceToSqr(mc.player) > 64 * 64) continue;
			String tag = dev.skyglass.world.NameCache.plain(e);
			if (cfg.dungeonKeyEsp && (tag.contains("Wither Key") || tag.contains("Blood Key"))) {
				found.add(new Mark(e.blockPosition(), tag.contains("Blood") ? 0xFF4040 : 0xB0B0B0, e.getBoundingBox().inflate(0.3), e));
				continue;
			}
			if (!cfg.dungeonStarredEsp) continue;
			boolean boss = false;
			for (String m : MINIBOSSES) boss |= tag.contains(m);
			if (!boss && !tag.contains("\u272f")) continue;
			Entity body = dev.skyglass.combat.MobEsp.under(mc, e);
			if (body != null) next.put(body.getId(), boss ? 0xC060FF : 0xFFA030);
		}
		// Shadow Assassins are invisible players without a tag of their own nearby at times: they glow purple too
		if (cfg.dungeonStarredEsp) {
			for (net.minecraft.world.entity.player.Player p : mc.level.players()) {
				if (p != mc.player && p.getName().getString().contains("Shadow Assassin")) next.put(p.getId(), 0xC060FF);
			}
		}
		starred = next;
		keys = found;
	}

	/** The boxes of this frame (through walls). */
	public static void emit() {
		float pulse = dev.skyglass.gui.Fx.full() ? 0.6f + 0.4f * (float) Math.sin(System.currentTimeMillis() / 250.0) : 0.85f;
		for (Mark k : keys) {
			if (k.src != null && dev.skyglass.world.EspLive.gone(k.src)) continue; // picked up: gone this frame
			Gizmos.cuboid(k.box, GizmoStyle.strokeAndFill(0xFF000000 | k.color, 3f, 0x50000000 | k.color)).setAlwaysOnTop();
			net.minecraft.world.phys.Vec3 c = k.box.getCenter();
			Gizmos.line(c, c.add(0, 40, 0), ((int) (0xD0 * pulse) << 24) | k.color, 4f).setAlwaysOnTop();
		}
		BossEsp.emit();
	}

	/** Bats glow pink in the Catacombs, starred mobs orange, minibosses purple. */
	public static int glowColor(Entity e) {
		if (!active()) return -1;
		if (e instanceof Bat && e.isAlive() && GlassConfig.get().dungeonBatEsp) return 0xFF55FF;
		int c = starred.isEmpty() ? -1 : starred.getOrDefault(e.getId(), -1);
		return c >= 0 ? c : BossEsp.glowColor(e);
	}
}
