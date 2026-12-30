package dev.skyglass.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import dev.skyglass.gui.QuadBatch;
import java.nio.ByteOrder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** The corners of a whole card of SkyGlass go into the game's buffer in one go (gui/QuadBatch); everything else is as it was. */
@Mixin(BufferBuilder.class)
public abstract class BufferBuilderMixin implements QuadBatch.Bulk {
	@Shadow @Final private static int COLOR_SEMANTIC_ID;
	@Shadow @Final private static int MAX_VERTEX_COUNT;
	@Shadow @Final private ByteBufferBuilder buffer;
	@Shadow @Final private int vertexSize, initialElementsToFill;
	@Shadow private long vertexPointer;
	@Shadow private int vertices, elementsToFill;

	@Shadow
	private void ensureBuilding() {
	}

	@Shadow
	private void endLastVertex() {
	}

	@Override
	public long skyglass$room(int corners) {
		if (corners <= 0 || vertexSize != QuadBatch.CORNER || initialElementsToFill != 1 << COLOR_SEMANTIC_ID || ByteOrder.nativeOrder() != ByteOrder.LITTLE_ENDIAN) return 0;
		if (vertices + corners > MAX_VERTEX_COUNT) return 0; // the game says what is wrong
		ensureBuilding();
		endLastVertex();
		long room = buffer.reserve(corners * QuadBatch.CORNER);
		vertices += corners;
		vertexPointer = room + (corners - 1L) * QuadBatch.CORNER;
		elementsToFill = 0; // each of them is whole
		return room;
	}
}
