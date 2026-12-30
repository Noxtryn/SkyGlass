package dev.skyglass.mixin;

// #mc26.2
import com.mojang.blaze3d.vertex.PoseStack;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.skyglass.config.GlassConfig;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A steady hand (General > Cleaner screen): Hypixel rewrites the item in your hand all the time (a drill's fuel, cooldowns, counters),
 * and Minecraft lowers and raises the hand for every such change. The same SkyBlock item takes the old one's place at once instead.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
	@WrapMethod(method = "renderItem")
	private void skyglass$handLayout(LivingEntity entity, ItemStack item, ItemDisplayContext context, PoseStack pose,
			SubmitNodeCollector collector, int light, Operation<Void> original) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.visualHandEnabled || !context.firstPerson() || item.isEmpty()) {
			original.call(entity, item, context, pose, collector, light);
			return;
		}
		pose.pushPose();
		try {
			float side = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? -1 : 1;
			pose.translate(side * Math.clamp(cfg.visualHandX, -.5f, .5f), Math.clamp(cfg.visualHandY, -.5f, .5f), Math.clamp(cfg.visualHandZ, -.5f, .5f));
			float scale = Math.clamp(cfg.visualHandScale, .5f, 1.5f);
			pose.scale(scale, scale, scale);
			original.call(entity, item, context, pose, collector, light);
		} finally {
			pose.popPose();
		}
	}

	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), index = 5, argsOnly = true)
	private float skyglass$handSwing(float progress) {
		var cfg = GlassConfig.get();
		return cfg.visualHandEnabled ? progress * Math.clamp(cfg.visualHandSwing, 0f, 1f) : progress;
	}

	/** In third person only what the hand holds (world/ThirdPersonHand): your arm is in the picture already. */
	@Inject(method = "renderPlayerArm", at = @At("HEAD"), cancellable = true)
	private void skyglass$noArmInThirdPerson(CallbackInfo ci) {
		if (dev.skyglass.world.ThirdPersonHand.shown()) ci.cancel();
	}

	@Inject(method = "shouldInstantlyReplaceVisibleItem", at = @At("HEAD"), cancellable = true)
	private void skyglass$steadyHand(ItemStack was, ItemStack now, CallbackInfoReturnable<Boolean> cir) {
		if (dev.skyglass.world.Clean.sameItem(was, now)) cir.setReturnValue(true);
	}
}
// #end
