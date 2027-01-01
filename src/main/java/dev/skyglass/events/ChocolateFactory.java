package dev.skyglass.events;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Rates;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.gui.Titles;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Widget;
import dev.skyglass.util.Num;
import dev.skyglass.util.Rx;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The Chocolate Factory, made easier (1.42, everything SkyHanni's helper shows since 15.12.2026 - its feature list, SkyGlass's own code).
 * <ul>
 * <li><b>Frames</b>: every upgrade you can pay for green, the best of them brighter; a star on the one that pays for itself first, amber while you
 * still save for it. A stray rabbit pulses gold with a sound and a title, a nearly full barn is red, a Time Tower with all its charges and a full
 * Hitman amber, unclaimed milestones blue. Each employee and upgrade shows its level.</li>
 * <li><b>In the tooltip</b> of an upgrade: the chocolate per second it brings, when it has paid for itself, when you can afford it.</li>
 * <li><b>The card beside the menu</b>: chocolate, production, prestige, barn, Time Tower, Hitman, strays, your rank and the best upgrade.</li>
 * <li><b>Titles</b> while you play: the Time Tower ends in a minute, all its charges are there - and, when switched on, the next upgrade.</li>
 * <li><b>Keys 1 to 7</b> (off unless chosen): one press, one click on that employee - a key held down does nothing more.</li>
 * <li><b>Hoppity's Collection and the milestones</b>: rabbits you lack and what is ready to claim.</li>
 * </ul>
 * What the menu says is read by {@link FactoryState}, only when the server changed it.
 */
public final class ChocolateFactory {
	private ChocolateFactory() {
	}

	private static final int GREEN = 0x6BE68A, GOLD = 0xFFD24A, AMBER = 0xFFB454, RED = 0xFF6A5C, BLUE = 0x6CB8FF, CHOCOLATE = 0xFFC07A;

