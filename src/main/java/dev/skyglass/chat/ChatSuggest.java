package dev.skyglass.chat;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.component.ItemLore;

/**
 * Suggestions with Tab for Hypixel commands. /warp knows every island (and learns the exact list from the Fast Travel menu), /visit the
 * public islands like Portalhub and the islands you visited before, /call the Abiphone contacts (learnt from the Abiphone), /f add the
 * players in your lobby, /p and /party your friends first and then the lobby; /msg, /trade, /ah and others the friends and the lobby too.
 * Friends are learnt from the chat ("Friend > X joined.", /f list, "You are now friends with X").
 *
 * <p>The commands are only described here, not handled: a node without an action is not a client command, so what you type still goes to
 * the server exactly as written. Only the suggestion list is added.
 */
public final class ChatSuggest {
	private ChatSuggest() {
	}

	private static final List<String> WARPS = List.of("hub", "home", "island", "garden", "barn", "desert", "trapper", "park", "howl", "jungle", "spider", "top", "arachne",
			"nest", "gold", "deep", "mines", "forge", "base", "camp", "tunnels", "crystals", "ch", "nucleus", "end", "drag", "void", "sepulture", "crimson", "nether", "isle",
			"dragontail", "scarleton", "smold", "tomb", "dungeon_hub", "dungeons", "dhub", "castle", "crypt", "da", "museum", "wizard", "village", "elizabeth",
			"taylor", "stonks", "carnival", "jerry", "winter", "workshop", "rift", "backwater", "bayou", "galatea", "murkwater", "moonglade", "dojo", "lotus", "atoll",
			// 19.12.2026: the rest of the warp names SkyHanni knows (SkyHanni-REPO constants/Warps.json, warpCommands)
			"basecamp", "canyon", "ci", "cn", "crypts", "deeper", "dh", "dmines", "dragon", "dragons", "dwarves", "farming", "foraging", "glacite", "glowing", "golem",
			"golemforge", "gt", "hollows", "howling_cave", "kuudra", "loch", "moby", "mound", "murk", "nuc", "safari", "skull", "smoldering", "smoldering_tomb", "spiders",
			"spring", "springs", "the_rift", "torrhus", "torrhus_canyon", "tower", "trap", "trees", "tunnel", "wiz", "wizard_tower");
	/** Public islands to visit: the portal hubs SkyHanni calls "VIP visits" (SkyHanni-REPO constants/VipVisits.json). */
	private static final List<String> ISLANDS = List.of("portalhub", "prtlhub", "cake_hub", "Hubportal", "MelonKingDe", "Minikloon");
	private static final List<String> CONTACTS = List.of("slayer", "trevor", "mismyla", "kat", "elizabeth", "sirih");
	private static final List<String> INSTANCES = List.of("catacombs_entrance", "catacombs_floor_one", "catacombs_floor_two", "catacombs_floor_three", "catacombs_floor_four",
			"catacombs_floor_five", "catacombs_floor_six", "catacombs_floor_seven", "master_catacombs_floor_one", "master_catacombs_floor_two", "master_catacombs_floor_three",
			"master_catacombs_floor_four", "master_catacombs_floor_five", "master_catacombs_floor_six", "master_catacombs_floor_seven"); // no Kuudra (1.57.0)
	private static final List<String> PARTY = List.of("invite", "accept", "leave", "list", "kick", "kickoffline", "promote", "demote", "transfer", "warp", "disband", "finder",
			"chat", "mute", "private", "settings", "poll");
	private static final List<String> FRIEND = List.of("add", "remove", "list", "accept", "deny", "requests", "best", "nickname", "toggle", "removeall", "notifications", "help");
	private static final List<String> GUILD = List.of("accept", "chat", "create", "demote", "disband", "discord", "help", "history", "info", "invite", "kick", "leave", "log",
			"member", "members", "menu", "motd", "mute", "mypermissions", "notifications", "officerchat", "online", "onlinemode", "party", "permissions", "promote", "quest",
			"rename", "setrank", "settings", "slow", "tag", "tagcolor", "toggle", "top", "transfer", "unmute");
	/** What /show (/showitem, /showoff) can show in the chat. */
	private static final List<String> SHOW = List.of("item", "helmet", "chestplate", "leggings", "boots", "necklace", "cloak", "belt", "bracelet", "gloves", "pet");

