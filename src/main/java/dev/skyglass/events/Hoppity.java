package dev.skyglass.events;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.data.Rarity;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Hoppity's Hunt and the rabbits of the Chocolate Factory, from the chat. An egg that appears is a short line; one you find is ticked off
 * on the eggs card (the meals of the SkyBlock day: open, found); a new rabbit is a moment in its rarity's colour, a duplicate a small line
 * with its chocolate, a rabbit crushed because the barn is full a warning. Stray rabbits caught in the factory count too.
 *
 * <p>The message formats follow the SkyHanni-REPO regexes (MIT): "HOPPITY'S HUNT A Chocolate Lunch Egg has appeared!", "HOPPITY'S HUNT You
 * found a Chocolate Lunch Egg ...!", "HOPPITY'S HUNT You found Rabbit Name (RARE)!", "NEW RABBIT! ...", "DUPLICATE RABBIT! +X Chocolate",
 * "BARN FULL! Name got crushed! +X Chocolate".
 */
public final class Hoppity {
	private Hoppity() {
	}

	private static final Pattern SPAWNED = Pattern.compile("^HOPPITY'S HUNT A Chocolate (\\S+) Egg has appeared!$");
	private static final Pattern EGG_FOUND = Pattern.compile("^HOPPITY'S HUNT You found a Chocolate (\\S+) Egg\\b.*$");
	private static final Pattern HITMAN = Pattern.compile("^HOPPITY'S HUNT You found a .*Hitman Egg.*$");
	private static final Pattern RABBIT = Pattern.compile("^HOPPITY'S HUNT You found (.+?) \\((COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL)\\)!$");
	private static final Pattern NEW_RABBIT = Pattern.compile("^NEW RABBIT! (.*)$");
	private static final Pattern DUPLICATE = Pattern.compile("^DUPLICATE RABBIT! \\+([\\d,]+) Chocolate$");
	private static final Pattern CRUSHED = Pattern.compile("^BARN FULL! (.+) got crushed! \\+([\\d,]+) Chocolate$");
	private static final Pattern CHOCOLATE = Pattern.compile("\\+([\\d,]+) Chocolate");
	private static final String[] MEALS = {"Breakfast", "Brunch", "Lunch", "Déjeuner", "Dinner", "Supper"};

	/** Egg state by meal: 1 open (it appeared), 2 found. */
	private static final Map<String, Integer> EGGS = new LinkedHashMap<>();
	private static long eggsDay = -1, lastEggAt;
	private static String rabbitName = "";
	private static Rarity rabbitRarity;
	private static long rabbitAt;
	private static int newRabbits, duplicates;
	private static long dupChocolate;

