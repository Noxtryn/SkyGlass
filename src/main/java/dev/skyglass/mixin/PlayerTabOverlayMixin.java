package dev.skyglass.mixin;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.GlassTab;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces the vanilla tab list drawing by the glass card (see {@link GlassTab}). */
@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin implements GlassTab.Access {
	@Shadow
	@Final
	private Minecraft minecraft;
	@Shadow
	private Component header;
	@Shadow
	private Component footer;
	@Shadow
	private boolean visible;

	@Shadow
	@Final
	private static Comparator<PlayerInfo> PLAYER_COMPARATOR;

	@Shadow
	protected abstract List<PlayerInfo> getPlayerInfos();

	@Shadow
	public abstract Component getNameForDisplay(PlayerInfo info);

	@Shadow
	protected abstract void extractPingIcon(GuiGraphicsExtractor graphics, int width, int x, int y, PlayerInfo info);

	@Override
	public List<PlayerInfo> skyglass$infos() {
		// vanilla stops at 80 entries (four columns); SkyBlock sends up to 100 (a fifth column, e.g. "Upgrades")
		if (minecraft.player == null) return getPlayerInfos();
		return minecraft.player.connection.getListedOnlinePlayers().stream().sorted(PLAYER_COMPARATOR).limit(120).toList();
	}

	@Override
	public Component skyglass$name(PlayerInfo info) {
		return getNameForDisplay(info);
	}

	@Override
	public void skyglass$ping(GuiGraphicsExtractor graphics, int width, int x, int y, PlayerInfo info) {
		extractPingIcon(graphics, width, x, y, info);
	}

	/** Your effects stand in the footer: read whenever it comes, for the board's effects row (board/Effects). */
	@Inject(method = "setFooter", at = @At("HEAD"), require = 0)
	private void skyglass$footer(Component footer, CallbackInfo ci) {
		try {
			dev.skyglass.board.Effects.onFooter(footer);
		} catch (RuntimeException dbgEx) {
			dev.skyglass.debug.DebugLog.error("mixin.PlayerTabOverlayMixin:69", dbgEx);
			// a strange footer must never break the tab list
		}
	}

	@Inject(method = "setVisible", at = @At("HEAD"))
	private void skyglass$shown(boolean show, CallbackInfo ci) {
		if (show && !visible) GlassTab.opened();
	}

	@Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;ILnet/minecraft/world/scores/Scoreboard;Lnet/minecraft/world/scores/Objective;)V", // #mc<26.4
	//#mc26.4 @Inject(method = "extractContents(Lnet/minecraft/client/gui/GuiGraphicsExtractor;ILnet/minecraft/world/scores/Scoreboard;Lnet/minecraft/world/scores/Objective;)V",
			at = @At("HEAD"), cancellable = true)
	private void skyglass$glass(GuiGraphicsExtractor graphics, int width, Scoreboard scoreboard, Objective objective, CallbackInfo ci) {
		if (!GlassConfig.get().tabGlass) return;
		int was = dev.skyglass.gui.Theme.classic() ? dev.skyglass.gui.Letters.beginGame() : dev.skyglass.gui.Letters.beginCard(); // 6.12.2026: in the same letters as the HUD
		try {
			GlassTab.render(graphics, width, minecraft, this, header, footer, scoreboard, objective);
		} finally {
			dev.skyglass.gui.Letters.end(was);
		}
		ci.cancel();
	}
}