	private static AbstractContainerScreen<?> screen;
	private static AbstractContainerMenu readMenu;
	private static int readState = Integer.MIN_VALUE;
	private static FactoryState state = new FactoryState();
	/** The upgrades by the item they stand on, for their tooltip. */
	private static final Map<ItemStack, FactoryState.Upgrade> BY_ITEM = new IdentityHashMap<>();
	private static final Set<Integer> ANNOUNCED = new HashSet<>(), COUNTED = new HashSet<>();
	private static int straysCaught;
	private static long strayChocolate;
	private static Widget card;
	private static long builtAt;

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> {
			if (!(s instanceof AbstractContainerScreen<?> acs) || !Rx.noCodes(s.getTitle().getString()).strip().equals("Chocolate Factory")) return;
			screen = acs;
			readState = Integer.MIN_VALUE;
			card = null;
			ScreenEvents.afterTick(s).register(sc -> {
				if (held != 0 && !dev.skyglass.util.Mc.keyDown(held)) held = 0;
			});
			ScreenEvents.remove(s).register(sc -> {
				if (screen == acs) screen = null;
				ANNOUNCED.clear();
				COUNTED.clear();
				BY_ITEM.clear();
				readMenu = null;
				held = 0;
			});
		});
		ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
			FactoryState.Upgrade u = screen == null || !GlassConfig.get().chocolateHelper ? null : BY_ITEM.get(stack);
			if (u == null) return;
			lines.add(Component.empty());
			if (u.gain() > 0) {
				lines.add(line("Brings ", "+" + amount(u.gain()) + " Chocolate per second", ChatFormatting.GOLD));
				lines.add(line("Pays for itself in ", Rates.duration((long) (u.payback() * 1000)), u == state.best ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
			}
			long wait = state.until(u.cost());
			if (wait > 0) lines.add(line("You can afford it in ", Rates.duration(wait), ChatFormatting.AQUA));
			if (u == state.best) lines.add(Component.literal("★ The best upgrade right now").withStyle(ChatFormatting.GREEN));
		});
		Beat.end("events.ChocolateFactory", ChocolateFactory::remind);
	}

	private static Component line(String label, String value, ChatFormatting color) {
		return Component.literal(label).withStyle(ChatFormatting.GRAY).append(Component.literal(value).withStyle(color));
	}

	/** Drawn by the container screen after its items and before its tooltip, so a tooltip is never under the card. */
	public static void panel(Screen s, GuiGraphicsExtractor g) {
		if (s != screen || s == null) return;
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.chocolateHelper && !cfg.chocolateStray && !cfg.chocolateTower) return;
		read(screen.getMenu());
		render(screen, g, cfg);
	}

	/** Reads the menu again when the server changed it. */
	private static void read(AbstractContainerMenu menu) {
		if (menu == readMenu && menu.getStateId() == readState) return;
		readMenu = menu;
		readState = menu.getStateId();
		List<FactoryState.Item> items = new ArrayList<>();
		int top = Math.max(0, menu.slots.size() - 36);
		for (int i = 0; i < top; i++) {
			ItemStack st = menu.getSlot(i).getItem();
			if (!st.isEmpty()) items.add(new FactoryState.Item(i, st.getHoverName().getString(), ItemUtil.lore(st)));
		}
		state = FactoryState.read(items);
		BY_ITEM.clear();
		for (FactoryState.Upgrade u : state.upgrades) BY_ITEM.put(menu.getSlot(u.slot()).getItem(), u);
		card = null;
		for (FactoryState.Caught c : state.caught) {
			if (!COUNTED.add(c.slot())) continue;
			straysCaught++;
			strayChocolate += c.chocolate();
		}
		COUNTED.removeIf(slot -> state.caught.stream().noneMatch(c -> c.slot() == slot));
		// a stray that just ran in: say so once
		for (int s : state.strays) {
			if (!ANNOUNCED.add(s) || !GlassConfig.get().chocolateStray) continue;
			boolean golden = state.golden.contains(s);
			Titles.act(golden ? "GOLDEN RABBIT" : "STRAY RABBIT", "click it before it runs off", golden ? 0xFFAA00 : GOLD);
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) dev.skyglass.sound.Tones.play(golden ? SoundEvents.PLAYER_LEVELUP : SoundEvents.NOTE_BLOCK_PLING.value(), 1f, 1.6f);
		}
		ANNOUNCED.retainAll(state.strays);
		plan(System.currentTimeMillis());
	}

	// ------------------------------------------------------------------------------------------------ frames and card

	private static void render(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, GlassConfig cfg) {
		Font font = Minecraft.getInstance().font;
		long now = System.currentTimeMillis();
		int[] box = s instanceof GlassContainers.Access a ? a.skyglass$box() : new int[] {(s.width - 176) / 2, (s.height - 222) / 2, 176, 222};
		FactoryState f = state;
		float pulse = Fx.light() ? 0.55f + 0.45f * (float) Math.sin(now / 140.0) : 1f;
		Glass.begin();
		try {
			if (cfg.chocolateHelper) {
				for (FactoryState.Upgrade u : f.upgrades) {
					if (u == f.bestNow) frame(g, s, box, u.slot(), GREEN, 1f, 0x48);
					else if (u == f.best) frame(g, s, box, u.slot(), AMBER, 0.9f, 0x20);
					else if (u.cost() <= f.chocolate) frame(g, s, box, u.slot(), GREEN, 0.5f, 0x18);
				}
				if (barnLow(f)) frame(g, s, box, f.barnSlot, RED, 1f, 0x40);
				if (!f.towerActive && f.charges > 0 && f.charges >= f.chargesMax) frame(g, s, box, f.towerSlot, AMBER, 1f, 0x40);
				if (f.eggSlots > 0 && f.eggs >= f.eggSlots) frame(g, s, box, f.hitmanSlot, AMBER, 1f, 0x40);
				for (int i : f.claims) frame(g, s, box, i, BLUE, 1f, 0x40);
			}
			if (cfg.chocolateStray) for (int i : f.strays) frame(g, s, box, i, GOLD, pulse, 0x60);
		} finally {
			Glass.end(g);
		}
		if (!cfg.chocolateHelper) return;
		for (int[] l : f.levels) {
			if (l[1] <= 0) continue;
			Slot sl = s.getMenu().getSlot(l[0]);
			String t = String.valueOf(l[1]);
			g.text(font, t, box[0] + sl.x + 17 - font.width(t), box[1] + sl.y + 9, 0xFFFFFFFF, true);
		}
		if (f.best != null) {
			Slot sl = s.getMenu().getSlot(f.best.slot());
			g.text(font, "★", box[0] + sl.x - 1, box[1] + sl.y - 2, 0xFF000000 | (f.best == f.bestNow ? GREEN : GOLD), true);
		}
		if (card == null || now - builtAt > 1000) {
			builtAt = now;
			card = card(f).layout(font);
		}
		if (card.isEmpty()) return;
		int x = box[0] + box[2] + 8;
		if (x + card.width > s.width - 4) x = box[0] - 8 - card.width;
		if (x >= 4) card.draw(g, font, x, Math.max(4, Math.min(box[1], s.height - card.height() - 4)));
	}

	private static boolean barnLow(FactoryState f) {
		return f.barnMax > 0 && f.barn >= f.barnMax - 2;
	}

	private static Widget card(FactoryState f) {
		Widget w = Widget.of("chocolatefactory", Signs.CHOCOLATE, CHOCOLATE, "Chocolate Factory", 178);
		if (f.chocolate >= 0) w.hero(Prices.fmt(f.chocolate), "chocolate").heroColor(0xFF000000 | CHOCOLATE);
		if (f.perSecond >= 0) {
			w.row("Per second", amount(f.perSecond), f.multiplier > 0 ? String.format(Locale.ROOT, "%.2fx", f.multiplier) : "").sign(Signs.UP);
			w.row("Per hour", Prices.fmt(f.perSecond * 3600), Prices.fmt(f.perSecond * 86_400) + "/day").sign(Signs.CLOCK);
		}
		if (f.allTime >= 0) w.row("All time", Prices.fmt(f.allTime), f.place).sign(Signs.TROPHY);
		if (f.max > 0 && f.chocolate >= 0 && f.until(f.max) >= 0 && f.until(f.max) < 86_400_000L) {
			w.row("Factory full", f.chocolate >= f.max ? "now" : "in " + Rates.duration(f.until(f.max))).sign(Signs.BELL, Hues.BAD);
		}
		if (f.prestigeNeeds > 0 && f.prestige >= 0) {
			long left = Math.max(0, f.prestigeNeeds - f.prestige);
			String when = left == 0 ? "ready" : f.perSecond > 0 ? Rates.duration((long) (left / f.perSecond * 1000)) : "";
			w.bar(null, "Prestige", 0xFFFFFFFF, Prices.fmt(f.prestige) + "/" + Prices.fmt(f.prestigeNeeds), when, (float) Math.min(1, f.prestige / (double) f.prestigeNeeds), 0xFF7EC0).sign(Signs.STAR);
		}
		if (f.barn >= 0) {
			w.row(null, "Barn", 0xFFFFFFFF, f.barn + "/" + f.barnMax, "", 0xFF000000 | (barnLow(f) ? RED : f.barn >= f.barnMax * 0.9 ? AMBER : GREEN)).sign(Signs.HOME);
		}
		if (f.charges >= 0) {
			String right = f.towerActive ? f.towerLeft > 0 ? "runs " + Rates.duration(f.towerLeft) : "runs" : f.charges < f.chargesMax && f.nextCharge > 0 ? "next " + Rates.duration(f.nextCharge) : "";
			w.row(null, "Time Tower", 0xFFFFFFFF, f.charges + "/" + f.chargesMax, right, 0xFF000000 | (f.towerActive ? GREEN : f.charges >= f.chargesMax ? AMBER : 0xFFFFFF)).sign(Signs.HOURGLASS);
		}
		if (f.eggs >= 0 && f.eggSlots > 0) {
			w.row(null, "Hitman", 0xFFFFFFFF, f.eggs + "/" + f.eggSlots, f.eggsFull.isEmpty() ? "" : "full in " + f.eggsFull, 0xFF000000 | (f.eggs >= f.eggSlots ? AMBER : 0xFFFFFF)).sign(Signs.HOPPITY_EGG);
		}
		if (straysCaught > 0) w.row("Strays", String.valueOf(straysCaught), strayChocolate > 0 ? "+" + Prices.fmt(strayChocolate) : "").sign(Signs.HOPPITY_RABBIT);
		if (f.best != null) {
			w.band(Signs.STAR, "Best upgrade", GREEN);
			upgrade(w, f, f.best, f.best == f.bestNow);
			if (f.bestNow != null && f.bestNow != f.best) upgrade(w, f, f.bestNow, true);
		}
		return w;
	}

	/** "Rabbit Uncle 41   3.0M   in 12m", and under it when it has paid for itself. */
	private static void upgrade(Widget w, FactoryState f, FactoryState.Upgrade u, boolean now) {
		long wait = f.until(u.cost());
		String name = u.name() + " " + (u.level() + 1);
		w.row(null, name, 0xFFFFFFFF, Prices.fmt(u.cost()), now ? "now" : wait > 0 ? "in " + Rates.duration(wait) : "", 0xFF000000 | (now ? GREEN : AMBER)).sign(Signs.UP);
		w.row("Pays for itself", Rates.duration((long) (u.payback() * 1000)), "+" + amount(u.gain()) + "/s").sign(Signs.CLOCK);
	}

	private static String amount(double v) {
		return v >= 10_000 ? Prices.fmt(v) : v >= 100 || v == Math.floor(v) ? Num.grouped(Math.round(v)) : String.format(Locale.ROOT, v >= 1 ? "%.1f" : "%.2f", v);
	}

	private static void frame(GuiGraphicsExtractor g, AbstractContainerScreen<?> s, int[] box, int slot, int rgb, float strength, int fill) {
		if (slot < 0 || slot >= s.getMenu().slots.size()) return;
		Slot sl = s.getMenu().getSlot(slot);
		int x = box[0] + sl.x - 1, y = box[1] + sl.y - 1;
		Glass.round(g, x, y, 18, 18, 3, Glass.argb((int) (fill * strength), rgb));
		Glass.outline(g, x, y, 18, 18, 3, Glass.argb((int) (0xFF * strength), rgb));
	}

	// ------------------------------------------------------------------------------------------------ keys

	/** The key that is down since its click: it has to come up before it counts again. */
	private static int held;

	/** 1 to 7 in the factory: one click on that employee, as if you had clicked it. True: the key was ours. */
	public static boolean key(Screen s, KeyEvent event) {
		if (s != screen || s == null || !GlassConfig.get().chocolateKeys) return false;
		int k = dev.skyglass.util.Mc.saved(event.key());
		if (k < '1' || k > '7') return false;
		if (held == k) return true;
		held = k;
		read(screen.getMenu());
		String who = "Rabbit " + new String[] {"Bro", "Cousin", "Sis", "Daddy", "Granny", "Uncle", "Dog"}[k - '1'];
		Minecraft mc = Minecraft.getInstance();
		for (FactoryState.Upgrade u : state.upgrades) {
			if (!u.name().equals(who) || u.cost() > state.chocolate || mc.gameMode == null || mc.player == null) continue;
			mc.gameMode.handleContainerInput(screen.getMenu().containerId, u.slot(), 0, ContainerInput.PICKUP, mc.player);
			break;
		}
		return true;
	}

	// ------------------------------------------------------------------------------------------------ titles while you play

	private static long endsAt, fullAt, upgradeAt;
	private static boolean warned;
	private static int chargesLeft;
	private static String upgradeName = "";
	private static int ticks = dev.skyglass.pace.Beat.phase();

	/** When the Time Tower ends, when its charges are full, when the best upgrade can be paid - from what the menu says now. */
	private static void plan(long now) {
		FactoryState f = state;
		if (f.charges >= 0) {
			long ends = f.towerActive && f.towerLeft > 0 ? now + f.towerLeft : 0;
			if (ends == 0 || Math.abs(ends - endsAt) > 120_000) warned = false;
			endsAt = ends;
			chargesLeft = f.charges;
			fullAt = f.charges < f.chargesMax && f.nextCharge > 0 ? now + f.nextCharge + (f.chargesMax - f.charges - 1) * 8L * 3_600_000 : 0;
		}
		long wait = f.best == null ? -1 : f.until(f.best.cost());
		upgradeAt = wait > 0 ? now + wait : 0;
		upgradeName = f.best == null ? "" : f.best.name();
	}

	private static void remind(Minecraft mc) {
		if (++ticks % 20 != 0 || endsAt == 0 && fullAt == 0 && upgradeAt == 0 || mc.player == null || screen != null || !BoardReader.onHypixel() || Titles.busy()) return;
		long now = System.currentTimeMillis();
		GlassConfig cfg = GlassConfig.get();
		if (endsAt > 0 && now >= endsAt) {
			endsAt = 0;
			if (cfg.chocolateTower && chargesLeft > 0) Titles.show("TIME TOWER OVER", chargesLeft + (chargesLeft == 1 ? " charge" : " charges") + " left · /cf", AMBER);
		} else if (endsAt > 0 && !warned && endsAt - now <= 60_000) {
			warned = true;
			if (cfg.chocolateTower) Titles.show("TIME TOWER", "ends in a minute", AMBER);
		} else if (fullAt > 0 && now >= fullAt) {
			fullAt = 0;
			if (cfg.chocolateTower) Titles.show("TIME TOWER FULL", "all charges are there · /cf", GREEN);
		} else if (upgradeAt > 0 && now >= upgradeAt) {
			upgradeAt = 0;
			if (cfg.chocolateUpgradeTitle) Titles.show("UPGRADE READY", upgradeName + " · /cf", GREEN);
		}
	}

	// ------------------------------------------------------------------------------------------------ Hoppity's Collection and the milestones

	private static Screen marksFor;
	/** 0: another menu, 1: Hoppity's Collection, 2: the milestones. */
	private static int marks;
	private static final Map<ItemStack, Integer> MARK = new WeakHashMap<>();

	/** Over a slot of those menus: what is ready to claim, and the rabbits you do not have. */
	public static void paint(GuiGraphicsExtractor g, Screen s, Slot slot) {
		if (s != marksFor) {
			marksFor = s;
			MARK.clear();
			marks = s == null ? 0 : menu(Rx.noCodes(s.getTitle().getString()).strip());
		}
		if (marks == 0 || !slot.hasItem() || slot.container instanceof Inventory || !GlassConfig.get().chocolateHelper) return;
		int c = MARK.computeIfAbsent(slot.getItem(), k -> mark(marks, ItemUtil.lore(k)));
		if (c != 0) Glass.outline(g, slot.x - 1, slot.y - 1, 18, 18, 3, 0xE0000000 | c);
	}

	static int menu(String title) {
		return title.matches("(?:\\(\\d+/\\d+\\) )?Hoppity's Collection") ? 1 : title.matches("Chocolate (?:Factory|Shop) Milestones") ? 2 : 0;
	}

	/** Green: to claim, or a rabbit you lack whose requirement you meet; red: its requirement is not met; amber: simply not found yet; 0: no mark. */
	static int mark(int menu, List<String> lore) {
		boolean missing = false, met = false, unmet = false;
		for (String raw : lore) {
			String l = Rx.noCodes(raw).strip();
			if (menu == 2 && l.equals("Click to claim!")) return GREEN;
			if (l.startsWith("You have not found this rabbit yet") || l.startsWith("You cannot find this rabbit until you")) missing = true;
			else if (l.startsWith("✔ Requirement")) met = true;
			else if (l.startsWith("✖ Requirement")) unmet = true;
		}
		return menu != 1 || !missing ? 0 : unmet ? RED : met ? GREEN : AMBER;
	}
}
