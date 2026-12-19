package dev.skyglass.mixin;

import dev.skyglass.roles.DisplayName;
import net.minecraft.client.gui.components.ComponentRenderUtils;
import net.minecraft.network.chat.FormattedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Substitute before wrapping, including server messages and chat lines replayed from history. */
@Mixin(ComponentRenderUtils.class)
abstract class ChatNameMixin {
	@ModifyVariable(method = "wrapComponents", at = @At("HEAD"), argsOnly = true)
	private static FormattedText skyglass$chatNames(FormattedText text) {
		return DisplayName.show(text);
	}
}
