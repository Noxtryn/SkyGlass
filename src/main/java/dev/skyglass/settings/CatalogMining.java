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

/** The settings pages of mining and money making (4.28: the catalog split by area; {@link Catalog} puts them together). */
final class CatalogMining {
	private CatalogMining() {
	}

	record Pages(Page mmm, Page mining) {
	}

	static Pages build() {
		// ---------------------------------------------------------------- Mining (+ effects)
		Page miningFx = page("Effects & Moments", "How mining feels.", Symbols.PICKAXE, Ui.MINT)
				.group("", "",
						feature("Mining effects", c -> c.miningFx, (c, v) -> c.miningFx = v).loud().recommended(),
						sw("Sounds of the effects", c -> c.miningFxSounds, (c, v) -> c.miningFxSounds = v).when(c -> c.miningFx),
						sw("Pristine: sparkles, +gems, combo", c -> c.miningPristineFx, (c, v) -> c.miningPristineFx = v).when(c -> c.miningFx),
						sw("Pristine combo card next to the hotbar", c -> c.pristineCard, (c, v) -> c.pristineCard = v).when(c -> c.miningFx),
						sw("Luck shows: Mineshaft, Goblins, stamps", c -> c.miningLuckFx, (c, v) -> c.miningLuckFx = v).when(c -> c.miningFx),
						sw("Mining event banner", c -> c.miningEventBanner, (c, v) -> c.miningEventBanner = v).when(c -> c.miningFx),
						sw("Confetti on a finished commission", c -> c.miningConfetti, (c, v) -> c.miningConfetti = v).when(c -> c.miningFx),
						sw("Powder chest loot fan", c -> c.miningChestFan, (c, v) -> c.miningChestFan = v).when(c -> c.miningFx))
				.group("Gemstones", "",
						feature("Gemstone sound", c -> c.gemstoneSound, (c, v) -> c.gemstoneSound = v).loud().recommended()
								.note("It climbs with your chain; the kick stays as it is").keywords("gemstone mining break sound neon rave kick"),
						menu("How it breaks", dev.skyglass.sound.Tones.GEM_NAMES, dev.skyglass.sound.Tones::gemStyle, dev.skyglass.sound.Tones::gemStyle).when(c -> c.tones && c.gemstoneSound)
								.keywords("gemstone sound style crystal thock kick bass click glass marble bubble drop chime ice wood"),
						sw("New sound in every mineshaft", c -> c.gemSoundShafts, (c, v) -> c.gemSoundShafts = v).when(c -> c.tones && c.gemstoneSound)
								.note("Each comes once before one comes again, all but Kick").keywords("gemstone sound change mineshaft random shuffle"),
						button("Hear gemstone sound", dev.skyglass.sound.Tones::sampleGemstone).when(c -> c.tones && c.gemstoneSound)
								.note("Click again for the next of the four").keywords("gemstone sound test kick preview"),
						feature("Gemstone chain", c -> c.gemChain, (c, v) -> c.gemChain = v).loud().recommended()
								.note("Counts up, rings at 10, 25, 50, 100 ... and when a vein is empty").keywords("gemstone chain combo streak vein clear dopamine effect"));
		// the ore & gemstone ESP has a switch per kind: a page of its own, one level down (1.56.8)
		Page oreEsp = page("Ore & gemstone ESP", "Through walls, each kind in its colour, gone the moment you mine it. A kind only shows on its island.", Symbols.EYE, Ui.MINT)
				.group("", "A soft cheat, openly marked. A longer reach costs frames.",
						feature("Ore & gemstone ESP", c -> c.oreEspOn, (c, v) -> c.oreEspOn = v)
								.note("Only on the kind's island; soft cheat, openly marked").keywords("esp ore gemstone xray glass vein through walls"),
						stepper("ESP reach", 16, 96, 8, c -> c.oreEspRange, (c, v) -> c.oreEspRange = (int) v, unit(" blocks")).when(c -> c.oreEspOn))
				.group("Crystal Hollows", "", espKinds(dev.skyglass.mining.OreEsp.HOLLOWS))
				.group("Glacite Tunnels and mineshafts", "", espKinds(dev.skyglass.mining.OreEsp.TUNNELS))
				.group("Dwarven Mines", "Mithril and Titanium - in the Crystal Hollows too.", espKinds(dev.skyglass.mining.OreEsp.DWARVEN))
				.group("Deep Caverns", "", espKinds(dev.skyglass.mining.OreEsp.DEEP));

		// 15.12.2026: the tunnels and the mineshafts on a page of their own (Mining had more than 60 rows); its features follow Mining's switch
		Page glacite = page("Glacite Tunnels & Mineshafts", "Cold, portals, corpses, fossils and the way through a mineshaft.", Symbols.PICKAXE, Ui.MINT)
				.group("Glacite Tunnels", "/sg goto jade shows the way to the nearest Jade in the tunnels, once more to the next one - with every ore and gemstone there.",
						feature("Cold: time left, titles, frost at the edges", c -> c.coldMeter, (c, v) -> c.coldMeter = v).recommended()
								.note("-45 · 2:10 on the board; a title at your cold").keywords("cold freeze glacite tunnels warm"),
						stepper("Warn at", 20, 95, 5, c -> c.coldWarnAt, (c, v) -> c.coldWarnAt = (int) v, v -> "-" + Math.round(v)).when(c -> c.coldMeter)
								.note("The title says to use an Ascension Rope").keywords("cold warning threshold ascension rope"),
						feature("Entrance outline in the tunnels", c -> c.shaftPortal, (c, v) -> c.shaftPortal = v).soft().recommended(),
						sw("Path to the portal you found", c -> c.shaftPath, (c, v) -> c.shaftPath = v).soft().when(c -> c.shaftPortal)
								.note("For its 30 seconds; the commission guide goes on after that").keywords("mineshaft portal path way entrance"),
						feature("Fossil solver", c -> c.fossilSolver, (c, v) -> c.fossilSolver = v).recommended()
								.note("In the Fossil Excavator: the one best tile framed green").keywords("fossil excavator solver chisel suspicious scrap tusk webbed clubbed spine footprint ugly"),
						sw("Mineshaft Pity HUD", c -> !c.hideShaftPityHud, (c, v) -> c.hideShaftPityHud = !v)
								.note("Shows progress and time remaining in the Glacite Tunnels").keywords("mining mineshaft pity hud"),
						feature("Scoreboard: what this block adds to the pity", c -> c.pityBlock, (c, v) -> c.pityBlock = v).recommended()
								.note("And how many are left until a mineshaft is sure. Needs Hypixel's Pity widget in the tab list")
								.keywords("mineshaft pity block quality left umber tungsten gemstone portal"),
						sw("Card with the possible fossils", c -> c.fossilCard, (c, v) -> c.fossilCard = v).when(c -> c.fossilSolver).keywords("fossil card chance"))
				.group("Glacite Mineshaft", "",
						feature("Title: which mineshaft it is", c -> c.shaftTitle, (c, v) -> c.shaftTitle = v).loud().recommended()
								.note("With your corpses. MONEY: 2 or more and Breaking Power 9").keywords("money no money mineshaft type variant crystal vanguard littlefoot title which"),
						sw("Your keys under that title", c -> c.shaftKeysLine, (c, v) -> c.shaftKeysLine = v).when(c -> c.shaftTitle)
								.note("And a word when you carry no Ascension Rope").keywords("corpse key tungsten umber skeleton ascension rope"),
						feature("Title: all corpses looted", c -> c.corpsesDone, (c, v) -> c.corpsesDone = v).loud().recommended()
								.note("Needs Hypixel's Frozen Corpses widget in the tab list").keywords("corpse looted done title"),
						feature("Scoreboard: what leaving pays now", c -> c.shaftBonus, (c, v) -> c.shaftBonus = v).recommended()
								.note("Glacite Powder for scraps, corpses and cold").keywords("leave bonus glacite powder bye rope"),
						feature("Mobs (pink glow)", c -> c.mineEspMobs, (c, v) -> c.mineEspMobs = v).soft().recommended(),
						feature("Fossils", c -> c.mineEspFossils, (c, v) -> c.mineEspFossils = v).soft().recommended(),
						feature("Frozen corpses", c -> c.mineEspCorpses, (c, v) -> c.mineEspCorpses = v).soft().recommended(),
						sw("Over each corpse: the key it needs, and yours", c -> c.corpseKeys, (c, v) -> c.corpseKeys = v).soft().when(c -> c.mineEspCorpses)
								.keywords("corpse key umber tungsten skeleton vanguard lapis"),
						feature("Path from corpse to corpse", c -> c.corpsePath, (c, v) -> c.corpsePath = v).soft().recommended().when(c -> c.mineEspCorpses)
								.note("The shortest round; without its key a corpse is passed over").keywords("corpse path way guide route mineshaft"),
						sw("Mobs, gems and the way out", c -> c.shaftPlan, (c, v) -> c.shaftPlan = v).soft().when(c -> c.mineEspCorpses && c.corpsePath)
								.note("MONEY: all mobs, corpses and gems. Else the corpses, then out")
								.keywords("whole visit money route gemstone vein mobs clear plan frostbite ability onyx jasper peridot citrine aquamarine"),
						sw("Skip empty veins", c -> c.shaftSkipEmpty, (c, v) -> c.shaftSkipEmpty = v).soft().when(c -> c.mineEspCorpses && c.corpsePath && c.shaftPlan)
								.note("The gem route goes past places with nothing left").keywords("route empty vein waypoint skip mined gemstone mineshaft"),
						sw("Use my best run as the route", c -> c.shaftOwnRoute, (c, v) -> c.shaftOwnRoute = v).soft().when(c -> c.mineEspCorpses && c.corpsePath && c.shaftPlan)
								.note("Made by itself as you leave. Without one: the given route").keywords("own route best run record mineshaft gemstone library"),
						menu("Main gemstone or metal", dev.skyglass.mining.ShaftType.gems(), dev.skyglass.mining.ShaftType::gem, dev.skyglass.mining.ShaftType::gem).soft()
								.when(c -> c.mineEspCorpses && c.corpsePath && c.shaftPlan)
								.note("All of its mineshafts are mined. The title says GRIND")
								.keywords("main gem grind umber tungsten ironman progress topaz ruby jade amber amethyst sapphire opal jasper onyx peridot citrine aquamarine mineshaft money"),
						sw("Then to the entrance", c -> c.shaftExit, (c, v) -> c.shaftExit = v).soft().when(c -> c.mineEspCorpses && c.corpsePath)
								.note("Even when you carry an Ascension Rope").keywords("exit leave entrance path mineshaft"),
						feature("Its gemstone through walls", c -> c.shaftGemEsp, (c, v) -> c.shaftGemEsp = v).soft()
								.note("Only the mineshaft's own, without choosing it").keywords("mineshaft gemstone esp outline jasper ruby"),
						feature("What it brought, as you leave", c -> c.shaftSummary, (c, v) -> c.shaftSummary = v).loud().recommended()
								.note("One line: time, corpses, gem blocks, money").keywords("mineshaft summary profit visit leave"),
						feature("Exit hologram (green)", c -> c.mineEspEntrance, (c, v) -> c.mineEspEntrance = v).soft().recommended()
								.note("A green plate behind \"Exit the Glacite Mineshaft\", EXIT and the distance over it, through walls").keywords("entrance exit hologram mineshaft esp leave"),
						feature("Corpse profit", c -> c.corpseProfit, (c, v) -> c.corpseProfit = v).note("Loot minus the key"),
						sw("Mute the corpse ping", c -> c.muteCorpsePing, (c, v) -> c.muteCorpsePing = v)
								.note("The harp note of the Organ Donor accessory").keywords("corpse sound ping harp organ donor mute quiet"));

		// ---------------------------------------------------------------- Money Making Methods (MMM, 1.56.14)
		// Every method is one row that opens: its settings stay out of the way until you want them.
		Page mmm = page("Money Making Methods", "MMM: what you grind for coins. One card for what you do, also in your inventory.", Symbols.DOLLAR, Ui.GREEN)
				.group("Profit cards", "Only what fits what you do counts; crafts are followed by their recipe. /sg profit reset begins a new session, /sg profit reset all clears all time.",
						seg("Shows", new String[] {"Session", "All time"}, c -> c.trackerAllTime ? 1 : 0, (c, i) -> c.trackerAllTime = i == 1)
								.note("All time: everything you got so far, also after a restart").keywords("profit tracker all time session total restart"),
						stepper("Items listed", 3, 15, 1, c -> c.profitItems, (c, v) -> c.profitItems = (int) v, NUM).keywords("profit tracker items rows lines"),
						sw("Goals, records and the running number", c -> c.mmmGoals, (c, v) -> c.mmmGoals = v).note("On every method's card: 250k, 500k, 1M … and your best hour")
								.keywords("mmm goals records money profit milestone"))
				.group("Methods", "",
						feature("Zealot money card", c -> c.zealotMoneyCard, (c, v) -> c.zealotMoneyCard = v).recommended()
								.note("In the End: the money, the drops, Zealots since the last special - instead of The End card").keywords("mmm zealot summoning eye end money"),
						feature("Slayer profit card", c -> c.slayerMoneyCard, (c, v) -> c.slayerMoneyCard = v).recommended()
								.note("While slaying: the drops, the quest costs and what is left. The quest itself too, unless the session card shows it").keywords("mmm slayer profit cost money"),
						feature("Mining money card", c -> c.gemstoneMoneyCard, (c, v) -> c.gemstoneMoneyCard = v).recommended()
								.note("Every mining drop but gemstones, with commissions, corpses and powder chests")
								.keywords("mmm mining mithril titanium umber tungsten glacite money"),
						feature("Gemstone Shafting card", c -> c.gemShaftCard, (c, v) -> c.gemShaftCard = v).recommended()
								.note("Gemstones on their own: money, pace, mineshafts and milestones up to 5T").keywords("mmm gemstone gem shaft shafting mineshaft portal pity fastest money tracker milestone lifetime"),
						stepper("Leaves after", 2, 20, 1, c -> c.gemShaftLeave, (c, v) -> c.gemShaftLeave = (int) v, v -> Math.round(v) + " ores").when(c -> c.gemShaftCard)
								.note("Other ores in a row, without a gemstone in between").keywords("gemstone shafting switch mining card ores"),
						sw("Gemstones throw splinters", c -> c.gemSparks, (c, v) -> c.gemSparks = v)
								.note("In the stone's colour, with Effects on Full").keywords("gemstone shafting effect particles sparks break"),
						feature("Farming money card", c -> c.farmingMoneyCard, (c, v) -> c.farmingMoneyCard = v).recommended()
								.note("Crops and pest drops").keywords("mmm farming garden crops pests money"),
						feature("Fishing money card", c -> c.fishingMoneyCard, (c, v) -> c.fishingMoneyCard = v).recommended()
								.note("What your catches bring").keywords("mmm fishing catch trophy money"),
						feature("Foraging and combat money cards", c -> c.profitTracker, (c, v) -> c.profitTracker = v)
								.note("Trees, every other fight, and the mobs of commissions").keywords("profit tracker foraging combat commission mob island skill grind coins per hour money"),
						fold("Ghosts", () -> ghostsOpen, () -> ghostsOpen = !ghostsOpen).note("The Mist in the Dwarven Mines")
								.keywords("mmm money making ghost ghosts mist sorrow plasma volta"),
						feature("Ghost card", c -> c.ghostCard, (c, v) -> c.ghostCard = v).note("Money, every drop, gemstones, your pace")
								.when(c -> ghosts()).keywords("ghost tracker card"),
						feature("Vacuum kill suction", c -> c.ghostSuction, (c, v) -> c.ghostSuction = v).note("A dying ghost streams into the Gemstone Gauntlet in your hand - with Effects on Full")
								.when(c -> ghosts()).keywords("ghost vacuum suction pull trail particles gauntlet"),
						menu("Ghosts look like", dev.skyglass.combat.GhostLook.NAMES, c -> dev.skyglass.combat.GhostLook.preset(), (c, i) -> c.ghostLook = i)
								.note("Drawn in full instead of invisible; works with the Ghost area texture pack").when(c -> ghosts())
								.keywords("ghost visible invisible texture look preset smoke black pink creeper aurora ember gold esp"),
						slider("Ghost size", 1.0, 1.6, 0.05, c -> c.ghostSize, (c, v) -> c.ghostSize = (float) v, v -> Math.round(v * 100) + "%")
								.when(c -> ghosts() && c.ghostLook != 0).keywords("ghost size bigger scale wide"),
						feature("Drops burst into coins", c -> c.ghostCoins, (c, v) -> c.ghostCoins = v).loud().note("They fly into your money - the drop's colour glows at the edge")
								.when(c -> ghosts()).keywords("ghost coins money particles drop effect glow ring pulse"),
						feature("Drops as one chat line", c -> c.ghostChat, (c, v) -> c.ghostChat = v).note("Bold, in the drop's colour - the same drop counts up")
								.when(c -> ghosts()).keywords("ghost chat line rare drop compact colour bold"),
						feature("Outline through walls", c -> c.ghostEsp, (c, v) -> c.ghostEsp = v).soft().when(c -> ghosts()).keywords("ghost esp box outline"),
						feature("Line to the nearest ghost", c -> c.ghostTracer, (c, v) -> c.ghostTracer = v).soft().when(c -> ghosts()).keywords("ghost tracer line esp"),
						feature("Crosshair marks a ghost in reach", c -> c.ghostReach, (c, v) -> c.ghostReach = v).note("Green strokes: a click would hit")
								.when(c -> ghosts()).keywords("ghost reach crosshair hit range"),
						feature("Low health warning at 15%", c -> c.ghostLowHealth, (c, v) -> c.ghostLowHealth = v).note("A title while you are that low")
								.when(c -> ghosts()).keywords("low health hp warning ghost"));

		Page mining = area(MiningSupplies.add(page("Mining", "Commissions, the mines, the Crystal Hollows and the Glacite Tunnels.", Symbols.PICKAXE, Ui.MINT))
				// #full
				.group("Controls", "Press once to hold attack, again to release. Opening a menu or leaving the window releases it.",
						key("Hold attack", dev.skyglass.mining.HoldAttack.KEY).keywords("toggle break mine left click"))
				// #end
				.group("Mining feedback", "",
						feature("Flowstate on the scoreboard", c -> c.flowstateBoard, (c, v) -> c.flowstateBoard = v),
						feature("Precision Mining target", c -> c.precisionSpot, (c, v) -> c.precisionSpot = v))
				.group("Commissions", "The guide leads you to the next block of your commission; where it led you, you stay until the area is mined out.",
						feature("Commission HUD", c -> c.mineCommHud, (c, v) -> c.mineCommHud = v).recommended(),
						feature("Commission guide", c -> c.commGuide, (c, v) -> {
							c.commGuide = v;
							net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
							if (c == GlassConfig.get() && mc != null && mc.player != null) dev.skyglass.mining.CommissionGuide.setOn(v); // not while the settings load
						}).note("The path to the next block: tunnels, mines, Hollows").keywords("pathfinder mithril titanium gemstone collector lava springs royal mines"),
						feature("Outline its blocks", c -> c.commHighlight, (c, v) -> c.commHighlight = v).soft(),
						sw("Outline in the block's own colour", c -> c.commGlowBlockColor, (c, v) -> c.commGlowBlockColor = v).soft(),
						feature("Commission mobs glow", c -> c.commMobGlow, (c, v) -> c.commMobGlow = v).soft().recommended()
								.note("Goblins, Glacite Walkers, Treasure Hoarders … while it is open")
								.keywords("commission mob glow esp goblin slayer glacite ice walker treasure hoarder automaton yog sludge thyst star sentry team treasurite corleone"),
						feature("DONE title when a commission is complete", c -> c.miningTitles, (c, v) -> c.miningTitles = v).loud().recommended(),
						feature("Pickaxe ability READY title", c -> c.pickaxeReadyTitle, (c, v) -> c.pickaxeReadyTitle = v).loud().essential()
								.note("Big blue READY when it is back").keywords("pickaxe ability ready mining speed boost pickobulus cooldown"),
						feature("Finished commissions framed in the menu", c -> c.commMenuDone, (c, v) -> c.commMenuDone = v).recommended()
								.keywords("commission claim completed menu royal pigeon emissary"),
						sw("Short title for a Glacite commission", c -> c.commGlaciteTitle, (c, v) -> c.commGlaciteTitle = v),
						sw("Also on the scoreboard", c -> c.mineCommOnBoard, (c, v) -> c.mineCommOnBoard = v))
				.group("Commission card", "",
						sw("Icons", c -> c.mineCommIcons, (c, v) -> c.mineCommIcons = v).when(c -> c.mineCommHud),
						menu("Position", POSITIONS, c -> c.mineCommAnchor, (c, i) -> c.mineCommAnchor = i).when(c -> c.mineCommHud),
						slider("Scale", 0.7, 1.5, 0.05, c -> c.mineCommScale, (c, v) -> c.mineCommScale = (float) v, PCT).when(c -> c.mineCommHud))
				.group("While you mine", "The break timer measures how long each kind of block takes you - Mining Speed, boost and buffs included.",
						feature("Mark the next gemstone", c -> c.gemNext, (c, v) -> c.gemNext = v).soft().recommended()
								.note("In reach, free to hit, the smallest turn").keywords("gemstone next block best route outline aim"),
						feature("Mark the best Pickobulus throw", c -> c.pickoSpot, (c, v) -> c.pickoSpot = v).soft().recommended()
								.note("While it is ready: the block in sight with the most ores").keywords("pickobulus best spot throw marker"),
						feature("Tick gliding: green gemstone", c -> c.tickGlide, (c, v) -> c.tickGlide = v).recommended()
								.note("The block itself turns green once you can go on to the next").keywords("tick glide gliding ping gemstone green switch next block destroy stage"),
						feature("Break timer with ping offset", c -> c.breakTimer, (c, v) -> c.breakTimer = v).recommended()
								.note("Green NEXT under the crosshair once the block is as good as broken").keywords("ping offset break timer mining speed next block"),
						stepper("Extra lead", 0, 150, 10, c -> c.breakTimerLead, (c, v) -> c.breakTimerLead = (int) v, unit(" ms")).when(c -> c.breakTimer),
						sw("A soft tick when it turns green", c -> c.breakTimerSound, (c, v) -> c.breakTimerSound = v).when(c -> c.breakTimer),
						feature("Pickaxe ability: ring at the crosshair", c -> c.abilityRing, (c, v) -> c.abilityRing = v).recommended()
								.note("Closes while it is on cooldown; green while it runs").keywords("pickaxe ability cooldown ring crosshair mining speed boost pickobulus timer"),
						feature("Pickobulus preview", c -> c.pickoPreview, (c, v) -> c.pickoPreview = v).recommended()
								.note("While it is ready: the space it hits and the ores in it").keywords("pickobulus preview box radius explosion blocks"),
						feature("Titanium next to you: a pop", c -> c.titaniumAlert, (c, v) -> c.titaniumAlert = v).loud().recommended().keywords("titanium alert"),
						feature("HotM and HotF perk costs in the tooltip", c -> c.hotmCalc, (c, v) -> c.hotmCalc = v).recommended()
								.note("Next 10 levels, to max, spent; a green level: your powder or whispers pay the next")
								.keywords("hotm heart of the mountain powder token perk cost max calculator hotf heart of the forest whispers afford green"),
						feature("HotM and HotF tree as pipes", c -> c.treePipes, (c, v) -> c.treePipes = v).recommended()
								.note("Locked: grey and empty. Unlocked: pink liquid (forest: orange). Maxed: blue (forest: green)")
								.keywords("hotm hotf heart of the mountain forest tree pipes liquid perks locked maxed"),
						link("Ore & gemstone ESP", oreEsp).soft().note("Through walls, a switch per kind").keywords("esp ore gemstone xray vein glass"))
				.group("Dwarven Mines", "",
						feature("Fetchur: what he wants, in plain words", c -> c.fetchurHelper, (c, v) -> c.fetchurHelper = v).recommended()
								.note("A title with the item and how many you have").keywords("fetchur riddle daily"),
						feature("Puzzler: the block to mine, boxed", c -> c.puzzlerSolver, (c, v) -> c.puzzlerSolver = v).recommended()
								.keywords("puzzler arrows solver mithril powder"),
						feature("King Talisman: Kings spoken to, the next new one", c -> c.kingTalisman, (c, v) -> c.kingTalisman = v)
								.note("A card on the Dwarven Mines; gone once the talisman is yours")
								.keywords("king talisman royal palace kings talked rotation countdown hotm commissions card"),
						feature("Golden / Diamond Goblins glow", c -> c.goblinGlow, (c, v) -> c.goblinGlow = v).soft())
				.group("Crystal Hollows", "",
						feature("Map", c -> c.hollowsMap, (c, v) -> c.hollowsMap = v).recommended().note("Every place as the ground it covers: Divan, City, Bal, Temple, Queen ...")
								.keywords("map hollows structure area mines of divan city bal temple queen grotto king nucleus"),
						feature("Structures: dot with name", c -> c.hollowsStructEsp, (c, v) -> c.hollowsStructEsp = v).soft().recommended(),
						feature("Powder chests: glow, seconds, lock", c -> c.powderChests, (c, v) -> c.powderChests = v).soft().recommended()
								.note("They glow through walls; a point shows where to aim").keywords("powder chest treasure lockpick glow esp timer"),
						sw("Line to the chest with the least time", c -> c.powderChestLine, (c, v) -> c.powderChestLine = v).soft().when(c -> c.powderChests)
								.note("Matches the chest countdown colour").keywords("powder chest line tracer route gradient"),
						sw("How many wait, over the crosshair", c -> c.powderChestCount, (c, v) -> c.powderChestCount = v).soft().when(c -> c.powderChests)
								.keywords("powder chest count number crosshair"),
						sw("Title at 25 s left, then 30 s quiet", c -> c.powderChestAlert, (c, v) -> c.powderChestAlert = v).soft().when(c -> c.powderChests)
								.note("With a soft chime: time to open them all").keywords("powder chest alert title sound despawn"),
						feature("Powder card: powder per hour and chest drops", c -> c.powderCard, (c, v) -> c.powderCard = v).recommended()
								.note("Only what the chests gave, most valuable first").keywords("powder card tracker gemstone powder per hour drops chest profit"),
						feature("Metal detector: treasure chest ESP", c -> c.metalDetector, (c, v) -> c.metalDetector = v).soft().recommended()
								.note("Mines of Divan: the chest as a box with a beam, from one reading standing still").keywords("metal detector treasure chest divan solver esp waypoint scavenged"),
						sw("Best guess while not certain (gold)", c -> c.metalDetectorPossible, (c, v) -> c.metalDetectorPossible = v).soft().when(c -> c.metalDetector)
								.keywords("metal detector possible spots candidates"),
						sw("Way to the chest", c -> c.metalDetectorPath, (c, v) -> c.metalDetectorPath = v).soft().when(c -> c.metalDetector)
								.keywords("metal detector path way route chest"),
						sw("Titles: found, best guess", c -> c.metalDetectorTitles, (c, v) -> c.metalDetectorTitles = v).when(c -> c.metalDetector)
								.keywords("metal detector title found spots left"),
						sw("Title: ALL TOOLS", c -> c.metalDetectorAllTools, (c, v) -> c.metalDetectorAllTools = v).when(c -> c.metalDetector)
								.note("Once you carry the Lapis Sword, both Hammers and the Diamond Axe").keywords("metal detector all tools divan scavenged hammer axe sword"),
						sw("Mute the detector's beeping", c -> c.metalDetectorMute, (c, v) -> c.metalDetectorMute = v).when(c -> c.metalDetector)
								.keywords("metal detector mute sound beep harp"),
						feature("Wishing compass solver", c -> c.wishingCompass, (c, v) -> c.wishingCompass = v).recommended(),
						feature("Area border walls", c -> c.hollowsWalls, (c, v) -> c.hollowsWalls = v))
				.group("Crystal Hollows: Nucleus and worms", "The cards start off: labels, alerts and /sg nucleus work without them.",
						feature("Crystal Nucleus: where each crystal goes", c -> c.nucleusHelper, (c, v) -> c.nucleusHelper = v).recommended()
								.note("Labels in the Nucleus; /sg nucleus shows the way to the next crystal").keywords("nucleus crystal jade amber amethyst sapphire topaz run"),
						sw("Card with the five crystals", c -> c.nucleusCard, (c, v) -> c.nucleusCard = v).when(c -> c.nucleusHelper).keywords("nucleus card hud"),
						feature("Scatha farming: alert when a worm comes", c -> c.wormTracker, (c, v) -> c.wormTracker = v).loud().recommended()
								.note("SCATHA big, a Stoneworm small").keywords("scatha worm stoneworm pet farming"),
						feature("Worm membrane fishing: title at your cap", c -> c.wormFishing, (c, v) -> c.wormFishing = v).loud().recommended()
								.keywords("worm membrane fishing flaming water worm cap"),
						stepper("Title at this many worms", 3, 60, 1, c -> c.wormCap, (c, v) -> c.wormCap = (int) v, NUM).when(c -> c.wormFishing)
								.note("Your own cap is 10 sea creatures"),
						sw("Card: worms, Scathas, next spawn", c -> c.wormCard, (c, v) -> c.wormCard = v).when(c -> c.wormTracker || c.wormFishing).keywords("scatha worm card hud"))
				.group("Glacite", "",
						link("Glacite Tunnels & Mineshafts", glacite))
				.group("Deep Caverns", "",
						feature("Deep Caverns: the Lift Operator of your layer", c -> c.deepLift, (c, v) -> c.deepLift = v).recommended()
								.note("/sg lift shows the way").keywords("deep caverns lift operator layer gunpowder lapis slimehill diamond obsidian"))
				.group("More", "",
						link("Effects & Moments", miningFx),
						feature("FORGE READY title", c -> c.forgeReadyTitle, (c, v) -> c.forgeReadyTitle = v).loud().recommended()
								.note("With the item, once - on every island").keywords("forge ready title claim slot done"),
						screen("Forge Planner", p -> {
							GlassConfig.save();
							return new dev.skyglass.planner.DashboardScreen(p);
						}, () -> "Open")), "Mining", "");
		return new Pages(mmm, mining.last("Mining feedback", "Controls", "Supplies"));
	}
}
