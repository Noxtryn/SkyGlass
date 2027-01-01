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

/** The settings pages of General, Look and Notifications (4.28: the catalog split by area; {@link Catalog} puts them together). */
final class CatalogGeneral {
	private CatalogGeneral() {
	}

	record Pages(Page general, Page visuals, Page appearance, Page notifications, Page performance) {
	}

	static Pages build() {
		// ---------------------------------------------------------------- General
		Page particles = page("Particles", "Kinds of particles that are not drawn. What reads them still works.", Symbols.GEAR, Ui.GRAY)
				.group("Hide", "Block break particles have their switch under Cleaner screen.",
						feature("Explosions", c -> c.hideExplosionParticles, (c, v) -> c.hideExplosionParticles = v).keywords("explosion poof particles fps"),
						feature("Smoke, flames, lava", c -> c.hideSmokeParticles, (c, v) -> c.hideSmokeParticles = v).keywords("smoke flame fire lava ash particles fps"),
						feature("Hits and crits", c -> c.hideHitParticles, (c, v) -> c.hideHitParticles = v).note("Diana's burrows show with these - leave them on for her")
								.keywords("crit enchanted hit damage sweep particles fps"),
						feature("Potion swirls", c -> c.hideEffectParticles, (c, v) -> c.hideEffectParticles = v).keywords("potion effect swirl witch particles fps"));
		Page general = page("General", "How SkyGlass behaves everywhere.", Symbols.GEAR, Ui.GRAY)
				.group("Other SkyBlock mods", "Choose which mod shows shared features. Other settings stay untouched.",
						screen("Shown by two mods", OtherMods::open, OtherMods::hereNames).when(c -> OtherMods.any())
								.keywords("other mods skyhanni skyblocker skyocean feesh sbo skysoft custom scoreboard twice double duplicate missing"))
				.group("Soft cheats", "ESP: mobs, blocks and drops shown through walls. Hypixel does not allow it - use it at your own risk, every one of them has its own switch.",
						sw("Streamer mode", c -> c.streamerMode, (c, v) -> c.streamerMode = v).soft().note("Only what is in sight - nothing shows through walls")
								.keywords("streamer stream mode esp walls sight highlight record video"))
				.group("Through walls", "Shorter range saves rendering time.",
						slider("ESP range", 16, 160, 16, c -> c.espRange, (c, v) -> c.espRange = (int) v, unit(" blocks")).soft().keywords("esp outline glow"),
						sw("Boxes instead of glow", c -> c.espBoxes, (c, v) -> c.espBoxes = v).soft().note("Off: mobs glow with an outline")
								.keywords("esp box hitbox outline glow"))
				.group("Advanced", "",
						sw("Keep the item list and prices between starts", c -> c.persistCache, (c, v) -> c.persistCache = v),
						stepper("Path search budget", 500, 10000, 500, c -> c.navBudget, (c, v) -> c.navBudget = (int) v, NUM),
						stepper("Pause between commands", 0, 3000, 100, c -> c.commandCooldownMs, (c, v) -> c.commandCooldownMs = (int) v, unit(" ms")))
				.group("Start over", "Reset puts every setting back to how SkyGlass starts; favourite pages and sets stay. Bring Back undoes what 1.48 turned off.",
						button("Bring Back My Old Features", Catalog::restoreFeatures).when(c -> GlassConfig.hasBackup())
								.confirm("Bring back your old features?", "Every feature goes back to how it was before 1.48. Your look and layout stay.", "Bring Back"),
						danger("Reset All Settings", GlassConfig::resetSettings).confirm("Reset all settings?", "Every SkyGlass setting goes back to its start value. This cannot be undone.", "Reset"));

		Page renderOptimizer = page("Performance", "Less for your computer to draw: more frames and a calmer picture.", Symbols.GRID, Ui.TEAL)
				.group("Optimizer", "",
						feature("FPS brake", c -> c.fpsBrake, (c, v) -> c.fpsBrake = v).essential()
								.note("SkyGlass's own effects step back while the frames are short. What costs how much: /sg perf").keywords("fps performance lag stutter effects frames slow automatic"),
						slider("Frames to keep", 30, 144, 6, c -> c.fpsGoal, (c, v) -> c.fpsGoal = (int) v, unit(" fps")).when(c -> c.fpsBrake),
						feature("Render optimizer", c -> c.visualRenderOptimizer, (c, v) -> c.visualRenderOptimizer = v)
								.note("Reduces distant entities, empty armor stands and explosion effects").keywords("performance culling fps"),
						feature("Fast warps with shaders", c -> c.shaderWorlds, (c, v) -> c.shaderWorlds = v).when(c -> dev.skyglass.world.ShaderWorlds.possible())
								.note("Iris builds the shader for every island while the game loads: a longer start, no wait on arrival")
								.keywords("iris shader pack warp island dimension nether end loading wait freeze lag"))
				.group("Cleaner screen", "Less to draw: a calmer picture and more frames.",
						feature("Hide the fire in front of you", c -> c.hideFire, (c, v) -> c.hideFire = v).essential().keywords("burning flames overlay fps"),
						feature("Hide dying mobs at once", c -> c.hideDeadMobs, (c, v) -> c.hideDeadMobs = v).keywords("dead entities fps"),
						feature("Hide block break particles", c -> c.hideBreakParticles, (c, v) -> c.hideBreakParticles = v).keywords("crumbs mining fps"),
						feature("Hide other players", c -> c.hidePlayers, (c, v) -> c.hidePlayers = v).note("NPCs stay").keywords("crowded hub fps"),
						feature("Hide experience orbs", c -> c.hideXpOrbs, (c, v) -> c.hideXpOrbs = v).keywords("xp fps"),
						feature("Hide far entities", c -> c.hideFarEntities, (c, v) -> c.hideFarEntities = v).note("What SkyGlass outlines stays")
								.keywords("entities distance far mobs players armor stands fps"),
						slider("Entities up to", 16, 128, 8, c -> c.farEntityRange, (c, v) -> c.farEntityRange = (int) v, unit(" blocks")).when(c -> c.hideFarEntities),
						feature("Hide empty armor stands", c -> c.hideEmptyStands, (c, v) -> c.hideEmptyStands = v).note("Invisible, no name, nothing on them")
								.keywords("armor stand useless invisible fps"),
						feature("Hide pet name tags", c -> c.hidePetTags, (c, v) -> c.hidePetTags = v).keywords("pets nametag lvl fps"),
						feature("Hide lightning", c -> c.hideLightning, (c, v) -> c.hideLightning = v).note("The bolt and the sky's flicker")
								.keywords("lightning thunder storm flash moonglade"),
						link("Particles", particles).keywords("particles explosion smoke crit potion fps"));
		Page hand = page("Hand Item Tools", "The item in your hand: place, size, swing, and in third person, too.", Symbols.BAG, Ui.INDIGO)
				.group("Held items", "",
						feature("Held item in third person", c -> c.handThirdPerson, (c, v) -> c.handThirdPerson = v)
								.note("Where it is in first person, as big and with the same swing").keywords("held item hud hand third person f5 perspective view viewmodel"),
						sw("Your figure only walks", c -> c.figureOnlyWalks, (c, v) -> c.figureOnlyWalks = v).when(c -> c.handThirdPerson)
								.note("No second swing: only the item at the edge moves").keywords("third person swing animation figure character double attack arm"),
						sw("Hide yourself looking up", c -> c.figureGoneUp, (c, v) -> c.figureGoneUp = v)
								.note("In third person: back as soon as your head is out of the way").keywords("third person look up below figure player hide head camera f5"),
						feature("Customize held items", c -> c.visualHandEnabled, (c, v) -> c.visualHandEnabled = v),
						slider("Offset sideways", -.5, .5, .05, c -> c.visualHandX, (c, v) -> c.visualHandX = (float) v, Catalog::signedOffset).when(c -> c.visualHandEnabled),
						slider("Offset up and down", -.5, .5, .05, c -> c.visualHandY, (c, v) -> c.visualHandY = (float) v, Catalog::signedOffset).when(c -> c.visualHandEnabled),
						slider("Offset depth", -.5, .5, .05, c -> c.visualHandZ, (c, v) -> c.visualHandZ = (float) v, Catalog::signedOffset).when(c -> c.visualHandEnabled),
						slider("Item scale", .5, 1.5, .05, c -> c.visualHandScale, (c, v) -> c.visualHandScale = (float) v, PCT).when(c -> c.visualHandEnabled),
						slider("Swing intensity", 0, 1, .05, c -> c.visualHandSwing, (c, v) -> c.visualHandSwing = (float) v, PCT).when(c -> c.visualHandEnabled),
						feature("Steady hand", c -> c.steadyHand, (c, v) -> c.steadyHand = v)
								.note("Keeps the hand steady when item data updates").keywords("hand bob swap animation item update drill reequip"));
		Page visuals = page("Visuals", "How the world looks: textures, shader, colours, motion and your hand.", Symbols.APPEARANCE, Ui.INDIGO)
				.group("SkyGlass Icons", "The menu icons of the SkyGlass Pack. Only pictures change - names, lore and clicks stay the server's. They show while the pack is on.",
						feature("SkyGlass diamond for the SkyBlock menu", c -> c.skinMenuStar, (c, v) -> {
							c.skinMenuStar = v;
							dev.skyglass.packs.SkinSwap.changed();
						}).recommended().note("In place of the nether star in your hotbar").keywords("texture pack nether star skyblock menu slot 9 diamond logo"),
						feature("Auction House and Bazaar icons", c -> c.skinMarket, (c, v) -> {
							c.skinMarket = v;
							dev.skyglass.packs.SkinSwap.changed();
						}).recommended().note("Categories, orders, bids, sorting of the market").keywords("texture pack auction house bazaar market icons category"),
						feature("Menu buttons in SkyGlass style", c -> c.skinMenuIcons, (c, v) -> {
							c.skinMenuIcons = v;
							dev.skyglass.packs.SkinSwap.changed();
						}).recommended().note("Close, Go Back, the arrows, the SkyBlock menu's buttons and skills")
								.keywords("texture pack menu icons gui retexture buttons skyblock menu close back"),
						feature("Quiet filler panes", c -> c.skinFiller, (c, v) -> {
							c.skinFiller = v;
							dev.skyglass.packs.SkinSwap.changed();
						}).recommended().note("The empty glass panes of a menu step back").keywords("filler pane glass empty slot menu texture"))
				.group("Hub map", "The map that hangs in the Hub, with a picture of your own. Only you see it.",
						feature("Your picture on the Hub's map", c -> c.hubMap, (c, v) -> c.hubMap = v).essential().keywords("hub map picture png image custom url link wall frames"),
						screen("Choose the picture", p -> new dev.skyglass.world.HubMapScreen(p), dev.skyglass.world.HubMap::word)
								.note("A file or a link; also with /sg hubmap").keywords("hub map picture png jpg gif image custom url link file wall frames"))
				.group("Sky", "",
						feature("SkyGlass sky", c -> c.clearSky, (c, v) -> c.clearSky = v).note("The same clear day on every island, without clouds and stars")
								.keywords("sky day night time always day clouds stars sun blue skybox light"),
						menu("Blue of the sky", new String[] {"Light", "Medium", "Deep"}, c -> Math.clamp(c.clearSkyDepth, 0, 2), (c, v) -> c.clearSkyDepth = v)
								.when(c -> c.clearSky).keywords("sky colour color blue light deep"),
						seg("Light and air of the islands", new String[] {"Off", "Minimal", "Full"}, c -> Math.clamp(c.mood, 0, 2), (c, v) -> c.mood = v)
								.note("Its own haze under the ground, slightly tinted light, clear blue water").keywords("fog mood water colour color light cave mines"),
						menu("Sky, air and effects at once", new String[] {"Your own", "Calm", "Normal", "Full"}, Catalog::look, Catalog::look)
								.note("Sets the sky, the air, the island sounds and the effects").keywords("preset calm normal full look"))
				.group("World shader", "",
						feature("SkyGlass shader", c -> c.visualShader, (c, v) -> c.visualShader = v).note("Pauses while an Iris shader pack is active"),
						button("Aurora-inspired preset", () -> visualPreset(true)).when(c -> c.visualShader),
						button("Neutral preset", () -> visualPreset(false)).when(c -> c.visualShader))
				.group("Color grading", "",
						slider("Saturation", 0, 2, .05, c -> c.visualSaturation, (c, v) -> c.visualSaturation = (float) v, PCT).when(c -> c.visualShader),
						slider("Vibrance", 0, 1, .05, c -> c.visualVibrance, (c, v) -> c.visualVibrance = (float) v, PCT).when(c -> c.visualShader),
						slider("Contrast", .65, 1.55, .05, c -> c.visualContrast, (c, v) -> c.visualContrast = (float) v, PCT).when(c -> c.visualShader),
						slider("Exposure", -1, 1, .05, c -> c.visualExposure, (c, v) -> c.visualExposure = (float) v, v -> signedOffset(v) + " EV").when(c -> c.visualShader),
						slider("Color temperature", -1, 1, .05, c -> c.visualTemperature, (c, v) -> c.visualTemperature = (float) v, Catalog::signedOffset).when(c -> c.visualShader),
						slider("Vignette", 0, .6, .05, c -> c.visualVignette, (c, v) -> c.visualVignette = (float) v, PCT).when(c -> c.visualShader),
						slider("Sharpen", 0, .6, .05, c -> c.visualSharpen, (c, v) -> c.visualSharpen = (float) v, PCT).when(c -> c.visualShader))
				.group("Camera motion blur", "",
						slider("Motion blur", 0, 1, .05, c -> c.visualMotionBlur, (c, v) -> c.visualMotionBlur = (float) v, PCT)
								.when(c -> c.visualShader).note("Blurs camera turns; zero disables the filter"),
						menu("Blur quality", new String[] {"Fast · 5 taps", "Balanced · 9 taps", "High · 13 taps"},
								c -> Math.clamp(c.visualBlurQuality, 0, 2), (c, v) -> c.visualBlurQuality = v).when(c -> c.visualShader && c.visualMotionBlur > 0),
						slider("Blur radius limit", .004, .05, .002, c -> c.visualBlurRadius, (c, v) -> c.visualBlurRadius = (float) v,
								v -> String.format(Locale.ROOT, "%.1f%%", v * 100)).when(c -> c.visualShader && c.visualMotionBlur > 0),
						slider("Edge protection", 0, 1, .05, c -> c.visualBlurEdge, (c, v) -> c.visualBlurEdge = (float) v, PCT)
								.when(c -> c.visualShader && c.visualMotionBlur > 0).note("Reduces bleed across depth and contrast edges"))
				.group("Rendering", "",
						feature("Fullbright: everything bright", c -> c.fullbright, (c, v) -> c.fullbright = v).keywords("fullbright gamma night vision bright dark cave"),
						stepper("Fullbright strength", 10, 100, 10, c -> c.fullbrightStrength, (c, v) -> c.fullbrightStrength = (int) v, v -> Math.round(v) + "%")
								.when(c -> c.fullbright).keywords("fullbright strength night vision slider"),
						sw("FancyCrosshair's design in third person, too", c -> c.crosshairThirdPerson, (c, v) -> c.crosshairThirdPerson = v)
								.when(c -> dev.skyglass.gui.CrosshairBridge.possible()).note("In the views ScaleMe shows a crosshair in")
								.keywords("crosshair cross third person f5 perspective view scaleme fancycrosshair fancy pixel design bridge"),
						link("Hand Item Tools", hand).keywords("swing viewmodel animation item scale third person hud"));

		// ---------------------------------------------------------------- Appearance
		Page appearance = page("Look", "One look for everything SkyGlass draws: the HUD, the menus and these settings.", Symbols.APPEARANCE, Ui.BLUE);
		Opt preview = new Opt(Opt.Kind.PREVIEW, "Preview");
		// 6.12.2026 (asked for): two themes, as different as can be; what only glass has is gone while Classic is on
		java.util.function.Predicate<dev.skyglass.config.GlassConfig> glass = c -> !Theme.CLASSIC.id.equals(c.theme);
		appearance
				.group("Theme", "Classic uses flat windows and vanilla chests.",
						preview,
						seg("Theme", new String[] {Theme.GLASSY.label, Theme.CLASSIC.label}, c -> Theme.byId(c.theme).ordinal(), (c, i) -> c.theme = Theme.values()[i].id)
								.keywords("theme style design look glassy classic plain simple skyhanni skyblocker vanilla background"),
						seg("Mode", new String[] {"Dark", "Light"}, c -> c.lightMode ? 1 : 0, (c, i) -> c.lightMode = i == 1).note("Windows and menus. The HUD, chests, the chat and tooltips stay dark")
								.keywords("dark light mode bright white night day hell dunkel"),
						sw("Dark background behind the HUD", c -> c.classicBox, (c, v) -> c.classicBox = v).when(glass.negate()).note("Off: only the text, over the world")
								.keywords("classic background box hud text"))
				.group("Style", "Applies to controls and selections.",
						swatches("Accent colour", ACCENTS, c -> c.accent, (c, v) -> c.accent = v).keywords("color"),
						swatches("Glass tint", TINTS, c -> c.tint, (c, v) -> c.tint = v).when(glass).note("Colours every card, overlay and menu").keywords("color"),
						sw("SkyGlass's own letters", c -> c.ownLetters, (c, v) -> c.ownLetters = v).note("Smooth, in SkyGlass's windows and on Glassy's HUD. Off: the game's font")
								.keywords("font letters text smooth russo pixel typeface"))
				.group("Glass", "",
						slider("Glass density", 0.15, 1.0, 0.05, c -> c.glassOpacity, (c, v) -> c.glassOpacity = (float) v, PCT).when(glass)
								.note("Also controls item tooltip backgrounds").keywords("opacity transparency tooltip hover background"),
						stepper("Corner radius", 0, 12, 1, c -> c.cornerRadius, (c, v) -> c.cornerRadius = (int) v, NUM).when(glass),
						sw("Background blur", c -> c.blur, (c, v) -> c.blur = v).when(glass))
				.group("Animation", "Minimal saves frames. Full adds glow and particles.",
						seg("Effects", new String[] {"Off", "Minimal", "Full"}, c -> Math.max(0, Math.min(2, c.effects)), (c, i) -> c.effects = i).when(glass)
								.keywords("animation particles fps"),
						sw("Flowing light", c -> c.flowingLight, (c, v) -> c.flowingLight = v).when(c -> glass.test(c) && c.effects > 0)
								.note("A soft light wanders through every card, overlay, menu and tooltip").keywords("animated background glow aurora fluid light hud tooltip overlay"))
				.group("Sounds", "Neon: a synth of the eighties. Click: touch and steel. Rave: hard techno. Choir: voices and a dark piano. Which of them you hear is still decided by each feature's own switch.",
						feature("SkyGlass's own sounds", c -> c.tones, (c, v) -> c.tones = v).essential().note("Off: Minecraft's sounds, as before").keywords("sound tones audio chime bell own glass"),
						seg("Sound pack", dev.skyglass.sound.SoundPack.labels(), c -> dev.skyglass.sound.SoundPack.chosen().ordinal(), dev.skyglass.sound.SoundPack::choose).when(c -> c.tones).keywords("sound pack style neon click rave choir music theme"),
						button("Hear a rare drop", () -> dev.skyglass.sound.Tones.sample(dev.skyglass.sound.Tone.RARE)).when(c -> c.tones).keywords("sound test listen preview drop"),
						slider("How loud", 0.1, 1.0, 0.05, c -> c.toneVolume, (c, v) -> c.toneVolume = (float) v, PCT).when(c -> c.tones).keywords("volume sound loud quiet"),
						sw("With windows and switches, too", c -> c.toneTouch, (c, v) -> c.toneTouch = v).when(c -> c.tones).keywords("click tick sound menu interface switch window"),
						seg("Sounds of the islands", new String[] {"Off", "Quiet", "Normal"}, c -> Math.clamp(c.ambience, 0, 2), (c, v) -> c.ambience = v)
								.note("Wind, cave, leaves or embers; no music").keywords("ambience ambient sound wind cave forest loop"))
				.group("Darker glass", "",
						sw("Darken glass surfaces", c -> c.visualDarkMode, (c, v) -> c.visualDarkMode = v).when(glass).note("Every card, overlay and menu").keywords("darker surface dark glass black"),
						sw("Animate it", c -> c.visualDarkAnimation, (c, v) -> c.visualDarkAnimation = v).when(glass))
				.group("Menus", "The title and the pause menu in SkyGlass's glass. Every button of Minecraft and of other mods is still there. Your own picture: config/skyglass/background.png, .jpg or .gif",
						feature("SkyGlass's title and pause menu", c -> c.ownMenus, (c, v) -> c.ownMenus = v).essential().note("Off: Minecraft's own").keywords("main menu title pause escape client home start"),
						feature("SkyGlass's picture behind the menus", c -> c.uiBackdrop, (c, v) -> c.uiBackdrop = v).keywords("background backdrop crystals diamonds panorama wallpaper"),
						seg("Picture", new String[] {"Crystals", "Your own"}, c -> c.ownBackdrop ? 1 : 0, (c, i) -> c.ownBackdrop = i == 1).when(c -> c.uiBackdrop).keywords("background gif png wallpaper"),
						sw("Rainbow neon frame around it", c -> c.uiBackdropFrame, (c, v) -> c.uiBackdropFrame = v).when(c -> c.uiBackdrop))
				.group("Minecraft's own menus", "",
						sw("Glass buttons, sliders, fields, tabs", c -> c.uiGlass, (c, v) -> c.uiGlass = v).when(glass),
						sw("Glass menu background", c -> c.uiGlassBackground, (c, v) -> c.uiGlassBackground = v).when(glass),
						sw("Glass lists", c -> c.uiGlassLists, (c, v) -> c.uiGlassLists = v).when(glass),
						sw("Glass toasts", c -> c.uiGlassToasts, (c, v) -> c.uiGlassToasts = v).when(glass),
						sw("RRV and SkyRecipes in glass", c -> c.recipeGlass, (c, v) -> c.recipeGlass = v).when(glass)
								.note("The recipe window, the item list and its search, if you have these mods").keywords("reliable recipe viewer rrv skyrecipes recipes item list dark theme"),
						sw("No blur behind menus in the game", c -> c.noMenuBlurInGame, (c, v) -> c.noMenuBlurInGame = v))
				.group("Extras", "The lava colour needs a restart.",
						feature("Soft glow behind cards and items", c -> c.softGlow, (c, v) -> c.softGlow = v).note("With Full effects").when(glass),
						feature("Moments in menus", c -> c.menuMoments, (c, v) -> c.menuMoments = v).loud().note("Cards come in and lift; sparkles with Full").when(glass),
						feature("Lava in the accent colour, with waves", c -> c.lavaAccent, (c, v) -> c.lavaAccent = v));

		// ---------------------------------------------------------------- Notifications
		Page notifications = page("Notifications", "Titles that tell you to act. The moments are archived.", Symbols.BELL, Ui.RED)
				.group("Moments (archived)", "Moments are the shows of luck: rare drops, catches, shards, gifts, level-ups, records. Off, none of them shows - warnings and what you have to act on stay. On, each one's own switch decides (here and on its skill's page).",
						sw("Moments", c -> c.moments, (c, v) -> c.moments = v).keywords("moments luck show pop stamp archive rare drop celebrate"),
						feature("Title when a pet levels up", c -> c.petLevelTitle, (c, v) -> c.petLevelTitle = v).loud().when(c -> c.moments),
						feature("Big show when a pet reaches its top level", c -> c.petMaxShow, (c, v) -> c.petMaxShow = v).loud().essential().when(c -> c.moments),
						feature("Big show on a SkyBlock level up", c -> c.skyblockLevelShow, (c, v) -> c.skyblockLevelShow = v).loud().essential().when(c -> c.moments),
						sw("Sounds of the moments", c -> c.luckSounds, (c, v) -> c.luckSounds = v).when(c -> c.moments))
				.group("Rare drops", "",
						feature("Rare drops fly into your inventory", c -> c.dropFly, (c, v) -> c.dropFly = v).loud().essential()
								.note("+1 Plasma - the drop's chat line is left out").keywords("rare drop fly animation chat hide rng ghost plasma sorrow"),
						feature("Title for a very rare drop", c -> c.rareDropTitles, (c, v) -> c.rareDropTitles = v).loud().essential()
								.note("VERY RARE and rarer, when the drops do not fly").keywords("rare drop title rng").when(c -> !c.dropFly))
				.group("Servers", "",
						feature("Title when the server closes", c -> c.serverCloseTitle, (c, v) -> c.serverCloseTitle = v).essential()
								.note("Hypixel's own chat lines about the restart are left out").keywords("reboot restart server closing warp out"),
						feature("Note when you were on a server lately", c -> c.lastServers, (c, v) -> c.lastServers = v),
						feature("Title when you may rejoin after a kick", c -> c.kickTimer, (c, v) -> c.kickTimer = v).loud().essential())
				.group("Reminders", "/sg remind 20m Compost sets your own reminder.",
						feature("Booster Cookie running out", c -> c.cookieReminder, (c, v) -> c.cookieReminder = v).loud().note("Once under a day, once when it is gone"),
						feature("God Potion running out", c -> c.effectAlert, (c, v) -> c.effectAlert = v).loud().note("One title; the time comes from the tab list")
								.keywords("god potion effects expire timer alchemy"),
						stepper("God Potion: minutes before", 1, 30, 1, c -> c.effectAlertMinutes, (c, v) -> c.effectAlertMinutes = (int) v, unit(" min")).when(c -> c.effectAlert),
						feature("NoSuffocate", c -> c.noSuffocate, (c, v) -> c.noSuffocate = v)
								.essential()
								.note("Hide the block texture when your camera is inside a block")
								.keywords("no suffocate suffocation in block texture overlay first person"),
						feature("Other effects running out", c -> c.otherEffectAlert, (c, v) -> c.otherEffectAlert = v).loud()
								.essential()
								.note("A minute before: Gummy Polar Bear, Glowy Tonic, Pest Repellent, Great Spook")
								.keywords("effect potion timer expire gummy tonic repellent harbinger wisp"),
						feature("No Gummy Polar Bear in the Smoldering Tomb", c -> c.gummyAlert, (c, v) -> c.gummyAlert = v).loud()
								.essential()
								.note("And in the Wasteland; one title when you walk in")
								.keywords("gummy polar bear smoldering polarization blaze slayer crimson"),
						feature("Bazaar order filled, auction sold", c -> c.tradeTitles, (c, v) -> c.tradeTitles = v).loud().essential());
		// 6.12.2026: "Broodmother has spawned" moved to the Spider's Den's own page (CatalogWorld)
		appearance.last("Animation", "Sounds", "Minecraft's own menus", "Extras");
		visuals.last("Hub map", "Camera motion blur");
		notifications.last("Moments (archived)");
		return new Pages(general, visuals, appearance, notifications, renderOptimizer);
	}
}
