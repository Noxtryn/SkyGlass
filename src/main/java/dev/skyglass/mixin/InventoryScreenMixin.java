package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyglass.gui.GlassContainers;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** The inventory's own bits: the player model has to be drawn after the glass card, and its "Crafting" label turns light. */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
	@WrapOperation(method = "extractBackground",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/InventoryScreen;extractEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIIFFFLnet/minecraft/world/entity/LivingEntity;)V"))
	private void skyglass$model(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int scale, float yOffset, float mx, float my, LivingEntity entity, Operation<Void> original) {
		if (GlassContainers.skipBlits) GlassContainers.defer(() -> original.call(g, x0, y0, x1, y1, scale, yOffset, mx, my, entity));
		else original.call(g, x0, y0, x1, y1, scale, yOffset, mx, my, entity);
	}

	@ModifyConstant(method = "extractLabels", constant = @Constant(intValue = -12566464))
	private int skyglass$label(int original) {
		return GlassContainers.label((Screen) (Object) this, original);
	}
}
