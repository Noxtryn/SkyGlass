package dev.skyglass.events;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.gui.Titles;
import dev.skyglass.util.Rx;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Chocolate Factory menu, made easier. A stray rabbit (it runs through the menu for a moment - "CLICK ME!", a Golden Rabbit) is framed
 * the moment it shows, with a sound and a title; the employee upgrade that gives the most chocolate per chocolate spent is framed as the best
 * one; beside the menu a card shows your chocolate, per second and per hour, the multiplier, the barn, the Time Tower and the best upgrade
 * with how long until you can afford it.
 *
 * <p>Lore formats follow the SkyHanni-REPO regexes (MIT): "Your Barn: 150/200 Rabbits", "Charges: 2/3", "Status: ACTIVE", "1,234 per
 * second", "Total Multiplier: 2.5x", employees "Rabbit Bro - [20] Supervisor" with their cost under "Cost".
 */
public final class ChocolateFactory {
	private ChocolateFactory() {
	}

	/** The employees and the chocolate per second one level of each gives (before the multiplier, which is the same for all). */
	private static final String[] EMPLOYEES = {"Bro", "Cousin", "Sis", "Daddy", "Granny", "Uncle", "Dog"};
	private static final Pattern EMPLOYEE = Pattern.compile("^Rabbit (Bro|Cousin|Sis|Daddy|Granny|Uncle|Dog) - \\[(\\d+)\\]");
	private static final Pattern COST = Pattern.compile("^([\\d,]+) Chocolate$");
	private static final Pattern PER_SECOND = Pattern.compile("^([\\d.,]+) per second$");
	private static final Pattern MULTIPLIER = Pattern.compile("^Total Multiplier: ([\\d.]+)x$");
	private static final Pattern BARN = Pattern.compile("^Your Barn: (\\d+)/(\\d+) Rabbits$");
	private static final Pattern CHARGES = Pattern.compile("^Charges: (\\d+)/(\\d+)$");
	private static final Pattern STATUS = Pattern.compile("^Status: (ACTIVE|INACTIVE)\\s*(.*)$");
	private static final Pattern NEXT_CHARGE = Pattern.compile("^Next Charge: (.+)$");
	private static final Pattern AMOUNT = Pattern.compile("^([\\d,]+) Chocolate$");

