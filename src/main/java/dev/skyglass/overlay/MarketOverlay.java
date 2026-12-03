package dev.skyglass.overlay;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.RenderPipelines;

/** Repaints known market pages, preserving the server's slot order and confirmation flow. */
public final class MarketOverlay extends Overlay {
	private static final Pattern AH = Pattern.compile(
			"(?:co-op )?auction house|auctions? browser(?: .*)?|auctions?: .+|(?:manage|your|co-op) auctions|your bids"
			+ "|(?:bin )?auction view|view auction|(?:create|confirm|cancel) (?:bin )?auction"
			+ "|auction (?:creation|settings|duration|stats)|bid history|confirm bid|confirm bin purchase");
	private static final Pattern BAZAAR = Pattern.compile(
			"bazaar(?:\\s*[➜→»➔>]\\s*.+|: .+)?|bazaar search(?: .*)?|(?:your |co-op )?bazaar orders"
			+ "|manage bazaar orders|(?:create|confirm|cancel) (?:a )?(?:buy order|sell offer)"
			+ "|(?:buy|sell) instantly|confirm instant (?:buy|sell)|sell (?:inventory|sacks)(?: now)?"
			+ "|how many do you want\\?|how much do you want to pay\\?|how many are you selling\\?"
			+ "|at what price are you selling\\?|instasell ignore list|order options"
			+ "|.{1,76}\\s+[➜→»➔>]\\s+(?:graphs|instant(?: buy| sell)?)");
	private static final Pattern FOLLOW_UP = Pattern.compile(
			"confirm(?:ation| .{1,85}|[!?])?|are you sure\\??|(?:manage|edit|cancel) (?:order|offer|listing)|manage orders"
			+ "|(?:select|choose|set|buy|sell) (?:an? )?(?:item|amount|quantity|price|duration)"
			+ "|how many(?: do you want to (?:buy|sell))?\\??|.{1,55}\\s+[➜→»➔>]\\s+.{1,65}");
	private static Object transitionConnection;
	private static String transitionMarket;
	private static long transitionUntil;
	private static Object categoryConnection;
	private static boolean accessoriesSelected;
	private static boolean transitionAccessories;
	private static final Identifier ICONS = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/market-icons.png");
	private final boolean bazaar;
	private boolean showInventory;
	private final ItemStack[] seen = new ItemStack[54];
	private final int[] icons = new int[54];

	static boolean hypixel(String address) {
		if (address == null) return false;
		String host = address.toLowerCase(Locale.ROOT).replaceFirst(":\\d+$", "").replaceFirst("\\.$", "");
		return host.equals("hypixel.net") || host.endsWith(".hypixel.net");
	}

	public static String pendingMarket() {
		var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
		return connection != null && connection == transitionConnection
				&& System.currentTimeMillis() <= transitionUntil ? transitionMarket : null;
	}

	String marketName() {
		return bazaar ? "Bazaar" : "Auction House";
	}

	static String detect(String title) {
		String name = title.strip().toLowerCase(Locale.ROOT);
		String previous = pendingMarket();
		transitionMarket = null;
		if (AH.matcher(name).matches()) return "Auction House";
		if (BAZAAR.matcher(name).matches()) return "Bazaar";
		if (previous != null && FOLLOW_UP.matcher(name).matches()) return previous;
		return null;
	}

	public static void expectFollowUp(String market) {
		if (market == null) return;
		transitionConnection = net.minecraft.client.Minecraft.getInstance().getConnection();
		transitionMarket = market;
		transitionAccessories = false;
		transitionUntil = System.currentTimeMillis() + 5_000;
	}

	public static boolean pendingAccessorySearch() {
		return "Auction House".equals(pendingMarket()) && transitionAccessories;
	}

	MarketOverlay(ContainerScreen screen, String market) {
		super(screen, null);
		bazaar = market.equals("Bazaar");
		showInventory = !bazaar && screen.getTitle().getString().toLowerCase(Locale.ROOT).matches(".*(?:creat|list).*auction.*|auction creation");
		var connection = mc.getConnection();
		String title = screen.getTitle().getString().strip().toLowerCase(Locale.ROOT);
		if (categoryConnection != connection || title.matches("(?:co-op )?auction house")) {
			categoryConnection = connection;
			accessoriesSelected = false;
		}
		if (!bazaar && title.contains("accessories")) accessoriesSelected = true;
	}

	@Override
	protected void clickLiveSlot(int slot, int button, boolean shift) {
		if (slot < menu.getRowCount() * 9 && (button == 0 || button == 1)) {
			if (!bazaar) {
				for (int index = 0; index < menu.getRowCount() * 9; index++) {
					ItemStack stack = menu.getSlot(index).getItem();
					int icon = category(stack);
					if (icon < 2 || icon > 7) continue;
					if (ItemUtil.lore(stack).stream().anyMatch(line -> {
						String label = line.strip().toLowerCase(Locale.ROOT);
						return label.equals("selected") || label.equals("currently selected")
								|| label.startsWith("currently selected!");
					})) accessoriesSelected = icon == 4;
				}
				int clicked = category(menu.getSlot(slot).getItem());
				if (clicked >= 2 && clicked <= 7) accessoriesSelected = clicked == 4;
			}
			expectFollowUp(marketName());
			transitionAccessories = !bazaar && accessoriesSelected;
		}
		super.clickLiveSlot(slot, button, shift);
	}

