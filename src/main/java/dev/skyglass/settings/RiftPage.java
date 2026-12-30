package dev.skyglass.settings;

import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Ui;
import static dev.skyglass.settings.Catalog.*;

final class RiftPage {
	private RiftPage() {}
	static Page build() {
		return page("Rift Helper", "Per-visit helpers. Board rows use the Rift section of the scoreboard.", Symbols.STAR, Ui.PURPLE)
				.group("Rift library", "Local snapshots per profile. Open each chest page once to include it.",
						screen("Inventory and storage", p -> new dev.skyglass.rift.RiftLibrary(p, 0), () -> "Search").keywords("rift bag inventory storage chest backpack"),
						button("Copy Rift library layout", () -> dev.skyglass.rift.RiftStorage.layout(true)),
						button("Paste Rift library layout", () -> dev.skyglass.rift.RiftStorage.layout(false)),
						feature("Record Rift inventory", c -> c.riftStorage, (c,v) -> c.riftStorage = v),
						screen("Rift Weight", p -> new dev.skyglass.rift.RiftLibrary(p, 3), () -> "Ranks")
								.note("Fetch requests a public list from SkyBlock Collections. Import reads a local JSON file."))
				.group("Mountaintop and Colosseum", "Warnings use observed game signals.",
						feature("Puff and Gravity reminders", c -> c.riftPuff, (c,v) -> c.riftPuff = v),
						feature("Puff glow and path", c -> c.riftPuffGlow, (c,v) -> c.riftPuffGlow = v).soft(),
						feature("Bacte phase and elapsed time", c -> c.riftBactePhase, (c,v) -> c.riftBactePhase = v))
				.group("Side quests", "Server messages drive every helper. Nothing is clicked for you.",
						feature("Gunther's race route", c -> c.riftRace, (c, v) -> c.riftRace = v).soft()
								.note("Gold landings, moving arcs and a race clock after the start message")
								.keywords("rift race gunther west village parkour path"),
						feature("Wooden buttons for the Buttons Enigma Soul", c -> c.riftButtons, (c, v) -> c.riftButtons = v).soft()
								.note("Glows unhit buttons in Dreadfarm and guides to the soul after 56/56")
								.keywords("rift buttons enigma dreadfarm blowgun glow"),
						feature("Punchcard: glow players you have not punched", c -> c.riftPunchcard, (c, v) -> c.riftPunchcard = v).soft()
								.note("Starts after your first Punchcard message this visit")
								.keywords("rift punchcard artifact players glow"),
						feature("Bacte kill-zone countdown", c -> c.riftKillZone, (c, v) -> c.riftKillZone = v)
								.keywords("rift bacte colosseum arena kill zone warning"),
						feature("Hide horses while holding the Horsezooka", c -> c.riftHorsezooka, (c, v) -> c.riftHorsezooka = v)
								.keywords("rift horsezooka horse hide"))
				.group("Trail and glow", "Mint marks the next landing. Violet shows the remaining jumps.",
						feature("Moving light on routes", c -> c.riftMotion, (c, v) -> c.riftMotion = v),
						feature("Particle trail", c -> c.riftParticles, (c, v) -> c.riftParticles = v).soft()
								.note("Local dust along the next jump. Hidden in streamer mode."),
						stepper("Landings ahead", 2, 8, 1, c -> c.riftPreview, (c, v) -> c.riftPreview = (int)v, unit(" steps")).soft(),
						feature("Bloodfiend to Ichor line", c -> c.riftIchorLine, (c, v) -> c.riftIchorLine = v).soft())
				.group("Walking routes", "Start one route at a time. Active guides keep priority.",
						screen("Rift routes", dev.skyglass.rift.RiftCompassScreen::new, dev.skyglass.rift.RiftPath::status).soft().keywords("terminal effigy metal berberis orb path"))
				.group("Visit", "The clock compares time left with the highest value observed this visit.",
						feature("Visit clock and time changes", c -> c.riftVisit, (c, v) -> c.riftVisit = v).keywords("rift visit"),
						feature("Low time warnings", c -> c.riftTimeWarnings, (c, v) -> c.riftTimeWarnings = v).keywords("rift visit"),
						feature("Inventory value in Motes", c -> c.riftWorth, (c, v) -> c.riftWorth = v)
								.note("Stacks with known base prices only, before bonuses"),
						feature("Motes spent and net balance", c -> c.riftBalance, (c, v) -> c.riftBalance = v).keywords("rift visit"),
						button("Reset this visit", () -> dev.skyglass.events.RiftTime.reset()))
				.group("Rift Guide", "Gold shows unfinished objectives. Green marks rewards and completed counts.",
						feature("Timecharms secured", c -> c.riftGallery, (c, v) -> c.riftGallery = v)
								.note("Uses your existing Hypixel profile data. /sg rift gallery for details."),
						screen("Timecharm Gallery", dev.skyglass.rift.GalleryScreen::new, dev.skyglass.rift.RiftGallery::summary),
						feature("Guide progress and claim markers", c -> c.riftGuide, (c, v) -> c.riftGuide = v).keywords("rift guide"),
						feature("Frame Rift-transferable items", c -> c.riftTransfer, (c, v) -> c.riftTransfer = v).keywords("rift guide"),
						feature("Enigma Souls and nearest missing soul", c -> c.riftSoulProgress, (c, v) -> c.riftSoulProgress = v).keywords("rift guide"),
						button("Enigma route on / off", () -> dev.skyglass.gui.LuckShow.say(dev.skyglass.nav.EnigmaSouls.toggle(), Ui.PURPLE)))
				.group("West Village", "The terminal counters and catches reset on world change.",
						feature("Kloon matching buttons and terminal count", c -> c.riftHack, (c, v) -> c.riftHack = v).keywords("rift west village"),
						feature("Nearest unrecorded Kloon terminal", c -> c.riftTerminals, (c, v) -> c.riftTerminals = v).soft().keywords("rift west village"),
						feature("Vermin catches by species", c -> c.riftCatches, (c, v) -> c.riftCatches = v).keywords("rift west village"))
				.group("Crux and Dreadfarm", "Read kill progress from a Crux item in your inventory.",
						feature("Volt status glow", c -> c.riftVolt, (c, v) -> c.riftVolt = v).soft()
								.note("Green friendly, red hostile, blue lightning"),
						feature("Crux kill progress", c -> c.riftCrux, (c, v) -> c.riftCrux = v).keywords("rift crux and dreadfarm"),
						feature("Shy look-away warning", c -> c.riftShy, (c, v) -> c.riftShy = v).loud().keywords("rift crux and dreadfarm"),
						feature("Crux and Living Cave nameplates", c -> c.riftTargets, (c, v) -> c.riftTargets = v).soft().keywords("rift crux and dreadfarm"),
						feature("Agaricus timer after targeting a brown mushroom", c -> c.riftCaps, (c, v) -> c.riftCaps = v).soft().keywords("rift crux and dreadfarm"))
				.group("Mirrorverse", "No automatic input. Barrier highlights use nearby blocks with headroom.",
						feature("Dance room step and next move", c -> c.riftDance, (c, v) -> c.riftDance = v).keywords("rift mirrorverse"),
						feature("Mirrorverse routes", c -> c.riftRoutes, (c, v) -> c.riftRoutes = v).soft()
								.note("Lava maze, Upside Down and Tubulator. Follow the mint landing."),
						feature("Visible landing surfaces of invisible blocks", c -> c.riftMirror, (c, v) -> c.riftMirror = v).soft().keywords("rift mirrorverse"))
				.group("Living Cave and Mountaintop", "Timite respawns are estimates after a targeted pane disappears.",
						feature("Living Metal suit progress", c -> c.riftSuit, (c, v) -> c.riftSuit = v)
								.note("Average of worn pieces that report progress"),
						feature("Living Metal ore and next nearby spawn", c -> c.riftMetal, (c, v) -> c.riftMetal = v).soft().keywords("rift living cave and mountaintop"),
						feature("Timite respawn estimates with Time Gun", c -> c.riftTimite, (c, v) -> c.riftTimite = v).soft().keywords("rift living cave and mountaintop"))
				.group("Colosseum and Stillgore", "Warnings use nearby nameplates during Vampire Slayer.",
						feature("Blobbercyst and Bacte tentacle nameplates", c -> c.riftBacte, (c, v) -> c.riftBacte = v).soft().keywords("rift colosseum and stillgore"),
						feature("Bloodfiend fight and Mania timer", c -> c.riftFightClock, (c, v) -> c.riftFightClock = v)
								.note("Elapsed time since the detected phase began"),
						feature("Healing Melon reminder at 40% health", c -> c.riftHeal, (c, v) -> c.riftHeal = v),
						feature("Twinclaws, Mania, Stake, Spring and Ichor warnings", c -> c.riftVampire, (c, v) -> c.riftVampire = v).keywords("rift colosseum and stillgore"),
						feature("Killer Spring and Blood Ichor nameplates", c -> c.riftBlood, (c, v) -> c.riftBlood = v).soft().keywords("rift colosseum and stillgore"))
				.group("Rift ESP", "Only active in the Rift.",
						feature("Larvae and odonatas glow (ESP)", c -> c.riftAnimals, (c, v) -> c.riftAnimals = v)
								.soft()
								.recommended()
								.note("With the Larva Hook or the empty bottle in your hand")
								.keywords("rift larva odonata glow esp hook bottle wyldwoods"),
						feature("Vermin glow (ESP)", c -> c.riftVermin, (c, v) -> c.riftVermin = v)
								.soft()
								.recommended()
								.note("With the Turbomax Vacuum in your hand")
								.keywords("rift vermin silverfish spider fly vacuum west village esp"),
						feature("Blood Effigies: place and time (ESP)", c -> c.riftEffigies, (c, v) -> c.riftEffigies = v)
								.soft()
								.recommended()
								.note("Each one you have seen, until you leave the Rift")
								.keywords("rift blood effigy effigies stillgore respawn timer esp"),
						feature("Wilted Berberis (ESP)", c -> c.riftBerberis, (c, v) -> c.riftBerberis = v)
								.soft()
								.recommended()
								.note("With the Farming Wand in your hand")
								.keywords("rift berberis wilted dreadfarm farming wand esp"),
						feature("Motes orbs (ESP)", c -> c.riftOrbs, (c, v) -> c.riftOrbs = v).soft().recommended().keywords("rift motes orb esp highlight"));
	}
}
