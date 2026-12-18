package dev.skyglass.inventory;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.data.PriceTooltip;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.gui.UnderTooltip;
import dev.skyglass.util.Rx;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.Map.Entry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.inventory.ChestMenu;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.ItemValue;
import dev.skyglass.data.Prices;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * What a currency is worth in a shop (1.55.0): in every menu that sells for Bits, Copper, Motes, North Stars, Pelts, Gems or an Essence,
 * an item's tooltip says how many coins one of that currency turns into ("≈ 1,234 coins per Bit": what the item sells for - the Bazaar
 * or the lowest BIN, on an Ironman profile the NPC), and beside the menu a card lists the best ones. Only shown, nothing is bought.
 */
public final class ShopValue {
	private ShopValue() {
	}

	/** A cost line: "2,000 Bits", "Cost: 350 Copper", "1.2k Motes", "25 Wither Essence". */
	private static final Pattern COST = Pattern.compile("^(?:Cost:?\\s*)?([\\d,]+(?:\\.\\d+)?)([kKmM]?)\\s+(Bits|Copper|Motes|North Stars|Pelts|Gems|[A-Z][a-z]+ Essence)\\b");

	record Offer(ItemStack icon, String name, String unit, double cost, double value) {
		double per() {
			return value / cost;
		}
	}

	/** The offer an item in an open shop stands for (for its tooltip). */
	private static final Map<ItemStack, Offer> BY_STACK = new WeakHashMap<>();
	private static final Pattern FAME = Pattern.compile("^Fame Rank: (.+)$");
	/** Your Fame Rank as the Community Shop says it (it sets the bits a Booster Cookie gives). */
	private static String fameRank = "";

	/** Fame Rank (lower case, without accents) -> bits multiplier: the SkyHanni-REPO's FameRank.json (MIT, {@code fame_ranks.json}). */
	private static Map<String, Double> multipliers;

	private static String plainRank(String name) {
		return java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").strip().toLowerCase(Locale.ROOT);
	}

	/** Bits a Booster Cookie gives: 4,800 times the Fame Rank's multiplier (New Player when unknown). */
	static double bitsPerCookie() {
		if (multipliers == null) {
			Map<String, Double> m = new HashMap<>();
			try (java.io.InputStream in = ShopValue.class.getResourceAsStream("/assets/skyglass/data/fame_ranks.json")) {
				if (in != null) for (Map.Entry<String, com.google.gson.JsonElement> e
						: com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().entrySet())
					m.put(plainRank(e.getKey()), e.getValue().getAsDouble());
			} catch (Exception e) {
				dev.skyglass.SkyGlass.LOGGER.warn("Fame ranks could not be read: {}", e.toString());
			}
			multipliers = m;
		}
		if (!fameRank.equals(cookieRank)) { // worked out once per rank, not in every tooltip frame
			cookieRank = fameRank;
			cookieBits = 4800 * multipliers.getOrDefault(plainRank(fameRank), 1.0);
		}
		return cookieBits;
	}

	private static String cookieRank;
	private static double cookieBits;

