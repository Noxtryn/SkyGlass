package dev.skyglass;
import dev.skyglass.pace.Beat;
import dev.skyglass.ai.AgentPet;
import dev.skyglass.ai.AiNotify;
import dev.skyglass.ai.PetSpeech;
import dev.skyglass.ai.PetVoice;
import dev.skyglass.board.BestiaryHud;
import dev.skyglass.board.Bits;
import dev.skyglass.board.BoardHooks;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Effects;
import dev.skyglass.board.ModApi;
import dev.skyglass.board.OtherEffects;
import dev.skyglass.chat.Aliases;
import dev.skyglass.chat.ChatPipeline;
import dev.skyglass.chat.ChatRules;
import dev.skyglass.chat.ChatSuggest;
import dev.skyglass.chat.WarpRetry;
import dev.skyglass.combat.AbilitySwing;
import dev.skyglass.combat.Alerts;
import dev.skyglass.combat.Arachne;
import dev.skyglass.combat.Cooldowns;
import dev.skyglass.combat.DamageNumbers;
import dev.skyglass.combat.Ghosts;
import dev.skyglass.combat.GroundItems;
import dev.skyglass.combat.MiniTag;
import dev.skyglass.combat.MobBars;
import dev.skyglass.combat.MobEsp;
import dev.skyglass.combat.QuiverWarn;
import dev.skyglass.combat.SlayerHelper;
import dev.skyglass.combat.WhipBeam;
import dev.skyglass.data.ChestValue;
import dev.skyglass.data.EnchantColors;
import dev.skyglass.data.Enchants;
import dev.skyglass.data.HypixelApi;
import dev.skyglass.data.ItemExtras;
import dev.skyglass.data.ItemLock;
import dev.skyglass.data.Keybinds;
import dev.skyglass.data.Museum;
import dev.skyglass.data.PageStore;
import dev.skyglass.data.PriceTooltip;
import dev.skyglass.data.Prices;
import dev.skyglass.data.Sacks;
import dev.skyglass.data.UpdateCheck;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.desert.GlowingMushrooms;
import dev.skyglass.desert.PeltGuide;
import dev.skyglass.dungeon.DungeonEsp;
import dev.skyglass.dungeon.RewardChest;
import dev.skyglass.dungeon.Weirdos;
import dev.skyglass.events.ChocolateFactory;
import dev.skyglass.events.CrimsonAlerts;
import dev.skyglass.events.Diana;
import dev.skyglass.events.DianaMobs;
import dev.skyglass.events.EggSpots;
import dev.skyglass.events.EventNotes;
import dev.skyglass.events.EventPanel;
import dev.skyglass.events.EventReminders;
import dev.skyglass.events.FrozenTreasure;
import dev.skyglass.events.HeavyPearls;
import dev.skyglass.events.ReadyAgain;
import dev.skyglass.events.Reminders;
import dev.skyglass.events.RiftFinds;
import dev.skyglass.events.RiftTime;
import dev.skyglass.finder.IslandChests;
import dev.skyglass.finder.ItemFinder;
import dev.skyglass.fishing.BiteRing;
import dev.skyglass.fishing.BobberTimer;
import dev.skyglass.fishing.FishingAlerts;
import dev.skyglass.fishing.FishingExtras;
import dev.skyglass.fishing.HookLog;
import dev.skyglass.fishing.SeaCreatures;
import dev.skyglass.fishing.ThunderSparks;
import dev.skyglass.fishing.Trophies;
import dev.skyglass.foraging.Foraging;
import dev.skyglass.foraging.ForagingSpots;
import dev.skyglass.foraging.GalateaInfo;
import dev.skyglass.foraging.HuntingBox;
import dev.skyglass.foraging.HuntingEsp;
import dev.skyglass.foraging.SafariEsp;
import dev.skyglass.foraging.SafariGuide;
import dev.skyglass.foraging.SafariRun;
import dev.skyglass.foraging.ShardExport;
import dev.skyglass.foraging.ShardNeeds;
import dev.skyglass.garden.ComposterCard;
import dev.skyglass.garden.ContestTimes;
import dev.skyglass.garden.CropMilestones;
import dev.skyglass.garden.FarmKeys;
import dev.skyglass.garden.FarmLuck;
import dev.skyglass.garden.FarmingHud;
import dev.skyglass.garden.GardenAlerts;
import dev.skyglass.garden.GardenHud;
import dev.skyglass.garden.Greenhouse;
import dev.skyglass.garden.JacobContest;
import dev.skyglass.garden.LaneEnd;
import dev.skyglass.garden.Loadouts;
import dev.skyglass.garden.Visitors;
import dev.skyglass.gui.AmmoCount;
import dev.skyglass.gui.Letters;
import dev.skyglass.gui.SignHelper;
import dev.skyglass.gui.TipScroll;
import dev.skyglass.gui.Titles;
import dev.skyglass.gui.UnderTooltip;
import dev.skyglass.hud.CrownAvariceHud;
import dev.skyglass.hud.DiscordStatus;
import dev.skyglass.hud.NowPlaying;
import dev.skyglass.hud.PetHud;
import dev.skyglass.inventory.Accessories;
import dev.skyglass.inventory.ClickGuards;
import dev.skyglass.inventory.CursorKeep;
import dev.skyglass.inventory.Experiments;
import dev.skyglass.inventory.FactoryButton;
import dev.skyglass.inventory.LastPage;
import dev.skyglass.inventory.MenuNumbers;
import dev.skyglass.inventory.MenuSearch;
import dev.skyglass.inventory.MinionCard;
import dev.skyglass.inventory.NewYearCakes;
import dev.skyglass.inventory.PageFlip;
import dev.skyglass.inventory.QuickNav;
import dev.skyglass.inventory.RecipePanel;
import dev.skyglass.inventory.ReforgeHelper;
import dev.skyglass.inventory.ShopCosts;
import dev.skyglass.inventory.ShopValue;
import dev.skyglass.inventory.SmartMenus;
import dev.skyglass.inventory.WidgetMenu;
import dev.skyglass.mining.BlockGlow;
import dev.skyglass.mining.BreakTimer;
import dev.skyglass.mining.ColdMeter;
import dev.skyglass.mining.CommissionGuide;
import dev.skyglass.mining.CommissionMobs;
import dev.skyglass.mining.CommissionPace;
import dev.skyglass.mining.CorpseProfit;
import dev.skyglass.mining.DwarvenAreas;
import dev.skyglass.mining.DwarvenHelpers;
import dev.skyglass.mining.EnderNodes;
import dev.skyglass.mining.Excavations;
import dev.skyglass.mining.Flowstate;
import dev.skyglass.mining.FossilSolver;
import dev.skyglass.mining.HollowsMap;
import dev.skyglass.mining.HollowsSolvers;
import dev.skyglass.mining.HotmCalc;
import dev.skyglass.mining.KingTalisman;
import dev.skyglass.mining.MineshaftEsp;
import dev.skyglass.mining.MiningFx;
import dev.skyglass.mining.NucleusHelper;
import dev.skyglass.mining.OreEsp;
import dev.skyglass.mining.PickaxeAbility;
import dev.skyglass.mining.PowderChests;
import dev.skyglass.mining.PowderLoot;
import dev.skyglass.mining.ShaftPortal;
import dev.skyglass.mining.ShaftRun;
import dev.skyglass.mining.ShaftStats;
import dev.skyglass.mining.ShaftTimer;
import dev.skyglass.mining.ShaftType;
import dev.skyglass.mining.TunnelOres;
import dev.skyglass.mining.WormTracker;
import dev.skyglass.mmm.Grinds;
import dev.skyglass.nav.Areas;
import dev.skyglass.nav.ChickenRace;
import dev.skyglass.nav.EnigmaSouls;
import dev.skyglass.nav.FairySouls;
import dev.skyglass.nav.GardenPests;
import dev.skyglass.nav.HubRaces;
import dev.skyglass.nav.IslandGraph;
import dev.skyglass.nav.Navigator;
import dev.skyglass.nav.Npcs;
import dev.skyglass.nav.Relics;
import dev.skyglass.nav.Route;
import dev.skyglass.nav.RouteLibrary;
import dev.skyglass.nav.RouteRecorder;
import dev.skyglass.nav.Waypoints;
import dev.skyglass.overlay.MarketHelpers;
import dev.skyglass.overlay.OverlayManager;
import dev.skyglass.packs.IconPack;
import dev.skyglass.planner.Collections;
import dev.skyglass.planner.Ironman;
import dev.skyglass.roles.Irc;
import dev.skyglass.roles.RolesCloud;
import dev.skyglass.settings.Catalog;
import dev.skyglass.settings.OtherMods;
import dev.skyglass.teleport.SmoothTeleport;
import dev.skyglass.track.Tracker;
import dev.skyglass.util.Typing;
import dev.skyglass.world.LavaTint;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import dev.skyglass.config.GlassConfig;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SkyGlass implements ClientModInitializer {
	public static final String MOD_ID = "skyglass";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitializeClient() {
		GlassConfig.essentials = dev.skyglass.settings.Catalog::applyEssentials; // fresh settings and the 1.48 step: only what players need
		Addons.load(); // 1.59.38: extra parts of a build of its own (none in the public jar) read their settings before SkyGlass's
		GlassConfig.load();
		dev.skyglass.gui.UnderTooltip.init(); // menu cards and buttons under the tooltip
		dev.skyglass.util.Typing.init(); // 8.12.2026: letters for SkyGlass's own text fields (from Minecraft 26.3 on they have to be asked for)
		dev.skyglass.overlay.OverlayManager.init();
		dev.skyglass.data.PageStore.init(); // 5.2: one page cache per SkyBlock profile
		dev.skyglass.overlay.MarketHelpers.init(); // 5.2: trading helpers (not on Ironman)
		dev.skyglass.chat.WarpRetry.init(); // 5.2: a warp on cooldown is sent again when the wait is over
		dev.skyglass.mining.ShaftTimer.init(); // 5.2: when a mineshaft's entrance caves in
		dev.skyglass.fishing.FishingAlerts.init(); // 5.2: bait, Golden Fish, cocoon, Legion / Bobbin' Time
		SkyGlassCommands.init();
		dev.skyglass.debug.DebugLog.init(); // /sg debug start | stop | mark: the session recorder
		dev.skyglass.board.BoardHooks.init();
		dev.skyglass.mining.MineshaftEsp.init();
		dev.skyglass.mining.MetalDetector.init();
		dev.skyglass.mining.ShaftType.init();
		dev.skyglass.mining.ShaftRun.init();
		dev.skyglass.events.FrozenTreasure.init(); // 1.59.34: frozen treasures in the Glacial Cave
		dev.skyglass.desert.GlowingMushrooms.init(); // 1.59.39: the Mushroom Desert
		dev.skyglass.desert.PeltGuide.init();
		dev.skyglass.fishing.SeaCreatures.init();
		dev.skyglass.fishing.Trophies.init();
		dev.skyglass.chat.ChatSuggest.init();
		dev.skyglass.combat.Alerts.init();
		dev.skyglass.data.ItemLock.init();
		dev.skyglass.hud.PetHud.init();
		dev.skyglass.mining.CorpseProfit.init();
		dev.skyglass.mining.Excavations.init(); // 15.12.2026: the digs on the mining card
		dev.skyglass.mining.ShaftStats.init(); // 15.12.2026: the mineshafts of all time
		dev.skyglass.data.Keybinds.init();
		dev.skyglass.planner.Ironman.init();
		dev.skyglass.coach.CoachReader.init(); // 24.12.2026: /sg coach - which islands you were on, numbers only shown there
		dev.skyglass.combat.Ghosts.init();
		dev.skyglass.packs.PackCarrier.init(); // 1.1.2027: the SkyGlass Pack, icons and Ghost look included, comes inside the mod
		dev.skyglass.garden.Visitors.init();
		dev.skyglass.garden.CropMilestones.init(); // 5.2: a title five seconds before a crop milestone
		dev.skyglass.garden.JacobContest.init(); // 5.2: blocks and BPS after Jacob's contest
		dev.skyglass.garden.ContestTimes.init(); // 6.12.2026, phase 2: Jacob's next contests in your own time
		dev.skyglass.garden.FarmKeys.init(); // 6.12.2026, asked for: your own keys while you hold a farming tool
		dev.skyglass.garden.Loadouts.init(); // ... when to change the loadout for the pests
		dev.skyglass.garden.LaneEnd.init(); // ... a title before the lane ends
		dev.skyglass.garden.FarmLuck.init(); // ... rare crops and Crop Fever
		dev.skyglass.garden.GardenHud.init(); // ... the farming weight card's link
		dev.skyglass.gui.Letters.init(); // 6.12.2026, the Glassy theme: smooth letters in SkyGlass's windows
		dev.skyglass.garden.GardenAlerts.init(); // 5.2: pests, traps, composter
		dev.skyglass.garden.ComposterCard.init();
		dev.skyglass.garden.Greenhouse.init();
		dev.skyglass.board.BestiaryHud.init();
		dev.skyglass.teleport.SmoothTeleport.init();
		dev.skyglass.events.ItemFx.init();
		dev.skyglass.world.LavaTint.init();
		dev.skyglass.world.Mood.init();
		dev.skyglass.sound.Ambience.init();
		dev.skyglass.combat.Cooldowns.init();
		dev.skyglass.fishing.FishingExtras.init();
		dev.skyglass.fishing.BiteRing.init();
		dev.skyglass.fishing.BobberTimer.init(); // 1.57.2: seconds in water / lava beside your bobber
		dev.skyglass.pace.Beat.split(); // the extra parts keep their place in the order of the ticks
		Addons.init();
		dev.skyglass.pace.Beat.split();
		dev.skyglass.fishing.HookLog.init();
		dev.skyglass.combat.WhipBeam.init();
		dev.skyglass.inventory.ReforgeHelper.init();
		dev.skyglass.events.ChocolateFactory.init();
		dev.skyglass.events.RiftTime.init();
		dev.skyglass.inventory.Experiments.init();
		dev.skyglass.inventory.ClickGuards.init(); // 5.2: guards against the wrong click
		dev.skyglass.inventory.MenuNumbers.init(); // 5.2: the Bestiary menu's kills in the tooltip
		SmartMenus.init();
		NewYearCakes.init();
		ReadyAgain.init();
		EventNotes.init();
		RiftFinds.init();
		OtherEffects.init();
		dev.skyglass.combat.AbilitySwing.init(); // 5.2: after the click guards - a withheld click does not swing
		dev.skyglass.combat.QuiverWarn.init(); // 5.2: below 50, below 10, empty
		dev.skyglass.gui.AmmoCount.init(); // 5.5: the arrows card counts down live
		dev.skyglass.data.HypixelApi.init(); // 5.5: your profile from the Hypixel API, with your own key (/sg apikey)
		dev.skyglass.combat.MobBars.init(); // 5.2: health bars over mobs
		dev.skyglass.combat.GroundItems.init(); // 5.2: dropped items' names and worth while slaying
		dev.skyglass.inventory.LastPage.init(); // 5.2: "/bp -" and "/ec -"
		dev.skyglass.garden.FarmingHud.init();
		dev.skyglass.dungeon.DungeonEsp.init();
		dev.skyglass.combat.SlayerHelper.init();
		dev.skyglass.combat.MiniTag.init(); // 1.57.12: every miniboss in the Park, until you hit it once
		dev.skyglass.foraging.Foraging.init();
		dev.skyglass.foraging.HuntingEsp.init();
		dev.skyglass.foraging.SafariEsp.init();
		dev.skyglass.foraging.SafariRun.init();
		dev.skyglass.foraging.SafariGuide.init();
		dev.skyglass.foraging.GalateaInfo.init();
		dev.skyglass.foraging.HuntingBox.init();
		dev.skyglass.foraging.ShardNeeds.init();
		dev.skyglass.foraging.ShardExport.init(); // 6.12.2026: the owner's shard export (runs only in his own build)
		dev.skyglass.inventory.ShopCosts.init(); // 6.12.2026, phase 1 of docs/PHASES-53.md: NPC shops against what you have
		dev.skyglass.inventory.WidgetMenu.init(); // 6.12.2026: /widget - on green, off red, what SkyGlass reads marked
		dev.skyglass.board.Bits.init(); // 6.12.2026: "+N Bits available" on a Booster Cookie
		dev.skyglass.foraging.ForagingSpots.init();
		dev.skyglass.combat.MobEsp.init();
		dev.skyglass.events.CrimsonAlerts.init();
		dev.skyglass.mmm.Grinds.init();
		dev.skyglass.mining.GemFocus.init();
		dev.skyglass.data.Sacks.init();
		dev.skyglass.dungeon.RewardChest.init();
		dev.skyglass.mining.MiningFx.init();
		dev.skyglass.mining.CommissionMobs.init(); // 1.57.1: the mobs of open commissions glow
		dev.skyglass.mining.CommissionPace.init(); // 2.6: the commission card counts on between tab lists
		dev.skyglass.combat.DamageNumbers.init();
		dev.skyglass.mining.PowderChests.init();
		dev.skyglass.mining.PowderLoot.init(); // 1.59.35: the powder card and one chat line for many chests
		dev.skyglass.data.Enchants.init();
		dev.skyglass.data.Prices.init();
		dev.skyglass.data.EnchantColors.init();
		dev.skyglass.data.PriceTooltip.init();
		dev.skyglass.gui.SignHelper.init();
		dev.skyglass.data.Museum.init();
		dev.skyglass.planner.Collections.init();
		dev.skyglass.events.EventPanel.init();
		dev.skyglass.nav.Navigator.init();
		dev.skyglass.nav.RouteLibrary.init();
		dev.skyglass.nav.Waypoints.init();
		Beat.end("nav.Route", dev.skyglass.nav.Route::tick);
		Beat.end("nav.RouteRecorder", dev.skyglass.nav.RouteRecorder::tick);
		dev.skyglass.nav.FairySouls.init();
		dev.skyglass.world.HubMap.init();
		dev.skyglass.world.ShaderWorlds.init(); // 25.12.2026: Iris' shader ready before you warp
		dev.skyglass.nav.EnigmaSouls.init();
		dev.skyglass.nav.HubRaces.init();
		dev.skyglass.race.Ghost.init(); // SkyGlass 7: your own best run beside you
		dev.skyglass.replay.Replay.init(); // SkyGlass 7: what your session was like
		dev.skyglass.nav.ChickenRace.init(); // 11.12.2026: the Chicken Race in Jerry's Workshop
		dev.skyglass.nav.Relics.init(); // 6.12.2026: the Spider's Den - its relics and Arachne
		dev.skyglass.combat.Arachne.init();
		dev.skyglass.finder.IslandChests.init(); // 6.12.2026: the item finder - what lies in your island's chests and the Pets menu
		dev.skyglass.finder.ItemFinder.init();
		dev.skyglass.events.EggSpots.init();
		dev.skyglass.events.Diana.init();
		dev.skyglass.hud.CrownAvariceHud.init();
		dev.skyglass.hud.NowPlaying.init();
		dev.skyglass.hud.DiscordStatus.init();
		dev.skyglass.events.DianaMobs.init();
		dev.skyglass.chat.ChatRules.init(dev.skyglass.config.GlassConfig.dir());
		dev.skyglass.nav.GardenPests.init();
		dev.skyglass.nav.Areas.init();
		dev.skyglass.nav.IslandGraph.init();
		dev.skyglass.events.HeavyPearls.init();
		dev.skyglass.board.ModApi.init();
		dev.skyglass.mining.HollowsMap.init();
		dev.skyglass.map.MiniMap.init();
		dev.skyglass.mining.CommissionGuide.init();
		dev.skyglass.mining.DwarvenAreas.init(); // 2.5: which area of the Dwarven Mines a block is in
		dev.skyglass.mining.FossilSolver.init();
		dev.skyglass.mining.OreEsp.init();
		dev.skyglass.mining.TunnelOres.init(); // 7.12.2026: /sg goto jade
		dev.skyglass.nav.Npcs.init(); // 15.12.2026: the way to every NPC
		dev.skyglass.mining.EnderNodes.init(); // 15.12.2026: the Endermite nests of The End
		dev.skyglass.mining.ColdMeter.init();
		dev.skyglass.mining.PickaxeAbility.init(); // before the break timer: it asks whether the boost runs
		dev.skyglass.mining.BreakTimer.init();
		Flowstate.init();
		ThunderSparks.init();
		dev.skyglass.mining.WormTracker.init();
		dev.skyglass.mining.NucleusHelper.init();
		dev.skyglass.mining.KingTalisman.init(); // 11.12.2026: the King Talisman card
		dev.skyglass.mining.DwarvenHelpers.init();
		dev.skyglass.mining.HotmCalc.init();
		dev.skyglass.dungeon.Weirdos.init();
		dev.skyglass.dungeon.BossFights.init(); // 26.12.2026: the Professor and Livid
		dev.skyglass.seal.BeachBall.init(); // 27.12.2026: the Year of the Seal
		dev.skyglass.mining.BlockGlow.init();
		dev.skyglass.track.Tracker.init();
		dev.skyglass.data.ChestValue.init();
		dev.skyglass.mining.HollowsSolvers.init();
		dev.skyglass.mining.ShaftPortal.init();
		dev.skyglass.mining.GemAim.init();
		dev.skyglass.mining.ShaftHunt.init();
		dev.skyglass.inventory.QuickNav.init();
		dev.skyglass.inventory.FactoryButton.init(); // 15.12.2026: the Chocolate Factory above Storage in the SkyBlock menu
		dev.skyglass.inventory.RecipePanel.init();
		dev.skyglass.inventory.MenuSearch.init();
		dev.skyglass.inventory.PageFlip.init();
		dev.skyglass.inventory.MinionCard.init();
		dev.skyglass.inventory.Accessories.init();
		dev.skyglass.inventory.ShopValue.init();
		dev.skyglass.chat.Aliases.init();
		dev.skyglass.ai.AgentPet.init(); // AI 7: "hey <name> …" in the chat
		dev.skyglass.chat.CoopChat.init(); // 5.8.2: after AgentPet, so a question to the pet never goes to the co-op
		dev.skyglass.ai.PetVoice.init(); // AI 10.1: push to talk
		dev.skyglass.ai.PetSpeech.init(); // AI 10.2: reads answers aloud
		dev.skyglass.ai.AiNotify.init(); // 4.26: the answer arrives with every window closed, and says so
		dev.skyglass.events.EventReminders.init();
		dev.skyglass.events.Reminders.init();
		// 1.58, general: God Potion title, long tooltips scroll, the mouse stays between menus, is there a newer SkyGlass
		dev.skyglass.board.Effects.init();
		dev.skyglass.gui.TipScroll.init();
		dev.skyglass.inventory.CursorKeep.init();
		dev.skyglass.data.UpdateCheck.init();
		Edition.init(); // 4.27: the legit edition asks about the online features first
		dev.skyglass.settings.OtherMods.init(); // 8.12.2026, asked for: SkyHanni, Skyblocker ... are there, too - who shows what
		Beat.end("SkyGlass", mc -> dev.skyglass.chat.ChatPipeline.tick());
		Beat.end("roles.RolesCloud", dev.skyglass.roles.RolesCloud::tick); // 3.4: roles
		Beat.end("roles.Irc", dev.skyglass.roles.Irc::tick); // 3.8: the chat between SkyGlass users
		Beat.end("DemoScreens", DemoScreens::tick);
		Beat.end("SkyGlass", SkyGlass::welcomeHint);
		dev.skyglass.data.ItemExtras.initFocus(); // 5.2: last of all tooltip hooks - while its key is held, only the name
		LOGGER.info("SkyGlass {} loaded", version());
	}

	private static int skyblockTicks;

	/** Once, five seconds into SkyBlock: a title that /sg opens the settings. */
	private static void welcomeHint(net.minecraft.client.Minecraft mc) {
		GlassConfig c = GlassConfig.get();
		if (c.hinted > 0 || mc.player == null) return;
		dev.skyglass.board.BoardState st = dev.skyglass.board.BoardReader.state();
		if (st == null || !st.skyblock) {
			skyblockTicks = 0;
			return;
		}
		if (++skyblockTicks < 100) return;
		c.hinted = 1;
		GlassConfig.save();
		dev.skyglass.gui.Titles.show("SkyGlass is ready", "/sg  ›  settings", c.accent);
	}

	/** The version of the jar that is actually running (shown in the settings, so a stale copy in mods/ is easy to spot). */
	public static String version() {
		return net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(MOD_ID)
				.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse(System.getProperty("skyglass.version", "?")); // tests: the build says it
	}
}
