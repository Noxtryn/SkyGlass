package dev.skyglass.mixin;

/* #mc26.3
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// A steady hand in Minecraft 26.3 (General > Cleaner screen; in 26.2 this is in ItemInHandRendererMixin): Hypixel rewrites the item in
// your hand all the time, and Minecraft lowers and raises the hand for every such change. The same SkyBlock item takes the old one's
// place at once instead. 26.3 keeps the hands' state in FirstPersonHandsAndItems.
@Mixin(FirstPersonHandsAndItems.class)
public abstract class FirstPersonHandsMixin {
	@Inject(method = "shouldInstantlyReplaceVisibleItem", at = @At("HEAD"), cancellable = true)
	private void skyglass$steadyHand(ItemStack was, ItemStack now, LocalPlayer player, CallbackInfoReturnable<Boolean> cir) {
		if (dev.skyglass.world.Clean.sameItem(was, now)) cir.setReturnValue(true);
	}
}
#end */
