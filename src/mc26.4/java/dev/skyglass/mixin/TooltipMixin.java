package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.skyglass.board.BoardReader;
import net.minecraft.client.gui.components.Tooltip;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 26.4 wraps the lines of an item at 170 pixels unless the server says not to. SkyBlock's lore comes in lines that are made to fit, and so are the ones SkyGlass
 * adds: on Hypixel they stay as they are, as until 26.3.
 */
@Mixin(Tooltip.class)
public abstract class TooltipMixin {
	@ModifyExpressionValue(method = "createForItem(Ljava/util/List;Lnet/minecraft/network/chat/Component;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/client/gui/components/Tooltip;",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/component/TooltipDisplay;splitLines()Z"))
	private static boolean skyglass$ownLines(boolean split) {
		return split && !BoardReader.onHypixel();
	}
}
