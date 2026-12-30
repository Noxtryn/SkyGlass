package dev.skyglass.mixin;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Rarity;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.gui.GlassTip;
import dev.skyglass.gui.GlassUi;
import java.util.List;
import com.mojang.blaze3d.pipeline.RenderPipeline; // #mc26.2
//#mc26.3 import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsExtractorMixin {
	/** 6.12.2026: in the Classic theme every text of SkyGlass's HUD has the game's shadow - there is no glass behind it. */
	@org.spongepowered.asm.mixin.injection.ModifyVariable(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V", at = @At("HEAD"), argsOnly = true)
	private boolean skyglass$hudShadow(boolean shadow) {
		return shadow || dev.skyglass.gui.Theme.hud && dev.skyglass.gui.Theme.classic();
	}

	/** The light mode: plain rectangles and gradients, whoever draws them (gui/Tone). */
	@org.spongepowered.asm.mixin.injection.ModifyVariable(method = "innerFill", at = @At("HEAD"), argsOnly = true, ordinal = 4)
	private int skyglass$tone(int argb) {
		return dev.skyglass.gui.Tone.light() ? dev.skyglass.gui.Tone.shape(argb) : argb;
	}

	@org.spongepowered.asm.mixin.injection.ModifyVariable(method = "innerFill", at = @At("HEAD"), argsOnly = true)
	private Integer skyglass$toneBelow(Integer argb) {
		return argb != null && dev.skyglass.gui.Tone.light() ? Integer.valueOf(dev.skyglass.gui.Tone.shape(argb)) : argb;
	}

	/** An item's count is written over the item: white in both modes. */
	@Inject(method = "itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V", at = @At("HEAD"))
	private void skyglass$itemsKeep(CallbackInfo ci) {
		dev.skyglass.gui.Tone.pause();
	}

	@Inject(method = "itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V", at = @At("RETURN"))
	private void skyglass$itemsKept(CallbackInfo ci) {
		dev.skyglass.gui.Tone.resume();
	}

	/** Minecraft's widgets (buttons, sliders, tabs, ...) are sprites: each is answered with its glass counterpart. */
	@Inject(method = "blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V", at = @At("HEAD"), cancellable = true) // #mc26.2
	//#mc26.3 @Inject(method = "blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V", at = @At("HEAD"), cancellable = true)
	private void skyglass$glassSprite(RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height, int color, CallbackInfo ci) {
		if (GlassContainers.skipBlits || GlassUi.sprite((GuiGraphicsExtractor) (Object) this, sprite, x, y, width, height, color)) ci.cancel();
	}

	/**
	 * The menu backgrounds and separator lines are plain textures: they get the glass tint and hairlines. The grey panel of a chest or the inventory is dropped while
	 * the glass card replaces it (8.12.2026: before, it lay under the card - the hook for it sat in another of the methods called "blit", and this is the one all
	 * of them lead to; seen without a texture pack only).
	 */
	@Inject(method = "blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIIII)V", at = @At("HEAD"), cancellable = true) // #mc26.2
	//#mc26.3 @Inject(method = "blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIIII)V", at = @At("HEAD"), cancellable = true)
	private void skyglass$glassTexture(RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v, int width, int height, int regionWidth, int regionHeight,
			int textureWidth, int textureHeight, int color, CallbackInfo ci) {
		if (GlassContainers.skipBlits || GlassUi.texture((GuiGraphicsExtractor) (Object) this, texture, x, y, width, height, color)
				|| dev.skyglass.gui.RecipeGlass.drawn((GuiGraphicsExtractor) (Object) this, texture, x, y, u, v, width, height, textureWidth, textureHeight)) ci.cancel();
	}

	/** A tooltip asked for with an item (chat hover, ...): remember its rarity colour for the background. */
	@Inject(method = "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V", at = @At("HEAD"))
	private void skyglass$itemTip(Font font, ItemStack stack, int x, int y, CallbackInfo ci) {
		GlassTip.hint = GlassConfig.get().rarityTooltips ? Rarity.colorOf(stack) : -1;
		GlassTip.stack = stack;
	}

	/**
	 * Every tooltip funnels through here: it takes over the colour and the item that were announced just before (nothing for tooltips without an item), and
	 * SkyGlass's card takes the place of its lines (tooltip/TipCards).
	 */
	@org.spongepowered.asm.mixin.injection.ModifyVariable(method = "setTooltipForNextFrameInternal", at = @At("HEAD"), argsOnly = true) // #mc26.2
	//#mc26.3= @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "setTooltipForNextFrameInternal(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;ZZ)V", at = @At("HEAD"), argsOnly = true)
	//#mc26.4 @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "setTooltipForNextFrameInternal(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;ZI)V", at = @At("HEAD"), argsOnly = true)
	private List<ClientTooltipComponent> skyglass$takeTip(List<ClientTooltipComponent> lines) {
		ItemStack stack = GlassTip.stack;
		GlassTip.rgb = GlassTip.hint;
		GlassTip.hint = -1;
		GlassTip.stack = null;
		return dev.skyglass.tooltip.TipCards.swap(lines, stack);
	}
}
