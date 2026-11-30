package dev.skyglass.ai;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Agent Pet's commands (AI 8, 30.11.2026): what "hey <name> öffne storage page 2" may do. A fixed list only - opening menus,
 * storage pages, backpacks, warps and SkyGlass's own windows - recognised by rules in German and English; one command per sentence,
 * only on the player's word, never clicks in a menu, never repeated. Pure Java, so the tests check every sentence.
 */
public final class PetCommands {
	private PetCommands() {
	}

	/** What to do: a server command (without "/") or a SkyGlass window ({@code local}), and the words for the pet's bubble. */
	public record Command(String command, String local, String label) {
		public static Command server(String cmd, String label) {
			return new Command(cmd, null, label);
		}

		public static Command window(String which, String label) {
			return new Command(null, which, label);
		}
	}

	// "öffne", "open", "zeig mir", "show me", "geh zu", "bring mich zu", "warp to" … at the start; "bitte", "please" anywhere
	private static final Pattern LEAD = Pattern.compile("^(?:(?:bitte|please|mal|kannst du|can you|could you)\\s+)*(?:öffne|oeffne|offne|mach|mache|open|zeig(?:e)?(?: mir)?|show(?: me)?|geh(?:e)?(?: zu| zum| zur| nach| in| ins)?|go(?: to)?|bring(?:e)? mich(?: zu| zum| zur| nach| in| ins)?|take me(?: to)?|teleportier(?:e)?(?: mich)?(?: zu| zum| zur| nach)?|teleport(?: me)?(?: to)?|tp(?: to| zu)?|warp(?:e)?(?: mich)?(?: to| zu| zum| zur| nach)?|reise(?: zu| zum| zur| nach)?|travel(?: to)?)\\s+");
	private static final Pattern TAIL = Pattern.compile("\\s+(?:auf|on|for me|für mich|bitte|please|pls)$");
	private static final Pattern FILLER = Pattern.compile("^(?:die|den|das|der|dem|meine?n?|my|the|a|an)\\s+");

	private static final Pattern EC = Pattern.compile("^(?:ender ?chest|enderchest|ec|storage|lager)(?: (?:seite|page|nr\\.?|nummer|number|#))? ?(\\d{1,2})$");
	private static final Pattern BP = Pattern.compile("^(?:backpack|rucksack|bp)(?: (?:seite|page|nr\\.?|nummer|number|#))? ?(\\d{1,2})$");

	/** Warps: what the player may say → Hypixel's warp name. Only places every player can reach the warp of. */
	private static final Map<String, String> WARPS = new LinkedHashMap<>();
	/** Menus: what the player may say → the command. */
	private static final Map<String, String> MENUS = new LinkedHashMap<>();
	/** SkyGlass's own windows. */
	private static final Map<String, String> WINDOWS = new LinkedHashMap<>();

