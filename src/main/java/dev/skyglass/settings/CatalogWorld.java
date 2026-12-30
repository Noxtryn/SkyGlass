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

/** The settings pages of dungeons, the End, events and the Crimson Isle (4.28: the catalog split by area; {@link Catalog} puts them together). */
final class CatalogWorld {
	private CatalogWorld() {
	}

	record Pages(Page dungeons, Page end, Page events, Page crimsonIsle, Page spidersDen) {
	}

	/** The Spider's Den's colour (its icon's plum). */
	static final int SPIDER_COLOR = 0xC064D8;

	static Pages build() {
		// ---------------------------------------------------------------- Dungeons, The End, Events
		Page dungeons = area(page("Dungeons", "Secrets, keys and what the chests are worth.", Symbols.SKULL, 0x6E6E73)
				.group("Solvers", "You click; SkyGlass marks what is right.",
						feature("Terminals (Floor 7 / M7)", c -> c.terminalSolver, (c, v) -> c.terminalSolver = v)
								.note("Panes, click in order, starts with, select colour: what to click framed, the rest dimmed").keywords("terminal f7 m7 goldor solver"),
						feature("Three Weirdos: the right chest", c -> c.weirdosSolver, (c, v) -> c.weirdosSolver = v)
								.keywords("three weirdos puzzle chest solver"),
						feature("Spirit Leap: classes on the heads", c -> c.leapOverlay, (c, v) -> c.leapOverlay = v)
								.note("Colour band and letter per class, dead players darkened").keywords("spirit leap infinileap class teammates"))
				.group("Secrets", "",
						feature("Secret ESP: chests, levers, essence, key", c -> c.dungeonSecretEsp, (c, v) -> c.dungeonSecretEsp = v).soft().recommended(),
						feature("Bat ESP", c -> c.dungeonBatEsp, (c, v) -> c.dungeonBatEsp = v).soft(),
						feature("Starred mobs and minibosses", c -> c.dungeonStarredEsp, (c, v) -> c.dungeonStarredEsp = v).soft().recommended(),
						feature("Wither and Blood key", c -> c.dungeonKeyEsp, (c, v) -> c.dungeonKeyEsp = v).soft().recommended())
				.group("Professor (Floor 3)", "Floor 3 and Master Mode 3. You cast; SkyGlass counts.",
						feature("Fire Freeze timer", c -> c.freezeTimer, (c, v) -> c.freezeTimer = v).recommended()
								.note("Counts down to the cast that freezes him as he lands, your ping included - with the staff in your hotbar").keywords("professor fire freeze staff f3 m3 timer countdown boss"),
						sw("Fire Freeze: sound", c -> c.freezeSound, (c, v) -> c.freezeSound = v).when(c -> c.freezeTimer).note("Three beats, then the note to cast on").keywords("professor fire freeze sound beat"),
						sw("Fire Freeze: circle on the floor", c -> c.freezeRing, (c, v) -> c.freezeRing = v).when(c -> c.freezeTimer).note("Green when the staff reaches him").keywords("professor fire freeze ring radius"),
						stepper("Fire Freeze: call earlier", -300, 300, 10, c -> c.freezeLead, (c, v) -> c.freezeLead = (int) v, unit(" ms")).when(c -> c.freezeTimer).note("Below 0: later").keywords("professor fire freeze offset delay lead"),
						feature("Guardians, attacks and giant", c -> c.professorTimers, (c, v) -> c.professorTimers = v).recommended()
								.note("How many are down and when the first is back, a title before each attack, when the giant can be hit").keywords("professor guardian respawn giga heal discharge tnt focus beam giant f3 m3 timer"),
						feature("Guardians glow in their own colours", c -> c.guardianGlow, (c, v) -> c.guardianGlow = v).soft().recommended()
								.note("Chaos purple, Healthy green, Reinforced gold, Laser red").keywords("professor guardian esp glow f3 m3"),
						feature("Rings where TNT comes down", c -> c.tntRings, (c, v) -> c.tntRings = v).soft().recommended().keywords("professor reinforced guardian tnt rain ring landing f3 m3"))
				.group("Livid (Floor 5)", "Floor 5 and Master Mode 5: a second ahead of the ceiling. You hit yourself.",
						feature("Who he is, before the ceiling shows it", c -> c.lividEarly, (c, v) -> c.lividEarly = v).recommended()
								.note("The one his eight shadows do not copy, about a second earlier. A guess until the ceiling says the same - silent after a wrong one").keywords("livid early real right missing colour color title f5 m5"),
						feature("Where he will appear", c -> c.lividSpot, (c, v) -> c.lividSpot = v).soft().recommended()
								.note("Learned from your own runs: shown once a rule was right in the last ones").keywords("livid spawn place spot esp f5 m5"),
						feature("HOLD when he changes (Master Mode)", c -> c.lividHold, (c, v) -> c.lividHold = v).recommended()
								.note("He blinds everyone before he is another one: from then until the ceiling shows his new colour").keywords("livid change swap blindness hold m5"),
						feature("WRONG: a shadow in the way", c -> c.lividWrong, (c, v) -> c.lividWrong = v).recommended()
								.note("Also a hidden one, and with a bow where your arrow meets it - and which way to step or turn").keywords("livid wrong clone shadow line of sight arrow bow f5 m5"),
						feature("STOP: a shadow is nearly dead", c -> c.lividStop, (c, v) -> c.lividStop = v).recommended()
								.note("A dead shadow is back with full health and heals the others").keywords("livid clone heal regenerate stop f5 m5"),
						feature("Shadows that come at you", c -> c.lividNear, (c, v) -> c.lividNear = v).soft().recommended()
								.note("Arcs around the crosshair and rings under their feet, also for hidden ones").keywords("livid clone near radar threat arc behind f5 m5"),
						feature("DODGE: his Wither Skulls", c -> c.lividSkulls, (c, v) -> c.lividSkulls = v).soft().recommended()
								.note("Where they come down, and which way out of their line").keywords("livid wither skull dodge landing ring f5 m5"),
						feature("Rings where potions come down", c -> c.potionRings, (c, v) -> c.potionRings = v).soft().recommended().keywords("livid potion splash ring landing f5 m5"),
						feature("Where to aim with a bow", c -> c.lividLead, (c, v) -> c.lividLead = v).soft().recommended()
								.note("A point ahead of him while he runs, your ping included").keywords("livid lead aim arrow bow archer terminator f5 m5"),
						feature("Where to push him from (Master Mode)", c -> c.lividPush, (c, v) -> c.lividPush = v)
								.note("The spot from which a hit sends him into the portal you came through").keywords("livid knockback portal push tank m5"),
						feature("The real Livid as a title", c -> c.lividTitle, (c, v) -> c.lividTitle = v).recommended()
								.note("Read from the ceiling. Stays away while NoammAddons or Odin show him").keywords("livid real right correct colour color title f5 m5"))
				.group("Chests", "",
						feature("Reward chest value, cost and profit", c -> c.rewardChestProfit, (c, v) -> c.rewardChestProfit = v).recommended())
				.group("Dungeon Hub", "Only in the Dungeon Hub.",
						feature("Guildford's races: the way", c -> c.hubRaces, (c, v) -> c.hubRaces = v)
								.note("Stand on the start plate: a line to the next points. Only the race without items and way back")
								.keywords("guildford race racing parkour dungeon hub precursor ruins giant mushroom crystal core")),
				"Dungeons", "Everything for the Catacombs. It only shows in a run.");
		Page end = area(page("The End", "Zealots, specials and dragons.", Symbols.EYE, Ui.PURPLE)
				.group("Zealots", "",
						feature("Rainbow glow around zealots", c -> c.zealotGlow, (c, v) -> c.zealotGlow = v).soft().note("A special one gold, a Bruiser orange-red"),
						feature("Special zealot title", c -> c.zealotAlert, (c, v) -> c.zealotAlert = v).loud().recommended(),
						feature("Counter card", c -> c.endKillsHud, (c, v) -> c.endKillsHud = v).recommended().note("Zealots, specials, armour kills"),
						sw("Mute the enderman death sound", c -> c.muteEndermanDeath, (c, v) -> c.muteEndermanDeath = v))
				.group("Endermite nests", "",
						feature("Highlight Endermite nests", c -> c.endNestEsp, (c, v) -> c.endNestEsp = v).soft().recommended()
								.note("Ender Nodes: the End Stone and Obsidian with purple particles, through walls")
								.keywords("endermite nest ender node nodes mite gel esp outline obsidian end stone block highlight"))
				.group("Dragon", "",
						feature("Title when a dragon spawns", c -> c.dragonAlert, (c, v) -> c.dragonAlert = v).loud().recommended()
								.note("And when the Endstone Protector rises").keywords("dragon protector endstone end title")),
				"The End", "Everything for the End. It only shows there.");
		Page reminders = page("Reminders", "A title a minute before an event starts.", Symbols.BELL, Ui.ORANGE);
		List<Opt> each = new ArrayList<>();
		for (dev.skyglass.events.SbEvents.Event e : dev.skyglass.events.SbEvents.ALL) {
			String name = e.name();
			Opt o = sw(name, c -> dev.skyglass.events.EventReminders.on(c, name), (c, v) -> c.eventRemind.put(name, v));
			if (e == dev.skyglass.events.SbEvents.FISHING_FESTIVAL) o.note("While Marina's perk runs (mayor or minister)").keywords("fishing festival marina sharks");
			each.add(o);
		}
		reminders.group("Events", "Jacob's contest and the Dark Auction come every hour, so they start off.", each.toArray(new Opt[0]));
		// 5.2 (re-sorted): Diana on a page of its own inside Events - burrows, rare mobs, chat and sound, warps, the party
		Page diana = page("Diana", "The Mythological Ritual: burrows, rare mobs, warps and your party.", Symbols.STAR, Ui.ORANGE)
				.group("Burrows", "The card shows in the Hub while you dig.",
						feature("Diana card and rare mob titles", c -> c.diana, (c, v) -> c.diana = v).recommended().note("Profit, burrows, mobs, loot, the Sphinx's answer - in the Hub, while you dig")
								.keywords("diana mythological ritual burrow inquisitor sphinx manticore king minos chimera tracker loot sbo"),
						feature("Burrow from the spade's trail", c -> c.dianaGuess, (c, v) -> c.dianaGuess = v).recommended().when(c -> c.diana)
								.note("The spade and arrows mark verified Hub terrain; the path leads to the nearest eligible burrow").keywords("diana spade guess burrow line warp echo curve arrow next"),
						feature("Detected burrows, by kind", c -> c.dianaBurrows, (c, v) -> c.dianaBurrows = v).recommended().when(c -> c.diana)
								.note("Verified Hub targets, even far away; blue, red, gold and pink for Close").keywords("diana burrow particles start mob treasure waypoint box"),
						feature("Curved way to the next burrow", c -> c.dianaRainbow, (c, v) -> c.dianaRainbow = v).recommended().when(c -> c.diana && c.dianaGuess)
								.note("An arc in the burrow's colour that glides with you - off: a straight line").keywords("diana line arc way path burrow colour curve"),
						menu("Diana: go for", new String[] {"All burrows", "Treasure", "Mobs"}, c -> c.dianaPrefer, (c, i) -> c.dianaPrefer = i).when(c -> c.diana)
								.note("Treasure: mob burrows are left lying, a new start takes their place - Mobs: the other way round").keywords("diana prefer treasure mob skip burrow more less"),
						stepper("Diana: chains open at once", 1, 8, 1, c -> c.dianaMaxChains, (c, v) -> c.dianaMaxChains = (int) v, unit(" chains")).when(c -> c.diana)
								.note("With that many open, start burrows wait until a chain is finished").keywords("diana multi burrow chain start close"),
						stepper("Diana: burrows marked at once", 1, 10, 1, c -> c.dianaMaxShown, (c, v) -> c.dianaMaxShown = (int) v, unit(" burrows")).when(c -> c.diana)
								.keywords("diana multi burrow shown beam maximum"),
						menu("Burrow particles", new String[] {"Off", "Some", "Many"}, c -> c.dianaParticles, (c, i) -> c.dianaParticles = i).when(c -> c.diana && (c.dianaBurrows || c.dianaGuess))
								.note("SkyGlass draws them itself - there whatever Minecraft's particle setting is; off with Effects: Off").keywords("diana burrow particle rune spark glow highlight minimal effects"),
						feature("Item pulses: spade, wands, blades", c -> c.itemFx, (c, v) -> c.itemFx = v)
								.note("Spade dig, healing wands, Florid Zombie Sword, Daedalus blades - SkyGlass draws them; fewer with Effects: Minimal, none with Off").keywords("diana item pulse spade wand healing restoration mending florid zombie sword daedalus blade axe effect"))
				.group("Rare mobs", "",
						feature("Rare mobs: health, loot share ring, titles", c -> c.dianaMobs, (c, v) -> c.dianaMobs = v).recommended().when(c -> c.diana)
								.note("Inquisitor, Sphinx, King Minos, Manticore - green inside the 30 blocks of loot share").keywords("diana inquisitor sphinx king minos manticore lootshare ring health"),
						feature("Rare mobs through walls, with a line", c -> c.dianaMobEsp, (c, v) -> c.dianaMobEsp = v).soft().recommended().when(c -> c.diana && c.dianaMobs)
								.keywords("diana inquisitor esp glow line walls"),
						feature("Shuriken status above the crosshair", c -> c.dianaShurikenHud, (c, v) -> c.dianaShurikenHud = v).recommended().when(c -> c.diana)
								.note("Shows whether the nearest visible rare Diana mob is tagged").keywords("diana shuriken magic find rare mob crosshair"),
						feature("Loot roll", c -> c.dianaRoll, (c, v) -> c.dianaRoll = v).loud().recommended().when(c -> c.diana)
								.note("A rare mob's loot runs through a row of items for three seconds and stops on what you got; its chat line comes after").keywords("diana roll slot machine loot animation chimera"))
				.group("Chat and sound", "",
						feature("What you dig out as one chat line", c -> c.dianaChat, (c, v) -> c.dianaChat = v).recommended().when(c -> c.diana)
								.note("Bold, in colour - mobs, feathers and coins count up, the chain's step at the end").keywords("diana chat line compact burrow coins feather"),
						feature("Burrow tones", c -> c.dianaSounds, (c, v) -> c.dianaSounds = v).loud().recommended().when(c -> c.diana)
								.note("The spade found one - its kind is known (a tone each) - it waits to be closed").keywords("diana sound tone burrow found close"),
						menu("Diana: tone of a big drop", new String[] {"Level up", "Chime", "Bell", "Fanfare", "None"}, c -> c.dianaDropSound, (c, i) -> c.dianaDropSound = i)
								.when(c -> c.diana).keywords("diana sound tone chimera drop"),
						feature("Warning when you dig without a Griffin", c -> c.dianaGriffinWarn, (c, v) -> c.dianaGriffinWarn = v).loud().recommended().when(c -> c.diana)
								.note("The pet from the tab list").keywords("griffin pet diana spade warning"))
				.group("Warps", "0 = show the hint whenever a warp brings you closer; a warp never lands you farther than you were.",
						key("Diana: warp to the burrow or the shared mob", "@dianaWarp"),
						stepper("Diana: show warp hint when it saves", 0, 150, 10, c -> c.dianaWarpMin, (c, v) -> c.dianaWarpMin = (int) v, unit(" blocks")).when(c -> c.diana),
						sw("Diana warp: Hub", c -> c.dianaWarpHub, (c, v) -> c.dianaWarpHub = v).when(c -> c.diana),
						sw("Diana warp: Castle", c -> c.dianaWarpCastle, (c, v) -> c.dianaWarpCastle = v).when(c -> c.diana),
						sw("Diana warp: Crypt", c -> c.dianaWarpCrypt, (c, v) -> c.dianaWarpCrypt = v).when(c -> c.diana),
						sw("Diana warp: Dark Auction", c -> c.dianaWarpDa, (c, v) -> c.dianaWarpDa = v).when(c -> c.diana),
						sw("Diana warp: Museum", c -> c.dianaWarpMuseum, (c, v) -> c.dianaWarpMuseum = v).when(c -> c.diana),
						sw("Diana warp: Wizard", c -> c.dianaWarpWizard, (c, v) -> c.dianaWarpWizard = v).when(c -> c.diana),
						sw("Diana warp: Stonks", c -> c.dianaWarpStonks, (c, v) -> c.dianaWarpStonks = v).when(c -> c.diana),
						sw("Diana warp: Taylor", c -> c.dianaWarpTaylor, (c, v) -> c.dianaWarpTaylor = v).when(c -> c.diana))
				.group("Party", "Works with SBO players too: they see your mobs, you see theirs. The mobs switched on here are told to your party when you dig them out.",
						screen("SBO Party Finder", p -> new dev.skyglass.party.PartyScreen(p), () -> "Open")
								.note("The parties SBO players have listed - Diana, fishing, Kuudra and more. Look, see whether you fit, ask for a place; also /sg party")
								.keywords("party finder sbo skyblockoverhaul join invite list lfg find party diana fishing kuudra mining slayer bestiary safari rift"),
						// #full
						feature("Join when a leader I asked invites me", c -> c.partyAccept, (c, v) -> c.partyAccept = v).apart().essential()
								.note("Only leaders you asked in the party finder, up to two minutes after").keywords("party finder sbo accept invite join auto"),
						// #end
						key("Diana: tell the party where my rare mob is", "@dianaShare"),
						key("Diana: tell the party the rare mob's health", "@dianaHp"),
						feature("Waypoints for mobs your party shares", c -> c.dianaShared, (c, v) -> c.dianaShared = v).recommended()
								.note("In the mob's own colour, from party, co-op and public chat - gone the moment it is down. Which ones: under \"Shown when shared\"").keywords("diana party share waypoint inquisitor lootshare friend sbo co-op public"),
						// #full
						feature("Tell the party when I dig one of them out", c -> c.dianaAutoShare, (c, v) -> c.dianaAutoShare = v).recommended().when(c -> c.diana)
								.note("One party line with the place, by itself - only the mobs chosen below").keywords("diana party share auto announce inquisitor").playersOwn(),
						feature("Tell the party my rare mob's health", c -> c.dianaAutoHealth, (c, v) -> c.dianaAutoHealth = v).recommended().when(c -> c.diana)
								.note("At half, a quarter and a tenth - one party line each").keywords("diana party health hp auto inquisitor low").playersOwn(),
						feature("Sync shared mob deaths", c -> c.dianaSharedDeath, (c, v) -> c.dianaSharedDeath = v).recommended().when(c -> c.diana)
								.note("You saw somebody else's mob go down and nobody said so: one party line, so its waypoint goes for everybody").keywords("diana shared waypoint death party sync").playersOwn(),
						feature("Answer party commands (!burrows, !since ...)", c -> c.dianaPartyCommands, (c, v) -> c.dianaPartyCommands = v).recommended().when(c -> c.diana)
								.note("SBO's commands, answered in SBO's words from your numbers: !profit !burrows !mobs !inq !chim !chimls !since !mf !pb !stats ...").keywords("diana party command chat stats playtime since chim sbo bridge profit pb personal best lootshare").playersOwn(),
						// #end
						sw("Party mob: Minos Inquisitor", c -> dev.skyglass.events.DianaParty.on(c, "Minos Inquisitor"), (c, v) -> dev.skyglass.events.DianaParty.set(c, "Minos Inquisitor", v)).when(c -> c.diana).playersOwn(),
						sw("Party mob: Sphinx", c -> dev.skyglass.events.DianaParty.on(c, "Sphinx"), (c, v) -> dev.skyglass.events.DianaParty.set(c, "Sphinx", v)).when(c -> c.diana).playersOwn(),
						sw("Party mob: King Minos", c -> dev.skyglass.events.DianaParty.on(c, "King Minos"), (c, v) -> dev.skyglass.events.DianaParty.set(c, "King Minos", v)).when(c -> c.diana).playersOwn(),
						sw("Party mob: Manticore", c -> dev.skyglass.events.DianaParty.on(c, "Manticore"), (c, v) -> dev.skyglass.events.DianaParty.set(c, "Manticore", v)).when(c -> c.diana).playersOwn(),
						sw("Party mob: Minotaur", c -> dev.skyglass.events.DianaParty.on(c, "Minotaur"), (c, v) -> dev.skyglass.events.DianaParty.set(c, "Minotaur", v)).when(c -> c.diana).playersOwn(),
						sw("Party mob: Minos Champion", c -> dev.skyglass.events.DianaParty.on(c, "Minos Champion"), (c, v) -> dev.skyglass.events.DianaParty.set(c, "Minos Champion", v)).when(c -> c.diana).playersOwn(),
						sw("Party mob: Gaia Construct", c -> dev.skyglass.events.DianaParty.on(c, "Gaia Construct"), (c, v) -> dev.skyglass.events.DianaParty.set(c, "Gaia Construct", v)).when(c -> c.diana).playersOwn(),
						sw("Party: coordinates without a mob's name", c -> dev.skyglass.events.DianaParty.on(c, "Coordinates"), (c, v) -> dev.skyglass.events.DianaParty.set(c, "Coordinates", v)).when(c -> c.diana).playersOwn())
				.group("Shown when shared", "A waypoint shows for these when a line in party, co-op or public chat shares them - whatever its wording or coordinate form.",
						sw("Show mob: Minos Inquisitor", c -> dev.skyglass.events.DianaParty.showing(c, "Minos Inquisitor"), (c, v) -> dev.skyglass.events.DianaParty.showSet(c, "Minos Inquisitor", v)).when(c -> c.diana && c.dianaShared).playersOwn(),
						sw("Show mob: Sphinx", c -> dev.skyglass.events.DianaParty.showing(c, "Sphinx"), (c, v) -> dev.skyglass.events.DianaParty.showSet(c, "Sphinx", v)).when(c -> c.diana && c.dianaShared).playersOwn(),
						sw("Show mob: King Minos", c -> dev.skyglass.events.DianaParty.showing(c, "King Minos"), (c, v) -> dev.skyglass.events.DianaParty.showSet(c, "King Minos", v)).when(c -> c.diana && c.dianaShared).playersOwn(),
						sw("Show mob: Manticore", c -> dev.skyglass.events.DianaParty.showing(c, "Manticore"), (c, v) -> dev.skyglass.events.DianaParty.showSet(c, "Manticore", v)).when(c -> c.diana && c.dianaShared).playersOwn(),
						sw("Show mob: Minotaur", c -> dev.skyglass.events.DianaParty.showing(c, "Minotaur"), (c, v) -> dev.skyglass.events.DianaParty.showSet(c, "Minotaur", v)).when(c -> c.diana && c.dianaShared).playersOwn(),
						sw("Show mob: Minos Champion", c -> dev.skyglass.events.DianaParty.showing(c, "Minos Champion"), (c, v) -> dev.skyglass.events.DianaParty.showSet(c, "Minos Champion", v)).when(c -> c.diana && c.dianaShared).playersOwn(),
						sw("Show mob: Gaia Construct", c -> dev.skyglass.events.DianaParty.showing(c, "Gaia Construct"), (c, v) -> dev.skyglass.events.DianaParty.showSet(c, "Gaia Construct", v)).when(c -> c.diana && c.dianaShared).playersOwn(),
						sw("Show: coordinates without a mob's name", c -> dev.skyglass.events.DianaParty.showing(c, "Coordinates"), (c, v) -> dev.skyglass.events.DianaParty.showSet(c, "Coordinates", v)).when(c -> c.diana && c.dianaShared).playersOwn());
		Opt dianaLink = link("Diana", diana).note("Burrows, rare mobs, warps and the party").keywords("diana mythological ritual burrow inquisitor griffin");
		dianaLink.value = () -> GlassConfig.get().diana ? "On" : "Off";
		Page events = area(page("Events", "Diana, Hoppity, the Chocolate Factory and more.", Symbols.STAR, Ui.ORANGE)
				.group("Reminders", "",
						feature("Remind me a minute before events", c -> c.eventReminders, (c, v) -> c.eventReminders = v).loud().recommended(),
						stepper("And this many minutes before", 0, 30, 1, c -> c.eventLead2, (c, v) -> c.eventLead2 = (int) v, v -> v < 2 ? "Off" : Math.round(v) + " min")
								.when(c -> c.eventReminders).keywords("reminder minutes before early second lead time"),
						feature("New Year Cake not picked up yet", c -> c.cakeReminder, (c, v) -> c.cakeReminder = v)
								.recommended()
								.note("During the celebration, every 15 minutes until you have it")
								.keywords("new year cake baker claim reminder"),
						feature("Stonks Auction you bid in ends", c -> c.stonksReminder, (c, v) -> c.stonksReminder = v)
								.recommended()
								.note("Five minutes before, with your bid")
								.keywords("stonks auction bid round ends"),
						feature("Dark Auction: item and bid on the board", c -> c.darkAuctionRow, (c, v) -> c.darkAuctionRow = v)
								.recommended()
								.keywords("dark auction sirius item bid board"),
						feature("Fallen Star Cult on the board", c -> c.starCultRow, (c, v) -> c.starCultRow = v)
								.recommended()
								.note("In the Dwarven Mines, from 15 minutes before")
								.keywords("fallen star cult meeting dwarven mines timer"),
						feature("Title when the Enchanted Time Clock is ready", c -> c.clockReady, (c, v) -> c.clockReady = v).loud()
								.recommended()
								.note("48 hours after each time warp")
								.keywords("enchanted time clock warp cooldown ready reminder"),
						feature("Title when Split or Steal is ready", c -> c.ubikReady, (c, v) -> c.ubikReady = v).loud()
								.recommended()
								.note("After the game names its wait in the chat")
								.keywords("ubik cube split or steal rift cooldown reminder"),
						sw("A sound with each reminder", c -> c.eventSound, (c, v) -> c.eventSound = v).when(c -> c.eventReminders).keywords("reminder sound bell"),
						link("Which Events", reminders).when(c -> c.eventReminders))
				.group("Diana", "",
						dianaLink)
				.group("Hoppity's Hunt", "",
						feature("Eggs, new rabbits, duplicates, barn full", c -> c.hoppity, (c, v) -> c.hoppity = v).recommended()
								.note("/sg eggs shows where eggs can lie on this island").keywords("hoppity egg eggs places locations where spots"),
						feature("Eggs card", c -> c.hoppityCard, (c, v) -> c.hoppityCard = v).recommended().note("While you hunt eggs"),
						feature("Title when Hoppity calls", c -> c.hoppityCallTitle, (c, v) -> c.hoppityCallTitle = v).loud().recommended()
								.keywords("hoppity call abiphone ring title"))
				.group("Chocolate Factory", "",
						feature("Button in the SkyBlock menu", c -> c.factoryButton, (c, v) -> c.factoryButton = v).recommended()
								.note("Above Storage; opens the factory with /cf").keywords("chocolate factory button skyblock menu storage shortcut cf"),
						feature("Helper: upgrades framed, card beside the menu", c -> c.chocolateHelper, (c, v) -> c.chocolateHelper = v).recommended()
								.note("Green: you can pay for it. Star: pays for itself first. Also marks Hoppity's Collection and the milestones")
								.keywords("chocolate factory helper highlight best upgrade employee barn time tower hitman prestige collection milestone"),
						feature("Stray rabbits framed, with sound and title", c -> c.chocolateStray, (c, v) -> c.chocolateStray = v).loud().recommended(),
						feature("Titles for the Time Tower", c -> c.chocolateTower, (c, v) -> c.chocolateTower = v).loud().recommended()
								.note("A minute before it ends, and when all charges are there").keywords("chocolate factory time tower charge reminder"),
						feature("Title when the best upgrade can be paid", c -> c.chocolateUpgradeTitle, (c, v) -> c.chocolateUpgradeTitle = v).loud()
								.keywords("chocolate factory upgrade available warning"),
						feature("Keys 1 to 7 click the employees", c -> c.chocolateKeys, (c, v) -> c.chocolateKeys = v)
								.note("Only in the factory: one press, one click. Holding the key does nothing more").keywords("chocolate factory keybind hotkey employee number key"))
				.group("Rift", "Visit tracking, puzzles and combat",
						link("Rift Helper", RiftPage.build()).note("Time, Motes, Enigma, Kloon, Mirrorverse, Bacte and Vampire Slayer").keywords("rift esp helper"))
				.group("Carnival and Jerry", "",
						feature("Carnival Tickets of the day", c -> c.carnivalTickets, (c, v) -> c.carnivalTickets = v)
								.recommended()
								.note("In the Hub while the Carnival is there, until you have them")
								.keywords("carnival tickets daily claim foxy reminder"),
						feature("Hidden Jerrys glow (ESP)", c -> c.jerryGlow, (c, v) -> c.jerryGlow = v)
								.soft()
								.recommended()
								.keywords("jerry jerrypocalypse green blue purple golden glow esp"))
				.group("Jerry's Workshop", "",
						feature("Frozen treasures in the Glacial Cave (ESP)", c -> c.frozenTreasureEsp, (c, v) -> c.frozenTreasureEsp = v).soft().recommended()
								.note("Through the ice, with their name - gold for the rare ones (Red Gift, Talisman, Frozen Bait)")
								.keywords("jerry workshop winter glacial cave frozen treasure gift bait ice talisman esp highlight"),
						feature("Chicken Race: the way", c -> c.chickenRace, (c, v) -> c.chickenRace = v)
								.note("Frozen Chicken talisman: a line to the next point and the stretch you are on")
								.keywords("jerry workshop winter chicken race frozen chicken talisman parkour way guide")),
				"Events", "Seasonal events and the Rift. Each shows only where and while it runs.");

		// ---------------------------------------------------------------- Crimson Isle
		Page crimsonIsle = area(page("Crimson Isle", "Faction quests, bosses, Dojo, Heavy Pearls and trophy fishing.", Symbols.STAR, Ui.RED)
				.group("Faction reputation", "",
						screen("Reputation Helper", dev.skyglass.board.CrimsonReputationScreen::new, () -> "Open")
								.keywords("mage barbarian faction town board dailies reputation rescue fetch"),
						screen("Dojo progress", dev.skyglass.board.CrimsonReputationScreen::dojo, () -> "Open")
								.keywords("master tao score rank belt force stamina mastery discipline swiftness control tenacity"),
						feature("Crimson Reputation HUD", c -> c.crimsonReputationHud, (c, v) -> c.crimsonReputationHud = v).recommended()
								.note("On the Crimson Isle: your rank, the way to the next, today's quests and what you still need")
								.keywords("crimson reputation hud card faction rank quests"),
						feature("Quest and boss success animations", c -> c.crimsonSuccess, (c, v) -> c.crimsonSuccess = v).loud()
								.note("Uses your Effects setting"),
						feature("Pablo's requested flower and nearby boss spawn", c -> c.crimsonAlerts, (c, v) -> c.crimsonAlerts = v).recommended())
				.group("Minibosses and Matriarch", "",
						feature("When a miniboss is back, on the board", c -> c.crimsonRespawn, (c, v) -> c.crimsonRespawn = v)
								.recommended()
								.note("Two minutes after one went down next to you")
								.keywords("crimson miniboss respawn timer bladesoul ashfang duke outlaw magma boss"),
						feature("Vanquisher alert", c -> c.vanquisherAlert, (c, v) -> c.vanquisherAlert = v).loud().recommended(),
						feature("Heavy Pearls: the shortest round and the way out", c -> c.heavyPearls, (c, v) -> c.heavyPearls = v).recommended()
								.note("In the Belly of the Beast: on foot and over jumps, upwards, then to the pigs")
								.keywords("heavy pearl pearls matriarch belly beast route path exit balls crimson"))
				.group("Trophy fish", "",
						feature("Trophy show", c -> c.trophyShow, (c, v) -> c.trophyShow = v).loud().recommended()
								.note("Every trophy fish and frog leaps out of the water, bigger by tier. Not with Effects Off").keywords("trophy fish frog animation pop up leap show"),
						sw("Title for bronze too", c -> c.fishingTrophyBronze, (c, v) -> c.fishingTrophyBronze = v),
						feature("Trophy collection card", c -> c.trophyCard, (c, v) -> c.trophyCard = v).recommended(),
						feature("Geyser square (Steaming-Hot Flounder)", c -> c.geyserBox, (c, v) -> c.geyserBox = v),
						sw("Hide geyser smoke", c -> c.geyserHideParticles, (c, v) -> c.geyserHideParticles = v),
						feature("Golden fish timer", c -> c.fishingGoldenTimer, (c, v) -> c.fishingGoldenTimer = v).recommended()
								.note("Lava fishing time on the Crimson Isle").keywords("golden fish timer lava crimson"),
						seg("Hide repeat trophies", new String[] {"Off", "Bronze", "Both"}, c -> c.fishingTrophyHide, (c, i) -> c.fishingTrophyHide = i)
								.when(c -> c.fishingCompactChat && c.fishingAlerts).note("Bronze, or bronze and silver you have - never a new tier")
								.keywords("trophy fish duplicate repeat bronze silver hide chat spam lava")),
				"Crimson Isle", "Island-specific helpers and the faction planner.");

		// ---------------------------------------------------------------- Spider's Den (6.12.2026, the owner: "Spider's Den features")
		Page spidersDen = area(page("Spider's Den", "Arachne, the Broodmother and the hidden relics.", Symbols.SWORD, SPIDER_COLOR)
				.group("Arachne", "Read from her chat lines.",
						feature("Arachne on the board", c -> c.arachneTimer, (c, v) -> c.arachneTimer = v).recommended()
								.note("Callings on the altar, the seconds until she comes, the fight's time, then how long the kill took")
								.keywords("arachne calling crystal spawn timer countdown kill time board spider den"),
						feature("Title when Arachne comes", c -> c.arachneTitle, (c, v) -> c.arachneTitle = v).loud().recommended()
								.keywords("arachne spawn title alert"),
						feature("Her chat lines only near her Sanctuary", c -> c.arachneChatHide, (c, v) -> c.arachneChatHide = v).recommended()
								.note("\"[BOSS] Arachne\" lines are hidden while you are elsewhere in the Den").keywords("arachne chat hide boss lines spam"),
						feature("Arachne, brood and keepers glow", c -> c.arachneGlow, (c, v) -> c.arachneGlow = v).soft().recommended()
								.note("Arachne red, her brood orange, her keepers violet").keywords("arachne glow esp brood keeper highlight"))
				.group("Broodmother", "From the Broodmother line of the tab list.",
						feature("Title when she is imminent", c -> c.broodmotherImminent, (c, v) -> c.broodmotherImminent = v).loud().recommended()
								.note("Time to go up to her").keywords("broodmother imminent soon spawn title"),
						feature("Title when she has spawned", c -> c.broodmotherAlert, (c, v) -> c.broodmotherAlert = v).loud().recommended()
								.keywords("broodmother spawn alive title"))
				.group("Relics", "The 28 hidden relics. A relic counts as found when you click its head (/sg relics).",
						button("Relic guide: show / hide", () -> dev.skyglass.gui.LuckShow.say(dev.skyglass.nav.Relics.toggle(), SPIDER_COLOR))
								.keywords("relic relics hidden spider den guide waypoints find boxes"),
						button("Forget the found relics", () -> dev.skyglass.gui.LuckShow.say(dev.skyglass.nav.Relics.reset(), SPIDER_COLOR))
								.keywords("relic relics reset profile")),
				"Spider's Den", "Everything for the Spider's Den. It only shows there.");
		return new Pages(dungeons, end, events, crimsonIsle, spidersDen);
	}
}