	public static void onChat(String t) {
		GlassConfig cfg = GlassConfig.get();
		// 5.2 (phase 15): Hoppity calls you - the caller's line as the Abiphone writes it ("✆ Elizabeth ✆" in the owner's logs)
		if (cfg.hoppityCallTitle && t.strip().equals("✆ Hoppity ✆")) dev.skyglass.gui.Titles.show("HOPPITY", "is calling you", 0xFFE9A8);
		if (!cfg.hoppity || !t.contains("HOPPITY") && !t.contains("RABBIT") && !t.contains("BARN FULL") && !t.startsWith("You caught a stray")) return;
		long now = System.currentTimeMillis();
		newDay(now);
		Matcher m = SPAWNED.matcher(t);
		if (m.matches()) {
			String meal = meal(m.group(1));
			EGGS.merge(meal, 1, Math::max);
			lastEggAt = now;
			LuckShow.alert(meal.toUpperCase(Locale.ROOT) + " EGG", "Hoppity's Hunt", 0xFF7AD9);
			sound(SoundEvents.CHICKEN_EGG, 1.2f, 0.7f);
			return;
		}
		m = EGG_FOUND.matcher(t);
		if (m.matches()) {
			EGGS.put(meal(m.group(1)), 2);
			lastEggAt = now;
			return; // the rabbit line that follows is the moment
		}
		if (HITMAN.matcher(t).matches()) {
			LuckShow.pop("+ Hitman Egg", 0xFF7AD9, new ItemStack(Items.EGG));
			return;
		}
		m = RABBIT.matcher(t);
		if (m.matches()) {
			rabbitName = m.group(1).strip();
			rabbitRarity = rarity(m.group(2));
			rabbitAt = now;
			return;
		}
		m = NEW_RABBIT.matcher(t);
		if (m.matches()) {
			newRabbits++;
			boolean fresh = now - rabbitAt < 5000 && !rabbitName.isEmpty();
			int c = fresh && rabbitRarity != null ? rabbitRarity.rgb : 0xFF7AD9;
			boolean big = fresh && rabbitRarity != null && rabbitRarity.ordinal() >= Rarity.LEGENDARY.ordinal();
			String what = fresh ? rabbitName + "  ·  " + pretty(rabbitRarity) : "Hoppity's Hunt";
			LuckShow.line("NEW RABBIT", what + reward(m.group(1)), c, rabbitIcon(), 0, big, false);
			sound(SoundEvents.PLAYER_LEVELUP, 1.4f, 0.6f);
			return;
		}
		m = DUPLICATE.matcher(t);
		if (m.matches()) {
			duplicates++;
			long amount = num(m.group(1));
			dupChocolate += amount;
			String who = now - rabbitAt < 5000 && !rabbitName.isEmpty() ? rabbitName + " again  " : "Duplicate  ";
			LuckShow.pop(who + "+" + Prices.fmt(amount) + " Chocolate", 0xFFB46A, rabbitIcon());
			return;
		}
		m = CRUSHED.matcher(t);
		if (m.matches()) {
			LuckShow.alert("BARN FULL", m.group(1).strip() + " got crushed - upgrade the barn", 0xFF5555);
			sound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.7f, 0.8f);
			return;
		}
		if (t.startsWith("You caught a stray")) {
			Matcher c = CHOCOLATE.matcher(t);
			long amount = c.find() ? num(c.group(1)) : 0;
			if (t.contains("El Dorado")) LuckShow.line("EL DORADO", amount > 0 ? "+" + Prices.fmt(amount) + " Chocolate" : "the legend grows", 0xFFAA00, rabbitIcon(), 0, true, false);
			else if (t.contains("Golden Rabbit")) LuckShow.line("GOLDEN RABBIT", amount > 0 ? "+" + Prices.fmt(amount) + " Chocolate" : "a stray, caught", 0xFFAA00, rabbitIcon(), 0, false, false);
			else if (amount > 0) LuckShow.pop("Stray  +" + Prices.fmt(amount) + " Chocolate", 0xFFB46A, rabbitIcon());
		}
	}

	/** "Dejeuner" and the like as SkyBlock writes them. */
	private static String meal(String raw) {
		for (String m : MEALS) if (m.equalsIgnoreCase(raw)) return m;
		return raw.isEmpty() ? raw : Character.toUpperCase(raw.charAt(0)) + raw.substring(1).toLowerCase(Locale.ROOT);
	}

	/** A new SkyBlock day: what was found is ticked off again (the eggs come back); open eggs stay open. */
	private static void newDay(long now) {
		SbTime.Date d = SbTime.at(now);
		long day = d.year() * 400L + SbTime.dayOfYear(d.month(), d.day());
		if (day == eggsDay) return;
		eggsDay = day;
		EGGS.values().removeIf(v -> v == 2);
	}

	private static Rarity rarity(String s) {
		try {
			return Rarity.valueOf(s);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	private static String pretty(Rarity r) {
		if (r == null) return "";
		String n = r.name().replace('_', ' ').toLowerCase(Locale.ROOT);
		return Character.toUpperCase(n.charAt(0)) + n.substring(1);
	}

	/** "+X Chocolate and +0.002x Chocolate per second" -> "   +0.002x per second". */
	private static String reward(String s) {
		Matcher x = Pattern.compile("\\+([\\d.]+)x Chocolate per second").matcher(s);
		return x.find() ? "   +" + x.group(1) + "x per second" : "";
	}

	private static long num(String s) {
		try {
			return Long.parseLong(s.replace(",", ""));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static ItemStack rabbitIcon() {
		ItemStack s = dev.skyglass.data.Icons.of("RABBIT_HIDE");
		return s != null ? s : new ItemStack(Items.RABBIT_FOOT);
	}

	private static void sound(net.minecraft.sounds.SoundEvent s, float pitch, float vol) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && GlassConfig.get().luckSounds) dev.skyglass.sound.Tones.play(s, vol, pitch);
	}

	// ------------------------------------------------------------------------------------------- the card --

	/** The eggs card: while you hunt (an egg message in the last ten minutes, during Hoppity's Hunt or after it). */
	public static void render(GuiGraphicsExtractor g) {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (!cfg.hoppity || !cfg.hoppityCard || mc.gui.screen() != null || mc.player == null) return;
		if (lastEggAt == 0 || now - lastEggAt > 10 * 60_000 || dev.skyglass.board.BoardReader.island().run()) return; // not on every island all season long: only while you look for eggs
		newDay(now);
		if (card == null || now - cardAt > 1000) {
			cardAt = now;
			// the three meals always; the other three once one of them was seen
			String[] meals = EGGS.keySet().stream().anyMatch(k -> k.equals("Brunch") || k.equals("Déjeuner") || k.equals("Supper")) ? MEALS
					: new String[] {"Breakfast", "Lunch", "Dinner"};
			int found = 0;
			for (String meal : meals) if (EGGS.getOrDefault(meal, 0) == 2) found++;
			int pink = 0xFF7AD9;
			dev.skyglass.ui.Widget w = dev.skyglass.ui.Widget.of("hoppity", Signs.HOPPITY_EGG, pink, "Hoppity's Hunt", 150).trailing(found + "/" + meals.length);
			for (String meal : meals) { // found in green, one to find in pink, the rest grey
				int st = EGGS.getOrDefault(meal, 0), rgb = st == 2 ? Hues.GOOD : pink;
				if (st == 0) w.row(null, meal, Ui.SECONDARY, "", "").sign(Signs.HOPPITY_EGG);
				else w.row(null, meal, Ui.LABEL, st == 2 ? "found" : "find it", "", 0xFF000000 | rgb).sign(st == 2 ? Signs.CHECK : Signs.HOPPITY_EGG);
			}
			if (newRabbits + duplicates > 0) {
				w.band(Signs.HOPPITY_RABBIT, "Rabbits", Hues.MONEY);
				w.row("New", String.valueOf(newRabbits)).sign(Signs.SPARKLE, Hues.GOOD);
				w.row("Duplicates", String.valueOf(duplicates), dupChocolate > 0 ? "+" + Prices.fmt(dupChocolate) : "").sign(Signs.CHOCOLATE);
			}
			card = w.layout(mc.font);
		}
		card.show(g, mc.font, 6, Math.round(g.guiHeight() * 0.52f));
	}

	private static dev.skyglass.ui.Widget card;
	private static long cardAt;
}
