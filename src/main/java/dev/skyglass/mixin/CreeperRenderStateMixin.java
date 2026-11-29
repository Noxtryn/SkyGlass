package dev.skyglass.mixin;

import dev.skyglass.combat.GhostState;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** A creeper's render state remembers whether it is a ghost of the Mist (set when the state is filled, read when it is drawn). */
@Mixin(CreeperRenderState.class)
public class CreeperRenderStateMixin implements GhostState {
	@Unique
	private int skyglass$ghostId;

	@Override
	public int skyglass$ghost() {
		return skyglass$ghostId;
	}

	@Override
	public void skyglass$ghost(int ghost) {
		skyglass$ghostId = ghost;
	}
}
