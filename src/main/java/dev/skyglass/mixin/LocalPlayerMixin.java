package dev.skyglass.mixin;

// #mc26.2
import dev.skyglass.data.ItemLock;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The drop key does nothing while the item in your hand is locked (see {@link ItemLock}). */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
	@Inject(method = "drop", at = @At("HEAD"), cancellable = true)
	private void skyglass$keepLocked(boolean all, CallbackInfoReturnable<Boolean> cir) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		if (ItemLock.locked(self.getInventory().getSelectedItem())) {
			ItemLock.refused();
			cir.setReturnValue(false);
		}
	}
}
// #end
