package dev.skyglass.gui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.mojang.blaze3d.PrimitiveTopology; // #mc26.2
//#mc26.3 import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;
import org.joml.Matrix3x2f;
import org.junit.jupiter.api.Test;
import org.lwjgl.system.MemoryUtil;

/** 26.12.2026: the corners of a card written in one go are, byte for byte, what the game's own buffer makes of them one by one. */
class QuadBatchTest {
	@Test
	void theSameBytesAsTheGame() {
		assertEquals(ByteOrder.LITTLE_ENDIAN, ByteOrder.nativeOrder(), "on another machine the game's own way is taken");
		Random r = new Random(26);
		Matrix3x2f[] poses = {new Matrix3x2f(), new Matrix3x2f().translate(13.5f, -7), new Matrix3x2f().translate(3, 4).scale(1.5f, 0.75f), new Matrix3x2f().rotate(0.7f).translate(-20, 9)};
		for (Matrix3x2f pose : poses) {
			int n = 4 * 50;
			float[] xy = new float[2 * n + 8]; // a pooled array is longer than what is in it
			int[] col = new int[n + 4];
			for (int i = 0; i < 2 * n; i++) xy[i] = r.nextFloat() * 900 - 50;
			for (int i = 0; i < n; i++) col[i] = r.nextInt();
			byte[] game;
			try (ByteBufferBuilder buffer = new ByteBufferBuilder(256)) {
				BufferBuilder b = new BufferBuilder(buffer, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_COLOR);
				for (int i = 0; i < n; i++) b.addVertexWith2DPose(pose, xy[2 * i], xy[2 * i + 1]).setColor(col[i]);
				try (var mesh = b.buildOrThrow()) {
					ByteBuffer of = mesh.vertexBuffer();
					game = new byte[of.remaining()];
					of.get(game);
				}
			}
			assertEquals(n * QuadBatch.CORNER, game.length);
			ByteBuffer own = MemoryUtil.memAlloc(n * QuadBatch.CORNER);
			try {
				QuadBatch.write(MemoryUtil.memAddress(own), pose, xy, col, n);
				byte[] mine = new byte[game.length];
				own.get(0, mine);
				assertArrayEquals(game, mine);
			} finally {
				MemoryUtil.memFree(own);
			}
		}
	}

	/** What mixin/BufferBuilderMixin relies on: how the game's buffer tells one kind of corner from another, and the fields it moves on. */
	@Test
	void theGamesBufferIsAsTheMixinKnowsIt() throws Exception {
		try (ByteBufferBuilder buffer = new ByteBufferBuilder(256)) {
			BufferBuilder b = new BufferBuilder(buffer, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_COLOR), other = new BufferBuilder(buffer, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
			int colour = 1 << (int) field("COLOR_SEMANTIC_ID").get(null);
			assertEquals(QuadBatch.CORNER, field("vertexSize").get(b));
			assertEquals(colour, field("initialElementsToFill").get(b), "a place and a colour, nothing else");
			assertEquals(false, (int) field("initialElementsToFill").get(other) == colour, "with a texture it is another one");
			b.addVertex(1, 2, 3).setColor(-1);
			long first = (long) field("vertexPointer").get(b);
			assertEquals(1, field("vertices").get(b));
			assertEquals(0, field("elementsToFill").get(b), "the corner is whole");
			b.addVertex(4, 5, 6).setColor(-1);
			assertEquals(first + QuadBatch.CORNER, field("vertexPointer").get(b), "it points to the last corner");
			assertNotNull(field("MAX_VERTEX_COUNT").get(null));
			b.buildOrThrow().close();
		}
	}

	private static Field field(String name) throws Exception {
		Field f = BufferBuilder.class.getDeclaredField(name);
		f.setAccessible(true);
		return f;
	}
}
