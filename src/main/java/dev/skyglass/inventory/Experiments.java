package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Experimentation Table, solved: in Ultrasequencer the numbers are remembered while they are shown and the next one to click is marked
 * when they are hidden; in Chronomatron the lit colours are remembered in their order and the next one is marked; in Superpairs every card
 * that was turned once stays visible as a small picture, and the pairs you already know are marked green.
 */
public final class Experiments {
	private Experiments() {
	}

	private enum Game { NONE, ULTRA, CHRONO, PAIRS }

	private static Game game = Game.NONE;
	private static boolean remember;
	// Ultrasequencer: number -> slot
	private static final Map<Integer, Integer> ORDER = new HashMap<>();
	// Chronomatron: the lit items in their order, and what was lit in the last tick
	private static final List<net.minecraft.world.item.Item> SEQUENCE = new ArrayList<>();
	private static int litLast = -1;
	private static int clicks;
	// Superpairs: slot -> the item that was behind it
	private static final Map<Integer, ItemStack> SEEN = new HashMap<>();
	/** The seen cards that are RNG items (decided once, when the card was turned). */
	private static final java.util.Set<Integer> RNG_SEEN = new java.util.HashSet<>();

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Experiments::tick);
	}

	private static void tick(Minecraft mc) {
		if (!(mc.gui.screen() instanceof ContainerScreen cs) || !GlassConfig.get().experimentSolver) {
			if (game != Game.NONE) reset(Game.NONE);
			return;
		}
		String title = cs.getTitle().getString();
		Game g = title.startsWith("Ultrasequencer (") ? Game.ULTRA : title.startsWith("Chronomatron (") ? Game.CHRONO : title.startsWith("Superpairs (") ? Game.PAIRS : Game.NONE;
		if (g != game) reset(g);
		if (g == Game.NONE) return;
		List<Slot> slots = cs.getMenu().slots;
		int size = cs.getMenu().getRowCount() * 9;
		// the clock in the bottom row says which phase it is: "Remember the pattern!" or "Timer: 12s"
		String status = "";
		for (int i = size - 9; i < size; i++) {
			String n = slots.get(i).getItem().getHoverName().getString();
			if (n.startsWith("Remember the pattern!") || n.startsWith("Timer: ")) status = n;
		}
		boolean rem = status.startsWith("Remember");
		if (g == Game.ULTRA) {
			if (rem) {
				if (!remember) ORDER.clear();
				for (int i = 0; i < size - 9; i++) {
					ItemStack s = slots.get(i).getItem();
					if (!s.isEmpty() && !isPane(s)) ORDER.put(s.getCount(), i);
				}
				clicks = 0;
			}
		} else if (g == Game.CHRONO) {
			if (rem) {
				if (!remember) {
					SEQUENCE.clear();
					litLast = -1;
				}
				int lit = -1;
				for (int i = 0; i < size - 9; i++) {
					ItemStack s = slots.get(i).getItem();
					if (s.hasFoil() && !isPane(s)) {
						lit = i;
						break;
					}
				}
				if (lit >= 0 && lit != litLast) SEQUENCE.add(slots.get(lit).getItem().getItem());
				litLast = lit;
				clicks = 0;
			}
		} else {
			for (int i = 0; i < size - 9; i++) {
				ItemStack s = slots.get(i).getItem();
				if (!s.isEmpty() && !isPane(s) && !SEEN.containsKey(i)) {
					SEEN.put(i, s.copy());
					if (rngItem(s)) RNG_SEEN.add(i);
				}
			}
		}
		remember = rem;
	}

	private static boolean isPane(ItemStack s) {
		String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
		return id.endsWith("glass_pane") || id.endsWith("stained_glass") || id.equals("glass");
	}

	private static void reset(Game g) {
		game = g;
		remember = false;
		ORDER.clear();
		SEQUENCE.clear();
		SEEN.clear();
		RNG_SEEN.clear();
		clicks = 0;
		litLast = -1;
	}

	/** Ultrasequencer: a click on a numbered slot that is not the next number. {@code order}: number to slot. */
	static boolean wrongNumber(Map<Integer, Integer> order, int clicks, int slot) {
		Integer want = order.get(clicks + 1);
		return want != null && want != slot && order.containsValue(slot);
	}

	/**
	 * Whether this click would be the wrong one (5.2): in the Ultrasequencer a numbered slot that is not next, in the Chronomatron a
	 * colour of the sequence that is not next. Anything else in the menu (the close button) is never wrong, and nothing is while the
	 * pattern is still shown.
	 */
	public static boolean wrong(Slot slot) {
		if (game == Game.NONE || remember || slot == null || slot.container instanceof net.minecraft.world.entity.player.Inventory) return false;
		if (game == Game.ULTRA) return wrongNumber(ORDER, clicks, slot.index);
		if (game == Game.CHRONO && clicks < SEQUENCE.size()) {
			net.minecraft.world.item.Item it = slot.getItem().getItem();
			return it != SEQUENCE.get(clicks) && SEQUENCE.contains(it);
		}
		return false;
	}

	/** A slot was clicked in the experiment: the next one in the order is up. */
	public static void clicked(Slot slot) {
		if (game == Game.ULTRA || game == Game.CHRONO) {
			if (!remember) clicks++;
		}
	}

	/** Marks over a slot of the experiment menu. */
	public static void paint(GuiGraphicsExtractor g, Slot slot) {
		if (game == Game.NONE || slot.container instanceof net.minecraft.world.entity.player.Inventory) return;
		int i = slot.index;
		switch (game) {
			case ULTRA -> {
				if (remember) return;
				for (Map.Entry<Integer, Integer> e : ORDER.entrySet()) {
					if (e.getValue() != i) continue;
					int n = e.getKey();
					if (n == clicks + 1) frame(g, slot, 0xFF6BE68A);
					else if (n == clicks + 2) frame(g, slot, 0x806BE68A);
					if (n > clicks) g.text(Minecraft.getInstance().font, String.valueOf(n), slot.x + 1, slot.y + 1, 0xFFFFFFFF, true);
				}
			}
			case CHRONO -> {
				if (remember || clicks >= SEQUENCE.size()) return;
				if (slot.getItem().getItem() == SEQUENCE.get(clicks)) frame(g, slot, 0xFF6BE68A);
				else if (clicks + 1 < SEQUENCE.size() && slot.getItem().getItem() == SEQUENCE.get(clicks + 1)) frame(g, slot, 0x806BE68A);
			}
			case PAIRS -> {
				ItemStack seen = SEEN.get(i);
				if (seen == null) return;
				if (GlassConfig.get().pairsRngOnly && !RNG_SEEN.contains(i)) return; // 1.56.1: only what the RNG meter can give stays uncovered
				boolean shown = !slot.getItem().isEmpty() && !isPane(slot.getItem());
				// a known pair: another slot holds the same picture
				boolean pair = false;
				for (Map.Entry<Integer, ItemStack> e : SEEN.entrySet()) {
					if (e.getKey() != i && same(e.getValue(), seen)) pair = true;
				}
				if (!shown) {
					g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, pair ? 0x906BE68A : 0x80000000);
					g.item(seen, slot.x, slot.y);
				}
			}
			default -> {
			}
		}
	}

	/** The rewards of Superpairs that the RNG meter can give - the Experiments page of the community wiki (1.56.1). */
	private static final String[] RNG = {"Titanic Experience Bottle", "Experiment the Fish", "Metaphysical Serum", "Guardian", "Nadeshiko Dye",
			"Beginner's Guide to Pesthunting", "Chain of the End Times", "End Stone Idol", "Ensnared Snail", "Fateful Stinger", "Gold Bottle Cap",
			"Golden Bounty", "Octopus Tendril", "Severed Hand", "Severed Pincer", "Troubled Bubble", "Vibrant Coral"};

	/** An enchanted book, a Titanic bottle, Experiment the Fish, the Serum, the Guardian pet, the dye or an endcap upgrade. */
	static boolean rngItem(ItemStack s) {
		if (s.getItem() == Items.ENCHANTED_BOOK) return true;
		String name = dev.skyglass.util.Rx.noCodes(s.getHoverName().getString());
		if (name.contains("Enchanted Book")) return true;
		for (String r : RNG) if (name.contains(r)) return true;
		return false;
	}

	private static boolean same(ItemStack a, ItemStack b) {
		return a.getItem() == b.getItem() && a.getHoverName().getString().equals(b.getHoverName().getString());
	}

	private static void frame(GuiGraphicsExtractor g, Slot s, int c) {
		g.fill(s.x - 1, s.y - 1, s.x + 17, s.y, c);
		g.fill(s.x - 1, s.y + 16, s.x + 17, s.y + 17, c);
		g.fill(s.x - 1, s.y, s.x, s.y + 16, c);
		g.fill(s.x + 16, s.y, s.x + 17, s.y + 16, c);
		g.fill(s.x, s.y, s.x + 16, s.y + 16, (c & 0x00FFFFFF) | 0x40000000);
	}
}
