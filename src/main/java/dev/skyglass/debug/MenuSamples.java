package dev.skyglass.debug;

import dev.skyglass.Addons;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A copy of the menus whose texts SkyGlass has to read (4.19): the markets and the Crimson Isle's boards, kept as text files in
 * config/skyglass/menus the first time each is opened in a game. So what the market views and the reputation helper look for can be
 * checked against what the server really sends, without anyone pressing a key.
 * <p>
 * Only in the author's own builds (with extra parts, {@link Addons}) - the public SkyGlass never writes them - and off with its switch.
 * The files stay on this computer; nothing is sent. At most {@link #MAX} of them: one per menu title, overwritten by the next one.
 */
public final class MenuSamples {
	private MenuSamples() {
	}

	static final int MAX = 200;
	private static final Pattern WANTED = Pattern.compile(
			"auction|bazaar|order|confirm|your bids|how many|how much|at what price|➜|instasell|town board|^(?:mage |barbarian )?(?:fishing|fetch|wanted|miniboss|rescue|dojo)$|challenges"
					+ "|skyblock menu|skill|collection|setting|your bags|loadout|equipment|profile|leveling|quest log|calendar|fast travel|bank|recipe|trades|museum|effects|heart of the|pets|bestiary|booster cookie|time pocket|shop|stats|sack|quiver|potion|accessory|fishing bag|trades|wardrobe"
					// 6.12.2026, the 5 phases of docs/PHASES-53.md: the menus each phase reads, kept the first time they are opened
					+ "|guide|ways to gain|widget|minion|pet sitter|\\bkat\\b|george|pet collector|hub selector|craft item|crafting"
					+ "|crop|composter|jacob|contest|greenhouse|plot|garden|chips|skymart|desk"
					+ "|rng meter|maddox|slayer|batphone"
					+ "|tune frequency|beacon|fusion|fossil|excavat|odger|trophy|hunting box|attribute"
					+ "|hoppity|chocolate|rabbit|carnival|experiment|ultrasequencer|chronomatron|superpairs|spook");
	private static final Set<String> DONE = new HashSet<>();

	/** Whether menus are kept at all in this build. */
	public static boolean on() {
		return GlassConfig.get().menuSamples && Addons.owner();
	}

	static boolean wanted(String title) {
		return title != null && WANTED.matcher(title.strip().toLowerCase(Locale.ROOT)).find();
	}

	/** The file of a menu: its title without numbers (pages, amounts), so one kind of menu is one file. */
	static String fileName(String title) {
		String s = title.strip().toLowerCase(Locale.ROOT).replaceAll("\\(?\\d[\\d,./]*\\)?", " ").replaceAll("[^a-z]+", "-").replaceAll("^-+|-+$", "");
		if (s.isEmpty()) s = "menu";
		return (s.length() > 60 ? s.substring(0, 60) : s) + ".txt";
	}

	/** Called once a menu has stood for a moment (its items are there). {@code text}: made only when it is really kept. */
	public static void offer(String title, java.util.function.Supplier<String> text) {
		if (!on() || !wanted(title)) return;
		String name = fileName(title);
		if (!DONE.add(name)) return;
		try {
			Path dir = GlassConfig.dir().resolve("menus");
			Files.createDirectories(dir);
			Path file = dir.resolve(name);
			if (!Files.exists(file)) {
				try (Stream<Path> all = Files.list(dir)) {
					if (all.count() >= MAX) return;
				}
			}
			dev.skyglass.util.Saver.write(file, text.get());
		} catch (IOException e) {
			SkyGlass.LOGGER.warn("Could not keep a copy of the menu {}: {}", title, e.toString());
		}
	}
}
