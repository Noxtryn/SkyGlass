package dev.skyglass.mixin;

import dev.skyglass.world.HubMapPiece;
import net.minecraft.client.renderer.state.MapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** A framed map's render state remembers which piece of your own picture it shows (set when the state is filled, read when it is drawn). */
@Mixin(MapRenderState.class)
public class MapRenderStateMixin implements HubMapPiece {
	@Unique
	private int skyglass$cell = -1;

	@Override
	public int skyglass$piece() {
		return skyglass$cell;
	}

	@Override
	public void skyglass$piece(int cell) {
		skyglass$cell = cell;
	}
}