	public static void init() {
		ScreenEvents.AFTER_INIT.register((AfterInit)(mc, screen, w, h) -> {
			if (screen instanceof ContainerScreen cs) {
				int[] state = new int[]{Integer.MIN_VALUE};
				long[] at = new long[]{0L};
				Widget[] card = new Widget[]{null};
				UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
					if (GlassConfig.get().shopValue && mc.player != null) {
						long now = System.currentTimeMillis();
						int st = ((ChestMenu)cs.getMenu()).getStateId();
						if (st != state[0] || now - at[0] > 1000L) {
							state[0] = st;
							at[0] = now;
							card[0] = build(mc, cs);
							if (card[0] != null) {
								card[0].layout(mc.font);
							}
						}

						if (card[0] != null && GlassConfig.get().shopValueCard) {
							int[] box = ((GlassContainers.Access)s).skyglass$box();
							int x = box[0] - 8 - 170;
							if (x >= 4) {
								card[0].draw(g, mc.font, x, box[1]);
							}
						}
					}
				});
			}
		});
		ItemTooltipCallback.EVENT
			.register(
				(ItemTooltipCallback)(stack, ctx, flag, lines) -> {
					if (!PriceTooltip.untouched()) {
						Screen screen = Minecraft.getInstance().gui.screen();
						if (screen != null && Rx.noCodes(screen.getTitle().getString()).strip().equals("Anita")) {
							Anita.tooltip(stack, lines);
						}

						if (GlassConfig.get().shopValue) {
							ShopValue.Offer o = BY_STACK.get(stack);
							if (o != null) {
								if (!(o.value() <= 0.0) || o.unit().equals("Bit")) {
									if (DebugLog.on) {
										DebugLog.hit("tip.inventory.ShopValue");
									}

									lines.add(Component.empty());
									if (o.value() > 0.0) {
										lines.add(
											Component.literal("≈ " + Prices.fmt(o.per()) + " coins per " + o.unit())
												.withStyle(ChatFormatting.GOLD)
												.append(Component.literal(ironman() ? "  (NPC)" : "").withStyle(ChatFormatting.DARK_GRAY))
										);
									}

									if (o.unit().equals("Bit")) {
										double cookies = o.cost() / bitsPerCookie();
										lines.add(
											Component.literal(
													String.format(
														Locale.ROOT,
														"= %s Booster Cookie%s of bits",
														cookies < 10.0 ? String.format(Locale.ROOT, "%.1f", cookies) : String.valueOf(Math.round(cookies)),
														cookies == 1.0 ? "" : "s"
													)
												)
												.withStyle(ChatFormatting.AQUA)
												.append(Component.literal(fameRank.isEmpty() ? "" : "  (" + fameRank + ")").withStyle(ChatFormatting.DARK_GRAY))
										);
									}
								}
							}
						}
					}
				}
			);
	}

	/** The menu's offers; a card when at least two items cost the same currency, else null. */
	private static Widget build(Minecraft mc, ContainerScreen cs) {
		Map<String, List<Offer>> byUnit = new HashMap<>();
		for (Slot slot : cs.getMenu().slots) {
			if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
			ItemStack st = slot.getItem();
			for (String l : ItemUtil.lore(st)) { // the Community Shop's info item says your Fame Rank
				Matcher f = FAME.matcher(l.strip());
				if (f.find()) fameRank = f.group(1).strip();
			}
			Offer o = offer(st);
			if (o == null) continue;
			BY_STACK.put(st, o);
			if (o.value() > 0) byUnit.computeIfAbsent(o.unit(), k -> new ArrayList<>()).add(o); // the card: only what has a price
		}
		List<Offer> best = null;
		for (List<Offer> l : byUnit.values()) if (l.size() >= 2 && (best == null || l.size() > best.size())) best = l;
		if (best == null) return null;
		best.sort(Comparator.comparingDouble(Offer::per).reversed());
		String unit = best.get(0).unit();
		Widget w = Widget.of("shopvalue", Signs.CHART, Hues.MONEY, unit + " value", 176).trailing(ironman() ? "NPC" : "market");
		w.band(Signs.COIN, "Coins per " + unit, Hues.MONEY, "best first");
		for (int i = 0; i < Math.min(8, best.size()); i++) {
			Offer o = best.get(i);
			w.row(o.icon(), o.name(), Ui.LABEL, Prices.fmt(o.per()), "", 0xFF000000 | Hues.COINS).fill(best.get(0).per() > 0 ? o.per() / best.get(0).per() : 0, Hues.MONEY);
		}
		if (best.size() > 8) w.foot((best.size() - 8) + " more - their tooltips say it too");
		return w;
	}

	/** What an item in a shop costs and what it is worth, or null (no cost line, or no price known). */
	private static Offer offer(ItemStack st) {
		double cost = 0;
		String unit = null;
		for (String l : ItemUtil.lore(st)) {
			Matcher m = COST.matcher(l.strip());
			if (!m.find()) continue;
			try {
				cost = Double.parseDouble(m.group(1).replace(",", "")) * switch (m.group(2).toLowerCase(Locale.ROOT)) {
					case "k" -> 1e3;
					case "m" -> 1e6;
					default -> 1;
				};
			} catch (NumberFormatException e) {
				continue;
			}
			unit = singular(m.group(3));
			break;
		}
		if (unit == null || cost <= 0) return null;
		double value = Math.max(0, value(st)); // 0: no price known (the tooltip still says what it costs in cookies)
		String name = dev.skyglass.util.Rx.noCodes(ItemUtil.name(st)).strip();
		return new Offer(st.copyWithCount(1), name, unit, cost, value);
	}

	/** What the item (all of the stack) sells for: market price, or the NPC's on Ironman. */
	static double value(ItemStack st) {
		String id = SbKey.idOf(st);
		if (id.isEmpty()) {
			id = Icons.idOf(ItemUtil.name(st));
		}

		int n = Math.max(1, st.getCount());
		if (ironman()) {
			Double npc = id == null ? null : Prices.npc(id);
			return npc == null ? 0.0 : npc * n;
		} else {
			double v = ItemValue.stack(st);
			if (v > 0.0) {
				return v;
			} else if (id == null) {
				return 0.0;
			} else {
				double[] bz = Prices.bazaar(id);
				if (bz != null && bz[1] > 0.0) {
					return bz[1] * n;
				} else {
					Double bin = Prices.bin(id);
					return bin == null ? 0.0 : bin * n;
				}
			}
		}
	}

	private static String singular(String unit) {
		return switch (unit) {
			case "Bits" -> "Bit";
			case "Motes" -> "Mote";
			case "North Stars" -> "North Star";
			case "Pelts" -> "Pelt";
			case "Gems" -> "Gem";
			default -> unit;
		};
	}

	/** An Ironman profile: only NPC prices count (the Bazaar and the auctions are closed to it). */
	static boolean ironman() {
		GlassConfig c = GlassConfig.get();
		return !c.priceBazaar && !c.priceBin && !c.priceAvg;
	}
}
