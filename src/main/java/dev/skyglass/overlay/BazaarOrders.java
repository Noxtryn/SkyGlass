package dev.skyglass.overlay;

import dev.skyglass.board.BoardParser;
import dev.skyglass.board.BoardTracker;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.util.Rx;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class BazaarOrders {
	private static final Pattern MANAGE = Pattern.compile("^(?:\\(\\d+/\\d+\\) )?(?:manage orders|manage bazaar orders|your bazaar orders)$");
	private static final Pattern MAX = Pattern.compile("^Buy up to ([\\d,]{1,14})x\\.$", 2);
	private static final Pattern AMOUNT = Pattern.compile("^(?:Order|Offer) amount: ([\\d,]{1,14})x?$", 2);
	private static final Pattern FILLED = Pattern.compile("^Filled: ([\\d,]{1,14})/[\\d,.kKmM]+(?: .*)?$", 2);
	private static final Pattern TIER = Pattern.compile("^- ([\\d,.]+) coins each \\|.*$", 2);
	private static final long TTL = 120000L;
	private static Object connection;
	private static String profile;
	private static List<BazaarOrders.Open> orders = List.of();
	private static Screen snapshot;
	private static int revision;
	private static long seenAt;
	private static long limitAt;
	private static long limit;
	private static Object limitConnection;

	private BazaarOrders() {
	}

	static boolean ownMenu(String title) {
		return MANAGE.matcher(clean(title).toLowerCase(Locale.ROOT)).matches();
	}

	static long maximum(List<String> lore) {
		boolean quantity = false;
		boolean specify = false;
		long result = 0L;

		for (String raw : lore) {
			String line = clean(raw);
			if (line.equals("Buy Order Quantity")) {
				quantity = true;
			}

			if (line.equals("Click to specify!")) {
				specify = true;
			}

			Matcher match = MAX.matcher(line);
			if (match.matches()) {
				result = integer(match.group(1));
			}
		}

		return quantity && specify ? result : 0L;
	}

	static BazaarOrders.Open order(String name, List<String> lore) {
		MarketText.Order order = MarketText.order(name, lore);
		if (order != null && !order.product().isBlank()) {
			long amount = 0L;
			long filled = -1L;

			for (String raw : lore) {
				String line = clean(raw);
				Matcher a = AMOUNT.matcher(line);
				Matcher f = FILLED.matcher(line);
				if (a.matches()) {
					amount = integer(a.group(1));
				}

				if (f.matches()) {
					filled = integer(f.group(1));
				}
			}

			return amount > 0L && filled >= 0L && filled <= amount && order.percent() < 100
				? new BazaarOrders.Open(order.buy(), order.product(), order.unit(), amount - filled)
				: null;
		} else {
			return null;
		}
	}

	public static void quantityClick(Screen screen, Slot slot) {
		limit = 0L;
		if (MarketHelpers.on()
			&& screen != null
			&& slot != null
			&& !(slot.container instanceof Inventory)
			&& clean(screen.getTitle().getString()).equals("How many do you want?")) {
			limit = maximum(ItemUtil.lore(slot.getItem()));
			limitAt = System.currentTimeMillis();
			limitConnection = Minecraft.getInstance().getConnection();
		}
	}

	public static long consumeMaximum() {
		long result = limitConnection == Minecraft.getInstance().getConnection() && System.currentTimeMillis() - limitAt <= 4000L ? limit : 0L;
		limit = 0L;
		return result;
	}

	public static boolean copy(Screen screen, Slot slot, KeyEvent key) {
		if (key.isCopy() && slot != null && !(slot.container instanceof Inventory) && MarketHelpers.on() && ownMenu(screen.getTitle().getString())) {
			ItemStack item = slot.getItem();
			BazaarOrders.Open o = order(ItemUtil.name(item), ItemUtil.lore(item));
			if (o != null && o.left > 0L) {
				Minecraft.getInstance().keyboardHandler.setClipboard(Long.toString(o.left));
				LuckShow.say("Remaining quantity copied: " + o.left, 16766827);
				return true;
			} else {
				return false;
			}
		} else {
			return false;
		}
	}

	static void tick(Minecraft mc) {
		String currentProfile = BoardTracker.profileName();
		if (connection != mc.getConnection() || !Objects.equals(profile, currentProfile)) {
			connection = mc.getConnection();
			profile = currentProfile;
			orders = List.of();
			snapshot = null;
		}

		if (MarketHelpers.on() && mc.gui.screen() instanceof AbstractContainerScreen<?> menu) {
			if (!ownMenu(menu.getTitle().getString())) {
				snapshot = null;
			} else {
				int current = menu.getMenu().getStateId();
				if (snapshot != menu || revision != current) {
					snapshot = menu;
					revision = current;
					List<BazaarOrders.Open> found = new ArrayList<>();

					for (Slot slot : menu.getMenu().slots) {
						if (!(slot.container instanceof Inventory) && slot.hasItem()) {
							ItemStack item = slot.getItem();
							BazaarOrders.Open entry = order(ItemUtil.name(item), ItemUtil.lore(item));
							if (entry != null && entry.left > 0L) {
								found.add(entry);
							}
						}
					}

					orders = List.copyOf(found);
				}

				seenAt = System.currentTimeMillis();
			}
		}
	}

	static void tooltip(ItemStack item, List<Component> lines) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() instanceof AbstractContainerScreen<?> screen) {
			String var14 = clean(screen.getTitle().getString());
			String name = clean(ItemUtil.name(item));
			if (ownMenu(var14)) {
				BazaarOrders.Open o = order(name, ItemUtil.lore(item));
				if (o != null && o.left > 0L) {
					lines.add(Component.literal("Ctrl+C · copy " + o.left + " remaining").withStyle(ChatFormatting.GRAY));
				}
			} else {
				boolean buy = name.equals("Create Buy Order");
				if ((buy || name.equals("Create Sell Offer"))
					&& !orders.isEmpty()
					&& connection == mc.getConnection()
					&& System.currentTimeMillis() - seenAt <= 120000L
					&& var14.contains("➜")
					&& screen.getMenu().slots.size() > 13) {
					String product = clean(ItemUtil.name(((Slot)screen.getMenu().slots.get(13)).getItem()));
					if (!product.isBlank()) {
						for (int i = lines.size() - 1; i >= 0; i--) {
							Matcher m = TIER.matcher(clean(lines.get(i).getString()));
							if (m.matches()) {
								double price = BoardParser.number(m.group(1));
								long amount = atPrice(orders, buy, product, price);
								if (amount > 0L) {
									lines.add(i + 1, Component.literal("  Includes " + amount + " from your orders last seen").withStyle(ChatFormatting.GREEN));
								}
							}
						}
					}
				}
			}
		}
	}

	static long atPrice(List<BazaarOrders.Open> orders, boolean buy, String product, double price) {
		if (Double.isFinite(price) && !(price <= 0.0)) {
			long sum = 0L;

			for (BazaarOrders.Open o : orders) {
				if (o.buy == buy && o.product.equalsIgnoreCase(product) && Double.compare(o.unit, price) == 0) {
					sum += o.left;
				}
			}

			return sum;
		} else {
			return 0L;
		}
	}

	private static long integer(String value) {
		return Long.parseLong(value.replace(",", ""));
	}

	private static String clean(String value) {
		return Rx.noCodes(value).strip();
	}

	record Open(boolean buy, String product, double unit, long left) {
	}
}
