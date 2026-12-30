package dev.skyglass.mixin;

/* #mc26.3
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyglass.config.GlassConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The hand in Minecraft 26.3 (Visuals > Hand; in 26.2 this is in ItemInHandRendererMixin). 26.3 draws the hands from render states:
// submitArmWithItem has one more argument in front, so the swing is its sixth (index 6); and the item is handed over as a finished
// ItemStackRenderState, so its place and size are set around that hand-over (the same spot as renderItem in 26.2: after the arm's
// own movement, before the item's model).
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonRendererMixin {
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), index = 6, argsOnly = true)
	private float skyglass$handSwing(float progress) {
		var cfg = GlassConfig.get();
		return cfg.visualHandEnabled ? progress * Math.clamp(cfg.visualHandSwing, 0f, 1f) : progress;
	}

	@WrapOperation(method = "submitArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
	private void skyglass$handLayout(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, int outline,
			Operation<Void> original, @Local(argsOnly = true) InteractionHand hand) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.visualHandEnabled) {
			original.call(item, pose, collector, light, overlay, outline);
			return;
		}
		pose.pushPose();
		try {
			boolean right = (Minecraft.getInstance().options.mainHand().get() == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
			float side = right ? 1 : -1;
			pose.translate(side * Math.clamp(cfg.visualHandX, -.5f, .5f), Math.clamp(cfg.visualHandY, -.5f, .5f), Math.clamp(cfg.visualHandZ, -.5f, .5f));
			float scale = Math.clamp(cfg.visualHandScale, .5f, 1.5f);
			pose.scale(scale, scale, scale);
			original.call(item, pose, collector, light, overlay, outline);
		} finally {
			pose.popPose();
		}
	}

	// In third person only what the hand holds (world/ThirdPersonHand): your arm is in the picture already.
	@Inject(method = "renderPlayerArm", at = @At("HEAD"), cancellable = true)
	private void skyglass$noArmInThirdPerson(CallbackInfo ci) {
		if (dev.skyglass.world.ThirdPersonHand.shown()) ci.cancel();
	}
}
#end */
