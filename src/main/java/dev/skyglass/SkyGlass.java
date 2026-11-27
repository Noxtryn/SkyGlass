package dev.skyglass;

import dev.skyglass.config.GlassConfig;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SkyGlass implements ClientModInitializer {
	public static final String MOD_ID = "skyglass";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitializeClient() {
		GlassConfig.load();
		dev.skyglass.overlay.OverlayManager.init();
		SkyGlassCommands.init();
		dev.skyglass.board.BoardHooks.init();
		dev.skyglass.mining.MineshaftEsp.init();
		dev.skyglass.fishing.SeaCreatures.init();
		dev.skyglass.fishing.Trophies.init();
		dev.skyglass.chat.ChatSuggest.init();
		dev.skyglass.combat.Alerts.init();
		dev.skyglass.data.ItemLock.init();
		dev.skyglass.hud.PetHud.init();
		dev.skyglass.mining.CorpseProfit.init();
		dev.skyglass.data.Keybinds.init();
		dev.skyglass.planner.Ironman.init();
		dev.skyglass.combat.Ghosts.init();
		dev.skyglass.garden.Visitors.init();
		dev.skyglass.teleport.SmoothTeleport.init();
		dev.skyglass.world.LavaTint.init();
		dev.skyglass.combat.Cooldowns.init();
		dev.skyglass.fishing.FishingExtras.init();
		dev.skyglass.inventory.ReforgeHelper.init();
		dev.skyglass.events.ChocolateFactory.init();
		dev.skyglass.events.RiftTime.init();
		dev.skyglass.inventory.Experiments.init();
		dev.skyglass.garden.FarmingHud.init();
		dev.skyglass.dungeon.DungeonEsp.init();
		dev.skyglass.combat.SlayerHelper.init();
		dev.skyglass.foraging.Foraging.init();
		dev.skyglass.foraging.HuntingEsp.init();
		dev.skyglass.combat.MobEsp.init();
		dev.skyglass.events.CrimsonAlerts.init();
		dev.skyglass.data.Sacks.init();
		dev.skyglass.dungeon.RewardChest.init();
		dev.skyglass.mining.MiningFx.init();
		dev.skyglass.combat.DamageNumbers.init();
		dev.skyglass.mining.PowderChests.init();
		dev.skyglass.data.Enchants.init();
		dev.skyglass.data.Prices.init();
		dev.skyglass.data.EnchantColors.init();
		dev.skyglass.data.PriceTooltip.init();
		dev.skyglass.gui.SignHelper.init();
		dev.skyglass.data.Museum.init();
		dev.skyglass.events.EventPanel.init();
		dev.skyglass.nav.Navigator.init();
		dev.skyglass.nav.Waypoints.init();
		dev.skyglass.nav.FairySouls.init();
		dev.skyglass.nav.GardenPests.init();
		dev.skyglass.nav.Areas.init();
		dev.skyglass.mining.HollowsMap.init();
		dev.skyglass.mining.CommissionGuide.init();
		dev.skyglass.mining.BlockGlow.init();
		dev.skyglass.track.Tracker.init();
		dev.skyglass.data.ChestValue.init();
		dev.skyglass.mining.HollowsSolvers.init();
		dev.skyglass.mining.ShaftPortal.init();
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> dev.skyglass.chat.ChatPipeline.tick());
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(DemoScreens::tick);
		LOGGER.info("SkyGlass {} loaded", version());
	}

	/** The version of the jar that is actually running (shown in the settings, so a stale copy in mods/ is easy to spot). */
	public static String version() {
		return net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(MOD_ID)
				.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?");
	}
}
