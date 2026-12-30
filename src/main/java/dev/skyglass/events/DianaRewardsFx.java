package dev.skyglass.events;

import dev.skyglass.combat.GhostMoney;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.Rarity;
import dev.skyglass.gui.DropFly;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.gui.Titles;
import dev.skyglass.mmm.MoneySession;
import java.text.NumberFormat;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class DianaRewardsFx {
	private static final int GOLD = 0xFFC93A;
	private static final String CARD = "diana";
	private static long flashAt;

	private DianaRewardsFx() {
	}

	static void coins(double amount, MoneySession money) {
		var flight = GhostMoney.earnedSwarm(amount, CARD, null, GOLD, 0);
		if (flight != null) {
			LuckShow.say("+" + NumberFormat.getNumberInstance(Locale.ROOT).format(amount) + " coins", GOLD);
			money.arriving(amount, flight);
			GhostMoney.earnedPulse(GOLD, false);
		}
	}

	static void item(String id, String name, long amount, String mob, long waited, boolean shared, long magicFind) {
		// Enchanted Gold is tracked normally, without any loot animation.
		if (id.equals("ENCHANTED_GOLD")) return;
		if (id.equals(DianaRewards.FEATHER) || id.equals("MYTHOS_FRAGMENT") || id.equals(DianaRewards.HILT) || DianaRewards.petItem(id)) {
			// 6.2 (asked for): the frequent drops - feather, mythos fragment, hilt, every Griffin pet item - get the most
			// minimal cue there is: just the words float up from the crosshair, no icon, no spin, no flight.
			if (Fx.light())
				DropFly.show(ItemStack.EMPTY, "+" + dev.skyglass.util.Num.grouped(amount) + " " + name, "", Rarity.rgbOf(Icons.tier(id), GOLD), false);
			return;
		}
		if (id.equals("ANCIENT_CLAW") || id.equals("ENCHANTED_ANCIENT_CLAW")) return;
		GlassConfig cfg = GlassConfig.get();
		String tier = Icons.tier(id);
		boolean rare = mob != null || magicFind >= 0 || switch (tier) {
			case "EPIC", "LEGENDARY", "MYTHIC", "DIVINE", "SPECIAL", "VERY_SPECIAL", "ULTIMATE", "SUPREME" -> true;
			default -> false;
		};
		boolean moment = rare;
		boolean big = rare;
		int rgb = Rarity.rgbOf(tier, GOLD);
		String label = "+" + dev.skyglass.util.Num.grouped(amount) + " " + name;
		String sub = shared ? "loot share" : "";
		if (mob != null && waited > 0) sub += (sub.isEmpty() ? "" : " · ") + "after " + DianaFacts.many(waited, mob);
		if (magicFind >= 0) sub += (sub.isEmpty() ? "" : " · ") + "+" + dev.skyglass.util.Num.grouped(magicFind) + "% Magic Find";
		if (cfg.dropFly && !Fx.none()) {
			ItemStack icon = Icons.of(id);
			if (moment && (icon == null || icon.isEmpty())) {
				icon = new ItemStack(switch (id) {
					case "ENCHANTMENT_ULTIMATE_CHIMERA_1", "ULTIMATE_CHIMERA;1" -> Items.ENCHANTED_BOOK;
					default -> Items.NETHER_STAR;
				});
			}
			DropFly.show(icon, label, sub, rgb, big);
		} else if (moment && !Fx.none()) {
			Titles.show(label, sub, rgb);
		}
		if (moment) {
			flashAt = System.currentTimeMillis();
			GhostMoney.earnedPulse(rgb, big);
		}
		if (rare && cfg.luckSounds) rareTone(cfg.dianaDropSound);
	}

	static long flashAt() {
		return flashAt;
	}

	static void reset() {
		flashAt = 0;
		GhostMoney.clearEarnedCoins(CARD);
	}

	private static void rareTone(int tone) {
		var player = Minecraft.getInstance().player;
		if (player == null) return;
		switch (tone) {
			case 0 -> {
				dev.skyglass.sound.Tones.play(SoundEvents.PLAYER_LEVELUP, 0.8f, 1.2f);
				dev.skyglass.sound.Tones.play(SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.4f);
			}
			case 1 -> dev.skyglass.sound.Tones.play(SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.2f);
			case 2 -> dev.skyglass.sound.Tones.play(SoundEvents.NOTE_BLOCK_BELL.value(), 1f, 1f);
			case 3 -> dev.skyglass.sound.Tones.play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
			default -> {
			}
		}
	}
}
