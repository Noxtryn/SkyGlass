package dev.skyglass.board;

import dev.skyglass.pace.Beat;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;

/** Registers what the board needs from the game besides the sidebar: chat and action bar lines, and the Heart of the Mountain menu. */
public final class BoardHooks {
	private BoardHooks() {
	}

	private static long lastHotm;

	public static void init() {
		BoardTracker.init(GlassConfig.dir().resolve("board-state.json"));
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			try {
				if (!overlay && !BoardReader.isDemo()) {
					String text = message.getString();
					BoardTracker.onMessage(text, false);
					CrimsonReputation.observeDialogue(text);
				} // action bar lines come through HudMixin
			} catch (Throwable dbgEx) {
				dev.skyglass.debug.DebugLog.error("board.BoardHooks:27", dbgEx);
				// a odd message must never break chat
			}
		});
		Beat.end("board.BoardHooks", BoardHooks::tick);
	}

	/** Maxwell's menu (power, tunings), the bag menu (selected power) and the quiver menu (active arrow). */
	private static void menus(AbstractContainerScreen<?> screen, String title) {
		List<Slot> slots = screen.getMenu().slots;
		int chest = Math.max(0, slots.size() - 36); // the last 36 slots are the player's own inventory
		java.util.Map<Integer, MenuData.Item> items = new java.util.HashMap<>();
		List<String> all = new java.util.ArrayList<>();
		for (int i = 0; i < chest; i++) {
			ItemStack stack = slots.get(i).getItem();
			if (stack.isEmpty()) continue;
			List<String> lore = ItemUtil.lore(stack);
			items.put(i, new MenuData.Item(ItemUtil.name(stack), lore));
			all.addAll(lore);
		}
		if (title.contains("thaumaturgy")) BoardTracker.onThaumaturgy(items);
		else if (title.equals("stats tuning")) BoardTracker.onStatsTuning(items);
		else if (title.equals("quiver")) BoardTracker.onQuiver(all);
		else if (title.equals("booster cookie")) Bits.onMenu(items); // 6.12.2026: bits still to farm, what a cookie adds
		else if (title.equals("your skills")) SkillGoal.onMenu(items); // 6.12.2026: each skill's level and XP, for the skill goal
		else if (dev.skyglass.coach.CoachMenus.wanted(title)) { // 24.12.2026: the SkyBlock level, minions, floors ... for the coach
			List<String> names = new java.util.ArrayList<>();
			List<List<String>> lore = new java.util.ArrayList<>();
			for (MenuData.Item it : items.values()) {
				names.add(dev.skyglass.util.Rx.noCodes(it.name()));
				lore.add(it.lore());
			}
			dev.skyglass.coach.CoachReader.menu(title, names, lore);
		}
		else if (garden(title)) dev.skyglass.garden.GardenMenus.read(title, names(items), lore(items)); // 6.12.2026: crops, contests, loadouts
		else if (townBoard(title) || dojo(title)) {
			if (townBoard(title)) CrimsonReputation.observeTownBoard(items, title);
			if (dojo(title)) DojoProgress.observe(items);
		}
		else {
			for (MenuData.Item it : items.values()) {
				if (it.name().toLowerCase(Locale.ROOT).contains("accessory bag")) {
					BoardTracker.onBags(it.lore());
					return;
				}
			}
		}
	}

	private static boolean garden(String title) {
		return dev.skyglass.garden.GardenMenus.wanted(title);
	}

	private static String[] names(java.util.Map<Integer, MenuData.Item> items) {
		String[] out = new String[54];
		items.forEach((i, it) -> {
			if (i < out.length) out[i] = dev.skyglass.util.Rx.noCodes(it.name());
		});
		return out;
	}

	private static List<List<String>> lore(java.util.Map<Integer, MenuData.Item> items) {
		List<List<String>> out = new java.util.ArrayList<>(java.util.Collections.nCopies(54, null));
		items.forEach((i, it) -> {
			if (i < out.size()) out.set(i, it.lore());
		});
		return out;
	}

	private static boolean townBoard(String title) {
		return BoardReader.island() == Island.CRIMSON
				&& (title.equals("town board") || title.equals("mage town board") || title.equals("barbarian town board") || CrimsonReputation.questCategory(title) != null);
	}

	private static boolean dojo(String title) {
		return BoardReader.island() == Island.CRIMSON && DojoProgress.menu(title);
	}

	private static void tick(Minecraft mc) {
		if (BoardReader.isDemo() || !(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)) return;
		long now = System.currentTimeMillis();
		if (now - lastHotm < 400) return;
		String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
		if (title.contains("accessory bag thaumaturgy") || title.equals("stats tuning") || title.equals("your bags") || title.equals("quiver") || title.equals("booster cookie")
				|| title.equals("your skills") || garden(title) || townBoard(title) || dojo(title) || dev.skyglass.coach.CoachMenus.wanted(title)) {
			lastHotm = now;
			menus(screen, title);
			return;
		}
		boolean forest = title.contains("heart of the forest");
		if (!forest && !title.contains("heart of the mountain")) return;
		lastHotm = now;
		// 1.59.36: the tree's tier and XP are on its "Tier N" items (the tier in progress: "Progress: 48.9%", "195,598/400k") - for both trees
		java.util.Map<Integer, List<String>> tiers = new java.util.HashMap<>();
		for (Slot slot : screen.getMenu().slots) {
			ItemStack stack = slot.getItem();
			if (stack.isEmpty() || (mc.player != null && slot.container == mc.player.getInventory())) continue;
			String name = ItemUtil.name(stack);
			if (!forest && name.equalsIgnoreCase("Powder Buff"))
				dev.skyglass.mining.PowderLoot.observeBuff(ItemUtil.lore(stack));
			int n = HotmCalc.tierItem(name);
			if (n > 0) tiers.put(n, ItemUtil.lore(stack));
			else if (!forest && name.toLowerCase(Locale.ROOT).contains("heart of the mountain")) {
				List<String> lore = ItemUtil.lore(stack);
				if (!lore.isEmpty()) BoardTracker.onHotmLore(lore); // the older guess (its lore has no tier); the tier items go over it
			}
		}
		if (!tiers.isEmpty()) BoardTracker.onTreeTiers(forest, tiers);
	}
}
