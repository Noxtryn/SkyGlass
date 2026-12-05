package dev.skyglass.mixin;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Particles left out by kind (General > Cleaner screen > Particles): they are not made at all. The server's particle packets are
 * untouched, so everything that reads them (burrows, chests, geysers) works as before.
 */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
	@Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
	private void skyglass$leaveOut(ParticleOptions options, double x, double y, double z, double xd, double yd, double zd, CallbackInfoReturnable<Particle> cir) {
		if (dev.skyglass.world.Clean.hidesParticle(options) || dev.skyglass.combat.SlayerQuiet.hidesParticle(options)) cir.setReturnValue(null);
	}
}