	private static final Pattern FRIEND_JOIN = Pattern.compile("^Friend > (\\w{3,16}) (?:joined|left)\\.$");
	private static final Pattern FRIEND_NOW = Pattern.compile("^You are now friends with (?:\\[[^\\]]+] )?(\\w{3,16})");
	private static final Pattern FRIEND_LIST = Pattern.compile("^(?:\\[[^\\]]+] )?(\\w{3,16}) (?:is in|is currently|is online|is idle|is offline)");
	private static final Pattern FRIEND_GONE = Pattern.compile("^You removed (?:\\[[^\\]]+] )?(\\w{3,16}) from your friends list!");
	private static final Pattern NAME = Pattern.compile("^[A-Za-z0-9_]{3,16}$");
	private static final Pattern GUILD_NAME = Pattern.compile("^Guild Name: ");
	private static final Pattern GUILD_END = Pattern.compile("^(?:Offline Members: |Total Members: |Online Members: |-{10,})");
	private static final Pattern GUILD_JOIN = Pattern.compile("^(?:\\[[^\\]]+] )?(\\w{3,16}) joined the guild!$");
	private static final Pattern GUILD_GONE = Pattern.compile("^(?:\\[[^\\]]+] )?(\\w{3,16}) (?:left the guild!|was kicked from the guild by .*)$");
	private static final Pattern GUILD_OVER = Pattern.compile("^(?:You left the guild|You were kicked from the guild by .*|The guild has been disbanded.*)");
	/** Inside the member list of /g list or /g online. */
	private static boolean guildList;

	/** The names Tab offers first right now (friends): the suggestion list is sorted so that these come before the rest. */
	public static final Set<String> FIRST = new java.util.HashSet<>();

