package dev.skyglass.mixin;
import dev.skyglass.combat.Cooldowns;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.debug.DebugProbe;
import dev.skyglass.garden.FarmIcons;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.hud.GifHud;
import dev.skyglass.hud.HudCards;
import dev.skyglass.inventory.SlotMarks;
import dev.skyglass.mining.MetalDetector;

import dev.skyglass.board.BoardOverlay;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardTracker;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Rarity;
import dev.skyglass.events.DianaRoll;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline; // #mc26.2
//#mc26.3 import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.HudBars;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.contextualbar.ContextualBar;
import net.minecraft.client.gui.contextualbar.ExperienceBar;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Swaps vanilla's sidebar for the glass scoreboard (when it is on and has something to show). */
@Mixin(Hud.class)
public abstract class HudMixin {
	/** Both ways the server can send an action bar line (system chat with the overlay flag, or the action bar packet) end up here. */
	@Inject(method = "setOverlayMessage", at = @At("HEAD"))
	private void skyglass$actionBar(Component message, boolean animate, CallbackInfo ci) {
		try {
			if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugProbe.actionBar(message);
			HudBars.onActionBar(message);
			dev.skyglass.mining.MetalDetector.onActionBar(message.getString());
			if (!BoardReader.isDemo()) BoardTracker.onMessage(message.getString(), true);
		} catch (Throwable dbgEx) {
			dev.skyglass.debug.DebugLog.error("mixin.HudMixin:39", dbgEx);
			// a strange line must never break the HUD
		}
	}

	/** The rarity tile behind the item of a hotbar / off-hand slot (drawn before the item, so the item stays on top). */
	@Inject(method = "extractSlot", at = @At("HEAD"))
	private void skyglass$rarity(GuiGraphicsExtractor graphics, int x, int y, DeltaTracker deltaTracker, Player player, ItemStack stack, int seed, CallbackInfo ci) {
		if (GlassConfig.get().rarityHotbar) Rarity.paint(graphics, stack, x - 1, y - 1, 18, 18);
	}

	/** The cooldown shade over a hotbar item (drawn after it). */
	@Inject(method = "extractSlot", at = @At("TAIL"))
	private void skyglass$cooldown(GuiGraphicsExtractor graphics, int x, int y, DeltaTracker deltaTracker, Player player, ItemStack stack, int seed, CallbackInfo ci) {
		dev.skyglass.combat.Cooldowns.paint(graphics, stack, x, y);
		dev.skyglass.inventory.SlotMarks.fuel(graphics, stack, x, y); // a drill's fuel as a thin bar
		dev.skyglass.inventory.SlotMarks.charges(graphics, stack, x, y); // an item's charges, the same way
		dev.skyglass.garden.FarmIcons.onTool(graphics, stack, x, y); // 6.12.2026: a farming tool's crop, small in the corner
	}

	/** 25.12.2026: in third person FancyCrosshair's design where ScaleMe shows a crosshair (gui/CrosshairBridge). Around the whole method: the other mod ends it at its start. */
	@WrapMethod(method = "extractCrosshair")
	private void skyglass$crosshair(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, Operation<Void> original) {
		boolean ours = dev.skyglass.gui.CrosshairBridge.begin();
		try {
			original.call(graphics, deltaTracker); // #mc<26.4
			//#mc26.4 original.call(graphics);
		} finally {
			if (ours) dev.skyglass.gui.CrosshairBridge.end();
		}
	}

	/** The hotbar bar, its selection mark and the off-hand card as glass. */
	@WrapOperation(method = "extractItemHotbar",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V")) // #mc26.2
			//#mc26.3 at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void skyglass$hotbar(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier id, int x, int y, int w, int h, Operation<Void> original) {
		GlassConfig cfg = GlassConfig.get();
		String path = cfg.glassHotbar && !dev.skyglass.gui.Theme.classic() ? id.getPath() : ""; // Classic: Minecraft's own hotbar
		int r = Math.max(4, Math.min(cfg.cornerRadius, 8));
		switch (path) {
			case "hud/hotbar" -> { // the bar and its nine wells as one element
				dev.skyglass.gui.Glass.begin();
				try {
					GlassKit.pane(g, x, y, w, h, r);
					for (int i = 0; i < 9; i++) GlassKit.tile(g, x + 2 + i * 20, y + 2, 18, 18, 3);
				} finally {
					dev.skyglass.gui.Glass.end(g);
				}
			}
			case "hud/hotbar_selection" -> GlassKit.ring(g, x + 1, y + 1, 22, 22, 4, cfg.accent);
			case "hud/hotbar_offhand_left" -> {
				GlassKit.pane(g, x, y + 1, 24, 22, r);
				GlassKit.tile(g, x + 2, y + 3, 18, 18, 3);
			}
			case "hud/hotbar_offhand_right" -> {
				GlassKit.pane(g, x + 5, y + 1, 24, 22, r);
				GlassKit.tile(g, x + 9, y + 3, 18, 18, 3);
			}
			default -> original.call(g, pipeline, id, x, y, w, h);
		}
	}

	/** The hotbar and inventory HUD use the same loot snapshot for this frame. */
	@Inject(method = "extractHotbarAndDecorations", at = @At("HEAD"))
	private void skyglass$prepareLoot(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
		DianaRoll.prepareHud(Minecraft.getInstance());
	}

	@WrapOperation(method = "extractItemHotbar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;getItem(I)Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack skyglass$hotbarItem(Inventory inventory, int slot, Operation<ItemStack> original) {
		return DianaRoll.hudItem(inventory, slot, original.call(inventory, slot));
	}