	private static void icon(GuiGraphicsExtractor graphics, int index, int x, int y, int size) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, ICONS, x, y, index % 4 * 128, index / 4 * 128,
				size, size, 128, 128, 512, 512, 0xFFFFFFFF);
	}

	private int category(ItemStack stack) {
		String name = stack.getHoverName().getString().strip().toLowerCase(Locale.ROOT);
		return switch (name) {
			case "weapons" -> bazaar ? -1 : 2;
			case "armor" -> bazaar ? -1 : 3;
			case "accessories" -> bazaar ? -1 : 4;
			case "consumables" -> bazaar ? -1 : 5;
			case "blocks" -> bazaar ? -1 : 6;
			case "tools & misc", "tools & misc." -> bazaar ? -1 : 7;
			case "farming" -> bazaar ? 8 : -1;
			case "mining" -> bazaar ? 9 : -1;
			case "combat" -> bazaar ? 10 : -1;
			case "woods & fishes", "woods and fishes" -> bazaar ? 11 : -1;
			case "oddities" -> bazaar ? 12 : -1;
			case "search", "search items" -> 13;
			case "manage orders", "manage auctions", "your bids" -> 14;
			case "sell inventory now", "sell sacks now" -> 15;
			default -> -1;
		};
	}

	@Override
	public void extract(GuiGraphicsExtractor graphics, int mx, int my) {
		beginFrame(graphics, mx, my);
		int rows = menu.getRowCount();
		String rawTitle = screen.getTitle().getString();
		boolean auctionCreation = !bazaar && rawTitle.toLowerCase(Locale.ROOT).matches(".*(?:creat|list).*auction.*|auction creation");
		int cell = Math.clamp((graphics.guiHeight() - 50 - (showInventory ? 12 : 0)) / (rows + (showInventory ? 4 : 0)), 14, 30);
		int stride = Math.min(42, (graphics.guiWidth() - 24) / 9);
		int width = inventoryWidth(stride);
		int height = HEAD_H + rows * cell + 8;
		int x = (graphics.guiWidth() - width) / 2;
		int totalHeight = height + (showInventory ? 5 + inventoryHeight(cell) : 0);
		int y = Math.max(2, (graphics.guiHeight() - totalHeight) / 2);
		GlassKit.pane(graphics, x, y, width, height, GlassConfig.get().cornerRadius);
		String title = Glass.ellipsize(font, rawTitle, Math.max(20, (width - (auctionCreation ? 160 : 96)) * 3 / 4));
		drawHead(graphics, x, y, width, ItemStack.EMPTY, title, "");
		icon(graphics, bazaar ? 1 : 0, x + 7, y + 3, 21);
		Glass.button(graphics, font, x + width - 58, y + 5, 51, 15, "Vanilla", false,
				hovered(x + width - 58, y + 5, 51, 15) ? 1f : 0f);
		addHit(x + width - 58, y + 5, 51, 15).onClick((button, shift, ctrl) -> {
			if (button == 0) vanilla = true;
		});
		if (auctionCreation) {
			int buttonX = x + width - 124;
			Glass.button(graphics, font, buttonX, y + 5, 60, 15, "Select item", showInventory,
					hovered(buttonX, y + 5, 60, 15) ? 1f : 0f);
			addHit(buttonX, y + 5, 60, 15).onClick((button, shift, ctrl) -> {
				if (button == 0) showInventory = !showInventory;
			});
		}
		for (int slot = 0; slot < rows * 9; slot++) {
			ItemStack stack = menu.getSlot(slot).getItem();
			if (ItemUtil.isFiller(stack)) continue;
			int sx = x + 4 + slot % 9 * stride;
			int sy = y + HEAD_H + slot / 9 * cell;
			Glass.cell(graphics, sx, sy, stride - 2, cell - 2,
					hovered(sx, sy, stride - 2, cell - 2) ? 1f : 0f);
			if (seen[slot] != stack) {
				seen[slot] = stack;
				icons[slot] = category(stack);
			}
			int size = Math.min(stride - 4, cell - 4);
			int ix = sx + (stride - 2 - size) / 2;
			if (icons[slot] >= 0) icon(graphics, icons[slot], ix, sy + 1, size);
			else drawStack(graphics, stack, ix, sy + 1, size, false);
			addHit(sx, sy, stride - 2, cell - 2).slot(slot).tip(stack);
		}
		if (showInventory) drawInventoryCard(graphics, x, y + height + 5, cell, stride, new String[0]);
		endFrame(graphics, mx, my);
	}
}