	private static AbstractContainerScreen<?> screen;
	private static AbstractContainerMenu readMenu;
	private static int readState = Integer.MIN_VALUE;
	// what the menu says
	private static long chocolate = -1;
	private static double perSecond = -1, multiplier = -1;
	private static int barn = -1, barnMax = -1, charges = -1, chargesMax = -1;
	private static String towerStatus = "", nextCharge = "";
	private static int bestSlot = -1;
	private static String bestName = "";
	private static long bestCost;
	private static final List<Integer> STRAYS = new ArrayList<>();
	private static final java.util.Set<Integer> ANNOUNCED = new java.util.HashSet<>();

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> {
			if (!(s instanceof AbstractContainerScreen<?> acs) || !s.getTitle().getString().equals("Chocolate Factory")) return;
			screen = acs;
			readState = Integer.MIN_VALUE;
			ScreenEvents.remove(s).register(sc -> {
				if (screen == acs) screen = null;
				ANNOUNCED.clear();
			});
		});
	}

	/** Drawn by the container screen after its items and before its tooltip, so a tooltip is never under the card. */
	public static void panel(net.minecraft.client.gui.screens.Screen s, GuiGraphicsExtractor g) {
		if (s == screen && GlassConfig.get().chocolateHelper) render(screen, g);
	}

	/** Reads the menu again when the server changed it. */
	private static void read(AbstractContainerMenu menu) {
		if (menu == readMenu && menu.getStateId() == readState) return;
		readMenu = menu;
		readState = menu.getStateId();
		STRAYS.clear();
		bestSlot = -1;
		bestName = "";
		bestCost = 0;
		double bestValue = 0;
		int top = Math.max(0, menu.slots.size() - 36);
		for (int i = 0; i < top; i++) {
			ItemStack st = menu.getSlot(i).getItem();
			if (st.isEmpty()) continue;
			String name = Rx.noCodes(st.getHoverName().getString()).strip();
			if (name.equals("CLICK ME!") || name.startsWith("Golden Rabbit - ") || name.startsWith("Golden Rabbit -")) {
				STRAYS.add(i);
				continue;
			}
			List<String> lore = ItemUtil.lore(st);
			Matcher em = EMPLOYEE.matcher(name);
			if (em.find()) { // an employee: what one more level gives, against what it costs
				long cost = costOf(lore);
				int k = 1 + java.util.Arrays.asList(EMPLOYEES).indexOf(em.group(1));
				if (cost > 0 && k > 0) {
					double value = k / (double) cost;
					if (value > bestValue) {
						bestValue = value;
						bestSlot = i;
						bestName = "Rabbit " + em.group(1);
						bestCost = cost;
					}
				}
				continue;
			}
			Matcher am = AMOUNT.matcher(name);
			if (am.matches()) chocolate = num(am.group(1)); // the big chocolate in the middle: its name is the amount
			for (String raw : lore) {
				String l = Rx.noCodes(raw).strip();
				Matcher m;
				if ((m = PER_SECOND.matcher(l)).matches()) perSecond = dbl(m.group(1));
				else if ((m = MULTIPLIER.matcher(l)).matches()) multiplier = dbl(m.group(1));
				else if ((m = BARN.matcher(l)).matches()) {
					barn = Integer.parseInt(m.group(1));
					barnMax = Integer.parseInt(m.group(2));
				} else if ((m = CHARGES.matcher(l)).matches()) {
					charges = Integer.parseInt(m.group(1));
					chargesMax = Integer.parseInt(m.group(2));
				} else if ((m = STATUS.matcher(l)).matches()) towerStatus = m.group(1).equals("ACTIVE") ? "active " + m.group(2).strip() : "inactive";
				else if ((m = NEXT_CHARGE.matcher(l)).matches()) nextCharge = m.group(1).strip();
			}
		}
		// a stray that just ran in: say so once
		for (int s : STRAYS) {
			if (ANNOUNCED.add(s)) {
				if (GlassConfig.get().chocolateStray) {
					Titles.showInstant("STRAY RABBIT", "click it before it runs off", 0xFFD24A);
					Minecraft mc = Minecraft.getInstance();
					if (mc.player != null) mc.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1f, 1.6f);
				}
			}
		}
		ANNOUNCED.retainAll(STRAYS);
	}

	/** What an upgrade costs: the chocolate on the line after "Cost". */
	private static long costOf(List<String> lore) {
		for (int i = 0; i + 1 < lore.size(); i++) {
			if (!Rx.noCodes(lore.get(i)).strip().equals("Cost")) continue;
			Matcher m = COST.matcher(Rx.noCodes(lore.get(i + 1)).strip());
			if (m.matches()) return num(m.group(1));
		}
		return -1;
	}

	private static void render(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
		read(s.getMenu());
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		GlassConfig cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		int[] box = s instanceof GlassContainers.Access a ? a.skyglass$box() : new int[] {(s.width - 176) / 2, (s.height - 222) / 2, 176, 222};
		// the frames on the slots: strays pulse gold, the best upgrade green
		float pulse = dev.skyglass.gui.Fx.light() ? 0.55f + 0.45f * (float) Math.sin(now / 140.0) : 1f;
		Glass.begin();
		try {
			if (cfg.chocolateStray) for (int i : STRAYS) frame(g, s, box, i, Glass.argb((int) (0xFF * pulse), 0xFFD24A));
			if (bestSlot >= 0) frame(g, s, box, bestSlot, 0xE06BE68A);
		} finally {
			Glass.end(g);
		}
		if (bestSlot >= 0) {
			Slot sl = s.getMenu().getSlot(bestSlot);
			g.pose().pushMatrix();
			g.pose().translate(box[0] + sl.x + 8, box[1] + sl.y - 4);
			g.pose().scale(0.55f, 0.55f);
			String b = "BEST";
			g.text(font, b, -font.width(b) / 2, 0, 0xFF6BE68A, true);
			g.pose().popMatrix();
		}
		// the card beside the menu
		List<String[]> rows = new ArrayList<>(); // label, value, colour
		if (chocolate >= 0) rows.add(new String[] {"Chocolate", Prices.fmt(chocolate), "FFC07A"});
		if (perSecond >= 0) {
			rows.add(new String[] {"Per second", fmt(perSecond), "FFFFFF"});
			rows.add(new String[] {"Per hour", Prices.fmt(perSecond * 3600), "FFFFFF"});
		}
		if (multiplier > 0) rows.add(new String[] {"Multiplier", String.format(Locale.ROOT, "%.3fx", multiplier), "C9D3E3"});
		if (barn >= 0) rows.add(new String[] {"Barn", barn + " / " + barnMax, barn >= barnMax - 2 ? "FF6A5C" : barn >= barnMax * 0.9 ? "FFB454" : "6BE68A"});
		if (charges >= 0) rows.add(new String[] {"Time Tower", charges + "/" + chargesMax + (towerStatus.isEmpty() ? "" : "  " + towerStatus), charges >= chargesMax ? "FFB454" : "C9D3E3"});
		if (!nextCharge.isEmpty() && charges >= 0 && charges < chargesMax) rows.add(new String[] {"Next charge", nextCharge, "9CA8BC"});
		if (bestSlot >= 0) {
			rows.add(new String[] {"Best upgrade", bestName, "6BE68A"});
			String when = chocolate >= bestCost ? "now" : perSecond > 0 ? "in " + dev.skyglass.board.Rates.duration((long) ((bestCost - chocolate) / perSecond * 1000)) : "";
			rows.add(new String[] {"Costs", Prices.fmt(bestCost) + (when.isEmpty() ? "" : "  ·  " + when), chocolate >= bestCost ? "6BE68A" : "C9D3E3"});
		}
		if (rows.isEmpty()) return;
		int w = 168, rowH = 11, h = 24 + rows.size() * rowH + 4;
		int x = box[0] + box[2] + 6;
		if (x + w > s.width - 2) x = box[0] - w - 6;
		if (x < 2) return;
		int y = Math.max(4, Math.min(box[1], s.height - h - 4));
		dev.skyglass.gui.GlassKit.pane(g, x, y, w, h, Math.max(4, cfg.cornerRadius));
		g.item(new ItemStack(Items.COCOA_BEANS), x + 5, y + 4);
		g.text(font, "Chocolate Factory", x + 24, y + 8, 0xFFFFC07A, true);
		Glass.rect(g, x + 6, y + 21, x + w - 6, y + 22, 0x22FFFFFF);
		int ry = y + 26;
		for (String[] r : rows) {
			g.text(font, r[0], x + 7, ry, 0xFF9CA8BC, true);
			String v = Glass.ellipsize(font, r[1], w - 14 - font.width(r[0]) - 6);
			g.text(font, v, x + w - 7 - font.width(v), ry, 0xFF000000 | Integer.parseInt(r[2], 16), true);
			ry += rowH;
		}
	}

	private static void frame(GuiGraphicsExtractor g, AbstractContainerScreen<?> s, int[] box, int slot, int color) {
		if (slot < 0 || slot >= s.getMenu().slots.size()) return;
		Slot sl = s.getMenu().getSlot(slot);
		int x = box[0] + sl.x - 1, y = box[1] + sl.y - 1;
		Glass.outline(g, x, y, 18, 18, 3, color);
		Glass.outline(g, x - 1, y - 1, 20, 20, 4, Glass.mulAlpha(color, 0.45f));
	}

	private static String fmt(double v) {
		return v >= 1000 ? Prices.fmt(v) : String.format(Locale.ROOT, v == Math.floor(v) ? "%.0f" : "%.1f", v);
	}

	private static long num(String s) {
		try {
			return Long.parseLong(s.replace(",", ""));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static double dbl(String s) {
		try {
			return Double.parseDouble(s.replace(",", ""));
		} catch (NumberFormatException e) {
			return -1;
		}
	}
}
