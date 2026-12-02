package dev.skyglass.mining;

import com.mojang.math.Transformation;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Blocks outlined the way glowing mobs are: one contour around what you see of them - a block's own shape, blocks next to each other as
 * one shape - seen through walls, and nothing on their faces: no box, no tint, nothing over the breaking cracks.
 *
 * <p>It is the game's own glow. Each block gets a display entity that only this client knows, showing a cube (or the pieces of the block's
 * shape) with a texture that is all but clear: the normal pass throws such faint pixels away, so the cube itself is never drawn, while the
 * outline pass keeps everything that is not fully clear - which leaves exactly the outline.
 */
public final class BlockGlow {
	private BlockGlow() {
	}

	private static final class Shown {
		final List<Display.ItemDisplay> parts = new ArrayList<>();
		BlockState state;
		int color;
		int sides;
		boolean full;
	}

	private static final Identifier MASK = Identifier.fromNamespaceAndPath("skyglass", "glow_mask");
	private static final Map<BlockPos, Shown> LIVE = new HashMap<>();
	/** Which block each cube stands for, by the cube's id. */
	private static final it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<BlockPos> AT = new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>();
	private static final IntOpenHashSet IDS = new IntOpenHashSet();
	private static final AABB CUBE = new AABB(0, 0, 0, 1, 1, 1);
	private static ClientLevel level;
	/** Ids far below anything a server hands out. */
	private static int nextId = -2_000_000;
	/**
	 * Every cube reaches a hair beyond its block on all sides, so blocks that are outlined together overlap - next to each other, and just as
	 * much where they only touch at an edge or a corner. Without it, two blocks that meet at an edge leave a crack thinner than a pixel
	 * between them, and the contour flickers along it as a dashed line; with it, they make one surface with one contour around it.
	 */
	private static final double EPS = 0.003;

	public static void init() {
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.START_CLIENT_TICK.register(mc -> prune());
	}

	/** Whether a cube's block is no longer what it outlined (mined, changed): it is not drawn any more, from this frame on. */
	public static boolean stale(Entity e) {
		if (level == null) return false;
		BlockPos p = AT.get(e.getId());
		if (p == null) return false;
		Shown s = LIVE.get(p);
		return s == null || level.getBlockState(p) != s.state;
	}

	/** Takes away the cubes whose blocks are gone - every tick, without waiting for the next {@link #show}. */
	public static void prune() {
		if (LIVE.isEmpty() || level == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != level) {
			forget();
			return;
		}
		for (Iterator<Map.Entry<BlockPos, Shown>> it = LIVE.entrySet().iterator(); it.hasNext();) {
			Map.Entry<BlockPos, Shown> e = it.next();
			if (level.getBlockState(e.getKey()) != e.getValue().state) {
				drop(e.getValue());
				it.remove();
			}
		}
	}

	/** The block an outline cube stands for, or null when the entity is not one of them (2.0, for streamer mode's line of sight). */
	public static BlockPos blockOf(Entity e) {
		return IDS.isEmpty() ? null : AT.get(e.getId());
	}

	/** Whether the entity is one of the outline cubes. */
	public static boolean owns(Entity e) {
		return e instanceof Display.ItemDisplay && IDS.contains(e.getId());
	}

	/**
	 * What each feature wants outlined (1.59.35: the commission guide's veins and the powder chests at the same time). Each feature sends
	 * its whole set; together they are what is shown.
	 */
	private static final Map<String, Map<BlockPos, Integer>> WANTS = new HashMap<>();

	/** Shows exactly these blocks for {@code source} (position → outline colour), beside what the other features show. */
	public static void show(String source, Map<BlockPos, Integer> want) {
		if (Minecraft.getInstance().level != level) WANTS.clear(); // another world: what the others wanted was in the old one (they send it again)
		if (want.isEmpty()) WANTS.remove(source);
		else WANTS.put(source, want);
		apply();
	}

	/** Takes away what {@code source} showed. */
	public static void clear(String source) {
		if (WANTS.remove(source) != null) apply();
	}

	private static void apply() {
		if (WANTS.isEmpty()) {
			dropAll();
			return;
		}
		if (WANTS.size() == 1) {
			sync(WANTS.values().iterator().next());
			return;
		}
		Map<BlockPos, Integer> all = new HashMap<>();
		for (Map<BlockPos, Integer> w : WANTS.values()) all.putAll(w);
		sync(all);
	}

