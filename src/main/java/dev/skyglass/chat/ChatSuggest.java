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
			"taylor", "stonks", "carnival", "jerry", "winter", "workshop", "rift", "backwater", "bayou", "galatea", "murkwater", "moonglade", "dojo", "lotus", "atoll");
	private static final List<String> ISLANDS = List.of("portalhub");
	private static final List<String> CONTACTS = List.of("slayer", "trevor", "mismyla", "kat", "elizabeth", "sirih");
	private static final List<String> INSTANCES = List.of("catacombs_entrance", "catacombs_floor_one", "catacombs_floor_two", "catacombs_floor_three", "catacombs_floor_four",
			"catacombs_floor_five", "catacombs_floor_six", "catacombs_floor_seven", "master_catacombs_floor_one", "master_catacombs_floor_two", "master_catacombs_floor_three",
			"master_catacombs_floor_four", "master_catacombs_floor_five", "master_catacombs_floor_six", "master_catacombs_floor_seven"); // no Kuudra (1.57.0)
	private static final List<String> PARTY = List.of("invite", "accept", "leave", "list", "kick", "promote", "transfer", "warp", "disband", "finder", "chat", "mute", "settings", "poll");
	private static final List<String> FRIEND = List.of("add", "remove", "list", "accept", "deny", "requests", "best", "toggle", "removeall", "notifications");

	private static final Pattern FRIEND_JOIN = Pattern.compile("^Friend > (\\w{3,16}) (?:joined|left)\\.$");
	private static final Pattern FRIEND_NOW = Pattern.compile("^You are now friends with (?:\\[[^\\]]+] )?(\\w{3,16})");
	private static final Pattern FRIEND_LIST = Pattern.compile("^(?:\\[[^\\]]+] )?(\\w{3,16}) (?:is in|is currently|is online|is idle|is offline)");
	private static final Pattern FRIEND_GONE = Pattern.compile("^You removed (?:\\[[^\\]]+] )?(\\w{3,16}) from your friends list!");
	private static final Pattern NAME = Pattern.compile("^[A-Za-z0-9_]{3,16}$");

	/** The names Tab offers first right now (friends): the suggestion list is sorted so that these come before the rest. */
	public static final Set<String> FIRST = new java.util.HashSet<>();

	public static void init() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
			add(dispatcher, "warp", w -> words(w, 0) ? merge(GlassConfig.get().learntWarps, WARPS) : List.of());
			add(dispatcher, "visit", w -> words(w, 0) ? merge(ISLANDS, past("visit"), friends(), lobby()) : List.of());
			add(dispatcher, "call", w -> words(w, 0) ? merge(GlassConfig.get().learntContacts, CONTACTS, contacts()) : List.of());
			Function<String[], List<String>> friendCmd = w -> {
				if (w.length == 0) return merge(FRIEND, friends());
				String sub = w[0].toLowerCase(Locale.ROOT);
				if (w.length == 1 && sub.equals("add")) return notFriends(lobby());
				if (w.length == 1 && (sub.equals("remove") || sub.equals("best"))) return friends();
				if (w.length == 1 && (sub.equals("accept") || sub.equals("deny"))) return lobby();
				return List.of();
			};
			add(dispatcher, "f", friendCmd);
			add(dispatcher, "friend", friendCmd);
			Function<String[], List<String>> partyCmd = w -> {
				if (w.length == 0) return merge(friendsFirst(), PARTY);
				String sub = w[0].toLowerCase(Locale.ROOT);
				if (w.length == 1 && (sub.equals("invite") || sub.equals("kick") || sub.equals("promote") || sub.equals("transfer") || sub.equals("accept"))) return friendsFirst();
				return List.of();
			};
			add(dispatcher, "p", partyCmd);
			add(dispatcher, "party", partyCmd);
			for (String c : new String[] {"msg", "w", "tell", "trade", "ah", "pv", "boop", "invite", "coopadd"}) add(dispatcher, c, w -> words(w, 0) ? friendsFirst() : List.of());
			add(dispatcher, "joininstance", w -> words(w, 0) ? INSTANCES : List.of());
			add(dispatcher, "joindungeon", w -> words(w, 0) ? List.of("catacombs", "master_catacombs") : List.of());
			add(dispatcher, "viewstash", w -> words(w, 0) ? List.of("material", "item") : List.of());
			add(dispatcher, "pickupstash", w -> words(w, 0) ? List.of("material", "item") : List.of());
			add(dispatcher, "chat", w -> words(w, 0) ? List.of("all", "party", "guild", "officer", "coop", "skyblock-coop") : List.of());
			add(dispatcher, "skills", w -> words(w, 0) ? List.of("combat", "mining", "farming", "foraging", "fishing", "enchanting", "alchemy", "taming", "carpentry",
					"runecrafting", "social", "hunting") : List.of());
			// 5.2 (phase 11): every item the Bazaar sells after /bz, every one the Auction House has after /ahs - by the whole text typed
			addItems(dispatcher, "bz", true);
			addItems(dispatcher, "ahs", false);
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
