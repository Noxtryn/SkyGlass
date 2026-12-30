package dev.skyglass.settings;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.DoubleFunction;
import java.util.function.Function;
import java.util.function.ObjDoubleConsumer;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.screens.Screen;

import static dev.skyglass.settings.Catalog.*;

/** The settings pages of combat, fishing, farming, the Mushroom Desert, foraging and hunting (4.28: the catalog split by area; {@link Catalog} puts them together). */
final class CatalogSkills {
	private CatalogSkills() {
	}

	record Pages(Page combat, Page fishing, Page farming, Page desert, Page foraging) {
	}

	static Pages build() {
		// ---------------------------------------------------------------- Combat & Slayer
		Page combat = area(page("Combat & Slayer", "Bosses, mobs and damage.", Symbols.SWORD, Ui.RED)
				.group("Slayer", "",
						feature("Titles: boss, slain + time, failed", c -> c.slayerAlerts, (c, v) -> c.slayerAlerts = v).loud().recommended(),
						feature("Boss alert: a big title and three notes", c -> c.slayerBossAlert, (c, v) -> c.slayerBossAlert = v).loud().recommended().when(c -> c.slayerAlerts)
								.note("With how far away it is and in which direction").keywords("slayer boss spawned alert alarm title sound direction distance"),
						feature("Park: every miniboss until you hit it once", c -> c.miniTag, (c, v) -> c.miniTag = v).recommended()
								.note("A title; first hit bright note, second low")
								// #full
								.note("A title, a glow through walls; first hit bright note, second low")
								// #end
								.keywords("miniboss mini boss park howling cave wolf sven tag hit loot"),
						feature("Sven: title before the pups come", c -> c.svenPups, (c, v) -> c.svenPups = v).loud().recommended()
								.note("At a little over half health").keywords("sven wolf slayer pups packmaster"),
						feature("BOSS SOON when the quest is 90% full", c -> c.slayerSoon, (c, v) -> c.slayerSoon = v).loud().recommended(),
						feature("Boss card: health, hits, time left", c -> c.slayerBossCard, (c, v) -> c.slayerBossCard = v).recommended(),
						feature("Miniboss bars at the top", c -> c.slayerMiniBars, (c, v) -> c.slayerMiniBars = v).recommended()
								.note("Name and health of the minibosses near you, under the boss card").keywords("miniboss bar health top slayer"),
						feature("Slayer session card", c -> c.slayerSessionCard, (c, v) -> c.slayerSessionCard = v).note("Quest, bosses, level, RNG - above the profit card"),
						feature("Goal in the card: recipe steps, big show on the drop", c -> c.slayerGoalRows, (c, v) -> c.slayerGoalRows = v).recommended()
								.when(c -> c.slayerSessionCard).note("/sg goal <item> sets it, /sg goal off removes it").keywords("goal ironman recipe overflux capacitor golden tooth wolf sack"),
						feature("Drops as moments", c -> c.luckDrops, (c, v) -> c.luckDrops = v).loud().recommended().when(c -> c.moments))
				.group("Goals", "What you slay for. The card shows the steps, the bosses it takes and what the quests cost.",
						goalMenu("Zombie", dev.skyglass.combat.SlayerHelper.Kind.REVENANT), goalMenu("Spider", dev.skyglass.combat.SlayerHelper.Kind.TARANTULA),
						goalMenu("Wolf", dev.skyglass.combat.SlayerHelper.Kind.SVEN), goalMenu("Enderman", dev.skyglass.combat.SlayerHelper.Kind.VOID),
						goalMenu("Blaze", dev.skyglass.combat.SlayerHelper.Kind.INFERNO), goalMenu("Vampire", dev.skyglass.combat.SlayerHelper.Kind.VAMPIRE))
				.group("Your boss", "",
						feature("Path to your boss", c -> c.slayerPath, (c, v) -> c.slayerPath = v).recommended()
								.note("Until you are there; again when it is far away").keywords("slayer boss path way route navigator find spawned"),
						feature("Line to your boss", c -> c.slayerTracer, (c, v) -> c.slayerTracer = v).soft().note("Not while the path shows"),
						feature("Hide other players' bosses", c -> c.slayerHideOthers, (c, v) -> c.slayerHideOthers = v).recommended(),
						feature("Boss mechanics", c -> c.slayerMechanics, (c, v) -> c.slayerMechanics = v).recommended().note("Chips, titles, pillar, egg sacs, heads"),
						feature("RNG Meter: a title when no drop is chosen", c -> c.rngNoDrop, (c, v) -> c.rngNoDrop = v).loud().recommended()
								.note("Once a session, when the meter only stores your XP").keywords("rng meter drop selected stored xp slayer"),
						feature("Boss and miniboss glow", c -> c.slayerGlow, (c, v) -> c.slayerGlow = v).soft().recommended(),
						feature("Boss ESP: box and health through walls", c -> c.slayerBossEsp, (c, v) -> c.slayerBossEsp = v).soft(),
						feature("Voidgloom beacon: box, line and timer", c -> c.slayerBeacon, (c, v) -> c.slayerBeacon = v).recommended())
				.group("Combat", "",
						screen("Custom Mob ESP", p -> new dev.skyglass.combat.MobEspScreen(p), () -> {
							int n = dev.skyglass.combat.MobEsp.entries().size();
							return n == 0 ? "None" : n + (n == 1 ? " mob" : " mobs");
						}).soft().keywords("glow outline"),
						feature("Small bosses of an area glow (ESP)", c -> c.areaBossGlow, (c, v) -> c.areaBossGlow = v)
								.soft()
								.recommended()
								.note("Golden Ghoul, Old Wolf, Soul of the Alpha, Voidling Extremist, Millennia-Aged Blaze")
								.keywords("area boss miniboss golden ghoul old wolf voidling extremist blaze esp glow"),
						feature("Power orb card", c -> c.deployableHud, (c, v) -> c.deployableHud = v).recommended(),
						feature("A title when your orb or lantern runs out", c -> c.deployableGone, (c, v) -> c.deployableGone = v).loud().recommended()
								.note("Place the next one").keywords("power orb lantern deployable despawned overflux plasmaflux glacite"),
						feature("Items on the ground: name and worth", c -> c.groundItemNames, (c, v) -> c.groundItemNames = v).essential()
								.note("While a slayer quest runs; only in sight").keywords("ground items dropped name price worth slayer"),
						feature("After a boss: the key that calls Maddox", c -> c.maddoxPrompt, (c, v) -> c.maddoxPrompt = v).essential()
								.note("Pick the key under Keys: Call Maddox").keywords("maddox call abiphone slayer key"),
						feature("Quiet boss fight: its sounds off", c -> c.muteSlayerSounds, (c, v) -> c.muteSlayerSounds = v)
								.note("Blaze, Spider, Wolf, Enderman, Zombie - while your boss is there").keywords("mute slayer sounds blaze spider wolf enderman"),
						feature("No enderman particles in the End", c -> c.hideEndermanParticles, (c, v) -> c.hideEndermanParticles = v)
								.keywords("enderman portal particles zealot voidgloom fps"),
						feature("Cheap drop lines out of the chat", c -> c.hideCheapDrops, (c, v) -> c.hideCheapDrops = v)
								.note("A plain RARE DROP under 100k, while a quest runs").keywords("drop chat cheap poor filter slayer"),
						feature("Health bars over mobs", c -> c.mobHealthBars, (c, v) -> c.mobHealthBars = v).essential()
								.note("From the name tag; only mobs in sight").keywords("mob health bar hp name tag life"),
						sw("Hide Hypixel's health numbers", c -> c.mobHealthHideNumbers, (c, v) -> c.mobHealthHideNumbers = v).when(c -> c.mobHealthBars)
								.note("Off: the name keeps its health numbers over the bar").keywords("hide health numbers text name tag"),
						stepper("Health bars: how far", 8, 48, 4, c -> c.mobHealthRange, (c, v) -> c.mobHealthRange = (int) v, v -> Math.round(v) + " blocks")
								.when(c -> c.mobHealthBars).keywords("health bar range distance"),
						feature("Quiver warning", c -> c.quiverWarn, (c, v) -> c.quiverWarn = v).essential().note("Below 50 arrows, below 10, empty")
								.keywords("quiver arrows low empty warning bow"),
						feature("Hand swings on right-click abilities", c -> c.abilitySwing, (c, v) -> c.abilitySwing = v).essential()
								.note("Only on your screen").keywords("swing hand ability right click animation"),
						feature("Whip as a beam", c -> c.whipBeam, (c, v) -> c.whipBeam = v).note("Soul Whip, Flaming Flay: a line instead of particles")
								.keywords("whip flay soul flaming beam line particles"),
						swatches("Beam colour", WHIP_COLORS, c -> c.whipColor, (c, v) -> c.whipColor = v).when(c -> c.whipBeam).keywords("whip beam color"),
						sw("Mobs it hits flash", c -> c.whipHitFlash, (c, v) -> c.whipHitFlash = v).when(c -> c.whipBeam).keywords("whip hit flash damage"))
				.group("Damage numbers", "",
						feature("Own damage numbers", c -> c.damageNumbers, (c, v) -> c.damageNumbers = v).note("Bold, crits glow"),
						sw("Short damage numbers (1.23M)", c -> c.damageShort, (c, v) -> c.damageShort = v),
						feature("Hide damage numbers", c -> c.hideDamageSplash, (c, v) -> c.hideDamageSplash = v)),
				"Slayer", "The cards only show while you do slayer.");

		// ---------------------------------------------------------------- Fishing
		Page fishing = area(page("Fishing", "Bites, sea creatures and fishing sessions.", Symbols.FISH, Ui.TEAL)
				.group("Alerts", "",
						feature("Bite alert, timer, rare creatures", c -> c.fishingAlerts, (c, v) -> c.fishingAlerts = v).recommended(),
						sw("Titles for rare creatures", c -> c.fishingRareTitles, (c, v) -> c.fishingRareTitles = v).when(c -> c.fishingAlerts)
								.keywords("rare catch sea creature title feesh skyhanni"),
						feature("Big entrance for mythic catches", c -> c.fishingCinematic, (c, v) -> c.fishingCinematic = v).loud().recommended()
								.note("Lord Jawbus, Thunder and the other mythic ones").when(c -> c.fishingAlerts && c.fishingRareTitles)
								.keywords("jawbus thunder mythic rare catch animation cinematic entrance title"),
						feature("Catches as moments", c -> c.fishingMoments, (c, v) -> c.fishingMoments = v).loud().recommended().when(c -> c.moments),
						feature("Good / great / outstanding catches", c -> c.fishingTreasureTitles, (c, v) -> c.fishingTreasureTitles = v),
						// #full
						feature("Rare catch: tell your party where", c -> c.partyCatchShare, (c, v) -> c.partyCatchShare = v).recommended()
								.note("One short party line with your coordinates - Feesh and SkyHanni understand it. A Yeti adds \"Lootshare!\"")
								.when(c -> c.fishingAlerts)
								.keywords("party share chat coordinates waypoint yeti jerry reindrake jawbus rare catch feesh").playersOwn(),
						// #end
						feature("Party's rare catches: title and way", c -> c.partyCatchShow, (c, v) -> c.partyCatchShow = v).loud().recommended()
								.note("Their title with their name, and the path to them when nothing else is shown")
								.keywords("party rare catch title waypoint path coordinates feesh skyhanni"),
						feature("Kill alert: cap reached or 5 minutes", c -> c.fishingCapAlert, (c, v) -> c.fishingCapAlert = v).loud().recommended(),
						stepper("Sea creature cap", 5, 60, 1, c -> c.fishingCap, (c, v) -> c.fishingCap = (int) v, NUM).when(c -> c.fishingCapAlert),
						feature("Running out of air", c -> c.fishingAirAlert, (c, v) -> c.fishingAirAlert = v).loud()
								.note("Also when you dive without a rod").keywords("air breath bubbles dive diving underwater drown galatea sea lumies"),
						feature("Hotspot near you / gone", c -> c.fishingHotspots, (c, v) -> c.fishingHotspots = v))
				.group("Bite", "",
						sw("Bite and its countdown as a title", c -> c.fishingBiteTitle, (c, v) -> c.fishingBiteTitle = v).when(c -> c.fishingAlerts)
								.note("The seconds, then !!! - as long as the bite lasts").keywords("bite hook timer countdown title skyhanni"),
						feature("Bell sound on a bite", c -> c.fishingBiteSound, (c, v) -> c.fishingBiteSound = v).loud().recommended(),
						feature("Ring around the crosshair", c -> c.fishingBiteRing, (c, v) -> c.fishingBiteRing = v),
						feature("Bobber timer", c -> c.fishingBobberTimer, (c, v) -> c.fishingBobberTimer = v).recommended()
								.note("Seconds in water or lava beside it; green from 20 s in lava (Slugfish)")
								.keywords("bobber timer seconds hook water lava slugfish trophy wait"),
						sw("Hide the timer over the bobber", c -> c.fishingHideTag, (c, v) -> c.fishingHideTag = v).when(c -> c.fishingAlerts && c.fishingBiteTitle),
						sw("Smooth bobber", c -> c.fishingSmoothBobber, (c, v) -> c.fishingSmoothBobber = v)
								.note("It flies by itself, no stops or hanging").keywords("bobber hook stuck stops hangs cast throw smooth"))
				.group("Sea creatures", "",
						feature("Sea creature card", c -> c.fishingTracker, (c, v) -> c.fishingTracker = v),
						seg("Card shows", new String[] {"Session", "All time"}, c -> c.fishingTrackerTotal ? 1 : 0, (c, i) -> c.fishingTrackerTotal = i == 1).when(c -> c.fishingTracker),
						stepper("Creatures listed", 3, 15, 1, c -> c.fishingTrackerRows, (c, v) -> c.fishingTrackerRows = (int) v, NUM).when(c -> c.fishingTracker),
						feature("Rare creatures nearby: health and glow", c -> c.fishingNearby, (c, v) -> c.fishingNearby = v).soft().recommended(),
						feature("Rare creature slain: stamp with the time", c -> c.fishingKillTime, (c, v) -> c.fishingKillTime = v).loud().recommended()
								.note("Last kill on the scoreboard; the stamp only with Moments").keywords("kill time fight slain jawbus thunder"))
				.group("Scoreboard", "In the scoreboard's Fishing part while you fish, each row only while it has a value. Golden fish, totem, cap, health and kill time come from their own switches.",
						feature("Show Thunder Sparks", c -> c.thunderSparks, (c, v) -> c.thunderSparks = v).recommended().note("Marks charge pickups in the Crimson Isle"),
						feature("Title when your bait changes, warning when it runs out", c -> c.baitWarn, (c, v) -> c.baitWarn = v).loud().recommended()
								.keywords("bait fishing title warning empty change"),
						feature("Title for a cocooned sea creature", c -> c.cocoonTitle, (c, v) -> c.cocoonTitle = v).loud().recommended()
								.keywords("cocoon cocooned sea creature title"),
						feature("Names and worth over what lies on the ground", c -> c.groundItemNamesFishing, (c, v) -> c.groundItemNamesFishing = v).recommended()
								.note("While you fish; only in sight").keywords("ground items dropped name price fishing"),
						sw("Legion / Bobbin' Time: players and bobbers near you", c -> c.fishingLegionRow, (c, v) -> c.fishingLegionRow = v)
								.note("A scoreboard row within 30 blocks").keywords("legion bobbin time players bobbers nearby count"),
						feature("Rows while you fish", c -> c.fishingBoardRows, (c, v) -> c.fishingBoardRows = v).recommended()
								.note("Nearby 7/10 · 4:12, Lord Jawbus 45%, Totem, Festival, Spirit Mask")
								.keywords("scoreboard board rows sidebar golden fish totem nearby cap despawn clock jawbus thunder health last kill festival marina sharks spirit mask cooldown"))
				.group("Rings", "",
						feature("Lootshare ring around rare creatures", c -> c.fishingLootshareRing, (c, v) -> c.fishingLootshareRing = v).recommended(),
						feature("Totem of Corruption: time left", c -> c.fishingTotem, (c, v) -> c.fishingTotem = v).recommended()
								.note("On the scoreboard; a title when it has run out").keywords("totem corruption time left remaining"),
						feature("Totem: title 30 s before it ends", c -> c.fishingTotemWarn, (c, v) -> c.fishingTotemWarn = v).loud().recommended().when(c -> c.fishingTotem)
								.note("Place a new one").keywords("totem corruption warning runs out place new title"),
						feature("Totem of Corruption range", c -> c.fishingTotemRing, (c, v) -> c.fishingTotemRing = v))
				.group("Year of the Seal", "The beach balls of the event, only while one flies or is in your hand.",
						feature("Where the beach ball comes down", c -> c.sealBall, (c, v) -> c.sealBall = v).recommended()
								.note("A ring on the ground and the ball's way. Green: you stand right - red: a wall, a ceiling or an edge")
								.keywords("beach ball bouncy giant seal event landing ring ground spot bounce lukas fishy treats"),
						sw("The same around the crosshair", c -> c.sealGuide, (c, v) -> c.sealGuide = v).when(c -> c.sealBall)
								.note("For when you look up at the ball").keywords("beach ball compass crosshair arrow direction seal"),
						feature("Bounces and treats", c -> c.sealCard, (c, v) -> c.sealCard = v).recommended()
								.note("A card: bounces, treats, the next treat. With a ball in your hand: whether the place is good")
								.keywords("beach ball card bounces fishy treats seal count counter best"),
						// #full
						feature("Walk to the beach ball", c -> c.sealWalk, (c, v) -> c.sealWalk = v).soft()
								.note("Hold W, A, S or D: your steps go to the spot and stop on it. Sneak or jump to walk freely. Against Hypixel's rules")
								.keywords("beach ball walk assist movement help seal bounce auto"),
						// #end
						sw("Titles: ball caught, all 20 treats, the event ends", c -> c.sealTitles, (c, v) -> c.sealTitles = v)
								.keywords("beach ball title seal caught treats end lukas reminder"))
				.group("Hide", "",
						feature("Other players' chum buckets", c -> c.fishingHideChum, (c, v) -> c.fishingHideChum = v),
						feature("Players close to your bobber", c -> c.fishingHidePlayersNearBobber, (c, v) -> c.fishingHidePlayersNearBobber = v),
						feature("Other players' hooks", c -> c.fishingHideHooks, (c, v) -> c.fishingHideHooks = v).recommended())
				.group("Chat and session", "",
						feature("Compact catch lines in chat", c -> c.fishingCompactChat, (c, v) -> c.fishingCompactChat = v).recommended()
								.note("Hover: Hypixel's line, what a trophy fish needs").keywords("chat catch line compact trophy condition requirement needs hover slugfish"),
						feature("Since the last one of each", c -> c.fishingSinceEach, (c, v) -> c.fishingSinceEach = v).recommended()
								.note("LORD JAWBUS · after 312, Radioactive Vial · after 23 Jawbus")
								.keywords("since last jawbus thunder rare catch drop radioactive vial after count")),
				"Fishing", "Everything for fishing. It shows while your rod is out. Keep two Hypixel settings on: Fishing Status Holograms (bite timer, !!!) and Sea Creature Chat (catch lines).");

		// ---------------------------------------------------------------- Farming
		// 6.12.2026 (asked for): your own keys while a farming tool is in your hand - a page of their own, eight rows
		Page farmKeys = page("Keys While You Farm", "With a farming tool in your hand on the Garden these keys count instead of your usual ones.", Symbols.KEYBOARD, Ui.YELLOW)
				.group("", "One press stays one press: a key only stands in for another. Your Minecraft key settings are not touched.",
						feature("Use them", c -> c.farmKeys, (c, v) -> c.farmKeys = v).recommended().note("An action without a key of its own keeps your usual one")
								.keywords("custom keybinds farming tool garden keys remap"))
				.group("Keys", "Click one, then press a key or a mouse button. Esc: back to your usual key.",
						key("Break", dev.skyglass.garden.FarmKeys.NAMES[0]).keywords("attack break left click farming key"),
						key("Use", dev.skyglass.garden.FarmKeys.NAMES[1]).keywords("use right click farming key"),
						key("Walk left", dev.skyglass.garden.FarmKeys.NAMES[2]).keywords("left strafe farming key"),
						key("Walk right", dev.skyglass.garden.FarmKeys.NAMES[3]).keywords("right strafe farming key"),
						key("Walk forward", dev.skyglass.garden.FarmKeys.NAMES[4]).keywords("forward farming key"),
						key("Walk back", dev.skyglass.garden.FarmKeys.NAMES[5]).keywords("back backwards farming key"),
						key("Jump", dev.skyglass.garden.FarmKeys.NAMES[6]).keywords("jump farming key"),
						key("Sneak", dev.skyglass.garden.FarmKeys.NAMES[7]).keywords("sneak shift farming key"))
				.group("", "",
						button("All back to your usual keys", dev.skyglass.garden.FarmKeys::clear));
		// 6.12.2026: the pests with the loadout for them on a page of their own (the Farming page had more than sixty rows)
		Page farmPests = page("Pests & Loadout", "Pests on the Garden: when they come, where they are, and the gear for them.", Symbols.EYE, Ui.YELLOW)
				.group("Loadout for the pests", "The gear that shortens the pest cooldown counts the moment you wear it: change shortly before its end, and back when the pests are there.",
						feature("Title when to change your loadout", c -> c.loadoutRemind, (c, v) -> c.loadoutRemind = v).loud().recommended()
								.note("And when to change back; only while you farm").keywords("loadout switch pest cooldown title gear equipment pesthunter blossom swap"),
						stepper("When the cooldown is down to", 0, 300, 5, c -> c.loadoutSwitchAt, (c, v) -> c.loadoutSwitchAt = (int) v,
								v -> v < 1 ? "Over" : v >= 60 ? Math.round(v) / 60 + "m " + Math.round(v) % 60 + "s" : Math.round(v) + " s").when(c -> c.loadoutRemind),
						loadoutMenu("Pest loadout", c -> c.pestLoadout, (c, v) -> c.pestLoadout = v).note("Open the Loadouts menu once, then yours are listed").when(c -> c.loadoutRemind)
								.keywords("pest loadout name"),
						loadoutMenu("Farming loadout", c -> c.farmLoadout, (c, v) -> c.farmLoadout = v).when(c -> c.loadoutRemind).keywords("farming loadout name"))
				.group("Pests", "",
						feature("Pest ESP", c -> c.gardenPests, (c, v) -> c.gardenPests = v).soft().recommended()
								.note("Your vinyl's pest purple, the contest crop's gold"),
						feature("Infested plots: border and number", c -> c.pestPlots, (c, v) -> c.pestPlots = v).recommended()
								.note("As the tab list's Pests widget names them").keywords("pest infested plot border outline number garden"),
						feature("Title when pests spawn", c -> c.pestSpawnTitle, (c, v) -> c.pestSpawnTitle = v).loud().recommended()
								.note("The scoreboard says how long ago").keywords("pest spawn title plot yuck eww last"),
						feature("Title before the pest cooldown ends", c -> c.pestCooldownWarn, (c, v) -> c.pestCooldownWarn = v).loud().recommended()
								.note("Not when the title for your loadout says it at that moment").keywords("pest cooldown timer warning title gear"),
						stepper("Seconds before", 1, 60, 1, c -> c.pestCooldownSecs, (c, v) -> c.pestCooldownSecs = (int) v, unit(" s")).when(c -> c.pestCooldownWarn),
						feature("Title when a pest trap is full or without bait", c -> c.pestTrapAlerts, (c, v) -> c.pestTrapAlerts = v).loud().recommended()
								.keywords("pest trap full bait title"),
						feature("Title when a plot's spray is over", c -> c.sprayOverTitle, (c, v) -> c.sprayOverTitle = v).loud().recommended()
								.keywords("spray sprayonator expired over title plot"),
						key("Teleport to an infested plot", "@pestPlot").note("One /plottp per press").keywords("pest plot teleport plottp key warp infested"),
						feature("Configure Plots: plots with pests framed", c -> c.plotPests, (c, v) -> c.plotPests = v).recommended()
								.note("Red, with how many - right-click one to go there").keywords("configure plots desk pests infested frame count plot menu"),
						feature("Pests by kind on the profit card", c -> c.pestProfit, (c, v) -> c.pestProfit = v).recommended()
								.note("How many of each, what their drops were worth").keywords("pest profit kind slug rat drops tracker"),
						feature("Plot borders", c -> c.gardenPlotBorders, (c, v) -> c.gardenPlotBorders = v),
						stepper("Build limit", 59, 200, 1, c -> c.gardenBuildTop <= 0 ? 59 : c.gardenBuildTop, (c, v) -> c.gardenBuildTop = v <= 59 ? 0 : (int) v,
								v -> v <= 59 ? "Auto" : "y " + Math.round(v)).when(c -> c.gardenPlotBorders));
		Page farming = area(page("Farming", "The Garden: pests, plots and visitors.", Symbols.LEAF, Ui.YELLOW)
				.group("", "",
						feature("Farming card", c -> c.farmingHud, (c, v) -> c.farmingHud = v).recommended().note("Blocks per second, crops per hour, yaw / pitch"),
						sw("Coins per hour on the card", c -> c.farmingCoins, (c, v) -> c.farmingCoins = v).note("What your crops are worth - on Ironman at the NPC")
								.when(c -> c.farmingHud).keywords("coins per hour profit npc crops farming money"),
						sw("Farming Fortune on the card", c -> c.farmingFortune, (c, v) -> c.farmingFortune = v).note("And the crop's own - needs the tab list's Stats")
								.when(c -> c.farmingHud || c.milestoneHud).keywords("true farming fortune crop fortune card"),
						sw("Tool level on the card", c -> c.farmingTool, (c, v) -> c.farmingTool = v).note("And when it needs an Overclock").when(c -> c.farmingHud || c.milestoneHud)
								.keywords("hoe level tool overclock progress card"),
						sw("Rare crops of this session", c -> c.farmingRare, (c, v) -> c.farmingRare = v).note("Cropie, Squash, Dung … under the milestone (or farming) card").when(c -> c.farmingHud || c.milestoneHud)
								.keywords("rare crop cropie squash fermento helianthus burrowing spores counter tracker drops"),
						sw("Today's blocks on the card", c -> c.farmingToday, (c, v) -> c.farmingToday = v).note("/sg farm today, week, month, all").when(c -> c.farmingHud || c.milestoneHud)
								.keywords("crop break tracker today week month blocks uptime history"),
						feature("The crop's icon on farming tools", c -> c.toolCropIcon, (c, v) -> c.toolCropIcon = v).recommended()
								.note("Small in the corner, in the hotbar and in menus").keywords("crop icon tool hotbar farming toolkit hoe"),
						link("Keys while you farm", farmKeys).keywords("custom keybinds farming tool garden keys remap attack space"),
						feature("Title before the end of a lane", c -> c.laneEndTitle, (c, v) -> c.laneEndTitle = v).loud().recommended()
								.note("Learned from your own walking: from the second lane on").keywords("lane end switch notification farm row turn"),
						stepper("Seconds before the end", 1, 5, 1, c -> c.laneEndSecs, (c, v) -> c.laneEndSecs = (int) v, unit(" s")).when(c -> c.laneEndTitle),
						feature("Title when a Crop Fever starts", c -> c.cropFeverTitle, (c, v) -> c.cropFeverTitle = v).loud().recommended()
								.note("Its seconds stand on the farming card").keywords("crop fever title timer ultimate enchantment"),
						feature("A fishing rod breaks nothing on the Garden", c -> c.rodGuardGarden, (c, v) -> c.rodGuardGarden = v).recommended()
								.keywords("fishing rod guard break crops prevent"),
						sw("Slower mouse with a farming tool", c -> c.farmMouseSlow, (c, v) -> c.farmMouseSlow = v).note("A finer aim for your farm's angle")
								.keywords("mouse sensitivity slow farming tool angle yaw"),
						slider("Mouse speed", 10, 90, 5, c -> c.farmMouseFactor, (c, v) -> c.farmMouseFactor = (int) v, v -> Math.round(v) + "%").when(c -> c.farmMouseSlow),
						key("Mouse lock off / on", "@mouseLock").note("The camera stays while you farm; lets go after a minute without farming")
								.keywords("mouse lock camera angle yaw pitch sensitivity farming"))
				.group("Cards", "Each has its own place (HUD editor). What a card shows leaves the scoreboard.",
						feature("Crop milestone", c -> c.milestoneHud, (c, v) -> c.milestoneHud = v).recommended()
								.note("Tier, crops and time left at your rate - past tier 46 too").keywords("crop milestone card hud eta tier progress overflow"),
						sw("With the other crops", c -> c.milestoneOthers, (c, v) -> c.milestoneOthers = v).note("The soonest first: those you have farmed").when(c -> c.milestoneHud)
								.keywords("best crop display next milestone list"),
						sw("With the farming weight per hour", c -> c.weightPerHour, (c, v) -> c.weightPerHour = v).note("Elite's formula, worked out on your computer").when(c -> c.milestoneHud)
								.keywords("farming weight elite per hour formula"),
						feature("Farming weight and rank", c -> c.weightHud, (c, v) -> c.weightHud = v).recommended().playersOwn()
								.note("Asks eliteskyblock.com with your player and profile id").when(c -> dev.skyglass.garden.EliteRanks.available())
								.keywords("farming weight elite rank leaderboard next player overtake eta"),
						seg("Ranks among", new String[] {"Everyone", "Ironman"}, c -> c.ranksOwnMode ? 1 : 0, (c, i) -> c.ranksOwnMode = i == 1)
								.when(c -> dev.skyglass.garden.EliteRanks.available() && c.ironman()).keywords("elite rank ironman everyone leaderboard"),
						screen("Leaderboards", dev.skyglass.garden.RanksScreen::of, () -> "Open").when(c -> dev.skyglass.garden.EliteRanks.available())
								.note("/sg farm ranks: weight, crops, pests").keywords("elite leaderboard top farmers crop collection ranks"),
						feature("Pests", c -> c.pestHud, (c, v) -> c.pestHud = v).recommended()
								.note("Alive, cooldown, loadout, plots, spray, vinyl, traps").keywords("pest card hud cooldown spray vinyl traps plots"),
						feature("Jacob's contest", c -> c.contestHud, (c, v) -> c.contestHud = v).recommended()
								.note("Its time, its crops and how fast you farm them").keywords("jacob contest card hud next crops timer"),
						stepper("Minutes before it starts", 1, 40, 1, c -> c.contestLead, (c, v) -> c.contestLead = (int) v, unit(" min")).when(c -> c.contestHud),
						feature("Visitors", c -> c.visitorHud, (c, v) -> c.visitorHud = v).note("The next one, who waits, what they want and what you have")
								.keywords("visitor card hud shopping list next timer"),
						feature("Composter", c -> c.composterHud, (c, v) -> c.composterHud = v).note("Organic matter, fuel, time left").keywords("composter card hud organic matter fuel"))
				.group("Pests", "",
						link("Pests and your loadout for them", farmPests).keywords("pest loadout switch cooldown esp spray trap plot borders title"))
				.group("Visitors", "",
						feature("Arrival title, offer cost card", c -> c.visitorHelper, (c, v) -> c.visitorHelper = v).loud().recommended(),
						feature("Your stock on Accept Offer", c -> c.visitorStock, (c, v) -> c.visitorStock = v).recommended()
								.note("Tooltip: have / need, stacks, craftable - sacks, storage, inventory").keywords("visitor stock have need items required sacks ironman craftable stacks"),
						feature("How long you would farm what is missing", c -> c.visitorFarmTime, (c, v) -> c.visitorFarmTime = v).recommended().when(c -> c.visitorStock)
								.note("In the same tooltip, at your last rate for that crop").keywords("visitor farm time amount ironman missing crops"),
						feature("Rare reward: gold frame, Refuse locked", c -> c.visitorRareGuard, (c, v) -> c.visitorRareGuard = v).recommended()
								.note("Hold Ctrl to refuse anyway").keywords("visitor rare reward refuse lock bouquet bandana dedication overgrown grass"),
						feature("Title when the visitor queue is full", c -> c.visitorQueueFull, (c, v) -> c.visitorQueueFull = v).loud().recommended()
								.note("The scoreboard shows the next visitor's time").keywords("visitor queue full next visitor timer title"),
						feature("Shopping list on the scoreboard", c -> c.boardVisitorList, (c, v) -> c.boardVisitorList = v).recommended()
								.note("What your waiting visitors ask for, have / need - read when you open their menu")
								.keywords("visitor shopping list items needed scoreboard sacks have need"))
				.group("Milestones and contests", "/sg farm 5000 wheat: worth, time at your rate, milestone. /sg farm 1h wheat: what an hour brings.",
						feature("Title 5 seconds before a crop milestone", c -> c.milestoneTitle, (c, v) -> c.milestoneTitle = v).loud().recommended()
								.note("The scoreboard shows the time to it while you farm").keywords("crop milestone title time eta tier farming"),
						feature("After Jacob's contest: blocks and BPS, a personal best", c -> c.contestSummary, (c, v) -> c.contestSummary = v).recommended()
								.keywords("jacob contest blocks per second bps summary farming"),
						feature("Crop Milestones and Crop Upgrades: the tier as a number", c -> c.cropTiers, (c, v) -> c.cropTiers = v).recommended()
								.note("Green at the last tier").keywords("crop milestones upgrades tier number garden desk"),
						feature("Anita: medal offers and Fortune upgrades", c -> c.anitaHelper, (c, v) -> c.anitaHelper = v)
								.recommended()
								.keywords("anita gold silver bronze medals jacob tickets extra farming fortune"),
						feature("Jacob: crops to the next medal", c -> c.jacobMedalTarget, (c, v) -> c.jacobMedalTarget = v)
								.recommended()
								.note("Uses a recorded cutoff for the same crop when available")
								.keywords("jacob medal goal cutoff"),
						feature("Jacob's menu: medal labels", c -> c.contestMarks, (c, v) -> c.contestMarks = v)
								.recommended()
								.keywords("jacob contest medal bronze silver gold platinum diamond reward"),
						feature("Title with the food he means", c -> c.hungryHiker, (c, v) -> c.hungryHiker = v).loud()
								.recommended()
								.keywords("hungry hiker food riddle npc farming islands"),
						feature("Jacob's menu: the next contests in your time", c -> c.contestTimes, (c, v) -> c.contestTimes = v).recommended()
								.note("Summer 4th · 17:35 (in 25m)").keywords("jacob farming contest upcoming schedule time clock real"))
				.group("Greenhouse", "",
						screen("Mutation planner", dev.skyglass.garden.Greenhouse::screen, () -> "Open")
								.keywords("greenhouse mutation bed layout scan plants crops"))
				.group("Composter", "",
						feature("Card: what to feed it (organic matter, fuel)", c -> c.composterCard, (c, v) -> c.composterCard = v)
								.note("The cheapest per 1,000 - on Ironman what you hold").keywords("composter organic matter fuel compost cheapest"),
						feature("Title when the composter runs out", c -> c.composterLow, (c, v) -> c.composterLow = v).loud().recommended()
								.note("Under five minutes left").keywords("composter empty low organic matter fuel time left title"),
						feature("In its menus: organic matter, fuel and upgrades as numbers", c -> c.composterNumbers, (c, v) -> c.composterNumbers = v).recommended()
								.note("Red while too little to start; the compost you can collect").keywords("composter organic matter fuel meter number compost"))
				.group("Chat", "Hide lines on the Garden.",
						sw("Visitors' talk", c -> c.chatHideVisitorTalk, (c, v) -> c.chatHideVisitorTalk = v).note("Not Beth, Maeve and Spaceman")
								.keywords("chat hide visitor npc talk dialogue garden"),
						sw("A visitor's rewards in one line", c -> c.visitorChatCompact, (c, v) -> c.visitorChatCompact = v).note("Hover it for the whole block")
								.keywords("chat visitor offer accepted rewards compact one line copper garden xp"),
						sw("\"No pests\" line of the vacuum", c -> c.chatHideNoPests, (c, v) -> c.chatHideNoPests = v).keywords("chat hide pests vacuum not any"),
						sw("Pests that spawned", c -> c.chatHidePestSpawn, (c, v) -> c.chatHidePestSpawn = v).note("The title and the pest card say it").keywords("chat hide pest spawn yuck eww gross teleport"),
						sw("Kernels added to your purse", c -> c.chatHideKernels, (c, v) -> c.chatHideKernels = v).keywords("chat hide kernel harvest feast donation")),
				"Farming", "Everything for the Garden. It only shows there.");

		// ---------------------------------------------------------------- Mushroom Desert (1.59.39)
		Page desert = area(page("Mushroom Desert", "Glowing mushrooms and Trevor's hunt.", Symbols.MUSHROOM, Ui.ORANGE)
				.group("Glowing Mushroom Cave", "Only the mushrooms with particles give Glowing Mushrooms. A soft cheat, openly marked.",
						feature("Glowing mushrooms (ESP)", c -> c.glowingMushrooms, (c, v) -> c.glowingMushrooms = v).soft().recommended()
								.note("Outlined through walls, gone the moment you pick them").keywords("glowing mushroom cave highlight esp moby chum shears red brown"))
				.group("Trevor the Trapper", "Trevor names the area. SkyGlass leads there, finds the animal and leads you back for the next one.",
						feature("Way to your animal and back to Trevor", c -> c.peltGuide, (c, v) -> c.peltGuide = v).recommended()
								.note("/sg goto stop ends it for this hunt").keywords("trevor trapper pelt pelts animal hunt path pathfinder way route oasis gorge settlement"),
						feature("Your animal glows (ESP)", c -> c.peltEsp, (c, v) -> c.peltEsp = v).soft().recommended()
								.note("Through walls, in its rarity's colour").keywords("trevor trapper pelt animal esp glow trackable untrackable undetected endangered elusive")),
				"Mushroom Desert", "Everything for the Mushroom Desert. It only shows there.");

		// ---------------------------------------------------------------- Foraging & Hunting
		Page huntMobsPage = page("Hunting ESP: which mobs", "Galatea and Torrhus Canyon: only the mobs switched on here glow. A mob joins the list when you meet it; the Critter Safari always shows every critter.", Symbols.EYE, Ui.GREEN)
				.group("", "Switch \"met for the first time\" off and only the mobs you switch on below glow.", huntMobControls())
				.group("Mobs met so far", "", huntMobList());
		Page foraging = area(page("Foraging & Hunting", "Trees, shards and the hunt.", Symbols.TREE, Ui.GREEN)
				.group("Trees", "Cutting trees on Galatea and in the Park.",
						feature("Foraging card", c -> c.foragingHud, (c, v) -> c.foragingHud = v).recommended()
								.note("Tree, sweep, toughness, gifts, logs / h, whispers / h, lottery, weather, hives, traps")
								.keywords("foraging card tree sweep logs per hour fig mangrove rate whispers"),
						feature("Plain tree breaking: no turning logs", c -> c.plainTrees, (c, v) -> c.plainTrees = v).recommended()
								.note("Hypixel's log animation is left out").keywords("fig log turn rotate spin animation tree break"),
						feature("Trees being cut: progress through walls", c -> c.foragingTrees, (c, v) -> c.foragingTrees = v).soft().recommended()
								.note("Fresh ones green - a big share of the gift").keywords("tree progress percent esp share gift"),
						feature("Helix trees: the blocks to cut now", c -> c.helixOrder, (c, v) -> c.helixOrder = v).recommended()
								.note("Beige first, then red - the wrong order halves the logs").keywords("helix order stripped birch mangrove"),
						feature("A mob that fell from a tree glows", c -> c.fallenGlow, (c, v) -> c.fallenGlow = v).soft().recommended()
								.keywords("phantom fell tree mob glow esp"),
						sw("Mute the phantoms", c -> c.mutePhantoms, (c, v) -> c.mutePhantoms = v)
								.note("On the foraging islands and in the Safari").keywords("phantom sound mute silent quiet safari galatea"))
				.group("Tree titles", "Whether they show, how big and where is yours to choose.",
						feature("Tree gift title: your share of the tree", c -> c.treeGiftTitle, (c, v) -> c.treeGiftTitle = v).loud().recommended()
								.note("TREE GIFT - you cut 62% of the Fig Tree").keywords("tree gift title share cut percent"),
						feature("TIMBER title when a tree falls", c -> c.foragingTitles, (c, v) -> c.foragingTitles = v).loud().keywords("timber title tree felled"),
						slider("Tree title size", 50, 250, 10, c -> c.treeTitleSize, (c, v) -> c.treeTitleSize = (int) v, unit(" %"))
								.when(c -> c.treeGiftTitle || c.foragingTitles),
						screen("Tree title place", p -> {
							GlassConfig.save();
							return new dev.skyglass.hud.HudEditorScreen(p);
						}, () -> "HUD editor").when(c -> c.treeGiftTitle || c.foragingTitles).note("Drag \"Tree gift title\" where you want it").keywords("tree title position move where"))
				.group("Tree gifts in chat", "",
						feature("Tree gift in one chat line", c -> c.compactGift, (c, v) -> c.compactGift = v).recommended()
								.note("Hover it for the whole message").keywords("tree gift compact chat"),
						feature("Hide the Sweep Details chat lines", c -> c.foragingHideSweepChat, (c, v) -> c.foragingHideSweepChat = v).recommended(),
						feature("Tree gift, bonus gifts, Queen Bee moments", c -> c.foragingMoments, (c, v) -> c.foragingMoments = v).loud().recommended()
								.note("And the bracket of a Starlyn contest").when(c -> c.moments),
						feature("Contest result in one chat line", c -> c.contestOneLine, (c, v) -> c.contestOneLine = v).recommended()
								.note("Bracket, points, where to claim - hover it for every line").keywords("starlyn contest agatha miria result bracket points personal best chat compact"))
				.group("Galatea", "Moonglade's weather, honeyhives, beacons and what grows there.",
						feature("Moonfall and Thunderstorm times", c -> c.weatherTimer, (c, v) -> c.weatherTimer = v).recommended()
								.note("On the card before it starts, a title when it does").keywords("weather moonfall thunderstorm fortune moonglade"),
						feature("Honeyhives: an hour after looting", c -> c.hiveTimers, (c, v) -> c.hiveTimers = v).recommended()
								.note("Every hive of Torrhus, a title when one is ready, /sg hives shows the way").keywords("honeyhive timer refill cooldown route"),
						feature("Protected trees: label and a title when you hit one", c -> c.protectedTrees, (c, v) -> c.protectedTrees = v).recommended()
								.note("Cutting one costs 1,000 coins - coat it with honeycomb instead").keywords("tree protection order protected fine honeycomb"),
						feature("Highlight full honeyhives, lushlilacs, sea lumies, veilshrooms", c -> c.foragingHighlight, (c, v) -> c.foragingHighlight = v).soft()
								.keywords("lushlilac sea lumies veilshroom honeyhive esp"),
						feature("Ruby Veilshroom: when it grows back", c -> c.veilshroomTimer, (c, v) -> c.veilshroomTimer = v).recommended()
								.keywords("veilshroom respawn timer"),
						feature("Beacon out of stacks: a title", c -> c.beaconAlert, (c, v) -> c.beaconAlert = v).loud().recommended()
								.keywords("moonglade beacon stacks tune"))
				.group("Hunting", "Torrhus Canyon, Moonglade and the Safari.",
						feature("Lasso progress under the crosshair", c -> c.lassoHud, (c, v) -> c.lassoHud = v).recommended().note("REEL big at the top too"),
						sw("Hide Hypixel's own lasso bar over the mob", c -> c.lassoHideTag, (c, v) -> c.lassoHideTag = v).when(c -> c.lassoHud)
								.note("So it is not there twice").keywords("lasso bar tag double hide reel"),
						feature("Mob ESP: every critter", c -> c.huntingEsp, (c, v) -> c.huntingEsp = v).soft().recommended()
								.note("Galatea: in the colour each mob shows most; Torrhus and the Safari: by kind or rarity")
								.keywords("critter safari esp glow hideonleaf blue jay birries colour color galatea"),
						sw("Thick box around every critter", c -> c.critterBoxes, (c, v) -> c.critterBoxes = v).soft().when(c -> c.huntingEsp && c.espBoxes),
						link("Which mobs glow", huntMobsPage).soft().when(c -> c.huntingEsp).note("Galatea and Torrhus: a switch per mob you met").keywords("esp mobs choose galatea torrhus"),
						feature("Huntrap full: a title", c -> c.huntrapAlert, (c, v) -> c.huntrapAlert = v).loud().recommended()
								.keywords("huntrap trap hunting full"),
						feature("Empty Huntrap: no click in the toolkit", c -> c.huntrapGuard, (c, v) -> c.huntrapGuard = v).recommended()
								.note("Red frame; hold Ctrl to click it anyway").keywords("huntrap trap misclick guard lock protect toolkit empty click"),
						feature("Floor drops through walls", c -> c.huntFloorDrops, (c, v) -> c.huntFloorDrops = v).soft().recommended()
								.note("Galatea and Torrhus: a box and a beam, like in the Safari").keywords("floor drop shard ground esp box beam moonglade galatea torrhus"),
						button("Hideonleaf / Hideonsun route off / on", dev.skyglass.foraging.ForagingSpots::togglePop)
								.note("From spot to spot, the nearest next - also /sg hideonleaf or a key (Keys)").keywords("hideonleaf hideonsun route spots shulker"),
						stepper("ESP line width", 2, 12, 1, c -> c.espLineWidth, (c, v) -> c.espLineWidth = (int) v, NUM).soft().keywords("esp thick thicker line"))
				.group("Shards", "",
						feature("Each shard pops up with its value", c -> c.shardMoments, (c, v) -> c.shardMoments = v).loud().recommended().when(c -> c.moments),
						feature("Short shard lines in chat", c -> c.huntingCompactChat, (c, v) -> c.huntingCompactChat = v).recommended()
								.note("Capture, charm, loot share; repeats count up. Hover: Hypixel's line").keywords("shard capture charm loot share chat compact short spam hunting repeat fold"),
						feature("Shards card", c -> c.shardCard, (c, v) -> c.shardCard = v).note("What came, per hour, worth"),
						feature("Attribute Menu: the shards you still need", c -> c.shardNeeds, (c, v) -> c.shardNeeds = v).recommended()
								.note("To the next level and to max; \"?\" asks SkyAttribute's AI")
								.keywords("attribute menu hunting box shards need missing level max syphon skyattribute ai ask fusion"),
						feature("Hunting Box: card with what your shards are worth", c -> c.huntingBox, (c, v) -> c.huntingBox = v)
								.note("And what the next level costs; only while the list above is off").keywords("hunting box shards value attribute level syphon"),
						feature("Attribute levels and shards on their icons", c -> c.attributeMarks, (c, v) -> c.attributeMarks = v).recommended()
								.note("Attribute Menu: the level, switched off red. Hunting Box: how many you own, ready to syphon green")
								.keywords("attribute menu level number enabled disabled off toggle hunting box shards owned syphon ready frame"))
				.group("Critter Safari", "You play, SkyGlass keeps count and shows the way. Keys for the guide and /warp torrhus: Keys.",
						feature("Safari card", c -> c.safariHud, (c, v) -> c.safariHud = v).recommended()
								.note("Capsules, time, caught per biome, what the big ones need").keywords("safari card hud capsules time biome wumpa doomspiral gemzie"),
						feature("Safari places through walls", c -> c.safariMarkers, (c, v) -> c.safariMarkers = v).soft().recommended()
								.note("Full beehives, floor drops, bells, campfires, Birdfeeder").keywords("safari beehive bee nest honeybug floor drop gem incense bell campfire birdfeeder esp"),
						feature("Safari guide: path to the next critter", c -> c.safariGuide, (c, v) -> c.safariGuide = v).soft().recommended()
								.note("One you have not caught yet, your biome first").keywords("safari guide route path next critter"),
						feature("Critter Capsule flight and target", c -> c.huntingTrajectory, (c, v) -> c.huntingTrajectory = v).soft()
								.note("Green when the capsule will hit").keywords("critter capsule throw arc line trajectory"),
						sw("Aim point for critters that walk", c -> c.capsuleLead, (c, v) -> c.capsuleLead = v).soft().when(c -> c.huntingTrajectory)
								.keywords("aim lead point catch chance rarity"),
						stepper("Line width", 2, 12, 1, c -> c.capsuleLineWidth, (c, v) -> c.capsuleLineWidth = (int) v, NUM).soft().when(c -> c.huntingTrajectory),
						stepper("Capsule speed", 50, 400, 5, c -> c.capsuleSpeed, (c, v) -> c.capsuleSpeed = (int) v, v -> String.format(Locale.ROOT, "%.2f", v / 100.0)).soft().when(c -> c.huntingTrajectory),
						stepper("Capsule gravity", 0, 120, 2, c -> c.capsuleGravity, (c, v) -> c.capsuleGravity = (int) v, v -> String.format(Locale.ROOT, "%.3f", v / 1000.0)).soft().when(c -> c.huntingTrajectory)),
				"Foraging", "Everything for the Park, Galatea and the hunt. It only shows there.");
		combat.last("Goals", "Damage numbers");
		fishing.last("Rings", "Hide", "Chat and session");
		foraging.last("Tree titles", "Tree gifts in chat");
		return new Pages(combat, fishing, farming, desert, foraging);
	}
}
