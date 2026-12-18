package dev.skyglass.inventory;

import dev.skyglass.board.Rates;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.gui.SlotText;
import dev.skyglass.util.Rx;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class MenuProgress {
	private static final Pattern PAGE = Pattern.compile("^\\(\\d+/\\d+\\) ");
	private static final Pattern TIER = Pattern.compile(" ([IVXLC]+)$");
	private static final Pattern BALANCE = Pattern.compile("^Your [\\p{L} ]+ Essence: ([\\d,]{1,19})$");
	private static final Pattern ESSENCE_OWNED = Pattern.compile("^You currently own ([\\d,]{1,19})(?: [\\p{L} ]+ Essence)?\\.?$");
	private static final Pattern MEDAL = Pattern.compile("^You placed in the (BRONZE|SILVER|GOLD|PLATINUM|DIAMOND) bracket!$");
	private static final WeakHashMap<ItemStack, MenuProgress.Cached> CACHE = new WeakHashMap<>();
	private static Screen lastScreen;
	private static MenuProgress.Menu lastMenu = MenuProgress.Menu.NONE;

	private MenuProgress() {
	}

	static MenuProgress.Menu menu(String title) {
		String name = PAGE.matcher(Rx.noCodes(title).strip()).replaceFirst("").toLowerCase(Locale.ROOT);
		if (name.endsWith(" essence shop")) {
			return MenuProgress.Menu.ESSENCE_SHOP;
		} else if (name.equals("your essence") || name.equals("essence guide")) {
			return MenuProgress.Menu.ESSENCE;
		} else if (name.startsWith("community shop")) {
			return MenuProgress.Menu.UPGRADES;
		} else {
			return switch (name) {
				case "greenhouse upgrades" -> MenuProgress.Menu.GREENHOUSE;
				case "your contests" -> MenuProgress.Menu.CONTESTS;
				default -> MenuProgress.Menu.NONE;
			};
		}
	}

	public static boolean draw(Screen screen, GuiGraphicsExtractor g, Slot slot) {
		if (slot.hasItem() && !(slot.container instanceof Inventory)) {
			if (screen != lastScreen) {
				lastScreen = screen;
				lastMenu = screen == null ? MenuProgress.Menu.NONE : menu(screen.getTitle().getString());
				CACHE.clear();
			}

			GlassConfig cfg = GlassConfig.get();
			switch (lastMenu) {
				case NONE:
					return false;
				case GREENHOUSE:
					if (!cfg.cropTiers) {
						return false;
					}
					break;
				case CONTESTS:
					if (!cfg.contestMarks) {
						return false;
					}
					break;
				default:
					if (!cfg.menuProgress) {
						return false;
					}
			}

			if (lastMenu == MenuProgress.Menu.UPGRADES && !communityUpgradeSlot(screen, slot)) {
				return false;
			} else {
				ItemStack item = slot.getItem();
				Object name = item.get(DataComponents.CUSTOM_NAME);
				Object lore = item.get(DataComponents.LORE);
				MenuProgress.Cached cached = CACHE.get(item);
				if (cached == null || cached.name != name || cached.lore != lore) {
					cached = new MenuProgress.Cached(name, lore, read(lastMenu, ItemUtil.name(item), ItemUtil.lore(item)));
					CACHE.put(item, cached);
				}

				MenuNumbers.Label label = cached.label;
				if (label != null && item.getCount() <= 1) {
					SlotText.drawLabel(g, label.text(), label.color(), slot.x - 1, slot.y - 1);
					return true;
				} else {
					return false;
				}
			}
		} else {
			return false;
		}
	}

	private static boolean communityUpgradeSlot(Screen screen, Slot slot) {
		return !(screen instanceof AbstractContainerScreen<?> container)
			? false
			: slot.index >= 18
				&& slot.index <= 44
				&& container.getMenu().slots.size() > 44
				&& ((Slot)container.getMenu().slots.get(11)).getItem().is((Item)Items.STAINED_GLASS_PANE.lime());
	}

	static MenuNumbers.Label read(MenuProgress.Menu menu, String name, List<String> lore) {
		if (lore.isEmpty()) {
			return null;
		} else {
			return switch (menu) {
				case NONE -> null;
				case ESSENCE_SHOP -> essenceBalance(lore, false);
				case ESSENCE -> essenceBalance(lore, true);
				case UPGRADES -> community(name, lore);
				case GREENHOUSE -> MenuNumbers.cropUpgrade(lore);
				case CONTESTS -> medal(lore);
			};
		}
	}

	private static MenuNumbers.Label essenceBalance(List<String> lore, boolean personalMenu) {
		Iterator var2 = lore.iterator();

		Matcher match;
		while (true) {
			if (!var2.hasNext()) {
				return null;
			}

			String raw = (String)var2.next();
			String line = clean(raw);
			match = BALANCE.matcher(line);
			if (match.matches()) {
				break;
			}

			if (personalMenu) {
				match = ESSENCE_OWNED.matcher(line);
				if (!match.matches()) {
					continue;
				}
				break;
			}
		}

		try {
			long value = Long.parseLong(match.group(1).replace(",", ""));
			return new MenuNumbers.Label(Rates.compact(value), -4944129);
		} catch (NumberFormatException var8) {
			return null;
		}
	}

	private static MenuNumbers.Label community(String name, List<String> lore) {
		int tier = tier(name);
		if (tier <= 0) {
			return null;
		} else {
			String var3 = clean(lore.getLast());

			return switch (var3) {
				case "Maxed out!" -> new MenuNumbers.Label("Max", -10389);
				case "Currently upgrading!", "Click to instantly upgrade!" -> new MenuNumbers.Label("…", -10389);
				case "Click to claim!" -> new MenuNumbers.Label("✓", -9705846);
				default -> new MenuNumbers.Label(Integer.toString(tier), -4944129);
			};
		}
	}

	private static MenuNumbers.Label medal(List<String> lore) {
		for (String raw : lore) {
			Matcher m = MEDAL.matcher(clean(raw));
			if (m.matches()) {
				String var4 = m.group(1);

				return switch (var4) {
					case "BRONZE" -> new MenuNumbers.Label("B", -1924236);
					case "SILVER" -> new MenuNumbers.Label("S", -1709583);
					case "GOLD" -> new MenuNumbers.Label("G", -10389);
					case "PLATINUM" -> new MenuNumbers.Label("P", -5848833);
					case "DIAMOND" -> new MenuNumbers.Label("D", -8263436);
					default -> null;
				};
			}
		}

		return null;
	}

	private static int tier(String name) {
		Matcher m = TIER.matcher(clean(name));
		return m.find() ? MenuNumbers.roman(m.group(1)) : 0;
	}

	private static String clean(String line) {
		return Rx.noCodes(line).strip();
	}

	private record Cached(Object name, Object lore, MenuNumbers.Label label) {
	}

	static enum Menu {
		NONE,
		ESSENCE_SHOP,
		ESSENCE,
		UPGRADES,
		GREENHOUSE,
		CONTESTS;
	}
}
