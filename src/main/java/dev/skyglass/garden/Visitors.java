package dev.skyglass.garden;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Titles;
import dev.skyglass.util.Rx;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/**
 * Garden visitors: a title when one arrives, and in a visitor's menu a card beside it with what the offer costs - every required item at
 * its Bazaar price - and what the copper is worth then (coins per copper), so a bad offer is seen at a glance.
 * <p>
 * 1.58, in place (no card): the "Accept Offer" button's tooltip says what you have of every item it asks for (sacks, storage pages,
 * inventory - never the Bazaar), and an offer with a rare reward gets a gold frame while its "Refuse Offer" button takes no click
 * (hold Ctrl to refuse anyway). It only ever stops a click of yours. On an Ironman profile the cost card is left out: the stock lines
 * say what counts there.
 */
public final class Visitors {
	private Visitors() {
	}

	/** Hypixel's line (1.56.29): no ":" or ">" in the name, so a player's chat ("Name: ...", "Party > ...") never calls a visitor. */
	private static final Pattern ARRIVED = Pattern.compile("^([^:>\\[\\]]{2,40}) has arrived on your Garden!$");
	private static final Pattern ITEM = Pattern.compile("^(.+?)(?: x(\\d[\\d,]*))?$");
	private static final Pattern COPPER = Pattern.compile("\\+(\\d[\\d,]*) Copper");
	private static final long REREAD_MS = 5000;

	private record Need(String name, long count, double price) {
	}

	/** What an "Accept Offer" button says: the items it asks for ({name, count}), the copper, and a rare reward's name (or null). */
	private record Parsed(List<Object[]> needs, long copper, String rare) {
	}

	/**
	 * The rewards that are worth a second look before refusing (game facts, by the name in the button's "Rewards" list, lower case).
	 * A reward that is not listed is simply not framed.
	 */
	private static final String[] RARE = {"flowering bouquet", "overgrown grass", "green bandana", "dedication iv", "music rune", "space helmet",
			"copper dye", "jungle key", "fruit bowl"};
	/** Visitors whose words matter (a riddle, a quest): their lines are never hidden. */
	private static final Set<String> TALK_KEPT = Set.of("beth", "maeve", "spaceman");
	/** The visitors that arrived while you were there (lower case); the tab list's "Visitors" widget names the others. */
	private static final Set<String> ARRIVALS = new java.util.HashSet<>();

	/** A button of a visitor's menu as read once: 0 no button, 1 Accept Offer, 2 Refuse Offer. The stock lines follow the stock's version. */
	private static final class Tip {
		final int kind;
		final Parsed offer;
		int version = Integer.MIN_VALUE;
		List<Component> stock = List.of();

		Tip(int kind, Parsed offer) {
			this.kind = kind;
			this.offer = offer;
		}
	}

	private static final Tip NO_TIP = new Tip(0, null);
	private static final Map<ItemStack, Tip> TIPS = new WeakHashMap<>();
	private static Screen menuScreen;
	private static boolean menuGarden;
	private static int rareState = Integer.MIN_VALUE;
	private static boolean rareNow;
	private static long notedAt;

	/** What one visitor's menu shows, read once per state of the menu (and every few seconds, for new prices) - not every frame. */
	private static final class Offer {
		int state = Integer.MIN_VALUE;
		long readAt;
		List<String[]> rows = List.of();
		int needs, width, valueColor;
	}

