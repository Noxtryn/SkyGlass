package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.skyglass.world.ThirdPersonHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The item in your hand in third person with a shader pack on (see {@link ThirdPersonHand}): Iris draws the hand then, in the light of the pack, and not when the
 * view has left your head. Only its answer is changed, by name: without Iris, or with one that asks elsewhere, nothing happens here.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.pathways.HandRenderer", remap = false)
public abstract class IrisHandMixin {
	@ModifyReturnValue(method = "canRender", at = @At("RETURN"), require = 0, remap = false)
	private boolean skyglass$handInThirdPerson(boolean can) {
		return can || ThirdPersonHand.shown() && ThirdPersonHand.free();
	}
}
