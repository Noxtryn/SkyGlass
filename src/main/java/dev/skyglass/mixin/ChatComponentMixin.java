package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyglass.chat.GlassChat;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Hooks the vanilla chat: counts incoming messages for the tabs and lets the glass chat wrap how a frame is drawn. */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin implements dev.skyglass.chat.ChatPipeline.Access {
	private static final String PRIVATE_RENDER = "Lnet/minecraft/client/gui/components/ChatComponent;extractRenderState("
			+ "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V";

	@Shadow
	@Final
	private List<GuiMessage.Line> trimmedMessages;
	@Shadow
	@Final
	private List<GuiMessage> allMessages;

	@Shadow
	private void addMessage(Component content, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag) {
	}

	@Shadow
	private void refreshTrimmedMessages() {
	}

	@Override
	public void skyglass$add(Component c, MessageSignature sig, GuiMessageSource src, GuiMessageTag tag) {
		addMessage(c, sig, src, tag);
	}

	@Override
	public List<GuiMessage> skyglass$all() {
		return allMessages;
	}

	@Override
	public void skyglass$refresh() {
		refreshTrimmedMessages();
	}

	/** Filter, reward-block compacting and the duplicate counter (see ChatPipeline). */
	@Inject(method = "addMessage", at = @At("HEAD"), cancellable = true)
	private void skyglass$pipeline(Component content, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag, CallbackInfo ci) {
		if (dev.skyglass.chat.ChatPipeline.onAdd(this, content, signature, source, tag)) ci.cancel();
	}

	@Inject(method = "addMessage", at = @At("TAIL"))
	private void skyglass$added(Component content, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag, CallbackInfo ci) {
		dev.skyglass.chat.ChatPipeline.afterAdd(this, content);
	}
	@Shadow
	private int chatScrollbarPos;

	@Shadow
	protected abstract int getWidth();

	@Shadow
	protected abstract double getScale();

	@Shadow
	protected abstract int getLineHeight();

	@Shadow
	public abstract int getLinesPerPage();

	@Unique
	private GuiGraphicsExtractor skyglass$graphics;
	@Unique
	private Font skyglass$font;
	@Unique
	private int skyglass$mouseX;
	@Unique
	private int skyglass$mouseY;

	/** 5.2: while your chat peek key is held (no screen open), the chat shows its lines as when it is open. */
	@org.spongepowered.asm.mixin.injection.ModifyVariable(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
			at = @At("HEAD"), argsOnly = true)
	private ChatComponent.DisplayMode skyglass$peek(ChatComponent.DisplayMode mode) {
		return mode == ChatComponent.DisplayMode.BACKGROUND && dev.skyglass.chat.ShortCoins.peek() ? ChatComponent.DisplayMode.FOREGROUND : mode;
	}

	@Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
			at = @At("HEAD"))
	private void skyglass$capture(GuiGraphicsExtractor graphics, Font font, int guiTicks, int mouseX, int mouseY,
			ChatComponent.DisplayMode mode, boolean insertionClickMode, CallbackInfo ci) {
		GlassChat.sync();
		skyglass$graphics = graphics;
		skyglass$font = font;
		skyglass$mouseX = mouseX;
		skyglass$mouseY = mouseY;
	}

	@WrapOperation(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
			at = @At(value = "INVOKE", target = PRIVATE_RENDER))
	private void skyglass$wrapDraw(ChatComponent self, ChatComponent.ChatGraphicsAccess access, int guiHeight, int guiTicks,
			ChatComponent.DisplayMode mode, Operation<Void> original) {
		if (!GlassChat.enabled() || skyglass$graphics == null) {
			original.call(self, access, guiHeight, guiTicks, mode);
			return;
		}
		ChatComponent.ChatGraphicsAccess glass = GlassChat.wrapDraw(access, mode, skyglass$graphics, skyglass$font, skyglass$mouseX,
				skyglass$mouseY, guiHeight, guiTicks, getScale(), getWidth(), getLineHeight(), getLinesPerPage(), chatScrollbarPos,
				trimmedMessages);
		original.call(self, glass, guiHeight, guiTicks, mode);
		GlassChat.finish(skyglass$graphics, skyglass$font, glass);
	}

	@WrapOperation(method = "captureClickableText", at = @At(value = "INVOKE", target = PRIVATE_RENDER))
	private void skyglass$wrapClick(ChatComponent self, ChatComponent.ChatGraphicsAccess access, int guiHeight, int guiTicks,
			ChatComponent.DisplayMode mode, Operation<Void> original) {
		original.call(self, GlassChat.wrapClick(access, mode), guiHeight, guiTicks, mode);
	}

	@Inject(method = "clearMessages", at = @At("HEAD"))
	private void skyglass$cleared(boolean clearHistory, CallbackInfo ci) {
		GlassChat.reset();
		dev.skyglass.chat.ChatPipeline.reset();
	}
}
