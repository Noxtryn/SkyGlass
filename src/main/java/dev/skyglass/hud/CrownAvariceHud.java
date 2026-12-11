package dev.skyglass.hud;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.Prices;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/** Reads the server's own counter from the equipped item. Wallet and chat gains never feed this tracker. */
public final class CrownAvariceHud {
	static final String ID = "CROWN_OF_AVARICE";
	static final String CELEBRATION = "CROWN_OF_AVARICE_CELEBRATION";
	static final long CAP = 1_000_000_000L;
	private static final long ANIMATION_MS = 550, GAIN_MS = 2_000, MILESTONE_MS = 3_000;
	private static final int GOLD = 0xFFD25A, WIDTH = 154;
	private static final Pattern COIN_LINE = Pattern.compile(
			"(?i)^(?:Coins Consumed|Collected Coins)\\s*:\\s*(0|[1-9]\\d{0,2}(?:,\\d{3})+|[1-9]\\d*)(?:\\s+coins?)?$");
	private static final Session session = new Session();
	private static ItemStack observed = ItemStack.EMPTY;
	private static CustomData observedData;
	private static ItemLore observedLore;
	private static Object equippedKey, connection;
	private static long coins = -1, nextLayout;
	private static Widget card;

	private CrownAvariceHud() { }

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(CrownAvariceHud::tick);
	}

	private static void tick(Minecraft mc) {
		ItemStack head = mc.player == null ? ItemStack.EMPTY : mc.player.getItemBySlot(EquipmentSlot.HEAD);
		CustomData data = head.get(DataComponents.CUSTOM_DATA);
		ItemLore lore = head.get(DataComponents.LORE);
		long now = System.currentTimeMillis();
		if (connection != mc.getConnection()) {
			connection = mc.getConnection();
			session.observe(null, -1, now);
			nextLayout = 0;
		}
		if (head != observed || data != observedData || lore != observedLore) {
			observed = head;
			observedData = data;
			observedLore = lore;
			equippedKey = null;
			coins = -1;
			String id = SbKey.idOf(head);
			if (ID.equals(id) || CELEBRATION.equals(id)) {
				CompoundTag tag = SbKey.data(head);
				String uuid = tag == null ? "" : tag.getStringOr("uuid", "");
				equippedKey = uuid.isEmpty() ? head : id + "/" + uuid;
				long stored = storedCoins(tag);
				coins = coinCount(id, stored, stored < 0 && !CELEBRATION.equals(id) ? ItemUtil.lore(head) : List.of());
			}
			nextLayout = 0;
		}
		session.observe(equippedKey, coins, now);
	}

	/** Also supplies the existing Diana tracker when its standalone crown HUD is switched off. */
	public static long equippedCoins() { return coins; }

	/** Resets the local Crown HUD session and its coins/hour baseline. */
	public static void reset() {
		coins = -1;
		observed = ItemStack.EMPTY;
		observedData = null;
		observedLore = null;
		equippedKey = null;
		session.reset();
		nextLayout = 0;
	}

	static long storedCoins(CompoundTag data) {
		long value = data == null ? -1 : data.getLongOr("collected_coins", -1);
		return value >= 0 && value <= CAP ? value : -1;
	}

	static long coinCount(String id, long stored, List<String> lore) {
		if (CELEBRATION.equals(id)) return CAP;
		if (stored >= 0) return stored;
		for (String row : lore) {
			var line = COIN_LINE.matcher(row.replace('\u00a0', ' ').strip());
			if (!line.matches()) continue;
			try {
				long parsed = Long.parseLong(line.group(1).replace(",", ""));
				if (parsed <= CAP) return parsed;
			} catch (NumberFormatException ignored) {
				// Reject an overflowing or incomplete observation.
			}
		}
		return -1;
	}

	static long milestone(long total) {
		long milestone = 1;
		while (milestone < CAP && total >= milestone * 10) milestone *= 10;
		return total == 0 ? 0 : milestone;
	}

	static long nextMilestone(long total) {
		return Math.min(CAP, Math.max(10, milestone(total) * 10));
	}

	private static String milestoneName(long target) {
		return switch ((int) target) {
			case 100_000 -> "Hungry";
			case 1_000_000 -> "Starving";
			case 10_000_000 -> "Famished";
			case 100_000_000 -> "Ravenous";
			case (int) CAP -> "Satiated";
			default -> null;
		};
	}

	public static void render(GuiGraphicsExtractor graphics) {
		if (!GlassConfig.get().crownAvariceHud || equippedKey == null || Minecraft.getInstance().player == null) return;
		var font = Minecraft.getInstance().font;
		long now = System.currentTimeMillis();
		if (now >= nextLayout || card == null) {
			card = makeCard(now).layout(font);
			nextLayout = now + (Fx.light() && now - session.gainAt < ANIMATION_MS ? 35 : 250);
		}
		card.show(graphics, font, 6, Math.max(26, Math.round(graphics.guiHeight() * .62f) - card.height()));
	}

	private static Widget makeCard(long now) {
		var widget = Widget.of("crown-avarice", Signs.CROWN, GOLD, "Crown of Avarice", WIDTH);
		if (coins < 0) return widget.row(null, "Coins", Ui.FIELD, "awaiting the counter", "", Ui.SECONDARY).sign(Signs.COIN, GOLD);
		long age = now - session.gainAt;
		boolean animate = Fx.light() && age >= 0;
		boolean gaining = animate && age < GAIN_MS && session.gain > 0;
		long shown = animate ? session.display(now) : coins;
		float shine = gaining ? 1f - Math.clamp(age / 650f, 0f, 1f) : 0f;
		int valueColor = Glass.lerp(0xFFFFD25A, 0xFFFFF3C3, shine);
		widget.hero(dev.skyglass.util.Num.grouped(shown), "coins").heroSign(Signs.COIN).heroColor(valueColor);
		if (gaining) widget.trailing("+" + Prices.fmt(session.gain), 0xFF000000 | Hues.GOOD);

		long goal = nextMilestone(coins);
		boolean reached = animate && now - session.goalAt < MILESTONE_MS && session.goalAt != 0;
		if (coins >= CAP) widget.bar("Satiated", "1B cap", 1f).sign(Signs.CHECK, Hues.GOOD);
		else {
			String name = milestoneName(reached ? session.goal : goal);
			long from = goal <= 10 ? 0 : goal / 10;
			float progress = (float) Math.clamp((coins - from) / (double) (goal - from), 0, 1);
			String label = (reached ? "Reached" : "Next") + (name == null ? "" : " · " + name);
			widget.bar(label, Prices.fmt(reached ? session.goal : goal), reached ? 1f : progress).sign(Signs.FLAG, GOLD);
		}
		if (reached) widget.flash(session.goalAt, GOLD);
		// Diana's productivity clock pauses after 15 seconds without a burrow action.
		long rate = dev.skyglass.events.Diana.burrowActive(now) ? session.perHour(now) : -1;
		widget.row(null, "Per hour", Ui.FIELD, rate >= 0 ? Prices.fmt(rate) : coins >= CAP ? "0" : "measuring…", "", rate >= 0 ? 0xFF000000 | Hues.GOOD : Ui.SECONDARY).sign(Signs.UP, Hues.GOOD);
		return widget;
	}

	static final class Session {
		private Object item;
		private long baseline, last = -1, started, previousDisplay;
		private long gain, gainAt, goal, goalAt;

		void reset() {
			item = null;
			baseline = last = -1;
			started = previousDisplay = gain = gainAt = goal = goalAt = 0;
		}

		void observe(Object key, long count, long now) {
			boolean switched = !Objects.equals(key, item);
			if (switched || count < 0 || last < 0 || count < last || now < started) {
				item = key;
				baseline = last = count;
				started = now;
				gain = gainAt = goalAt = goal = 0;
				return;
			}
			if (count <= last) return;
			previousDisplay = display(now);
			gain = now - gainAt < 650 ? gain + count - last : count - last;
			gainAt = now;
			long milestone = milestone(count);
			if (milestone >= 10 && milestone > milestone(last)) {
				goal = milestone;
				goalAt = now;
			}
			last = count;
		}

		long display(long now) {
			if (gainAt == 0 || now - gainAt >= ANIMATION_MS) return last;
			double t = 1 - Math.clamp((now - gainAt) / (double) ANIMATION_MS, 0, 1);
			return last - Math.round((last - previousDisplay) * t * t * t);
		}

		long perHour(long now) {
			long elapsed = now - started;
			return last < 0 || elapsed < 15_000 ? -1 : Math.round((last - baseline) * 3_600_000d / elapsed);
		}
	}
}
