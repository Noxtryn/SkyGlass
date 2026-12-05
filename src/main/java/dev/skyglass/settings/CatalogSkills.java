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
						feature("Titles: boss, slain + time, failed", c -> c.slayerAlerts, (c, v) -> c.slayerAlerts = v).recommended(),
						feature("Park: every miniboss until you hit it once", c -> c.miniTag, (c, v) -> c.miniTag = v).recommended()
								.note("A title, a glow through walls; first hit bright note, second low").keywords("miniboss mini boss park howling cave wolf sven tag hit loot"),
						feature("Sven: title before the pups come", c -> c.svenPups, (c, v) -> c.svenPups = v).recommended()
								.note("At a little over half health").keywords("sven wolf slayer pups packmaster"),
						feature("BOSS SOON when the quest is 90% full", c -> c.slayerSoon, (c, v) -> c.slayerSoon = v).recommended(),
						feature("Boss card: health, hits, time left", c -> c.slayerBossCard, (c, v) -> c.slayerBossCard = v).recommended(),
						feature("Miniboss bars at the top", c -> c.slayerMiniBars, (c, v) -> c.slayerMiniBars = v).recommended()
								.note("Name and health of the minibosses near you, under the boss card").keywords("miniboss bar health top slayer"),
						feature("Slayer session card", c -> c.slayerSessionCard, (c, v) -> c.slayerSessionCard = v).note("Quest, bosses, level, RNG"),
						feature("Goal in the card: recipe steps, big show on the drop", c -> c.slayerGoalRows, (c, v) -> c.slayerGoalRows = v).recommended()
								.when(c -> c.slayerSessionCard).note("/sg goal <item> sets it, /sg goal off removes it").keywords("goal ironman recipe overflux capacitor golden tooth wolf sack"),
						feature("Drops as moments", c -> c.luckDrops, (c, v) -> c.luckDrops = v).recommended().when(c -> c.moments))
				.group("Goals", "What you slay for. The card shows the steps, the bosses it takes and what the quests cost.",
						goalMenu("Zombie", dev.skyglass.combat.SlayerHelper.Kind.REVENANT), goalMenu("Spider", dev.skyglass.combat.SlayerHelper.Kind.TARANTULA),
						goalMenu("Wolf", dev.skyglass.combat.SlayerHelper.Kind.SVEN), goalMenu("Enderman", dev.skyglass.combat.SlayerHelper.Kind.VOID),
						goalMenu("Blaze", dev.skyglass.combat.SlayerHelper.Kind.INFERNO), goalMenu("Vampire", dev.skyglass.combat.SlayerHelper.Kind.VAMPIRE))
				.group("Your boss", "",
						feature("Line to your boss", c -> c.slayerTracer, (c, v) -> c.slayerTracer = v).soft(),
						feature("Hide other players' bosses", c -> c.slayerHideOthers, (c, v) -> c.slayerHideOthers = v).recommended(),
						feature("Boss mechanics", c -> c.slayerMechanics, (c, v) -> c.slayerMechanics = v).recommended().note("Chips, titles, pillar, egg sacs, heads"),
						feature("Boss and miniboss glow", c -> c.slayerGlow, (c, v) -> c.slayerGlow = v).soft().recommended(),
						feature("Boss ESP: box and health through walls", c -> c.slayerBossEsp, (c, v) -> c.slayerBossEsp = v).soft(),
						feature("Voidgloom beacon: box, line and timer", c -> c.slayerBeacon, (c, v) -> c.slayerBeacon = v).recommended())
				.group("Combat", "",
						screen("Custom Mob ESP", p -> new dev.skyglass.combat.MobEspScreen(p), () -> {
							int n = dev.skyglass.combat.MobEsp.entries().size();
							return n == 0 ? "None" : n + (n == 1 ? " mob" : " mobs");
						}).soft().keywords("glow outline"),
						feature("Power orb card", c -> c.deployableHud, (c, v) -> c.deployableHud = v).recommended(),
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
						sw("Health numbers out of the name", c -> c.mobHealthHideNumbers, (c, v) -> c.mobHealthHideNumbers = v).when(c -> c.mobHealthBars)
								.keywords("hide health numbers name tag"),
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
				"Slayer", "Slayer bosses and fights. The cards show while your quest runs.");

		// ---------------------------------------------------------------- Fishing
		Page fishing = area(page("Fishing", "Bites, sea creatures and fishing sessions.", Symbols.FISH, Ui.TEAL)
				.group("Alerts", "",
						feature("Bite alert, timer, rare creatures", c -> c.fishingAlerts, (c, v) -> c.fishingAlerts = v).recommended(),
						feature("Big entrance for mythic catches", c -> c.fishingCinematic, (c, v) -> c.fishingCinematic = v).recommended()
								.note("Lord Jawbus, Thunder and the other mythic ones").when(c -> c.fishingAlerts)
								.keywords("jawbus thunder mythic rare catch animation cinematic entrance title"),
						feature("Catches as moments", c -> c.fishingMoments, (c, v) -> c.fishingMoments = v).recommended().when(c -> c.moments),
						feature("Good / great / outstanding catches", c -> c.fishingTreasureTitles, (c, v) -> c.fishingTreasureTitles = v),
						feature("Rare catch: tell your party where", c -> c.partyCatchShare, (c, v) -> c.partyCatchShare = v).recommended()
								.note("One short party line with your coordinates - Feesh and SkyHanni understand it. A Yeti adds \"Lootshare!\"")
								.when(c -> c.fishingAlerts)
								.keywords("party share chat coordinates waypoint yeti jerry reindrake jawbus rare catch feesh").playersOwn(),
						feature("Party's rare catches: title and way", c -> c.partyCatchShow, (c, v) -> c.partyCatchShow = v).recommended()
								.note("Their title with their name, and the path to them when nothing else is shown")
								.keywords("party rare catch title waypoint path coordinates feesh skyhanni"),
						feature("Kill alert: cap reached or 5 minutes", c -> c.fishingCapAlert, (c, v) -> c.fishingCapAlert = v).recommended(),
						stepper("Sea creature cap", 5, 60, 1, c -> c.fishingCap, (c, v) -> c.fishingCap = (int) v, NUM).when(c -> c.fishingCapAlert),
						feature("Running out of air", c -> c.fishingAirAlert, (c, v) -> c.fishingAirAlert = v)
								.note("Also when you dive without a rod").keywords("air breath bubbles dive diving underwater drown galatea sea lumies"),
						feature("Hotspot near you / gone", c -> c.fishingHotspots, (c, v) -> c.fishingHotspots = v))
				.group("Bite", "",
						feature("Bell sound on a bite", c -> c.fishingBiteSound, (c, v) -> c.fishingBiteSound = v).recommended(),
						feature("Ring around the crosshair", c -> c.fishingBiteRing, (c, v) -> c.fishingBiteRing = v),
						feature("Bobber timer", c -> c.fishingBobberTimer, (c, v) -> c.fishingBobberTimer = v).recommended()
								.note("Seconds in water or lava beside it; green from 20 s in lava (Slugfish)")
								.keywords("bobber timer seconds hook water lava slugfish trophy wait"),
						sw("Hide the timer over the bobber", c -> c.fishingHideTag, (c, v) -> c.fishingHideTag = v),
						sw("Smooth bobber", c -> c.fishingSmoothBobber, (c, v) -> c.fishingSmoothBobber = v)
								.note("It flies by itself, no stops or hanging").keywords("bobber hook stuck stops hangs cast throw smooth"))
				.group("Sea creatures", "",
						feature("Sea creature card", c -> c.fishingTracker, (c, v) -> c.fishingTracker = v),
						seg("Card shows", new String[] {"Session", "All time"}, c -> c.fishingTrackerTotal ? 1 : 0, (c, i) -> c.fishingTrackerTotal = i == 1).when(c -> c.fishingTracker),
						stepper("Creatures listed", 3, 15, 1, c -> c.fishingTrackerRows, (c, v) -> c.fishingTrackerRows = (int) v, NUM).when(c -> c.fishingTracker),
						feature("Rare creatures nearby: health and glow", c -> c.fishingNearby, (c, v) -> c.fishingNearby = v).soft().recommended(),
						feature("Rare creature slain: stamp with the time", c -> c.fishingKillTime, (c, v) -> c.fishingKillTime = v).recommended()
								.note("Last kill on the scoreboard; the stamp only with Moments").keywords("kill time fight slain jawbus thunder"))
				.group("Scoreboard", "In the scoreboard's Fishing part while you fish, each row only while it has a value. Golden fish, totem, cap, health and kill time come from their own switches.",
						feature("Title when your bait changes, warning when it runs out", c -> c.baitWarn, (c, v) -> c.baitWarn = v).recommended()
								.keywords("bait fishing title warning empty change"),
						feature("Title for a cocooned sea creature", c -> c.cocoonTitle, (c, v) -> c.cocoonTitle = v).recommended()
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
						feature("Totem: title 30 s before it ends", c -> c.fishingTotemWarn, (c, v) -> c.fishingTotemWarn = v).recommended().when(c -> c.fishingTotem)
								.note("Place a new one").keywords("totem corruption warning runs out place new title"),
						feature("Totem of Corruption range", c -> c.fishingTotemRing, (c, v) -> c.fishingTotemRing = v))
				.group("Hide", "",
						feature("Other players' chum buckets", c -> c.fishingHideChum, (c, v) -> c.fishingHideChum = v),
						feature("Players close to your bobber", c -> c.fishingHidePlayersNearBobber, (c, v) -> c.fishingHidePlayersNearBobber = v),
						feature("Other players' hooks", c -> c.fishingHideHooks, (c, v) -> c.fishingHideHooks = v).recommended())
				.group("Chat and session", "",
						feature("Compact catch lines in chat", c -> c.fishingCompactChat, (c, v) -> c.fishingCompactChat = v).recommended()
								.note("Hover: Hypixel's line, what a trophy fish needs").keywords("chat catch line compact trophy condition requirement needs hover slugfish"),
						feature("Since the last one of each", c -> c.fishingSinceEach, (c, v) -> c.fishingSinceEach = v).recommended()
								.note("LORD JAWBUS · after 312, Radioactive Vial · after 23 Jawbus")
								.keywords("since last jawbus thunder rare catch drop radioactive vial after count"),
						feature("Session recap when you stop fishing", c -> c.fishingRecap, (c, v) -> c.fishingRecap = v)),
				"Fishing", "Everything for fishing. It shows while your rod is out. Keep two Hypixel settings on: Fishing Status Holograms (bite timer, !!!) and Sea Creature Chat (catch lines).");

		// ---------------------------------------------------------------- Farming
		Page farming = area(page("Farming", "The Garden: pests, plots and visitors.", Symbols.LEAF, Ui.YELLOW)
				.group("", "",
						feature("Farming card", c -> c.farmingHud, (c, v) -> c.farmingHud = v).recommended().note("Blocks per second, crops per hour, yaw / pitch"),
						sw("Coins per hour on the card", c -> c.farmingCoins, (c, v) -> c.farmingCoins = v).note("What your crops are worth - on Ironman at the NPC")
								.when(c -> c.farmingHud).keywords("coins per hour profit npc crops farming money"),
						sw("Slower mouse with a farming tool", c -> c.farmMouseSlow, (c, v) -> c.farmMouseSlow = v).note("A finer aim for your farm's angle")
								.keywords("mouse sensitivity slow farming tool angle yaw"),
						slider("Mouse speed", 10, 90, 5, c -> c.farmMouseFactor, (c, v) -> c.farmMouseFactor = (int) v, v -> Math.round(v) + "%").when(c -> c.farmMouseSlow),
						key("Mouse lock off / on", "@mouseLock").note("The camera stays while you farm; lets go after a minute without farming")
								.keywords("mouse lock camera angle yaw pitch sensitivity farming"))
				.group("Pests", "",
						feature("Pest ESP and infested plots", c -> c.gardenPests, (c, v) -> c.gardenPests = v).soft().recommended()
								.note("Your vinyl's pest purple, the contest crop's gold"),
						feature("Title when pests spawn", c -> c.pestSpawnTitle, (c, v) -> c.pestSpawnTitle = v).recommended()
								.note("The scoreboard says how long ago").keywords("pest spawn title plot yuck eww last"),
						feature("Title before the pest cooldown ends", c -> c.pestCooldownWarn, (c, v) -> c.pestCooldownWarn = v).recommended()
								.keywords("pest cooldown timer warning title gear"),
						stepper("Seconds before", 1, 60, 1, c -> c.pestCooldownSecs, (c, v) -> c.pestCooldownSecs = (int) v, unit(" s")).when(c -> c.pestCooldownWarn),
						feature("Title when a pest trap is full or without bait", c -> c.pestTrapAlerts, (c, v) -> c.pestTrapAlerts = v).recommended()
								.keywords("pest trap full bait title"),
						key("Teleport to an infested plot", "@pestPlot").note("One /plottp per press").keywords("pest plot teleport plottp key warp infested"),
						feature("Pests by kind on the profit card", c -> c.pestProfit, (c, v) -> c.pestProfit = v).recommended()
								.note("How many of each, what their drops were worth").keywords("pest profit kind slug rat drops tracker"),
						feature("Plot borders", c -> c.gardenPlotBorders, (c, v) -> c.gardenPlotBorders = v),
						stepper("Build limit", 59, 200, 1, c -> c.gardenBuildTop <= 0 ? 59 : c.gardenBuildTop, (c, v) -> c.gardenBuildTop = v <= 59 ? 0 : (int) v,
								v -> v <= 59 ? "Auto" : "y " + Math.round(v)).when(c -> c.gardenPlotBorders))
				.group("Visitors", "",
						feature("Arrival title, offer cost card", c -> c.visitorHelper, (c, v) -> c.visitorHelper = v).recommended(),
						feature("Your stock on Accept Offer", c -> c.visitorStock, (c, v) -> c.visitorStock = v).recommended()
								.note("Tooltip: have / need, stacks, craftable - sacks, storage, inventory").keywords("visitor stock have need items required sacks ironman craftable stacks"),
						feature("Rare reward: gold frame, Refuse locked", c -> c.visitorRareGuard, (c, v) -> c.visitorRareGuard = v).recommended()
								.note("Hold Ctrl to refuse anyway").keywords("visitor rare reward refuse lock bouquet bandana dedication overgrown grass"),
						feature("Title when the visitor queue is full", c -> c.visitorQueueFull, (c, v) -> c.visitorQueueFull = v).recommended()
								.note("The scoreboard shows the next visitor's time").keywords("visitor queue full next visitor timer title"),
						feature("Shopping list on the scoreboard", c -> c.boardVisitorList, (c, v) -> c.boardVisitorList = v).recommended()
								.note("What your waiting visitors ask for, have / need - read when you open their menu")
								.keywords("visitor shopping list items needed scoreboard sacks have need"))
				.group("Milestones and contests", "/sg farm 5000 wheat: worth, time at your rate, milestone. /sg farm 1h wheat: what an hour brings.",
						feature("Title 5 seconds before a crop milestone", c -> c.milestoneTitle, (c, v) -> c.milestoneTitle = v).recommended()
								.note("The scoreboard shows the time to it while you farm").keywords("crop milestone title time eta tier farming"),
						feature("After Jacob's contest: blocks and BPS", c -> c.contestSummary, (c, v) -> c.contestSummary = v).recommended()
								.keywords("jacob contest blocks per second bps summary farming"))
				.group("Greenhouse", "",
						screen("Mutation planner", dev.skyglass.garden.Greenhouse::screen, () -> "Open")
								.keywords("greenhouse mutation bed layout scan plants crops"))
				.group("Composter", "",
						feature("Card: what to feed it (organic matter, fuel)", c -> c.composterCard, (c, v) -> c.composterCard = v)
								.note("The cheapest per 1,000 - on Ironman what you hold").keywords("composter organic matter fuel compost cheapest"),
						feature("Title when the composter runs out", c -> c.composterLow, (c, v) -> c.composterLow = v).recommended()
								.note("Under five minutes left").keywords("composter empty low organic matter fuel time left title"))
				.group("Chat", "Hide lines on the Garden.",
						sw("Visitors' talk", c -> c.chatHideVisitorTalk, (c, v) -> c.chatHideVisitorTalk = v).note("Not Beth, Maeve and Spaceman")
								.keywords("chat hide visitor npc talk dialogue garden"),
						sw("A visitor's rewards in one line", c -> c.visitorChatCompact, (c, v) -> c.visitorChatCompact = v).note("Hover it for the whole block")
								.keywords("chat visitor offer accepted rewards compact one line copper garden xp"),
						sw("\"No pests\" line of the vacuum", c -> c.chatHideNoPests, (c, v) -> c.chatHideNoPests = v).keywords("chat hide pests vacuum not any")),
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
						feature("Tree gift title: your share of the tree", c -> c.treeGiftTitle, (c, v) -> c.treeGiftTitle = v).recommended()
								.note("TREE GIFT - you cut 62% of the Fig Tree").keywords("tree gift title share cut percent"),
						feature("TIMBER title when a tree falls", c -> c.foragingTitles, (c, v) -> c.foragingTitles = v).keywords("timber title tree felled"),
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
						feature("Tree gift, bonus gifts, Queen Bee moments", c -> c.foragingMoments, (c, v) -> c.foragingMoments = v).recommended()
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
						feature("Beacon out of stacks: a title", c -> c.beaconAlert, (c, v) -> c.beaconAlert = v).recommended()
								.keywords("moonglade beacon stacks tune"))
				.group("Hunting", "Torrhus Canyon, Moonglade and the Safari.",
						feature("Lasso progress under the crosshair", c -> c.lassoHud, (c, v) -> c.lassoHud = v).recommended().note("REEL big at the top too"),
						sw("Hide Hypixel's own lasso bar over the mob", c -> c.lassoHideTag, (c, v) -> c.lassoHideTag = v).when(c -> c.lassoHud)
								.note("So it is not there twice").keywords("lasso bar tag double hide reel"),
						feature("Mob ESP: every critter", c -> c.huntingEsp, (c, v) -> c.huntingEsp = v).soft().recommended()
								.note("Torrhus, Moonglade, the Safari - colour by kind or rarity").keywords("critter safari esp glow hideonleaf blue jay birries"),
						sw("Thick box around every critter", c -> c.critterBoxes, (c, v) -> c.critterBoxes = v).soft().when(c -> c.huntingEsp && c.espBoxes),
						link("Which mobs glow", huntMobsPage).soft().when(c -> c.huntingEsp).note("Galatea and Torrhus: a switch per mob you met").keywords("esp mobs choose galatea torrhus"),
						feature("Huntrap full: a title", c -> c.huntrapAlert, (c, v) -> c.huntrapAlert = v).recommended()
								.keywords("huntrap trap hunting full"),
						feature("Empty Huntrap: no click in the toolkit", c -> c.huntrapGuard, (c, v) -> c.huntrapGuard = v).recommended()
								.note("Red frame; hold Ctrl to click it anyway").keywords("huntrap trap misclick guard lock protect toolkit empty click"),
						feature("Floor drops through walls", c -> c.huntFloorDrops, (c, v) -> c.huntFloorDrops = v).soft().recommended()
								.note("Galatea and Torrhus: a box and a beam, like in the Safari").keywords("floor drop shard ground esp box beam moonglade galatea torrhus"),
						button("Hideonleaf / Hideonsun route off / on", dev.skyglass.foraging.ForagingSpots::togglePop)
								.note("From spot to spot, the nearest next - also /sg hideonleaf or a key (Keys)").keywords("hideonleaf hideonsun route spots shulker"),
						stepper("ESP line width", 2, 12, 1, c -> c.espLineWidth, (c, v) -> c.espLineWidth = (int) v, NUM).soft().keywords("esp thick thicker line"))
				.group("Shards", "",
						feature("Each shard pops up with its value", c -> c.shardMoments, (c, v) -> c.shardMoments = v).recommended().when(c -> c.moments),
						feature("Short shard lines in chat", c -> c.huntingCompactChat, (c, v) -> c.huntingCompactChat = v).recommended()
								.note("Capture, charm, loot share; repeats count up. Hover: Hypixel's line").keywords("shard capture charm loot share chat compact short spam hunting repeat fold"),
						feature("Shards card", c -> c.shardCard, (c, v) -> c.shardCard = v).note("What came, per hour, worth"),
						feature("Attribute Menu: the shards you still need", c -> c.shardNeeds, (c, v) -> c.shardNeeds = v).recommended()
								.note("To the next level and to max; \"?\" asks SkyAttribute's AI")
								.keywords("attribute menu hunting box shards need missing level max syphon skyattribute ai ask fusion"),
						feature("Hunting Box: card with what your shards are worth", c -> c.huntingBox, (c, v) -> c.huntingBox = v)
								.note("And what the next level costs; only while the list above is off").keywords("hunting box shards value attribute level syphon"))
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
		return new Pages(combat, fishing, farming, desert, foraging);
	}
}
