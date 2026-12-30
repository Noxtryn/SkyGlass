package dev.skyglass.map;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.SkyGlass;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3fc;

/**
 * What every block looks like from straight above (24.12.2026, asked for: "every block as one pixel, as if one really looked down"): the mean colour of what
 * faces up in its model, in the textures of the packs that are in use, and how much of what is below it it hides. Worked out when a block is met for the first
 * time, on the map's own thread; made anew when the packs change.
 */
final class BlockTops {
	/** A colour's part as light, which one can add up and share out, and back; and how much something that lets light through hides, as the game draws it. */
	private static final float[] LIGHT = new float[256], CLEAR = new float[256];
	private static final int[] BACK = new int[4097];
	static {
		for (int i = 0; i < LIGHT.length; i++) {
			LIGHT[i] = (float) Math.pow(i / 255.0, 2.2);
			CLEAR[i] = (float) (1 - Math.pow(1 - i / 255.0, 1.4)); // it mixes colours, not light: what is below comes through darker
		}
		for (int i = 0; i < BACK.length; i++) BACK[i] = (int) Math.round(255 * Math.pow(i / 4096.0, 1 / 2.2));
	}

	static float light(int part) {
		return LIGHT[part & 0xFF];
	}

	static int rgb(float r, float g, float b) {
		return back(r) << 16 | back(g) << 8 | back(b);
	}

	private static int back(float light) {
		return BACK[Math.clamp(Math.round(light * 4096), 0, 4096)];
	}

	/**
	 * A block from above: the light that comes from it, without and with a tint (grass and leaves have their biome's), as much of it as the block is there, and
	 * how much of what is below it it hides.
	 */
	static final class Top {
		final float r, g, b, tr, tg, tb, cover;
		final BlockTintSource tint;
		final boolean leaves;
		/** Water stands in it, too. */
		final boolean water;

		Top(float r, float g, float b, float tr, float tg, float tb, float cover, BlockTintSource tint, boolean leaves, boolean water) {
			this.r = r;
			this.g = g;
			this.b = b;
			this.tr = tr;
			this.tg = tg;
			this.tb = tb;
			this.cover = cover;
			this.tint = tint;
			this.leaves = leaves;
			this.water = water;
		}

		/** Nothing of it is to be seen. */
		boolean nothing() {
			return cover == 0 && !water;
		}

		/** Nothing below it is to be seen. */
		boolean solid() {
			return cover > 0.96f;
		}
	}

	static final Top NOTHING = new Top(0, 0, 0, 0, 0, 0, 0, null, false, false);

	/** A side of the field a block is looked at in. */
	private static final int N = 16;

	private final Function<BlockState, BlockStateModel> models;
	private final BlockColors colours;
	private final ResourceManager files;
	private final Map<BlockState, Top> known = new IdentityHashMap<>();
	/** Textures in {@value #N} by {@value #N} fields (ARGB); empty: there is no such file. */
	private final Map<Identifier, int[]> textures = new HashMap<>();
	private Top water;

	BlockTops(Function<BlockState, BlockStateModel> models, BlockColors colours, ResourceManager files) {
		this.models = models;
		this.colours = colours;
		this.files = files;
	}

	/** What this block looks like from above. */
	Top of(BlockState s) {
		Top t = known.get(s);
		if (t == null) known.put(s, t = look(s));
		return t;
	}

	/** The surface of water; its colour is the biome's. */
	Top water() {
		if (water == null) water = fluid("block/water_still", 0.82f, BlockTintSources.water());
		return water;
	}

	private Top look(BlockState s) {
		if (s.isAir()) return NOTHING;
		Block in = s.getFluidState().createLegacyBlock().getBlock(); // what flows in it
		if (in == Blocks.LAVA) return fluid("block/lava_still", 1, null);
		boolean wet = in == Blocks.WATER;
		try {
			return model(s, wet);
		} catch (RuntimeException e) { // a model of another mod: what the game's own maps show has to do
			SkyGlass.LOGGER.debug("{} has no look from above: {}", s, e.toString());
			return plain(s, wet);
		}
	}

	private Top fluid(String texture, float cover, BlockTintSource tint) {
		float r = 0, g = 0, b = 0;
		for (int c : texture(Identifier.withDefaultNamespace(texture), 0, 0)) {
			r += light(c >> 16) / (N * N);
			g += light(c >> 8) / (N * N);
			b += light(c) / (N * N);
		}
		return tint == null ? new Top(r * cover, g * cover, b * cover, 0, 0, 0, cover, null, false, false) : new Top(0, 0, 0, r * cover, g * cover, b * cover, cover, tint, false, true);
	}

