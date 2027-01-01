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
		if (dev.skyglass.photo.Photo.taking()) return; // a photo shows the world as it is
		try (Gizmos.TemporaryCollection ignored = collectPerFrameRenderThreadGizmos()) {
			// what is not ESP - ways, waypoints, solvers, timers, your own casts: always
			dev.skyglass.pace.Cost.world("mining.DwarvenHelpers");
			dev.skyglass.mining.DwarvenHelpers.emit();
			dev.skyglass.pace.Cost.world("dungeon.Weirdos");
			dev.skyglass.dungeon.Weirdos.emit();
			dev.skyglass.pace.Cost.world("dungeon.BossFights");
			dev.skyglass.dungeon.BossFights.emit(); // 26.12.2026: the staff's circle, the spot behind Livid - walls hide them
			dev.skyglass.pace.Cost.world("teleport.TeleportPreview");
			dev.skyglass.teleport.TeleportPreview.emit();
			dev.skyglass.pace.Cost.world("teleport.TeleportFx");
			dev.skyglass.teleport.TeleportFx.emit();
			dev.skyglass.pace.Cost.world("events.ItemFx");
			dev.skyglass.events.ItemFx.emit();
			dev.skyglass.pace.Cost.world("nav.Navigator");
			dev.skyglass.nav.Navigator.emit();
			dev.skyglass.pace.Cost.world("events.HeavyPearls");
			dev.skyglass.events.HeavyPearls.emit();
			dev.skyglass.pace.Cost.world("nav.Waypoints");
			dev.skyglass.nav.Waypoints.emit();
			dev.skyglass.pace.Cost.world("nav.Route");
			dev.skyglass.nav.Route.emit();
			dev.skyglass.nav.RouteRecorder.emit(); // while a route is recorded: its waypoints so far
			dev.skyglass.pace.Cost.world("nav.EnigmaSouls");
			dev.skyglass.nav.EnigmaSouls.emit();
			dev.skyglass.pace.Cost.world("nav.HubRaces");
			dev.skyglass.nav.HubRaces.emit(); // 5.6: Guildford's races, the next stretch
			dev.skyglass.pace.Cost.world("race.Ghost");
			dev.skyglass.race.Ghost.emit(); // SkyGlass 7: your own best run - walls hide it
			dev.skyglass.pace.Cost.world("nav.ChickenRace");
			dev.skyglass.nav.ChickenRace.emit(); // 11.12.2026: the Chicken Race in Jerry's Workshop
			dev.skyglass.pace.Cost.world("nav.Relics");
			dev.skyglass.nav.Relics.emit(); // 6.12.2026: the Spider's Den's relics, while their guide runs
			dev.skyglass.finder.ItemFinder.emit(); // 6.12.2026: the chest of the item looked for, in the rainbow until it is opened
			dev.skyglass.pace.Cost.world("events.Diana");
			dev.skyglass.events.Diana.emit();
			dev.skyglass.events.DianaScan.emit();
			dev.skyglass.events.Diana.emitTarget();
			dev.skyglass.events.DianaMobs.emit();
			dev.skyglass.pace.Cost.world("events.EggSpots");
			dev.skyglass.events.EggSpots.emit();
			dev.skyglass.pace.Cost.world("combat.WandRadius");
			dev.skyglass.combat.WandRadius.emit();
			dev.skyglass.pace.Cost.world("mining.HollowsMap");
			dev.skyglass.mining.HollowsMap.emit();
			dev.skyglass.pace.Cost.world("combat.WhipBeam");
			dev.skyglass.combat.WhipBeam.emit();
			dev.skyglass.pace.Cost.world("combat.MobBars");
			dev.skyglass.combat.MobBars.emit(); // 5.2: health bars over mobs - not through walls
			dev.skyglass.combat.GroundItems.emit(); // 5.2: dropped items' names and worth while slaying - not through walls
			dev.skyglass.pace.Cost.world("foraging.GalateaInfo");
			dev.skyglass.foraging.GalateaInfo.emit();
			dev.skyglass.pace.Cost.world("mining.MetalDetector");
			dev.skyglass.mining.MetalDetector.emit();
			dev.skyglass.mining.BreakTimer.emit(); // 1.1.2027: the gemstone you can leave now is green
			dev.skyglass.mining.PickaxeAbility.emit(); // 15.12.2026: what a Pickobulus would hit - walls hide it
			dev.skyglass.pace.Cost.world("fishing.FishingExtras");
			dev.skyglass.fishing.FishingExtras.emit();
			dev.skyglass.pace.Cost.world("fishing.Geysers");
			dev.skyglass.fishing.Geysers.emit();
			dev.skyglass.pace.Cost.world("fishing.BobberTimer");
			dev.skyglass.fishing.BobberTimer.emit();
			dev.skyglass.pace.Cost.world("mining.HollowsSolvers");
			dev.skyglass.mining.HollowsSolvers.emit();
			dev.skyglass.garden.Greenhouse.emit();
			dev.skyglass.mining.PrecisionSpot.emit();
			dev.skyglass.fishing.ThunderSparks.emit();
			dev.skyglass.pace.Cost.world("seal.BeachView");
			dev.skyglass.seal.BeachView.emit(); // where the beach ball comes down
			dev.skyglass.pace.Cost.world("nav.GardenPests");
			dev.skyglass.nav.GardenPests.plots(); // the plots' borders
			dev.skyglass.pace.Cost.world("fishing.SeaCreatures");
			dev.skyglass.fishing.SeaCreatures.emit(); // the rings of loot share and of your totem
			// the Voidgloom's beacon: a mechanic you must act on, not an ESP (2.1: line and timer)
			dev.skyglass.pace.Cost.world("combat.Alerts");
			dev.skyglass.combat.Alerts.emit();
			// #full
			// the ESPs (2.0, world/Soft): only while the soft cheats are unlocked; in streamer mode without "always on top", so walls hide them
			if (dev.skyglass.world.Soft.on()) {
				dev.skyglass.world.Soft.inSightScope = dev.skyglass.world.Soft.sightOnly();
				try {
					dev.skyglass.pace.Cost.world("mining.MineshaftEsp");
					MineshaftEsp.emit();
					dev.skyglass.pace.Cost.world("events.FrozenTreasure");
					dev.skyglass.events.FrozenTreasure.emit();
					dev.skyglass.events.RiftFinds.emit();
					dev.skyglass.rift.RiftMarks.emit();
					dev.skyglass.pace.Cost.world("mining.PowderChests");
					dev.skyglass.mining.PowderChests.emit();
					dev.skyglass.pace.Cost.world("nav.GardenPests");
					dev.skyglass.nav.GardenPests.emit();
					dev.skyglass.pace.Cost.world("mining.HollowsStructures");
					dev.skyglass.mining.HollowsStructures.emit();
					dev.skyglass.pace.Cost.world("dungeon.DungeonEsp");
					dev.skyglass.dungeon.DungeonEsp.emit();
					dev.skyglass.pace.Cost.world("combat.SlayerHelper");
					dev.skyglass.combat.SlayerHelper.emit();
					dev.skyglass.pace.Cost.world("combat.Ghosts");
					dev.skyglass.combat.Ghosts.emit();
					dev.skyglass.pace.Cost.world("foraging.Foraging");
					dev.skyglass.foraging.Foraging.emit();
					dev.skyglass.pace.Cost.world("foraging.HuntingEsp");
					dev.skyglass.foraging.HuntingEsp.emit();
					dev.skyglass.pace.Cost.world("foraging.SafariEsp");
					dev.skyglass.foraging.SafariEsp.emit();
					dev.skyglass.pace.Cost.world("mining.ShaftPortal");
					dev.skyglass.mining.ShaftPortal.emit();
					dev.skyglass.mining.GemAim.emit();
				} finally {
					dev.skyglass.world.Soft.inSightScope = false;
				}
			}
			// #end
		} finally {
			dev.skyglass.pace.Cost.world(null);
		}
	}
}
