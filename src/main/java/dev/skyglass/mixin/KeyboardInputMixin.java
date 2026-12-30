package dev.skyglass.mixin;

import dev.skyglass.seal.BallWalk;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 27.12.2026, only in the cheat edition: which of W, A, S and D count in this tick while the walk to the beach ball leads you (seal/BallWalk). */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
	@Inject(method = "tick", at = @At("TAIL"))
	private void skyglass$ballWalk(CallbackInfo ci) {
		Input to = BallWalk.steer(keyPresses);
		if (to == null || to.equals(keyPresses)) return;
		keyPresses = to;
		moveVector = new Vec2(skyglass$way(to.left(), to.right()), skyglass$way(to.forward(), to.backward())).normalized();
	}

	private static float skyglass$way(boolean one, boolean other) {
		return one == other ? 0 : one ? 1 : -1;
	}
}
