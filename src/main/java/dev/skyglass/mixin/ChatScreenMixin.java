package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyglass.chat.GlassChat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The channel tabs of the glass chat live on the chat screen: they get opened/closed with it, clicked, and the input bar is glass. */
@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
	@Shadow
	protected EditBox input;

	@Inject(method = "init", at = @At("TAIL"))
	private void skyglass$opened(CallbackInfo ci) {
		GlassChat.screenOpened();
	}

	@Inject(method = "removed", at = @At("HEAD"))
	private void skyglass$closed(CallbackInfo ci) {
		GlassChat.screenClosed();
	}

	@Inject(method = "mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z", at = @At("HEAD"), cancellable = true)
	private void skyglass$tabs(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		if (GlassChat.copy(dev.skyglass.util.Mc.button(event), event.hasControlDownWithQuirk()) || GlassChat.click(event.x(), event.y(), dev.skyglass.util.Mc.button(event))) cir.setReturnValue(true);
	}

	@WrapOperation(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", // #mc<26.4
	//#mc26.4 @WrapOperation(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
	private void skyglass$inputBar(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
		if (GlassChat.enabled()) {
			int[] box = GlassChat.drawInputBar(graphics, Minecraft.getInstance().font, x0, y0, x1, y1);
			// the typing area lies inside the bar: it starts a little right of the bar's left edge and ends where the bar (and the channel label) does
			int left = box[0] + 7;
			input.setX(left);
			input.setWidth(Math.max(40, box[1] - 5 - box[2] - left));
		} else {
			original.call(graphics, x0, y0, x1, y1, color);
		}
	}
}
