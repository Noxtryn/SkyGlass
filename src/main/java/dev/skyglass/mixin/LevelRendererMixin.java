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
		boolean rec = dev.skyglass.debug.DebugLog.on; // the debug recording: which feature draws
		try (Gizmos.TemporaryCollection ignored = collectPerFrameRenderThreadGizmos()) {
			// what is not ESP - ways, waypoints, solvers, timers, your own casts: always
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.mining.DwarvenHelpers");
			dev.skyglass.mining.DwarvenHelpers.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.dungeon.Weirdos");
			dev.skyglass.dungeon.Weirdos.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.teleport.TeleportPreview");
			dev.skyglass.teleport.TeleportPreview.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.teleport.TeleportFx");
			dev.skyglass.teleport.TeleportFx.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.events.ItemFx");
			dev.skyglass.events.ItemFx.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.nav.Navigator");
			dev.skyglass.nav.Navigator.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.events.HeavyPearls");
			dev.skyglass.events.HeavyPearls.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.nav.Waypoints");
			dev.skyglass.nav.Waypoints.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.nav.Route");
			dev.skyglass.nav.Route.emit();
			dev.skyglass.nav.RouteRecorder.emit(); // while a route is recorded: its waypoints so far
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.nav.FairySouls");
			dev.skyglass.nav.FairySouls.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.nav.EnigmaSouls");
			dev.skyglass.nav.EnigmaSouls.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.nav.HubRaces");
			dev.skyglass.nav.HubRaces.emit(); // 5.6: Guildford's races, the next stretch
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.nav.ChickenRace");
			dev.skyglass.nav.ChickenRace.emit(); // 11.12.2026: the Chicken Race in Jerry's Workshop
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.nav.Relics");
			dev.skyglass.nav.Relics.emit(); // 6.12.2026: the Spider's Den's relics, while their guide runs
			dev.skyglass.finder.ItemFinder.emit(); // 6.12.2026: the chest of the item looked for, in the rainbow until it is opened
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.events.Diana");
			dev.skyglass.events.Diana.emit();
			dev.skyglass.events.DianaScan.emit();
			dev.skyglass.events.Diana.emitTarget();
			dev.skyglass.events.DianaMobs.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.events.EggSpots");
			dev.skyglass.events.EggSpots.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.combat.WandRadius");
			dev.skyglass.combat.WandRadius.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.mining.HollowsMap");
			dev.skyglass.mining.HollowsMap.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.combat.WhipBeam");
			dev.skyglass.combat.WhipBeam.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.combat.MobBars");
			dev.skyglass.combat.MobBars.emit(); // 5.2: health bars over mobs - not through walls
			dev.skyglass.combat.GroundItems.emit(); // 5.2: dropped items' names and worth while slaying - not through walls
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.foraging.GalateaInfo");
			dev.skyglass.foraging.GalateaInfo.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.mining.MetalDetector");
			dev.skyglass.mining.MetalDetector.emit();
			dev.skyglass.mining.PickaxeAbility.emit(); // 15.12.2026: what a Pickobulus would hit - walls hide it
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.fishing.FishingExtras");
			dev.skyglass.fishing.FishingExtras.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.fishing.Geysers");
			dev.skyglass.fishing.Geysers.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.fishing.BobberTimer");
			dev.skyglass.fishing.BobberTimer.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.mining.HollowsSolvers");
			dev.skyglass.mining.HollowsSolvers.emit();
			dev.skyglass.garden.Greenhouse.emit();
			dev.skyglass.mining.PrecisionSpot.emit();
			dev.skyglass.fishing.ThunderSparks.emit();
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.nav.GardenPests");
			dev.skyglass.nav.GardenPests.plots(); // the plots' borders
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.fishing.SeaCreatures");
			dev.skyglass.fishing.SeaCreatures.emit(); // the rings of loot share and of your totem
			// the Voidgloom's beacon: a mechanic you must act on, not an ESP (2.1: line and timer)
			if (rec) dev.skyglass.debug.DebugLog.scope("esp.combat.Alerts");
			dev.skyglass.combat.Alerts.emit();
			// #full
			// the ESPs (2.0, world/Soft): only while the soft cheats are unlocked; in streamer mode without "always on top", so walls hide them
			if (dev.skyglass.world.Soft.on()) {
				dev.skyglass.world.Soft.inSightScope = dev.skyglass.world.Soft.sightOnly();
				try {
					if (rec) dev.skyglass.debug.DebugLog.scope("esp.mining.MineshaftEsp");
					MineshaftEsp.emit();
					if (rec) dev.skyglass.debug.DebugLog.scope("esp.events.FrozenTreasure");
					dev.skyglass.events.FrozenTreasure.emit();
					dev.skyglass.events.RiftFinds.emit();
					dev.skyglass.rift.RiftMarks.emit();
					if (rec) dev.skyglass.debug.DebugLog.scope("esp.mining.PowderChests");
					dev.skyglass.mining.PowderChests.emit();
					if (rec) dev.skyglass.debug.DebugLog.scope("esp.nav.GardenPests");
					dev.skyglass.nav.GardenPests.emit();
					if (rec) dev.skyglass.debug.DebugLog.scope("esp.mining.HollowsStructures");
					dev.skyglass.mining.HollowsStructures.emit();
					if (rec) dev.skyglass.debug.DebugLog.scope("esp.dungeon.DungeonEsp");
					dev.skyglass.dungeon.DungeonEsp.emit();
					if (rec) dev.skyglass.debug.DebugLog.scope("esp.combat.SlayerHelper");
					dev.skyglass.combat.SlayerHelper.emit();
					if (rec) dev.skyglass.debug.DebugLog.scope("esp.combat.Ghosts");
					dev.skyglass.combat.Ghosts.emit();
					if (rec) dev.skyglass.debug.DebugLog.scope("esp.foraging.Foraging");
					dev.skyglass.foraging.Foraging.emit();
					if (rec) dev.skyglass.debug.DebugLog.scope("esp.foraging.HuntingEsp");
					dev.skyglass.foraging.HuntingEsp.emit();
					if (rec) dev.skyglass.debug.DebugLog.scope("esp.foraging.SafariEsp");
					dev.skyglass.foraging.SafariEsp.emit();
					if (rec) dev.skyglass.debug.DebugLog.scope("esp.mining.ShaftPortal");
					dev.skyglass.mining.ShaftPortal.emit();
				} finally {
					dev.skyglass.world.Soft.inSightScope = false;
				}
			}
			// #end
		} finally {
			if (rec) dev.skyglass.debug.DebugLog.scope(null);
		}
	}
}
