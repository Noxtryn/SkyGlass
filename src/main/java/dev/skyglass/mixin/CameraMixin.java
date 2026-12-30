package dev.skyglass.mixin;

import dev.skyglass.teleport.SmoothTeleport;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The smooth teleport: after the camera was put on its entity, it is held back by what is left of the glide (see {@link SmoothTeleport}). */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private Vec3 position;

	@Shadow
	private Entity entity;

	@Shadow
	private boolean detached;

	@Shadow
	protected abstract void setPosition(Vec3 pos);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void skyglass$glide(float partialTick, CallbackInfo ci) {
		Vec3 off = SmoothTeleport.frame(entity, detached, partialTick);
		if (off != Vec3.ZERO) setPosition(position.add(off));
	}
}
