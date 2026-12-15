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

/** The settings pages of Aetherion, the AI tools, roles, About, bestiary and waypoints (4.28: the catalog split by area; {@link Catalog} puts them together). */
final class CatalogMore {
	private CatalogMore() {
	}

	record Pages(Page aetherion, Page ai, Page skyAttribute, Page skyForge, Page roles, Page chroma, Page about, Page bestiary, Page waypoints) {
	}

	static Pages build(Page debug) {
		// ---------------------------------------------------------------- Aetherion (2.0): the texture pack by Freelocs, and his other projects
		Page aetherion = page("Aetherion", "The SkyBlock texture pack by Freelocs.", Symbols.GEM, Ui.TEAL)
				.group("Texture pack", "Aetherion gives Hypixel SkyBlock its own look: items, mining and foraging blocks, cursors, skies. It needs two mods: Catharsis (Aetherion is a Catharsis pack) and Entity Texture Features (ETF). It is off until you turn it on; the first time, SkyGlass downloads it from GitHub.",
						info("Catharsis", dev.skyglass.packs.Aetherion::catharsis),
						button("Get Catharsis", () -> dev.skyglass.util.Mc.openUri(dev.skyglass.packs.Aetherion.CATHARSIS_PAGE))
								.when(c -> !dev.skyglass.packs.Aetherion.hasCatharsis()).note("Opens its page on Modrinth").keywords("catharsis mod download modrinth aetherion"),
						info("Entity Texture Features (ETF)", dev.skyglass.packs.Aetherion::etf),
						button("Get Entity Texture Features", () -> dev.skyglass.util.Mc.openUri(dev.skyglass.packs.Aetherion.ETF_PAGE))
								.when(c -> !dev.skyglass.packs.Aetherion.hasEtf()).note("Opens its page on Modrinth").keywords("etf entity texture features mod download modrinth aetherion"),
						info("Aetherion", dev.skyglass.packs.Aetherion::status),
						sw("Use Aetherion", c -> dev.skyglass.packs.Aetherion.on() || dev.skyglass.packs.Aetherion.coming(), (c, v) -> dev.skyglass.packs.Aetherion.set(v))
								.note("Loads the game's resources anew").keywords("aetherion texture resource pack catharsis etf entity texture features freelocs download"),
						button("Update Aetherion", dev.skyglass.packs.Aetherion::update).when(c -> dev.skyglass.packs.Aetherion.outdated())
								.keywords("aetherion texture resource pack update new version download"),
						button("Open the resource pack folder", dev.skyglass.packs.Aetherion::openFolder).keywords("aetherion texture resource pack folder install"))
				.group("More by Freelocs", "SkyAttribute: shards, attributes and fusions for Hypixel SkyBlock - a lexicon, a fusion calculator, a planner and an assistant. github.com/Noxtryn/SkyAttribute",
						button("SkyAttribute on GitHub", () -> dev.skyglass.util.Mc.openUri(dev.skyglass.packs.Aetherion.SKYATTRIBUTE))
								.keywords("skyattribute other projects freelocs github shards attributes fusion"));

		// ---------------------------------------------------------------- AI Tools (30.11.2026): SkyGlass AI, SkyAttribute, SkyForge
		Page ai = page("SkyGlass AI", "Ask anything about SkyBlock. Claude answers, searches the web and names its sources.", Symbols.STAR, Ui.PURPLE)
				.group("", "Chats, projects and screenshots in one window: /sg ai. Your chats with SkyAttribute and SkyForge are there too (read only).",
						screen("SkyGlass AI", p -> new dev.skyglass.ai.AiScreen(p), () -> "Open").keywords("ai assistant claude chat ask question help bingo wiki skyglass ai"),
						info("Questions left today", () -> dev.skyglass.ai.AiCloud.left() < 0 ? "-" : String.valueOf(dev.skyglass.ai.AiCloud.left())),
						info("Online service", () -> dev.skyglass.ai.AiCloud.available() ? "Claude (Sonnet 5.5)" : "Not in this build"))
				.group("Agent Pet", "A little glass spirit bottom right. Write \"hey " + "<name> …\" in the chat: it opens a storage page, a backpack, a menu or a warp from its list (one command, on your word), or asks SkyGlass AI and says the start of the answer. The line is not sent to the server. It breathes with Effects Minimal and Full, blinks with Full.",
						sw("Tell me when an answer is ready", c -> c.aiReady, (c, v) -> c.aiReady = v)
								.note("A soft chime; the pet hops and shows the first sentence (read aloud when that is on). A short tap on the talk key or a click on it in the chat opens it")
								.keywords("ai ready notify notification chime sound answer done tell pet"),
						sw("Agent Pet", c -> c.aiPet, (c, v) -> c.aiPet = v).keywords("agent pet ai companion spirit hey name assistant bottom right"),
						screen("Name", p -> new dev.skyglass.ai.PetNameScreen(p), dev.skyglass.ai.AgentPet::name).when(c -> c.aiPet)
								.note("The word after \"hey\"").keywords("agent pet name hey call"),
						seg("Size", new String[]{"Small", "Normal", "Large"}, c -> c.aiPetSize, (c, i) -> c.aiPetSize = i).when(c -> c.aiPet)
								.keywords("agent pet size small large"),
						sw("Voice (push to talk)", c -> c.aiVoice, (c, v) -> {
							c.aiVoice = v;
							if (v) c.giveTalkKey();
						}).when(c -> c.aiPet)
								.note("Hold the key (B, or yours under Keys > Talk to the pet) and speak. The microphone is only on while you hold it (red dot, at most 15 s)")
								.keywords("agent pet voice speak talk microphone mic push to talk speech whisper"),
						sw("Read answers aloud", c -> c.aiSpeak, (c, v) -> c.aiSpeak = v).when(c -> c.aiPet)
								.note("What is in its bubble. The talk key stops it")
								.keywords("agent pet read aloud speak voice tts text to speech sound answer"),
						slider("Voice volume", 0, 1, 0.05, c -> c.aiPetVolume, (c, v) -> c.aiPetVolume = (float) v, PCT).when(c -> c.aiReady || c.aiPet && c.aiSpeak).note("Of the voice and the ready chime")
								.keywords("agent pet voice volume loud quiet read aloud sound"))
				.group("Privacy", "A question goes to the SkyGlass service and to Claude (Anthropic) with the chat so far and an attached screenshot. With Voice on, what you say while holding the key goes to the SkyGlass service (Cloudflare) and comes back as text. Read aloud sends the bubble's text to the service and Microsoft Azure. Nothing is stored there.",
						sw("Questions may go out", c -> c.aiConsent, (c, v) -> c.aiConsent = v).keywords("ai consent privacy online claude anthropic allow"),
						sw("SkyGlass AI may work the mod", c -> c.aiActions, (c, v) -> c.aiActions = v).when(c -> c.aiContext)
								.note("Change settings, move cards, show ways - each with Undo under the answer. Never privacy, accounts or lines to others")
								.keywords("ai actions control change settings hud operate"),
						sw("Send what SkyGlass knows", c -> c.aiContext, (c, v) -> c.aiContext = v).note("Island, Ironman, language, scoreboard and your tab widgets, armour and hotbar, todos, your name and profile (read with every question), SkyAttribute and SkyForge - also lets Claude ask them and your item counts")
								.keywords("ai context island ironman language privacy"));
		Page skyAttribute = toolPage("skyattribute", "SkyAttribute", "Shards, attributes and fusions: a lexicon, a fusion calculator, a planner and an assistant.", Symbols.GEM, Ui.PURPLE);
		Page skyForge = toolPage("skyforge", "SkyForge", "Every forge recipe, a goal planner without the Bazaar, forge slots and timers, and an assistant.", Symbols.PICKAXE, Ui.ORANGE);

		// ---------------------------------------------------------------- About
		// 3.4: roles and Chroma (docs/PARTY-ROLES-PLAN.md)
		Page roles = page("Roles", "Everyone who uses SkyGlass has a role. It grows with the days and the hours you play.", Symbols.PERSON, Ui.PINK)
				.group("You", "",
						screen("My role, progress and achievements", p -> new dev.skyglass.roles.RolesScreen(p, dev.skyglass.roles.RolesScreen.ROLE), () -> dev.skyglass.roles.RolesCloud.signedIn() ? dev.skyglass.roles.RolesCloud.myRole().title : "Not signed in")
								.keywords("role roles rank progress achievements new member regular veteran elite legend mythic friend owner"),
						screen("Users", p -> new dev.skyglass.roles.RolesScreen(p, dev.skyglass.roles.RolesScreen.USERS), () -> "Owner").when(c -> dev.skyglass.roles.RolesCloud.owner())
								.note("Everyone who uses SkyGlass - give a role"))
				.group("Shown", "",
						feature("Diamonds before the names of SkyGlass users", c -> c.roleBadges, (c, v) -> c.roleBadges = v).recommended()
								.note("In the tab list, above heads, in the chat and on the scoreboard - in the role's colour").keywords("badge diamond role icon tab chat nametag scoreboard"),
						feature("The looks others gave their names", c -> c.roleNames, (c, v) -> c.roleNames = v).recommended().when(c -> c.roleBadges)
								.note("Off: only the diamond, the names stay as the game colours them").keywords("chroma name colour gradient look style"))
				.group("SkyGlass chat", "Everyone who uses SkyGlass reads it, on any server. The service keeps the lines for a day.",
						feature("Chat between SkyGlass users", c -> c.ircChat, (c, v) -> c.ircChat = v).recommended().when(c -> c.rolesOnline)
								.note("/sgc <text> - with the diamond of your role and your name's look").keywords("irc chat skyglass users global sgc"),
						feature("A line when a SkyGlass user comes online", c -> c.ircOnline, (c, v) -> c.ircOnline = v).recommended().when(c -> c.rolesOnline)
								.note("With their role").keywords("irc online join notice user role"))
				.group("Online", "Signing in tells the SkyGlass service your Minecraft account (its id and name, confirmed by Mojang - your session never leaves the game) "
						+ "and counts the time you play with the mod. Off: nothing is sent and your entry is taken away.",
						feature("Show me to other SkyGlass users", c -> c.rolesOnline, (c, v) -> c.rolesOnline = v).recommended()
								.note("Your role, its diamond and your name's look").keywords("roles online sign in privacy service account"),
						feature("My Diana numbers and what I wear on my profile", c -> c.rolesProfile, (c, v) -> c.rolesProfile = v).recommended().when(c -> c.rolesOnline)
								.note("What others see with /sg diana profile <your name>").keywords("diana profile stats gear share"));
		Page chroma = page("Chroma", "The look of your name - for you and everyone with SkyGlass.", Symbols.GEM, Ui.PURPLE)
				.group("", "More opens with your role: your own colour from Member, a second from Regular, gradients from Veteran, motion from Elite, signs from Legend, "
						+ "a text of your own and bold from Mythic. Friend and Owner have everything.",
						screen("Edit my name", p -> new dev.skyglass.roles.RolesScreen(p, dev.skyglass.roles.RolesScreen.NAME), () -> dev.skyglass.roles.RolesCloud.myRole().title)
								.keywords("chroma name colour color gradient rainbow bold italic prefix suffix symbol look style"));
		Page about = page("About", "SkyGlass for Hypixel SkyBlock.", Symbols.INFO, Ui.GRAY)
				.group("", "SkyGlass is open source under the MIT license. Item data comes from the NotEnoughUpdates-REPO, the SkyHanni-REPO and SkyblockRepo (all MIT).",
						info("Version", dev.skyglass.SkyGlass::version),
						info("Edition", () -> dev.skyglass.Edition.NAME),
						info("Minecraft", () -> "26.2 · Fabric"),
						info("License", () -> "MIT"))
				.group("Testing", "Found a bug? Switch parts off until it is gone, and report which part it was.",
						button("Turn everything off", Catalog::allOff).keywords("disable all features esp off"),
						link("Debug", debug).keywords("debug test bug report parts categories"))
				.group("More by Freelocs", "Other projects by the maker of SkyGlass.",
						button("SkyAttribute on GitHub", () -> dev.skyglass.util.Mc.openUri(dev.skyglass.packs.Aetherion.SKYATTRIBUTE))
								.note("Shards, attributes and fusions for Hypixel SkyBlock").keywords("skyattribute other projects freelocs github shards attributes fusion"),
						info("Aetherion texture pack", () -> "See the page Aetherion"))
				// #full
				.group("Updates", "SkyGlass updates itself: a new version on GitHub is downloaded in the background and goes in when you close Minecraft. Until then a title asks you to restart, every 30 minutes.",
						sw("Update by itself", c -> c.updateCheck, (c, v) -> {
							c.updateCheck = v;
							if (v) dev.skyglass.data.UpdateCheck.ask();
						}).keywords("update auto updater new version release github check download install restart"),
						info("Now", dev.skyglass.data.UpdateCheck::status),
						button("Open the Release Page", () -> dev.skyglass.util.Mc.openUri(dev.skyglass.data.UpdateCheck.PAGE))
								.when(c -> dev.skyglass.data.UpdateCheck.available()).keywords("download update release"))
				// #end
				;

		Page bestiary = page("Bestiary", "Progress from Hypixel's tab widget and its menu.", Symbols.SKULL, Ui.MINT)
				.group("In the Bestiary menu", "A family's tier stands on its icon with \"Level numbers on items\".",
						feature("Kills to the next and the last tier in the tooltip", c -> c.bestiaryKills, (c, v) -> c.bestiaryKills = v).essential()
								.keywords("bestiary kills left next tier max tooltip menu"))
				.group("Mob display", "Enable Bestiary and all details in /widget on each island.",
						feature("Bestiary HUD", c -> c.bestiaryHud, (c, v) -> c.bestiaryHud = v),
						menu("Mob selection", new String[] {"Automatic", "Selected mobs"}, c -> c.bestiaryMode, (c, v) -> c.bestiaryMode = v),
						screen("Choose mobs", dev.skyglass.board.BestiaryPicker::new, () -> "Open"))
				.group("Level-up alerts", "Show a smaller gold and glass-white title for each mob level-up.",
						feature("Bestiary level-up title", c -> c.bestiaryLevelUpTitle, (c, v) -> c.bestiaryLevelUpTitle = v).essential());
		Page waypoints = page("Waypoints", "Saved routes and waypoint markers.", Symbols.ARROW, Ui.BLUE)
				.group("Route library", "",
						screen("Waypoint library", dev.skyglass.nav.RouteScreen::new, () -> "Open"),
						sw("Automatically skip missed waypoints", c -> c.routeAutoSkip, (c, v) -> c.routeAutoSkip = v),
						sw("Show the real way: walk, warp or wall", c -> c.routePath, (c, v) -> c.routePath = v),
						sw("Moving banners on route cards", c -> c.routeBanners, (c, v) -> c.routeBanners = v),
						sw("While recording a route: every warp adds a waypoint", c -> c.routeRecordWarps, (c, v) -> c.routeRecordWarps = v));
		return new Pages(aetherion, ai, skyAttribute, skyForge, roles, chroma, about, bestiary, waypoints);
	}
}