	public static void init() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
			add(dispatcher, "warp", w -> words(w, 0) ? merge(GlassConfig.get().learntWarps, WARPS) : List.of());
			add(dispatcher, "visit", w -> words(w, 0) ? merge(ISLANDS, past("visit"), friends(), lobby(), party(), guild()) : List.of());
			add(dispatcher, "call", w -> words(w, 0) ? merge(GlassConfig.get().learntContacts, CONTACTS, contacts()) : List.of());
			Function<String[], List<String>> friendCmd = w -> {
				if (w.length == 0) return merge(FRIEND, friends());
				String sub = w[0].toLowerCase(Locale.ROOT);
				if (w.length == 1 && sub.equals("add")) return notFriends(merge(lobby(), party(), guild()));
				if (w.length == 1 && (sub.equals("remove") || sub.equals("best") || sub.equals("nickname"))) return friends();
				if (w.length == 1 && (sub.equals("accept") || sub.equals("deny"))) return notFriends(merge(lobby(), party(), guild()));
				if (w.length == 1 && sub.equals("list")) return List.of("best");
				return List.of();
			};
			add(dispatcher, "f", friendCmd);
			add(dispatcher, "friend", friendCmd);
			Function<String[], List<String>> partyCmd = w -> {
				if (w.length == 0) return merge(PARTY, notIn(friendsFirst(), party()));
				String sub = w[0].toLowerCase(Locale.ROOT);
				if (w.length != 1) return List.of();
				if (sub.equals("invite") || sub.equals("accept")) return notIn(merge(friendsFirst(), guild()), party());
				// kick, promote, demote, transfer: the party you are in (learnt from the chat), else friends and the lobby
				if (sub.equals("kick") || sub.equals("promote") || sub.equals("demote") || sub.equals("transfer")) return party().isEmpty() ? friendsFirst() : party();
				return List.of();
			};
			add(dispatcher, "p", partyCmd);
			add(dispatcher, "party", partyCmd);
			for (String c : new String[] {"msg", "w", "tell", "message", "ah", "boop", "boo", "invite", "coopadd"})
				add(dispatcher, c, w -> words(w, 0) ? merge(friendsFirst(), party(), guild()) : List.of());
			// /pv: you, too (SkyHanni); /trade: only who is on this island right now
			add(dispatcher, "pv", w -> words(w, 0) ? merge(friendsFirst(), party(), guild(), self()) : List.of());
			add(dispatcher, "trade", w -> words(w, 0) ? nearby() : List.of());
			Function<String[], List<String>> guildCmd = w -> {
				if (w.length == 0) return GUILD;
				String sub = w[0].toLowerCase(Locale.ROOT);
				if (w.length != 1) return List.of();
				if (sub.equals("invite")) return notIn(merge(friendsFirst(), lobby(), party()), guild());
				if (sub.equals("kick") || sub.equals("transfer") || sub.equals("setrank") || sub.equals("promote") || sub.equals("demote") || sub.equals("member")) return guild();
				if (sub.equals("mute") || sub.equals("unmute")) return merge(List.of("everyone"), guild());
				return List.of();
			};
			add(dispatcher, "g", guildCmd);
			add(dispatcher, "guild", guildCmd);
			for (String c : new String[] {"show", "showitem", "showoff"}) add(dispatcher, c, w -> words(w, 0) ? SHOW : List.of());
			// /viewrecipe <item id>: every SkyBlock item id SkyGlass knows prices for, by the whole id typed
			addIds(dispatcher, "viewrecipe");
			add(dispatcher, "joininstance", w -> words(w, 0) ? INSTANCES : List.of());
			add(dispatcher, "joindungeon", w -> words(w, 0) ? List.of("catacombs", "master_catacombs") : List.of());
			add(dispatcher, "viewstash", w -> words(w, 0) ? List.of("material", "item") : List.of());
			add(dispatcher, "pickupstash", w -> words(w, 0) ? List.of("material", "item") : List.of());
			add(dispatcher, "chat", w -> words(w, 0) ? List.of("all", "party", "guild", "officer", "coop", "skyblock-coop") : List.of());
			add(dispatcher, "skills", w -> words(w, 0) ? List.of("combat", "mining", "farming", "foraging", "fishing", "enchanting", "alchemy", "taming", "carpentry",
					"runecrafting", "social", "hunting") : List.of());
			// 5.2 (phase 11): every item the Bazaar sells after /bz, every one the Auction House has after /ahs - by the whole text typed
			addItems(dispatcher, "bz", true);
			addItems(dispatcher, "bazaar", true);
			addItems(dispatcher, "ahs", false);
			addItems(dispatcher, "ahsearch", false);
			// /gfs <item> <amount>: the items your sacks hold (as SkyGlass saw them), the most first; then the usual amounts (1.56.4)
			Function<String[], List<String>> gfs = w -> {
				if (w.length == 0) return sackItems();
				if (w.length == 1) return List.of("1", "16", "32", "64", "160", "320", "640");
				return List.of();
			};
			add(dispatcher, "gfs", gfs);
			add(dispatcher, "getfromsacks", gfs);
		});
		// friends from the chat
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			for (String line : dev.skyglass.util.Rx.noCodes(message.getString()).split("\n")) {
				String t = line.strip();
				Matcher m;
				if (guildLine(t)) continue;
				if ((m = FRIEND_JOIN.matcher(t)).matches() || (m = FRIEND_NOW.matcher(t)).find() || (m = FRIEND_LIST.matcher(t)).find()) learnFriend(m.group(1));
				else if ((m = FRIEND_GONE.matcher(t)).find()) {
					GlassConfig.get().friends.remove(m.group(1));
					GlassConfig.save();
				}
			}
		});
		// the exact warps from the Fast Travel menu, the contacts from the Abiphone
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?> cs)) return;
			String title = screen.getTitle().getString();
			boolean warps = title.contains("Fast Travel"), phone = title.contains("Abiphone");
			if (!warps && !phone) return;
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> {
				if (mc.player == null || mc.player.tickCount % 20 != 0) return;
				boolean changed = false;
				for (Slot slot : cs.getMenu().slots) {
					if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
					if (phone) {
						String n = dev.skyglass.util.Rx.noCodes(slot.getItem().getHoverName().getString()).strip();
						String first = n.split(" ")[0].toLowerCase(Locale.ROOT);
						if (NAME.matcher(first).matches() && !first.equals("close") && !first.equals("go") && !GlassConfig.get().learntContacts.contains(first)) {
							GlassConfig.get().learntContacts.add(first);
							changed = true;
						}
						continue;
					}
					ItemLore lore = slot.getItem().get(DataComponents.LORE);
					if (lore == null) continue;
					for (Component l : lore.lines()) {
						String t = dev.skyglass.util.Rx.noCodes(l.getString()).strip();
						Matcher m = Pattern.compile("/warp (\\S+)").matcher(t);
						if (m.find() && !GlassConfig.get().learntWarps.contains(m.group(1).toLowerCase(Locale.ROOT))) {
							GlassConfig.get().learntWarps.add(m.group(1).toLowerCase(Locale.ROOT));
							changed = true;
						}
					}
				}
				if (changed) GlassConfig.save();
			});
		});
	}

	/**
	 * The guild from the chat: the member list of /g list and /g online ("[MVP+] Name ●  Name ●" after "Guild Name: ..."), members joining,
	 * leaving and kicked. True when the line was one of these.
	 */
	static boolean guildLine(String t) {
		GlassConfig cfg = GlassConfig.get();
		Matcher m;
		if (GUILD_NAME.matcher(t).find()) {
			guildList = true;
			return true;
		}
		if (guildList) {
			if (GUILD_END.matcher(t).find()) {
				guildList = false;
				GlassConfig.save();
				return true;
			}
			if (t.contains("\u25CF")) {
				cfg.guildMembers.addAll(notIn(guildNames(t), self()));
				return true;
			}
			return false;
		}
		if ((m = GUILD_JOIN.matcher(t)).matches()) {
			if (cfg.guildMembers.add(m.group(1))) GlassConfig.save();
			return true;
		}
		if ((m = GUILD_GONE.matcher(t)).matches()) {
			if (cfg.guildMembers.remove(m.group(1))) GlassConfig.save();
			return true;
		}
		if (GUILD_OVER.matcher(t).find()) {
			cfg.guildMembers.clear();
			GlassConfig.save();
			return true;
		}
		return false;
	}

	/** The names in one line of the guild's member list: "[MVP+] Name ●  [VIP] Other ●" -> Name, Other. */
	static List<String> guildNames(String line) {
		List<String> out = new ArrayList<>();
		for (String part : line.split("\u25CF")) {
			String n = part.replaceAll("\\[[^\\]]+]", "").strip();
			if (NAME.matcher(n).matches()) out.add(n);
		}
		return out;
	}

	private static List<String> guild() {
		return new ArrayList<>(GlassConfig.get().guildMembers);
	}

	/** The party you are in (from the chat), without you. */
	private static List<String> party() {
		List<String> out = new ArrayList<>(dev.skyglass.social.People.party());
		out.removeAll(self());
		out.sort(String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	private static List<String> self() {
		Minecraft mc = Minecraft.getInstance();
		return mc == null || mc.player == null ? List.of() : List.of(mc.player.getGameProfile().name());
	}

	/** Real players whose figures are loaded around you on this island (what /trade can reach), nearest first. */
	private static List<String> nearby() {
		Minecraft mc = Minecraft.getInstance();
		List<String> out = new ArrayList<>();
		if (mc.level == null || mc.player == null) return out;
		List<net.minecraft.world.entity.player.Player> ps = new ArrayList<>(mc.level.players());
		ps.sort(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(mc.player)));
		for (net.minecraft.world.entity.player.Player p : ps) {
			String n = p.getGameProfile().name();
			if (p == mc.player || n == null || !NAME.matcher(n).matches() || p.getUUID().version() != 4 || out.contains(n)) continue;
			out.add(n);
		}
		return out;
	}

	private static List<String> notIn(List<String> names, List<String> without) {
		List<String> out = new ArrayList<>(names);
		out.removeIf(n -> without.stream().anyMatch(n::equalsIgnoreCase));
		return out;
	}

	private static void learnFriend(String name) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && name.equalsIgnoreCase(mc.player.getGameProfile().name())) return;
		if (GlassConfig.get().friends.add(name)) GlassConfig.save();
	}

	/** The Abiphone contacts as /call takes them: one word, the name without its title ("Queen Mismyla" -> mismyla, "Maddox the Slayer" -> maddox). */
	/** The ids of the items your sacks hold, the most first (what /gfs takes). */
	private static List<String> sackItems() {
		List<java.util.Map.Entry<String, Long>> l = new ArrayList<>(dev.skyglass.data.Sacks.stored().entrySet());
		l.removeIf(e -> e.getValue() <= 0);
		l.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
		List<String> out = new ArrayList<>();
		for (java.util.Map.Entry<String, Long> e : l) {
			String id = dev.skyglass.data.Sacks.idFor(e.getKey());
			if (id != null && !id.isEmpty() && !out.contains(id)) out.add(id);
		}
		return out;
	}

	private static List<String> contacts() {
		List<String> out = new ArrayList<>();
		for (String n : dev.skyglass.data.Icons.contacts()) {
			String t = n.replaceAll("(?i)^(Queen|King|Plumber|Lumber) ", "").replaceAll("(?i) the .*$", "");
			String word = t.split(" ")[0].toLowerCase(Locale.ROOT).replace("'", "");
			if (!word.isEmpty() && !out.contains(word)) out.add(word);
		}
		return out;
	}

	private static boolean words(String[] w, int n) {
		return w.length == n;
	}

	@SafeVarargs
	private static List<String> merge(List<String>... lists) {
		Set<String> out = new LinkedHashSet<>();
		for (List<String> l : lists) out.addAll(l);
		return new ArrayList<>(out);
	}

	private static List<String> friends() {
		return new ArrayList<>(GlassConfig.get().friends);
	}

	/** Real players in this lobby (the tab list, without SkyBlock's fake entries and without you). */
	private static List<String> lobby() {
		Minecraft mc = Minecraft.getInstance();
		List<String> out = new ArrayList<>();
		if (mc.getConnection() == null) return out;
		String me = mc.player == null ? "" : mc.player.getGameProfile().name();
		for (PlayerInfo i : mc.getConnection().getListedOnlinePlayers()) {
			String n = i.getProfile().name();
			if (n == null || !NAME.matcher(n).matches() || n.equals(me) || i.getProfile().id().version() != 4) continue;
			out.add(n);
		}
		out.sort(String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	private static List<String> notFriends(List<String> names) {
		List<String> out = new ArrayList<>();
		for (String n : names) if (!GlassConfig.get().friends.contains(n)) out.add(n);
		return out;
	}

	/** Friends, then the rest of the lobby; the friends are marked to be listed first. */
	private static List<String> friendsFirst() {
		FIRST.clear();
		FIRST.addAll(GlassConfig.get().friends);
		return merge(friends(), lobby());
	}

	/** What you typed after this command before ("/visit portalhub"), newest first. */
	private static List<String> past(String command) {
		Minecraft mc = Minecraft.getInstance();
		List<String> out = new ArrayList<>();
		String pre = "/" + command + " ";
		for (String s : mc.gui.hud.getChat().getRecentChat()) {
			if (!s.toLowerCase(Locale.ROOT).startsWith(pre)) continue;
			String arg = s.substring(pre.length()).strip();
			if (!arg.isEmpty() && !arg.contains(" ") && !out.contains(arg)) out.add(0, arg);
		}
		return out;
	}

	/** 5.2: an item name for /bz or /ahs - names have spaces, so the whole text typed counts, not its last word. */
	private static void addItems(com.mojang.brigadier.CommandDispatcher<FabricClientCommandSource> dispatcher, String command, boolean bazaar) {
		SuggestionProvider<FabricClientCommandSource> provider = (context, builder) -> {
			if (!GlassConfig.get().chatSuggest) return builder.buildFuture();
			String typed = builder.getRemaining().toLowerCase(Locale.ROOT).strip();
			List<String> first = new ArrayList<>(), later = new ArrayList<>();
			for (java.util.Map.Entry<String, String> e : dev.skyglass.data.Prices.names().entrySet()) {
				boolean bz = dev.skyglass.data.Prices.bazaar(e.getKey()) != null;
				if (bazaar != bz || !bazaar && dev.skyglass.data.Prices.bin(e.getKey()) == null) continue;
				String name = dev.skyglass.util.Rx.noCodes(e.getValue()).strip();
				String low = name.toLowerCase(Locale.ROOT);
				if (low.startsWith(typed)) first.add(name);
				else if (!typed.isEmpty() && low.contains(typed)) later.add(name);
				if (first.size() >= 40) break;
			}
			first.sort(String.CASE_INSENSITIVE_ORDER);
			int n = 0;
			for (String s : first) if (n++ < 40) builder.suggest(s);
			for (String s : later) if (n++ < 40) builder.suggest(s);
			return builder.buildFuture();
		};
		// no action on purpose: the command itself stays the server's
		dispatcher.register(ClientCommands.literal(command).then(ClientCommands.argument("item", StringArgumentType.greedyString()).suggests(provider)));
	}

	/** An item id (/viewrecipe): the ids that start with what was typed first, then those that contain it; at most 40. */
	private static void addIds(com.mojang.brigadier.CommandDispatcher<FabricClientCommandSource> dispatcher, String command) {
		SuggestionProvider<FabricClientCommandSource> provider = (context, builder) -> {
			if (!GlassConfig.get().chatSuggest) return builder.buildFuture();
			String typed = builder.getRemaining().toUpperCase(Locale.ROOT).strip().replace(' ', '_');
			List<String> first = new ArrayList<>(), later = new ArrayList<>();
			for (String id : dev.skyglass.data.Prices.names().keySet()) {
				if (id.isEmpty() || id.contains(";") && !id.startsWith(typed)) continue;
				if (id.startsWith(typed)) first.add(id);
				else if (!typed.isEmpty() && id.contains(typed) && later.size() < 40) later.add(id);
			}
			first.sort(null);
			int n = 0;
			for (String s : first) if (n++ < 40) builder.suggest(s);
			for (String s : later) if (n++ < 40) builder.suggest(s);
			return builder.buildFuture();
		};
		dispatcher.register(ClientCommands.literal(command).then(ClientCommands.argument("item", StringArgumentType.greedyString()).suggests(provider)));
	}

	private static void add(com.mojang.brigadier.CommandDispatcher<FabricClientCommandSource> dispatcher, String command, Function<String[], List<String>> options) {
		SuggestionProvider<FabricClientCommandSource> provider = (context, builder) -> {
			if (!GlassConfig.get().chatSuggest) return builder.buildFuture();
			String rem = builder.getRemaining();
			int sp = rem.lastIndexOf(' ');
			String done = rem.substring(0, sp + 1).strip();
			String[] words = done.isEmpty() ? new String[0] : done.split("\\s+");
			String typed = rem.substring(sp + 1).toLowerCase(Locale.ROOT);
			SuggestionsBuilder b = builder.createOffset(builder.getStart() + sp + 1);
			FIRST.clear(); // filled again by the lists that put friends first
			List<String> list = options.apply(words);
			for (String o : list) if (o.toLowerCase(Locale.ROOT).startsWith(typed)) b.suggest(o);
			if (!typed.isEmpty()) for (String o : list) if (!o.toLowerCase(Locale.ROOT).startsWith(typed) && o.toLowerCase(Locale.ROOT).contains(typed)) b.suggest(o);
			return b.buildFuture();
		};
		// no action on purpose: the command itself stays the server's
		dispatcher.register(ClientCommands.literal(command).then(ClientCommands.argument("option", StringArgumentType.greedyString()).suggests(provider)));
	}
}