	/** Shows exactly these blocks (position → outline colour); everything else that was shown goes away. */
	private static void sync(Map<BlockPos, Integer> want) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			forget();
			return;
		}
		if (mc.level != level) { // another world: the old cubes went with it
			forget();
			level = mc.level;
		}
		for (Iterator<Map.Entry<BlockPos, Shown>> it = LIVE.entrySet().iterator(); it.hasNext();) {
			Map.Entry<BlockPos, Shown> e = it.next();
			Integer color = want.get(e.getKey());
			Shown s = e.getValue();
			if (color == null || level.getBlockState(e.getKey()) != s.state || s.parts.isEmpty() || s.parts.get(0).isRemoved()) {
				drop(s);
				it.remove();
			} else if (color != s.color) {
				s.color = color;
				for (Display.ItemDisplay part : s.parts) part.setGlowColorOverride(color & 0xFFFFFF);
			}
		}
		for (Map.Entry<BlockPos, Integer> e : want.entrySet()) {
			BlockPos p = e.getKey();
			int sides = 0;
			for (Direction d : Direction.values()) if (want.containsKey(p.relative(d))) sides |= 1 << d.ordinal();
			Shown s = LIVE.get(p);
			if (s != null) {
				if (s.full && s.sides != sides) { // a neighbour came or went: the cube closes up to it or steps back
					s.sides = sides;
					place(s.parts.get(0), CUBE, sides);
				}
				continue;
			}
			BlockState state = level.getBlockState(p);
			if (state.isAir()) continue;
			VoxelShape shape = state.getShape(level, p);
			if (shape.isEmpty()) continue;
			s = new Shown();
			s.state = state;
			s.color = e.getValue();
			s.sides = sides;
			s.full = Block.isShapeFullBlock(shape);
			if (s.full) {
				s.parts.add(spawn(p, CUBE, sides, s.color));
			} else {
				for (AABB box : shape.toAabbs()) { // a pane, a slab, stairs: the pieces of its own shape
					if (s.parts.size() >= 8) break;
					s.parts.add(spawn(p, box, 0, s.color));
				}
			}
			LIVE.put(p.immutable(), s);
		}
	}

	private static void dropAll() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.level != level) {
			forget();
			return;
		}
		for (Shown s : LIVE.values()) drop(s);
		LIVE.clear();
	}

	public static int count() {
		return LIVE.size();
	}

	private static Display.ItemDisplay spawn(BlockPos p, AABB box, int sides, int color) {
		Display.ItemDisplay d = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
		int id = nextId--;
		if (nextId < -2_900_000) nextId = -2_000_000;
		d.setId(id);
		d.setPos(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
		ItemStack mask = new ItemStack(Items.GLASS);
		mask.set(DataComponents.ITEM_MODEL, MASK);
		d.setItemStack(mask);
		d.setGlowColorOverride(color & 0xFFFFFF);
		d.setViewRange(8f);
		place(d, box, sides);
		IDS.add(id);
		AT.put(id, p.immutable());
		level.addEntity(d);
		d.tick(); // builds what the renderer draws, so the outline is there in the next frame
		return d;
	}

	/** Sizes and shifts the cube (it sits at the middle of the block) to the box, a hair in or out per side. */
	private static void place(Display.ItemDisplay d, AABB box, int sides) {
		double x0 = box.minX + side(sides, Direction.WEST, -1), x1 = box.maxX + side(sides, Direction.EAST, 1);
		double y0 = box.minY + side(sides, Direction.DOWN, -1), y1 = box.maxY + side(sides, Direction.UP, 1);
		double z0 = box.minZ + side(sides, Direction.NORTH, -1), z1 = box.maxZ + side(sides, Direction.SOUTH, 1);
		Vector3f shift = new Vector3f((float) ((x0 + x1) / 2 - 0.5), (float) ((y0 + y1) / 2 - 0.5), (float) ((z0 + z1) / 2 - 0.5));
		Vector3f size = new Vector3f((float) Math.max(0.01, x1 - x0), (float) Math.max(0.01, y1 - y0), (float) Math.max(0.01, z1 - z0));
		d.setTransformation(new Transformation(shift, new Quaternionf(), size, new Quaternionf()));
	}

	/** How far a side moves: always a hair outwards (in the direction {@code sign}), see {@link #EPS}. */
	private static double side(int sides, Direction dir, int sign) {
		return sign * EPS;
	}

	private static void drop(Shown s) {
		for (Display.ItemDisplay d : s.parts) {
			IDS.remove(d.getId());
			AT.remove(d.getId());
			if (level != null && !d.isRemoved()) level.removeEntity(d.getId(), Entity.RemovalReason.DISCARDED);
		}
		s.parts.clear();
	}

	private static void forget() {
		LIVE.clear();
		IDS.clear();
		AT.clear();
		level = null;
	}
}
