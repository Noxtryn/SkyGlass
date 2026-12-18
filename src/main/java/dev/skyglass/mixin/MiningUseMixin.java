package dev.skyglass.mixin;

import dev.skyglass.mining.MiningRefill;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MiningUseMixin {
	@Inject(method = "startUseItem", at = @At("HEAD"))
	private void skyglass$watchSupply(CallbackInfo ci) {
		MiningRefill.use((Minecraft) (Object) this);
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void skyglass$refillSupply(CallbackInfo ci) {
		MiningRefill.tick((Minecraft) (Object) this);
	}
}