	/** The three layers above the hotbar: experience, and health + mana over it. */
	@Inject(method = "extractHotbarAndDecorations", at = @At("TAIL"))
	private void skyglass$bars(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
		HudBars.renderAll(graphics);
	}

	/** SkyBlock's own action bar is gone while the glass bars are on (see HudBars.hidesActionBar). */
	@Inject(method = "extractOverlayMessage", at = @At("HEAD"), cancellable = true)
	private void skyglass$noActionBar(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
		if (HudBars.hidesActionBar()) ci.cancel();
	}

	/** With the inventory panel on, the name of the selected item pops up above it instead of inside it. */
	@WrapOperation(method = "extractHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractSelectedItemName(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
	private void skyglass$itemName(Hud self, GuiGraphicsExtractor g, Operation<Void> original) {
		Player player = Minecraft.getInstance().player;
		if (player != null) {
			Inventory inventory = player.getInventory();
			ItemStack selected = inventory.getSelectedItem();
			if (!selected.isEmpty() && DianaRoll.hudItem(inventory, inventory.getSelectedSlot(), selected).isEmpty()) return;
		}
		if (!HudBars.inventoryShown()) {
			original.call(self, g);
			return;
		}
		g.pose().pushMatrix();
		try {
			g.pose().translate(0f, -(HudBars.INV_H + HudBars.INV_GAP));
			original.call(self, g);
		} finally {
			g.pose().popMatrix();
		}
	}

	// vanilla's armour, hearts and food (air bubbles stay) while the glass bars are on
	@WrapOperation(method = "extractPlayerHealth", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractArmor(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/entity/player/Player;IIII)V"))
	private static void skyglass$noArmor(GuiGraphicsExtractor g, Player p, int a, int b, int c, int d, Operation<Void> original) {
		if (!HudBars.active()) original.call(g, p, a, b, c, d);
	}

	@WrapOperation(
		method = "extractPlayerHealth",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/Hud;extractHearts(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/entity/player/Player;IIIIFIIIZ)V"
		)
	)
	private void skyglass$noHearts(
		Hud self, GuiGraphicsExtractor g, Player p, int a, int b, int c, int d, float e, int f, int h, int i, boolean j, Operation<Void> original
	) {
		if (!GlassConfig.get().hudBars) {
			original.call(new Object[]{self, g, p, a, b, c, d, e, f, h, i, j});
		}
	}

	@WrapOperation(method = "extractPlayerHealth", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractFood(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/entity/player/Player;II)V"))
	private void skyglass$noFood(Hud self, GuiGraphicsExtractor g, Player p, int a, int b, Operation<Void> original) {
		if (!HudBars.active()) original.call(self, g, p, a, b);
	}

	// vanilla's experience bar (the jump and locator bars stay) and its level number
	// #mc<26.4
	@WrapOperation(method = "extractHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"))
	private void skyglass$noXpBack(ContextualBar bar, GuiGraphicsExtractor g, DeltaTracker dt, Operation<Void> original) {
		if (!(bar instanceof ExperienceBar && HudBars.active())) original.call(bar, g, dt);
	}

	@WrapOperation(method = "extractHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"))
	private void skyglass$noXpFront(ContextualBar bar, GuiGraphicsExtractor g, DeltaTracker dt, Operation<Void> original) {
		if (!(bar instanceof ExperienceBar && HudBars.active())) original.call(bar, g, dt);
	}
	// #end
	/* #mc26.4
	@WrapOperation(method = "extractHotbarAndDecorations", at = {
			@At(value = "INVOKE", target = "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"),
			@At(value = "INVOKE", target = "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V")})
	private void skyglass$noXp(ContextualBar bar, GuiGraphicsExtractor g, Operation<Void> original) {
		if (!(bar instanceof ExperienceBar && HudBars.active())) original.call(bar, g);
	}
	#end */

	@WrapOperation(method = "extractHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractExperienceLevel(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;I)V"))
	private void skyglass$noXpLevel(GuiGraphicsExtractor g, Font font, int level, Operation<Void> original) {
		if (!HudBars.active()) original.call(g, font, level);
	}

	@Inject(method = "extractScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void skyglass$board(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.frame();
		dev.skyglass.pace.Cost.frame();
		dev.skyglass.pace.Brake.frame(Minecraft.getInstance());
		dev.skyglass.hud.HudCards.render(graphics);
		if (dev.skyglass.hud.HudCards.board(graphics)) ci.cancel();
	}

	/** The debug recording: the titles and subtitles the server sends. */
	@Inject(method = "setTitle", at = @At("HEAD"))
	private void skyglass$debugTitle(Component title, CallbackInfo ci) {
		dev.skyglass.rift.RiftRun.title(title);
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugProbe.title("title", title);
	}

	@Inject(method = "setSubtitle", at = @At("HEAD"))
	private void skyglass$debugSubtitle(Component subtitle, CallbackInfo ci) {
		dev.skyglass.rift.RiftRun.title(subtitle);
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugProbe.title("sub", subtitle);
	}

	/** The vanilla status effect icons (SkyBlock shows its effects elsewhere). */
	@Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
	private void skyglass$noEffects(net.minecraft.client.gui.GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker delta, CallbackInfo ci) {
		if (dev.skyglass.config.GlassConfig.get().hideEffects) ci.cancel();
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"), order = 1500)
	private void skyglass$gifOverlay(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
		if (!((Hud)(Object)this).isHidden()) {
			GifHud.render(graphics);
			dev.skyglass.hud.StreamBreak.render(graphics);
		}
	}
}