	/** A block without a model of its own (a chest, a bed): its colour on the game's own maps, as large as the block is. */
	private static Top plain(BlockState s, boolean wet) {
		int c = s.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).col;
		VoxelShape shape = c == 0 ? null : s.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
		if (shape == null || shape.isEmpty()) return wet ? new Top(0, 0, 0, 0, 0, 0, 0, null, false, true) : NOTHING;
		AABB box = shape.bounds();
		float cover = seen((float) Math.clamp((box.maxX - box.minX) * (box.maxZ - box.minZ), 0, 1));
		return new Top(light(c >> 16) * cover, light(c >> 8) * cover, light(c) * cover, 0, 0, 0, cover, null, s.getBlock() instanceof LeavesBlock, wet);
	}

	/** How much is made of something that fills only so much of its block: a fence or a flower is a pixel one sees, not a hint of one. */
	private static float seen(float cover) {
		return (float) Math.pow(cover, 0.6);
	}

	/** Looks down on its model: in each of 16 by 16 fields what lies highest comes first, and what shines through it after it. */
	private Top model(BlockState s, boolean wet) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		models.apply(s).collectParts(RandomSource.create(42), parts);
		List<BakedQuad> up = new ArrayList<>(), side = new ArrayList<>();
		for (BlockStateModelPart p : parts) {
			sort(p.getQuads(null), up, side);
			for (Direction d : Direction.values()) sort(p.getQuads(d), up, side);
		}
		if (up.isEmpty() && side.isEmpty()) return plain(s, wet);
		up.sort((a, b) -> Float.compare(height(b), height(a)));
		BlockTintSource tint = null;
		float[] sum = new float[6], open = new float[N * N];
		Arrays.fill(open, 1);
		for (BakedQuad q : up) {
			BlockTintSource t = tint(s, q);
			if (t != null) tint = t;
			field(q, open, sum, t != null);
		}
		float left = 0;
		for (float o : open) left += o / (N * N);
		float cover = 1 - left;
		if (cover < 0.05f && !side.isEmpty()) { // a flower, corn: nothing of it faces up, and yet one sees it
			float[] plant = plant(side);
			if (plant != null) {
				BlockTintSource t = tint(s, side.getFirst());
				if (t != null) tint = t;
				for (int i = 0; i < 3; i++) sum[i + (t == null ? 0 : 3)] += plant[i] * left;
				cover += plant[3] * left;
			}
		}
		if (cover < 0.02f) return wet ? new Top(0, 0, 0, 0, 0, 0, 0, null, false, true) : NOTHING;
		float f = up.stream().anyMatch(q -> q.materialInfo().layer() == ChunkSectionLayer.TRANSLUCENT) ? 1 : seen(cover) / cover; // glass: as clear as it is
		return new Top(sum[0] * f, sum[1] * f, sum[2] * f, sum[3] * f, sum[4] * f, sum[5] * f, cover * f, tint, s.getBlock() instanceof LeavesBlock, wet);
	}

	private static void sort(List<BakedQuad> from, List<BakedQuad> up, List<BakedQuad> side) {
		for (BakedQuad q : from) if (q.direction() != Direction.DOWN) (q.direction() == Direction.UP ? up : side).add(q);
	}

	private static float height(BakedQuad q) {
		return q.position(0).y() + q.position(1).y() + q.position(2).y() + q.position(3).y();
	}

	private BlockTintSource tint(BlockState s, BakedQuad q) {
		return q.materialInfo().isTinted() ? colours.getTintSource(s, q.materialInfo().tintIndex()) : null;
	}

	/** Adds the light of one side that faces up to {@code sum} (the last three: what is tinted) and closes the fields it covers. */
	private void field(BakedQuad q, float[] open, float[] sum, boolean tinted) {
		Vector3fc p = q.position(0), p1 = q.position(1), p3 = q.position(3);
		float ax = p1.x() - p.x(), az = p1.z() - p.z(), bx = p3.x() - p.x(), bz = p3.z() - p.z(), det = ax * bz - az * bx;
		if (Math.abs(det) < 1e-5f) return;
		TextureAtlasSprite sprite = q.materialInfo().sprite();
		int[] texture = texture(sprite.contents());
		boolean whole = q.materialInfo().layer() == ChunkSectionLayer.SOLID;
		float u0 = sprite.getU0(), us = N / (sprite.getU1() - u0), v0 = sprite.getV0(), vs = N / (sprite.getV1() - v0);
		float u = UVPair.unpackU(q.packedUV(0)), v = UVPair.unpackV(q.packedUV(0)), au = UVPair.unpackU(q.packedUV(1)) - u, av = UVPair.unpackV(q.packedUV(1)) - v,
				bu = UVPair.unpackU(q.packedUV(3)) - u, bv = UVPair.unpackV(q.packedUV(3)) - v;
		int to = tinted ? 3 : 0;
		for (int i = 0; i < N * N; i++) {
			if (open[i] < 0.004f) continue;
			float x = (i % N + 0.5f) / N - p.x(), z = (i / N + 0.5f) / N - p.z(), a = (x * bz - z * bx) / det, b = (z * ax - x * az) / det;
			if (a < 0 || b < 0 || a > 1 || b > 1) continue;
			int tx = Math.clamp((int) ((u + a * au + b * bu - u0) * us), 0, N - 1), ty = Math.clamp((int) ((v + a * av + b * bv - v0) * vs), 0, N - 1), c = texture[ty * N + tx];
			float there = (whole ? 1 : CLEAR[c >>> 24]) * open[i];
			sum[to] += light(c >> 16) * there / (N * N);
			sum[to + 1] += light(c >> 8) * there / (N * N);
			sum[to + 2] += light(c) * there / (N * N);
			open[i] -= there;
		}
	}

	/** The light of something that only stands there and how much it hides; null for what is flat against a wall, or no plant. */
	private float[] plant(List<BakedQuad> side) {
		float west = 9, north = 9, east = -9, south = -9, r = 0, g = 0, b = 0, there = 0;
		for (BakedQuad q : side) {
			for (int i = 0; i < 4; i++) {
				Vector3fc p = q.position(i);
				west = Math.min(west, p.x());
				east = Math.max(east, p.x());
				north = Math.min(north, p.z());
				south = Math.max(south, p.z());
			}
			for (int c : texture(q.materialInfo().sprite().contents())) {
				float a = (c >>> 24) / 255f / (N * N * side.size());
				r += light(c >> 16) * a;
				g += light(c >> 8) * a;
				b += light(c) * a;
				there += a;
			}
		}
		if (Math.min(east - west, south - north) < 0.5f || there > 0.9f || there < 0.01f) return null;
		float much = Math.min(0.6f, there * 0.9f) / there;
		return new float[] {r * much, g * much, b * much, there * much};
	}

	private int[] texture(SpriteContents s) {
		return texture(s.name(), s.width(), s.height());
	}

	/** The first picture of a texture, so many pixels wide and high (0: it is square), in fields. */
	private int[] texture(Identifier id, int wide, int high) {
		return textures.computeIfAbsent(id, k -> {
			Resource file = files.getResource(k.withPath(p -> "textures/" + p + ".png")).orElse(null);
			if (file == null) throw new IllegalStateException("no texture " + k);
			try (InputStream in = file.open(); NativeImage img = NativeImage.read(in)) {
				int w = wide == 0 ? img.getWidth() : Math.min(wide, img.getWidth()), h = high == 0 ? Math.min(w, img.getHeight()) : Math.min(high, img.getHeight());
				int[] out = new int[N * N];
				for (int i = 0; i < out.length; i++) {
					int x0 = i % N * w / N, x1 = Math.max(x0 + 1, (i % N + 1) * w / N), y0 = i / N * h / N, y1 = Math.max(y0 + 1, (i / N + 1) * h / N);
					float r = 0, g = 0, b = 0, a = 0;
					for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) {
						int c = img.getPixel(x, y);
						float there = c >>> 24;
						r += light(c >> 16) * there;
						g += light(c >> 8) * there;
						b += light(c) * there;
						a += there;
					}
					out[i] = a == 0 ? 0 : Math.round(a / ((x1 - x0) * (y1 - y0))) << 24 | rgb(r / a, g / a, b / a);
				}
				return out;
			} catch (IOException e) {
				throw new IllegalStateException("texture " + k, e);
			}
		});
	}
}
