package dev.skyglass.rift;

import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.PageData;
import dev.skyglass.data.PageStore;
import dev.skyglass.overlay.ScreenKind;
import dev.skyglass.util.Rx;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.item.ItemStack;

/** Profile-specific, read-only snapshots, isolated from normal inventory and stock accounting. */
public final class RiftStorage {
	private RiftStorage() {}
	private static final String BAG = "rift:inventory";
	private static long next;
	public record Item(ItemStack stack, String location, int slot) {}
	public static void layout(boolean copy) {
		var cfg = dev.skyglass.config.GlassConfig.get();
		var keyboard = Minecraft.getInstance().keyboardHandler;
		String note;
		if (copy) {
			keyboard.setClipboard(RiftSignals.layout(cfg.riftGrid,cfg.riftInventoryFirst));
			note = "Layout copied";
		} else {
			String code = keyboard.getClipboard().strip();
			if (!RiftSignals.validLayout(code)) { note = "No SkyGlass Rift layout on clipboard"; }
			else {
				cfg.riftGrid = code.contains("/grid/");
				cfg.riftInventoryFirst = code.endsWith("/bag");
				dev.skyglass.config.GlassConfig.save();
				note = "Rift layout imported";
			}
		}
		dev.skyglass.gui.LuckShow.say(note, 0x7CEBCD);
	}
	static String key(String title) {
		String clean = title.strip().replaceFirst("(?i)^Rift +", "");
		if (clean.equalsIgnoreCase("Storage")) return "rift:overview";
		if (clean.equalsIgnoreCase("Ender Chest")) return "rift:ec:1";
		var match = ScreenKind.detect(clean);
		if (match == null) return "";
		return switch (match.kind()) {
			case ENDER_CHEST -> "rift:ec:" + match.page();
			case BACKPACK -> "rift:bp:" + match.page();
			default -> "";
		};
	}
	public static void capture(Minecraft mc) {
		if (mc.player == null || !RiftRun.here() || !dev.skyglass.config.GlassConfig.get().riftStorage) return;
		var store = PageStore.get();
		if (store.profileId() == null) return;
		long now = System.currentTimeMillis();
		if (now < next) return;
		next = now + 450;
		if (mc.gui.screen() instanceof ContainerScreen screen) {
			String title = Rx.noCodes(screen.getTitle().getString());
			String key = key(title);
			if (key.isEmpty()) return;
			int n = screen.getMenu().getRowCount();
			if (n < 1 || n > 6) return;
			ItemStack[] items = new ItemStack[9 * n];
			boolean loaded = false;
			for (int i = 0; i < items.length; i++) {
				items[i] = screen.getMenu().getSlot(i).getItem();
				loaded |= !items[i].isEmpty();
			}
			if (loaded) {
				var page = store.getOrCreate(key,n);
				if (page.update(items,title,page.page,page.pages,n)) store.markDirty();
			}
			return;
		}
		if (mc.gui.screen() != null) return;
		ItemStack[] items = new ItemStack[36];
		for (int i = 0; i < 36; i++) items[i] = mc.player.getInventory().getItem(i);
		if (store.getOrCreate(BAG,4).update(items,"Inventory",1,1,4)) store.markDirty();
	}

	static boolean included(String key, int tab) {
		if (key.equals(BAG)) return tab == 0 || tab == 1;
		return (tab == 0 || tab == 2) && (key.startsWith("rift:ec:") || key.startsWith("rift:bp:"));
	}
	public static List<Item> items(int tab, String query) {
		var store = PageStore.get();
		if (store.profileId() == null) return List.of();
		String[] terms = ItemUtil.terms(query);
		boolean first = dev.skyglass.config.GlassConfig.get().riftInventoryFirst;
		List<Item> out = new ArrayList<>();
		for (String key : store.all().keySet().stream().filter(k -> included(k,tab))
				.sorted(java.util.Comparator.comparingInt((String k) -> k.equals(BAG) == first ? 0 : 1)
						.thenComparingInt(String::length).thenComparing(java.util.Comparator.naturalOrder())).toList()) {
			PageData page = store.page(key);
			String label = key.equals(BAG) ? "Inventory" : (key.startsWith("rift:ec:") ? "Ender " : "Pack ") + key.substring(8);
			for (int i = key.equals(BAG) ? 0 : 9; i < page.stacks.length; i++) {
				var stack = page.get(i);
				if (stack.isEmpty() || ItemUtil.isFiller(stack)) continue;
				if (terms.length > 0 && !ItemUtil.matchesAll(page.searchText(i) + " " + label.toLowerCase(Locale.ROOT), terms)) continue;
				out.add(new Item(stack, label, i + 1));
			}
		}
		return out;
	}
}
