package dev.skyglass.mixin;

import dev.skyglass.world.Mood;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The colour of the water (see {@link Mood}). Only on your screen. Not required: without it water keeps the game's colour. */
@Mixin(Biome.class)
public abstract class BiomeMixin {
	@Inject(method = "getWaterColor", at = @At("RETURN"), cancellable = true, require = 0)
	private void skyglass$water(CallbackInfoReturnable<Integer> cir) {
		int from = cir.getReturnValueI(), to = Mood.water(from);
		if (to != from) cir.setReturnValue(to);
	}
}
