package dev.skyglass.mixin;

import dev.skyglass.mining.MineshaftEsp;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.gizmos.Gizmos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	@Shadow
	public abstract Gizmos.TemporaryCollection collectPerFrameRenderThreadGizmos();

	/** The ESP boxes are gizmos of this frame: they are added right before vanilla turns the collected gizmos into draw calls (always on top = through walls). */
	@Inject(method = "finalizeGizmoCollection", at = @At("HEAD"))
	private void skyglass$esp(CallbackInfo ci) {
		try (Gizmos.TemporaryCollection ignored = collectPerFrameRenderThreadGizmos()) {
			MineshaftEsp.emit();
			dev.skyglass.mining.OreEsp.emit();
			dev.skyglass.mining.DwarvenHelpers.emit();
			dev.skyglass.dungeon.Weirdos.emit();
			dev.skyglass.teleport.TeleportPreview.emit();
			dev.skyglass.mining.PowderChests.emit();
			dev.skyglass.nav.Navigator.emit();
			dev.skyglass.nav.Waypoints.emit();
			dev.skyglass.nav.FairySouls.emit();
			dev.skyglass.nav.GardenPests.emit();
			dev.skyglass.mining.HollowsMap.emit();
			dev.skyglass.mining.HollowsStructures.emit();
			dev.skyglass.combat.Alerts.emit();
			dev.skyglass.dungeon.DungeonEsp.emit();
			dev.skyglass.combat.SlayerHelper.emit();
			dev.skyglass.combat.Ghosts.emit();
			dev.skyglass.foraging.Foraging.emit();
			dev.skyglass.foraging.HuntingEsp.emit();
			dev.skyglass.foraging.SafariEsp.emit();
			dev.skyglass.foraging.GalateaInfo.emit();
			dev.skyglass.mining.MetalDetector.emit();
			dev.skyglass.fishing.SeaCreatures.emit();
			dev.skyglass.fishing.FishingExtras.emit();
			dev.skyglass.fishing.Geysers.emit();
			dev.skyglass.mining.HollowsSolvers.emit();
			dev.skyglass.mining.ShaftPortal.emit();
		}
	}
}
