package dev.skyglass.mixin;

/* #mc26.3
import dev.skyglass.data.ItemLock;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The drop key does nothing while the item in your hand is locked (26.3: dropping moved here from LocalPlayer, see LocalPlayerMixin).
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
	@Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
	private void skyglass$keepLocked(LocalPlayer player, boolean all, CallbackInfo ci) {
		if (ItemLock.locked(player.getInventory().getSelectedItem())) {
			ItemLock.refused();
			ci.cancel();
		}
	}
}
#end */
