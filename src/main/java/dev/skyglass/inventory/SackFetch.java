package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.planner.ForgeData;
import dev.skyglass.planner.Stock;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * "From the sacks" (1.57.1, for Ironman): a key - none until you pick one under Keys ("@gfs") - over a missing ingredient sends exactly one
 * {@code /gfs <id> <amount>}: what one craft needs minus what your inventory holds, at most what your sacks hold. Over an ingredient row
 * of the recipe panel beside a menu (R over a forge or crafting item, then the ingredient), or over an ingredient in one of SkyBlock's
 * recipe menus (its product shown there says how many), or over a visitor's "Accept Offer" (5.2: the first item it asks for that your
 * inventory lacks). One press is one command; holding the key sends nothing more, and nothing is
 * ever sent on its own.
 */
public final class SackFetch {
	private SackFetch() {
	}

	/** When the key was last seen (a press or its repeats while held): only a fresh press sends. */
	private static long keyAt;

	/** A key in a menu: true when it was the sack key over an ingredient (it is used then, nothing else gets it). */
	public static boolean key(Screen screen, int key, Slot hovered) {
		Integer bind = GlassConfig.get().keybinds.get("@gfs");
		if (bind == null || bind < 0 || key != bind) return false;
		ForgeData.Ing ing = RecipePanel.hoveredNeed(screen);
		if (ing == null) ing = inRecipeMenu(screen, hovered);
		if (ing == null) ing = dev.skyglass.garden.Visitors.missing(hovered); // 5.2: a visitor's "Accept Offer" - what it lacks
		if (ing == null) return false; // not over an ingredient: the key does whatever else it does
		long now = System.currentTimeMillis();
		boolean fresh = now - keyAt > 600; // the repeats of a held key come every few dozen milliseconds
		keyAt = now;
		if (fresh) fetch(ing);
		return true;
	}

	/**
	 * In one of SkyBlock's recipe menus ("<item> Recipe" - not the Recipe Book, whose page shows many products), the hovered item as an
	 * ingredient of the product the menu shows: an item in the menu whose recipe needs it gives the amount. Null for anything else.
	 */
	private static ForgeData.Ing inRecipeMenu(Screen screen, Slot hovered) {
		if (!(screen instanceof AbstractContainerScreen<?> cs) || hovered == null || !hovered.hasItem()) return null;
		String title = screen.getTitle().getString().strip().toLowerCase(Locale.ROOT);
		if (!title.endsWith(" recipe") || title.contains("book")) return null;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || hovered.container == mc.player.getInventory()) return null;
		String want = SbKey.idOf(hovered.getItem());
		if (want.isEmpty()) return null;
		for (Slot s : cs.getMenu().slots) {
			if (s.container == mc.player.getInventory() || !s.hasItem()) continue;
			String id = SbKey.idOf(s.getItem());
			if (id.isEmpty() || id.equals(want)) continue;
			ForgeData.Recipe r = ForgeData.recipe(id);
			if (r == null) continue;
			long need = 0;
			for (ForgeData.Ing x : r.inputs()) if (x.id().equals(want)) need += x.amount();
			if (need > 0) return new ForgeData.Ing(want, need);
		}
		return null;
	}

	/** Exactly one /gfs for what is missing in the inventory - or a short answer why none was sent. */
	public static void fetch(ForgeData.Ing ing) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.getConnection() == null) return;
		String name = ForgeData.name(ing.id());
		long missing = ing.amount() - Stock.inInventory(ing.id());
		if (missing <= 0) {
			dev.skyglass.gui.LuckShow.say("Enough " + name + " in your inventory", 0x6BE68A);
			return;
		}
		Long sack = Stock.inSacks(ing.id());
		if (sack != null && sack <= 0) {
			dev.skyglass.gui.LuckShow.say("No " + name + " in your sacks", 0xFF6A5C);
			return;
		}
		long n = sack == null ? missing : Math.min(missing, sack); // a sack not read yet: ask for all that is missing
		mc.player.connection.sendCommand("gfs " + ing.id() + " " + n);
		dev.skyglass.gui.LuckShow.say("From the sacks: " + String.format(Locale.ROOT, "%,d", n) + "× " + name, 0x6BE68A, iconOf(ing.id()));
	}

	private static ItemStack iconOf(String id) {
		return dev.skyglass.data.Icons.of(id);
	}
}
