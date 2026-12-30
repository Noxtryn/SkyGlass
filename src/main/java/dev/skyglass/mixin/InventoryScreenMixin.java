package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.sets.PlayerFigure;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The inventory's own bits: the player model has to be drawn after the glass card, and its "Crafting" label turns light. Since 26.12.2026 the model is
 * drawn by sets/PlayerFigure, as in the wardrobe: a mod that shrinks you in the world (ScaleMe) also shrank you here.
 */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
	// #mc<26.4
	@WrapOperation(method = "extractBackground",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/InventoryScreen;extractEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIIFFFLnet/minecraft/world/entity/LivingEntity;)V"))
	private void skyglass$model(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int scale, float yOffset, float mx, float my, LivingEntity entity, Operation<Void> original) {
		Runnable figure = () -> {
			if (!PlayerFigure.inventory(g, x0, y0, x1, y1, scale, yOffset, mx, my, entity)) original.call(g, x0, y0, x1, y1, scale, yOffset, mx, my, entity);
		};
		if (GlassContainers.skipBlits) GlassContainers.defer(figure);
		else figure.run();
	}

	/** 22.12.2026: the figure without a name tag or a score over it, whatever mod asked for your own name to show. */
	@org.spongepowered.asm.mixin.injection.Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;",
			at = @At("RETURN"))
	private static void skyglass$noTag(LivingEntity entity, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.client.renderer.entity.state.EntityRenderState> cir) {
		dev.skyglass.gui.PreviewTags.strip(cir.getReturnValue());
		// 22.12.2026: a mod that shrinks only the render scale (ScaleMe) made the figure too big and cut it off at the feet
		if (cir.getReturnValue() instanceof net.minecraft.client.renderer.entity.state.LivingEntityRenderState living)
			dev.skyglass.gui.PreviewTags.trueScale(living, entity.getScale());
	}
	// #end
	/* #mc26.4
	@WrapOperation(method = "extractBackground",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/social/EntityPortraitWidget;extractEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIFFLnet/minecraft/world/entity/Entity;)V"))
	private void skyglass$model(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, float scale, float yOffset, net.minecraft.world.entity.Entity entity, Operation<Void> original) {
		Runnable figure = () -> {
			// 26.4 looks at the mouse from the figure's eyes, not from the middle of its box
			if (!(entity instanceof LivingEntity you) || !PlayerFigure.inventory(g, x0, y0, x1, y1, scale, yOffset, g.mouseX(),
					g.mouseY() - (you.getBbHeight() / 2f + yOffset - you.getEyeHeight()) * scale, you)) original.call(g, x0, y0, x1, y1, scale, yOffset, entity);
		};
		if (GlassContainers.skipBlits) GlassContainers.defer(figure);
		else figure.run();
	}
	#end */

	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "extractLabels", at = @At(value = "CONSTANT", args = "intValue=-12566464"))
	private int skyglass$label(int original) {
		return GlassContainers.label((Screen) (Object) this, original);
	}
}
