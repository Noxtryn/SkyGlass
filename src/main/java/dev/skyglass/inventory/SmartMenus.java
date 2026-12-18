package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.hud.PetHud;
import dev.skyglass.util.Mc;
import dev.skyglass.util.Rx;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterTick;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class SmartMenus {
	private static final Pattern POWER_MENU = Pattern.compile("^(?:\\(\\d+/\\d+\\) )?Accessory Bag Thaumaturgy$");
	private static final Pattern CONTEST_MENU = Pattern.compile("^(?:\\(\\d+/\\d+\\) )?Your Contests$");
	private static final Pattern PLAYERS = Pattern.compile("^Players: ([\\d,]+)/([\\d,]+)$");
	private static final Pattern ROMAN_END = Pattern.compile(" ([IVXLC]+)$");
	private static final int FIRST_NOTE = 37;
	private static final int NOTES = 7;
	private static Screen seen;
	private static SmartMenus.Menu open = SmartMenus.Menu.NONE;
	private static final Map<ItemStack, Integer> FRAMES = new WeakHashMap<>();
	private static int held;

	private SmartMenus() {
	}

	static SmartMenus.Menu menu(String title) {
		String t = title.strip();
		if (t.equalsIgnoreCase("SkyBlock Hub Selector")) {
			return SmartMenus.Menu.HUBS;
		} else if (t.startsWith("Harp - ")) {
			return SmartMenus.Menu.HARP;
		} else if (t.endsWith(" Essence Shop")) {
			return SmartMenus.Menu.ESSENCE;
		} else if (t.endsWith(" RNG Meter")) {
			return SmartMenus.Menu.RNG;
		} else if (t.equals("Power Stones Guide")) {
			return SmartMenus.Menu.STONES;
		} else if (POWER_MENU.matcher(t).matches()) {
			return SmartMenus.Menu.POWER;
		} else if (t.equals("Stats Tuning")) {
			return SmartMenus.Menu.TUNING;
		} else if (CONTEST_MENU.matcher(t).matches()) {
			return SmartMenus.Menu.CONTESTS;
		} else {
			return t.equals("Experimentation Table") ? SmartMenus.Menu.EXPERIMENTS : SmartMenus.Menu.NONE;
		}
	}

	static MenuNumbers.Label hub(List<String> lore) {
		for (String raw : lore) {
			Matcher m = PLAYERS.matcher(raw.strip());
			if (m.matches()) {
				int now = Integer.parseInt(m.group(1).replace(",", ""));
				int max = Integer.parseInt(m.group(2).replace(",", ""));
				double full = max <= 0 ? 1.0 : (double)now / max;
				return new MenuNumbers.Label(String.valueOf(now), full >= 0.9 ? -42418 : (full >= 0.6 ? -10389 : -9705846));
			}
		}

		return null;
	}

	static MenuNumbers.Label essence(String name, List<String> lore) {
		Matcher m = ROMAN_END.matcher(name.strip());
		if (!m.find()) {
			return null;
		} else {
			int level = MenuNumbers.roman(m.group(1));
			if (level <= 0) {
				return null;
			} else {
				return has(lore, "UNLOCKED")
					? new MenuNumbers.Label(String.valueOf(level), -9705846)
					: new MenuNumbers.Label(String.valueOf(level - 1), level == 1 ? -7432538 : -10389);
			}
		}
	}

	static MenuNumbers.Label stone(List<String> lore) {
		for (String raw : lore) {
			String l = raw.strip();
			if (l.startsWith("Learned: ")) {
				return l.startsWith("Learned: Yes") ? new MenuNumbers.Label("✔", -9705846) : new MenuNumbers.Label("✖", -42418);
			}
		}

		return null;
	}

	static int frame(SmartMenus.Menu menu, List<String> lore) {
		return switch (menu) {
			case RNG -> has(lore, "SELECTED") ? -10389 : (contains(lore, "You don't have an RNG drop") ? -42418 : 0);
			default -> 0;
			case POWER -> has(lore, "Power is selected!") ? -9705846 : 0;
			case TUNING -> has(lore, "Currently selected!") ? -9705846 : 0;
			case CONTESTS -> has(lore, "Click to claim reward!") ? -10389 : 0;
		};
	}

	private static boolean has(List<String> lore, String line) {
		for (String l : lore) {
			if (l.strip().equals(line)) {
				return true;
			}
		}

		return false;
	}

	private static boolean contains(List<String> lore, String part) {
		for (String l : lore) {
			if (l.contains(part)) {
				return true;
			}
		}

		return false;
	}

	static boolean experiment(String name) {
		String n = name.strip();
		return n.equals("Chronomatron") || n.equals("Ultrasequencer") || n.equals("Superpairs");
	}

	private static SmartMenus.Menu of(Screen s) {
		if (s != seen) {
			seen = s;
			open = s == null ? SmartMenus.Menu.NONE : menu(Rx.noCodes(s.getTitle().getString()));
			FRAMES.clear();
		}

		return open;
	}

	public static boolean numbers(Screen s) {
		GlassConfig c = GlassConfig.get();

		return switch (of(s)) {
			case HUBS -> c.hubPlayers;
			default -> false;
			case ESSENCE -> c.essenceLevels;
			case STONES -> c.powerStoneMarks;
		};
	}

	public static MenuNumbers.Label number(ItemStack st) {
		List<String> lore = ItemUtil.lore(st);

		return switch (open) {
			case HUBS -> hub(lore);
			default -> null;
			case ESSENCE -> essence(Rx.noCodes(ItemUtil.name(st)), lore);
			case STONES -> stone(lore);
		};
	}

	private static boolean framed(SmartMenus.Menu m) {
		GlassConfig c = GlassConfig.get();

		return switch (m) {
			case RNG -> c.rngMeterMarks;
			default -> false;
			case POWER, TUNING, CONTESTS -> c.chosenMarks;
		};
	}

	static void paint(GuiGraphicsExtractor g, Screen s, Slot slot) {
		SmartMenus.Menu m = of(s);
		if (m != SmartMenus.Menu.NONE && !(slot.container instanceof Inventory)) {
			if (m == SmartMenus.Menu.HARP) {
				int note = slot.index - 37;
				if (note >= 0 && note < 7 && GlassConfig.get().harpKeys) {
					g.text(Minecraft.getInstance().font, String.valueOf(note + 1), slot.x + 10, slot.y + 8, -1, true);
				}
			} else if (framed(m)) {
				ItemStack st = slot.getItem();
				Integer c = FRAMES.get(st);
				if (c == null) {
					c = frame(m, ItemUtil.lore(st));
					FRAMES.put(st, c);
				}

				if (c != 0) {
					SlotMarks.frame(g, slot.x - 1, slot.y - 1, c);
				}
			}
		}
	}

	public static boolean hidesTips(Screen s) {
		return of(s) == SmartMenus.Menu.HARP && GlassConfig.get().harpKeys;
	}

	public static boolean key(Screen s, KeyEvent event) {
		if (of(s) == SmartMenus.Menu.HARP && GlassConfig.get().harpKeys && s instanceof AbstractContainerScreen<?> acs) {
			int k = Mc.saved(event.key());
			if (k < 49 || k > 55) {
				return false;
			} else if (held == k) {
				return true;
			} else {
				held = k;
				Minecraft mc = Minecraft.getInstance();
				int slot = 37 + k - 49;
				if (mc.gameMode != null && mc.player != null && slot < acs.getMenu().slots.size()) {
					mc.gameMode.handleContainerInput(acs.getMenu().containerId, slot, 0, ContainerInput.PICKUP, mc.player);
				}

				return true;
			}
		} else {
			return false;
		}
	}

	public static void init() {
		ScreenEvents.AFTER_INIT.register((AfterInit)(mc, s, w, h) -> {
			if (of(s) == SmartMenus.Menu.HARP) {
				held = 0;
				ScreenEvents.afterTick(s).register((AfterTick)sc -> {
					if (held != 0 && !Mc.keyDown(held)) {
						held = 0;
					}
				});
			}
		});
		ItemTooltipCallback.EVENT.register((ItemTooltipCallback)(stack, ctx, flag, lines) -> {
			if (GlassConfig.get().guardianHint && of(Minecraft.getInstance().gui.screen()) == SmartMenus.Menu.EXPERIMENTS) {
				String pet = PetHud.activeName();
				if (!pet.isEmpty() && !pet.equals("Guardian") && experiment(Rx.noCodes(ItemUtil.name(stack)))) {
					lines.add(Component.empty());
					lines.add(Component.literal("Your pet is " + pet + " - a Guardian gives more XP here").withStyle(ChatFormatting.RED));
				}
			}
		});
	}

	static enum Menu {
		NONE,
		HUBS,
		HARP,
		ESSENCE,
		RNG,
		STONES,
		POWER,
		TUNING,
		CONTESTS,
		EXPERIMENTS;
	}
}