	private static Map<String, String> byName = new HashMap<>();
	private static int namesSize = -1;

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			try {
				String text = message.getString();
				if (!text.contains("has arrived")) return; // most lines: no regular expression
				Matcher m = ARRIVED.matcher(Rx.noCodes(text).trim());
				if (!m.matches()) return;
				if (ARRIVALS.size() > 200) ARRIVALS.clear();
				ARRIVALS.add(m.group(1).trim().toLowerCase(Locale.ROOT)); // for the chat filter, whatever the title's switch says
				if (GlassConfig.get().visitorHelper) Titles.show("VISITOR", m.group(1), 0x5BEA6A);
			} catch (RuntimeException e) {
				dev.skyglass.combat.Alerts.chatError(e); // never out of the chat packet's handler (1.56.29)
			}
		});
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			// visitors are only in the Garden: no other menu is looked at (their menus are named after the visitor, so not by title)
			if (!(screen instanceof AbstractContainerScreen<?> cs) || BoardReader.island() != Island.GARDEN) return;
			Offer offer = new Offer();
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (!GlassConfig.get().visitorHelper || mc.player == null) return;
				// Ironman: what an NPC would pay says nothing about an offer - the stock lines in the button's tooltip do (1.58)
				if (GlassConfig.get().ironman() && GlassConfig.get().visitorStock) return;
				int state = cs.getMenu().getStateId();
				long now = System.currentTimeMillis();
				if (state != offer.state || now - offer.readAt > REREAD_MS) read(mc, cs, offer, state, now);
				List<String[]> rows = offer.rows;
				if (rows.isEmpty()) return;
				Font font = mc.font;
				int wd = offer.width;
				int ht = 22 + rows.size() * 11;
				int x = Math.min(s.width - wd - 4, s.width / 2 + 96), y = Math.max(4, s.height / 2 - 84);
				GlassKit.pane(g, x, y, wd, ht, GlassConfig.get().cornerRadius);
				Glass.text(g, font, "Visitor offer", x + 8, y + 6, 0xFF000000 | Glass.lighten(GlassConfig.get().accent, 0.3f));
				int ry = y + 19;
				for (int i = 0; i < rows.size(); i++) {
					String[] r = rows.get(i);
					boolean sum = i >= offer.needs;
					Glass.text(g, font, r[0], x + 8, ry, sum ? 0xFFFFFFFF : 0xFFC8D2E4);
					Glass.text(g, font, r[1], x + wd - 8 - font.width(r[1]), ry, r[0].startsWith("Coins") ? offer.valueColor : 0xFFFFC94A);
					ry += 11;
				}
			});
		});
		ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
			GlassConfig cfg = GlassConfig.get();
			if (!cfg.visitorStock && !cfg.visitorRareGuard || BoardReader.island() != Island.GARDEN) return;
			Tip t = tip(stack);
			if (t.kind == 0) return;
			if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("tip.garden.Visitors");
			if (t.kind == 2) {
				if (cfg.visitorRareGuard && rareOpen(Minecraft.getInstance().gui.screen()))
					lines.add(Component.literal("◆ Rare reward - hold Ctrl to refuse").withStyle(ChatFormatting.GOLD));
				return;
			}
			if (cfg.visitorRareGuard && t.offer.rare() != null)
				lines.add(Component.literal("★ Rare reward: " + t.offer.rare()).withStyle(ChatFormatting.GOLD));
			if (!cfg.visitorStock) return;
			int v = dev.skyglass.planner.Stock.version();
			if (v != t.version) { // built again only when what you have changed
				t.version = v;
				t.stock = stockLines(t.offer.needs());
			}
			if (t.stock.isEmpty()) return;
			lines.add(Component.empty());
			lines.addAll(t.stock);
		});
	}

	/** What this stack is in a visitor's menu, read once per stack. */
	private static Tip tip(ItemStack stack) {
		Tip t = TIPS.get(stack);
		if (t == null) {
			String name = Rx.noCodes(stack.getHoverName().getString()).trim();
			Parsed p = name.equals("Accept Offer") ? parse(stack) : null;
			t = p != null ? new Tip(1, p) : name.equals("Refuse Offer") ? new Tip(2, null) : NO_TIP;
			TIPS.put(stack, t);
		}
		return t;
	}

	/** The "Items Required" and "Rewards" lists of an Accept Offer button, or null when it asks for nothing readable. */
	private static Parsed parse(ItemStack button) {
		ItemLore lore = button.get(DataComponents.LORE);
		if (lore == null) return null;
		List<Object[]> needs = new ArrayList<>();
		long copper = 0;
		String rare = null;
		int part = 0; // 1 = required items, 2 = rewards
		for (Component line : lore.lines()) {
			String t = Rx.noCodes(line.getString()).trim();
			if (t.startsWith("Items Required")) part = 1;
			else if (t.startsWith("Rewards")) part = 2;
			else if (t.isEmpty()) part = part == 1 ? 0 : part;
			else if (part == 1) {
				Matcher m = ITEM.matcher(t);
				if (m.matches()) needs.add(new Object[] {m.group(1), m.group(2) == null ? 1L : Long.parseLong(m.group(2).replace(",", ""))});
			} else if (part == 2) {
				Matcher m = COPPER.matcher(t);
				if (m.find()) copper = Long.parseLong(m.group(1).replace(",", ""));
				else if (rare == null) {
					String low = t.toLowerCase(Locale.ROOT);
					for (String r : RARE) {
						if (low.contains(r)) {
							rare = t.startsWith("+") ? t.substring(1).trim() : t;
							break;
						}
					}
				}
			}
		}
		return needs.isEmpty() ? null : new Parsed(needs, copper, rare);
	}

	/**
	 * "✔ Wheat  have 12k" in green, "✘ Wheat  have 800 / 2,400" in red, "craftable" when a recipe makes it from what you have, and for
	 * more than a stack "37 stacks + 32" - from the sacks, storage pages and inventory SkyGlass has seen (planner/Stock).
	 */
	private static List<Component> stockLines(List<Object[]> needs) {
		List<Component> out = new ArrayList<>();
		out.add(Component.literal("Your stock").withStyle(ChatFormatting.GRAY));
		for (Object[] n : needs) {
			String name = (String) n[0];
			long count = (Long) n[1];
			String id = idOf(name);
			if (id == null) {
				out.add(Component.literal(" ? " + name).withStyle(ChatFormatting.DARK_GRAY));
				continue;
			}
			long have = dev.skyglass.planner.Stock.seen(id);
			boolean ok = have >= count;
			MutableComponent l = Component.literal((ok ? " ✔ " : " ✘ ") + name).withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED)
					.append(Component.literal("  have " + amount(have) + (ok ? "" : " / " + amount(count))).withStyle(ChatFormatting.GRAY));
			if (!ok && dev.skyglass.planner.Stock.makeable().contains(id)) l.append(Component.literal(" · craftable").withStyle(ChatFormatting.YELLOW));
			if (count > 64) l.append(Component.literal("  " + count / 64 + (count / 64 == 1 ? " stack" : " stacks") + (count % 64 > 0 ? " + " + count % 64 : ""))
					.withStyle(ChatFormatting.DARK_GRAY));
			out.add(l);
		}
		return out;
	}

	private static String amount(long n) {
		return n < 10_000 ? String.format(Locale.ROOT, "%,d", n) : Prices.fmt(n);
	}

	/** Whether the open visitor menu's offer has a rare reward - worked out once per state of the menu. */
	private static boolean rareOpen(Screen s) {
		if (!(s instanceof AbstractContainerScreen<?> cs)) return false;
		if (s != menuScreen) {
			menuScreen = s;
			menuGarden = BoardReader.island() == Island.GARDEN;
			rareState = Integer.MIN_VALUE;
		}
		if (!menuGarden) return false;
		int state = cs.getMenu().getStateId();
		if (state != rareState) {
			rareState = state;
			rareNow = false;
			for (Slot slot : cs.getMenu().slots) {
				if (slot.container instanceof Inventory || !slot.hasItem()) continue;
				Tip t = tip(slot.getItem());
				if (t.kind == 1 && t.offer.rare() != null) {
					rareNow = true;
					break;
				}
			}
		}
		return rareNow;
	}

	/** Your click on "Refuse Offer" is not sent while the offer has a rare reward and Ctrl is not held. Says once in a while why. */
	public static boolean blocks(Screen s, Slot slot) {
		if (slot == null || !slot.hasItem() || slot.container instanceof Inventory || !GlassConfig.get().visitorRareGuard) return false;
		if (!rareOpen(s) || tip(slot.getItem()).kind != 2) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.hasControlDown()) return false;
		long now = System.currentTimeMillis();
		if (now - notedAt > 1500) {
			notedAt = now;
			mc.gui.hud.setOverlayMessage(Component.literal("◆ Rare reward - not refused (hold Ctrl to refuse)"), false);
		}
		return true;
	}

	/** A gold frame around the Accept Offer button of an offer with a rare reward, a red one around its Refuse Offer button. */
	public static void paint(GuiGraphicsExtractor g, Screen s, Slot slot) {
		if (slot.container instanceof Inventory || !GlassConfig.get().visitorRareGuard || !rareOpen(s)) return;
		int kind = tip(slot.getItem()).kind;
		if (kind == 0) return;
		int c = kind == 1 ? 0xFFFFC94A : 0xFFFF6A5C;
		Glass.begin(); // one element
		try {
			Glass.rect(g, slot.x - 1, slot.y - 1, slot.x + 17, slot.y, c);
			Glass.rect(g, slot.x - 1, slot.y + 16, slot.x + 17, slot.y + 17, c);
			Glass.rect(g, slot.x - 1, slot.y, slot.x, slot.y + 16, c);
			Glass.rect(g, slot.x + 16, slot.y, slot.x + 17, slot.y + 16, c);
		} finally {
			Glass.end(g);
		}
	}

	/**
	 * Whether an "[NPC] Name: ..." line is a visitor's small talk: the name is a visitor of yours (it arrived while you were there, or the
	 * tab list names it) and not one whose words matter. Any other NPC's line stays.
	 */
	public static boolean talk(String npc) {
		String n = npc.trim().toLowerCase(Locale.ROOT);
		if (n.isEmpty() || TALK_KEPT.contains(n)) return false;
		if (ARRIVALS.contains(n)) return true;
		dev.skyglass.board.TabInfo tab = BoardReader.tab();
		if (tab == null) return false;
		for (String l : tab.lines("visitors")) if (l.trim().toLowerCase(Locale.ROOT).startsWith(n)) return true;
		return false;
	}

	/** The offer of the menu (its "Accept Offer" button): every item with its price, the cost, the copper - once per state of the menu. */
	private static void read(Minecraft mc, AbstractContainerScreen<?> cs, Offer o, int state, long now) {
		o.state = state;
		o.readAt = now;
		o.rows = List.of();
		ItemStack button = null;
		for (Slot slot : cs.getMenu().slots) {
			if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
			if (Rx.noCodes(slot.getItem().getHoverName().getString()).trim().equals("Accept Offer")) {
				button = slot.getItem();
				break;
			}
		}
		if (button == null) return;
		Parsed p = parse(button);
		if (p == null) return;
		List<Need> needs = new ArrayList<>();
		for (Object[] n : p.needs()) needs.add(new Need((String) n[0], (Long) n[1], price((String) n[0])));
		long copper = p.copper();
		Font font = mc.font;
		List<String[]> rows = new ArrayList<>();
		double total = 0;
		boolean unknown = false;
		for (Need n : needs) {
			double cost = n.price() * n.count();
			if (n.price() <= 0) unknown = true;
			total += cost;
			rows.add(new String[] {String.format(Locale.ROOT, "%,d", n.count()) + "x " + n.name(), n.price() > 0 ? Prices.fmt(cost) : "?"});
		}
		rows.add(new String[] {"Cost", Prices.fmt(total) + (unknown ? " + ?" : "")});
		if (copper > 0) {
			rows.add(new String[] {"Copper", "+" + copper});
			rows.add(new String[] {"Coins per copper", Prices.fmt(total / copper)});
		}
		int wd = 60;
		for (String[] r : rows) wd = Math.max(wd, font.width(r[0]) + font.width(r[1]) + 26);
		o.needs = needs.size();
		o.width = wd;
		o.valueColor = perCopperColor(total / Math.max(1, copper));
		o.rows = rows;
	}

	/** Cheap copper is green, dear copper red. */
	private static int perCopperColor(double v) {
		return v <= 3000 ? 0xFF5BEA6A : v <= 8000 ? 0xFFFFC94A : 0xFFFF6B6B;
	}

	/** The id of an item by its name (a symbol or glyph in front of the name does not matter), or null. */
	public static String idOf(String name) {
		price(name);
		String id = byName.get(dev.skyglass.data.Icons.clean(name).toLowerCase(Locale.ROOT));
		return id != null ? id : dev.skyglass.data.Icons.idOf(name);
	}

	public static double price(String name) {
		Map<String, String> names = Prices.names();
		if (names.size() != namesSize) {
			Map<String, String> rev = new HashMap<>();
			for (Map.Entry<String, String> e : names.entrySet()) rev.putIfAbsent(dev.skyglass.data.Icons.clean(e.getValue()).toLowerCase(Locale.ROOT), e.getKey());
			byName = rev;
			namesSize = names.size();
		}
		String id = byName.get(dev.skyglass.data.Icons.clean(name).toLowerCase(Locale.ROOT));
		return id == null ? 0 : dev.skyglass.data.ItemValue.unit(id); // 1.57.0: on Ironman what the NPC pays, not the Bazaar
	}
}
