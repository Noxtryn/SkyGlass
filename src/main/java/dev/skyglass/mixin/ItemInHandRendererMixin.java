package dev.skyglass.mixin;

import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A steady hand (General > Cleaner screen): Hypixel rewrites the item in your hand all the time (a drill's fuel, cooldowns, counters),
 * and Minecraft lowers and raises the hand for every such change. The same SkyBlock item takes the old one's place at once instead.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
	@Inject(method = "shouldInstantlyReplaceVisibleItem", at = @At("HEAD"), cancellable = true)
	private void skyglass$steadyHand(ItemStack was, ItemStack now, CallbackInfoReturnable<Boolean> cir) {
		if (dev.skyglass.world.Clean.sameItem(was, now)) cir.setReturnValue(true);
	}
}
