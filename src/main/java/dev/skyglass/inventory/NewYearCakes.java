package dev.skyglass.inventory;

import dev.skyglass.board.BoardTracker;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.events.SbTime;
import dev.skyglass.util.Rx;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class NewYearCakes {
	private static final Pattern OWN = Pattern.compile("^(?:New Year Cake Bag|Ender Chest \\(\\d{1,2}/\\d{1,2}\\)|.*Backpack \\(Slot #\\d{1,2}\\))$");
	private static Screen seen;
	private static boolean own;
	private static boolean auctions;
	private static int ticks;

	private NewYearCakes() {
	}

	static int lastYear(long now) {
		SbTime.Date d = SbTime.at(now);
		return d.month() == 12 && d.day() >= 29 ? d.year() : d.year() - 1;
	}

	static List<Integer> missing(Collection<Integer> owned, int last) {
		List<Integer> out = new ArrayList<>();

		for (int y = 1; y <= last; y++) {
			if (!owned.contains(y)) {
				out.add(y);
			}
		}

		return out;
	}

	static String ranges(List<Integer> years) {
		StringBuilder b = new StringBuilder();
		int i = 0;

		while (i < years.size()) {
			int j = i;

			while (j + 1 < years.size() && years.get(j + 1) == years.get(j) + 1) {
				j++;
			}

			if (j == i + 1) {
				j = i;
			}

			if (!b.isEmpty()) {
				b.append(", ");
			}

			b.append(years.get(i));
			if (j > i) {
				b.append('-').append(years.get(j));
			}

			i = j + 1;
		}

		return b.toString();
	}

	private static int year(ItemStack st) {
		SbKey k = SbKey.of(st);
		if (k != null && k.id().equals("NEW_YEAR_CAKE")) {
			CompoundTag t = SbKey.data(st);
			return t == null ? 0 : t.getIntOr("new_years_cake", 0);
		} else {
			return 0;
		}
	}

	private static String profile() {
		String p = BoardTracker.profileName();
		return p != null && !p.isBlank() ? p : "";
	}

	private static Set<Integer> owned() {
		return GlassConfig.get().cakeYears.getOrDefault(profile(), Set.of());
	}

	private static void ask(Screen s) {
		if (s != seen) {
			seen = s;
			String t = s == null ? "" : Rx.noCodes(s.getTitle().getString()).strip();
			own = OWN.matcher(t).matches();
			auctions = t.equals("Auctions Browser") || t.startsWith("Auctions: \"");
		}
	}

	private static void tick(Minecraft mc) {
		if (++ticks % 10 == 0 && mc.player != null && GlassConfig.get().cakeHelper && !profile().isEmpty()) {
			Screen s = mc.gui.screen();
			ask(s);
			if (own && s instanceof AbstractContainerScreen<?> acs) {
				TreeSet found = null;

				for (Slot sl : acs.getMenu().slots) {
					int y = sl.hasItem() ? year(sl.getItem()) : 0;
					if (y > 0 && !owned().contains(y)) {
						if (found == null) {
							found = new TreeSet<>(owned());
						}

						found.add(y);
					}
				}

				if (found != null) {
					GlassConfig.get().cakeYears.put(profile(), found);
					GlassConfig.save();
				}
			}
		}
	}

	static void paint(GuiGraphicsExtractor g, Screen s, Slot slot) {
		if (GlassConfig.get().cakeHelper && !(slot.container instanceof Inventory)) {
			ask(s);
			if (auctions) {
				int y = year(slot.getItem());
				if (y > 0 && !owned().isEmpty() && !owned().contains(y)) {
					SlotMarks.frame(g, slot.x - 1, slot.y - 1, -10389);
				}
			}
		}
	}

	private static List<Component> bag() {
		List<Component> out = new ArrayList<>();
		out.add(Component.empty());
		if (owned().isEmpty()) {
			out.add(Component.literal("Open the bag once to see the years you miss").withStyle(ChatFormatting.GRAY));
			return out;
		} else {
			List<Integer> miss = missing(owned(), lastYear(System.currentTimeMillis()));
			if (miss.isEmpty()) {
				out.add(Component.literal("You have every New Year Cake").withStyle(ChatFormatting.GREEN));
				return out;
			} else {
				out.add(
					Component.literal("Missing years: ").withStyle(ChatFormatting.GRAY).append(Component.literal(String.valueOf(miss.size())).withStyle(ChatFormatting.WHITE))
				);
				StringBuilder line = new StringBuilder();
				int shown = 0;

				for (String part : ranges(miss).split(", ")) {
					if (line.length() + part.length() > 38) {
						out.add(Component.literal(line.toString()).withStyle(ChatFormatting.GOLD));
						line.setLength(0);
						if (++shown == 8) {
							out.add(Component.literal("...").withStyle(ChatFormatting.DARK_GRAY));
							return out;
						}
					}

					if (!line.isEmpty()) {
						line.append(", ");
					}

					line.append(part);
				}

				if (!line.isEmpty()) {
					out.add(Component.literal(line.toString()).withStyle(ChatFormatting.GOLD));
				}

				return out;
			}
		}
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(NewYearCakes::tick);
		ItemTooltipCallback.EVENT.register((ItemTooltipCallback)(stack, ctx, flag, lines) -> {
			if (GlassConfig.get().cakeHelper) {
				SbKey k = SbKey.of(stack);
				if (k != null && k.id().equals("NEW_YEAR_CAKE_BAG")) {
					lines.addAll(bag());
				}
			}
		});
	}
}