	static {
		for (String s : new String[]{"hub", "village", "dorf"}) WARPS.put(s, "hub");
		for (String s : new String[]{"island", "home", "insel", "zuhause", "private island", "meine insel"}) WARPS.put(s, "home");
		WARPS.put("garden", "garden");
		WARPS.put("garten", "garden");
		for (String s : new String[]{"dungeon hub", "dungeons", "dungeon"}) WARPS.put(s, "dungeon_hub");
		for (String s : new String[]{"dwarven mines", "mines", "minen", "dwarven"}) WARPS.put(s, "mines");
		WARPS.put("forge", "forge");
		WARPS.put("schmiede", "forge");
		for (String s : new String[]{"deep caverns", "deep", "deep cavern"}) WARPS.put(s, "deep");
		for (String s : new String[]{"gold mine", "goldmine", "gold"}) WARPS.put(s, "gold");
		for (String s : new String[]{"barn", "farming islands", "the barn"}) WARPS.put(s, "barn");
		for (String s : new String[]{"mushroom desert", "desert", "wüste", "wueste"}) WARPS.put(s, "desert");
		for (String s : new String[]{"park", "the park"}) WARPS.put(s, "park");
		for (String s : new String[]{"spider's den", "spiders den", "spider", "spiders"}) WARPS.put(s, "spider");
		for (String s : new String[]{"the end", "end"}) WARPS.put(s, "end");

		for (String s : new String[]{"storage", "lager"}) MENUS.put(s, "storage");
		for (String s : new String[]{"pets", "pet menu", "haustiere"}) MENUS.put(s, "pets");
		for (String s : new String[]{"wardrobe", "kleiderschrank", "garderobe"}) MENUS.put(s, "wardrobe");
		for (String s : new String[]{"sacks", "sack", "säcke", "saecke"}) MENUS.put(s, "sacks");
		for (String s : new String[]{"skyblock menu", "skyblock menü", "sb menu", "menu", "menü"}) MENUS.put(s, "sbmenu");
		for (String s : new String[]{"hotm", "heart of the mountain"}) MENUS.put(s, "hotm");
		for (String s : new String[]{"collections", "collection", "sammlungen", "sammlung"}) MENUS.put(s, "collection");
		for (String s : new String[]{"skills", "skill menu", "fähigkeiten"}) MENUS.put(s, "skills");
		for (String s : new String[]{"crafting table", "crafting", "craft", "werkbank"}) MENUS.put(s, "craft");
		for (String s : new String[]{"trades", "handel"}) MENUS.put(s, "trades");
		for (String s : new String[]{"equipment", "ausrüstung", "ausruestung"}) MENUS.put(s, "equipment");
		for (String s : new String[]{"ender chest", "enderchest", "ec"}) MENUS.put(s, "ec");
		for (String s : new String[]{"bazaar", "bz", "basar"}) MENUS.put(s, "bz");
		for (String s : new String[]{"auction house", "auctions", "ah", "auktionshaus"}) MENUS.put(s, "ah");

		for (String s : new String[]{"skyglass", "settings", "einstellungen", "skyglass settings"}) WINDOWS.put(s, "settings");
		for (String s : new String[]{"planner", "planer", "todos", "dashboard"}) WINDOWS.put(s, "planner");
		for (String s : new String[]{"skyglass ai", "chat", "ai", "ki"}) WINDOWS.put(s, "ai");
		WINDOWS.put("skyforge", "skyforge");
		WINDOWS.put("skyattribute", "skyattribute");
	}

	/** The command a sentence asks for, or null when it is something else (then it is a question for SkyGlass AI). */
	public static Command parse(String sentence) {
		if (sentence == null) return null;
		String s = sentence.toLowerCase(Locale.ROOT).replaceAll("[!?.,;:]+", " ").replaceAll("\\s+", " ").strip();
		if (s.isEmpty() || s.length() > 60) return null;
		boolean verb = false;
		Matcher lead = LEAD.matcher(s);
		if (lead.find()) {
			s = s.substring(lead.end()).strip();
			verb = true;
		}
		s = TAIL.matcher(s).replaceAll("").strip();
		while (FILLER.matcher(s).find()) s = FILLER.matcher(s).replaceFirst("").strip();
		if (s.isEmpty()) return null;

		Matcher m = EC.matcher(s);
		if (m.matches()) {
			int n = Integer.parseInt(m.group(1));
			return n >= 1 && n <= 9 ? Command.server("ec " + n, "Ender Chest page " + n) : null;
		}
		m = BP.matcher(s);
		if (m.matches()) {
			int n = Integer.parseInt(m.group(1));
			return n >= 1 && n <= 18 ? Command.server("bp " + n, "Backpack " + n) : null;
		}
		if (WINDOWS.containsKey(s)) {
			String w = WINDOWS.get(s);
			return Command.window(w, switch (w) {
				case "settings" -> "SkyGlass settings";
				case "planner" -> "Your planner";
				case "ai" -> "SkyGlass AI";
				case "skyforge" -> "SkyForge";
				default -> "SkyAttribute";
			});
		}
		if (MENUS.containsKey(s)) return Command.server(MENUS.get(s), "/" + MENUS.get(s));
		// a warp needs a travel word ("warp", "bring mich", "go to" …) or the place on its own after "warp"
		String place = s.startsWith("warp ") ? s.substring(5).strip() : s;
		if (WARPS.containsKey(place) && (verb || s.startsWith("warp "))) return Command.server("warp " + WARPS.get(place), "Warp to " + place);
		return null;
	}
}
