package dev.skyglass.events;

import dev.skyglass.data.SbKey;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** A render-only view of the inventory while Diana loot is being revealed. */
final class DianaRollInventory {
	// Inventory updates can reach the client just before the drop line or the inventory tracker starts the roll.
	private static final long RECEIPT_MS = 250;
	private static final int SLOTS = Inventory.INVENTORY_SIZE;
	/** {@code roll}: which roll it belongs to (0: none yet). */
	private record Hold(int visibleBefore, int amount, long until, long roll) { }

	private final Map<String, Integer> previous = new HashMap<>(), current = new HashMap<>(), allowance = new HashMap<>();
	private final Map<String, java.util.List<Hold>> holds = new HashMap<>();
	private final Map<String, Hold> pending = new HashMap<>();
	private final String[] slotKeys = new String[SLOTS], lastKeys = new String[SLOTS];
	private final int[] shownCounts = new int[SLOTS], counts = new int[SLOTS];
	private Inventory owner;
	// what the inventory held at the last pass (4.15: the 36 slots are only worked through when one of them changed)
	private final ItemStack[] lastStacks = new ItemStack[SLOTS];
	private final int[] lastStackCounts = new int[SLOTS];
	private boolean touched = true;
	private long due;

	private boolean unchanged(Inventory inventory) {
		for (int slot = 0; slot < SLOTS; slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (stack != lastStacks[slot] || stack.getCount() != lastStackCounts[slot]) return false;
		}
		return true;
	}

	/** New units of an item stay hidden until {@code revealAt} - or until {@link #lands} says otherwise for this roll. */
	void hold(Inventory inventory, String key, long amount, long now, long revealAt, long roll) {
		if (owner != inventory) prepare(inventory, now, ignored -> false);
		Hold incoming = pending.remove(key);
		int before = incoming == null ? previous.getOrDefault(key, 0) : incoming.visibleBefore();
		holds.computeIfAbsent(key, ignored -> new java.util.ArrayList<>())
				.add(new Hold(before, (int) Math.min(Integer.MAX_VALUE, amount), revealAt, roll));
		touched = true;
	}

	/** The loot of a roll is there at {@code at}: from then on the inventory shows it. */
	void lands(long roll, long at) {
		for (java.util.List<Hold> list : holds.values()) list.replaceAll(h -> h.roll() == roll ? new Hold(h.visibleBefore(), h.amount(), at, roll) : h);
		touched = true;
	}

	/** The slot in which units of an item are hidden right now, or -1: that is where it flies to. */
	int slot(String key) {
		if (owner == null) return -1;
		for (int slot = 0; slot < SLOTS; slot++) if (key.equals(slotKeys[slot]) && shownCounts[slot] < counts[slot]) return slot;
		return -1;
	}

	void prepare(Inventory inventory, long now, java.util.function.Predicate<String> waitForReceipt) {
		boolean sameInventory = owner == inventory;
		if (sameInventory && !touched && now < due && unchanged(inventory)) return;
		if (!sameInventory) clear();
		owner = inventory;
		touched = false;
		due = Long.MAX_VALUE;
		for (int slot = 0; slot < SLOTS; slot++) {
			lastStacks[slot] = inventory.getItem(slot);
			lastStackCounts[slot] = lastStacks[slot].getCount();
		}
		holds.values().removeIf(list -> {
			list.removeIf(hold -> hold.until() <= now);
			return list.isEmpty();
		});
		pending.values().removeIf(hold -> hold.until() <= now);
		current.clear();
		for (int slot = 0; slot < SLOTS; slot++) {
			ItemStack stack = inventory.getItem(slot);
			String key = lootKey(stack);
			slotKeys[slot] = key;
			counts[slot] = key == null ? 0 : stack.getCount();
			if (key != null) current.merge(key, counts[slot], Integer::sum);
		}
		if (sameInventory) current.forEach((key, total) -> {
			if (!waitForReceipt.test(key) || holds.containsKey(key)) return;
			int before = previous.getOrDefault(key, 0);
			if (total <= before) return;
			Hold incoming = pending.get(key);
			if (incoming == null) pending.put(key, new Hold(before, total - before, now + RECEIPT_MS, 0));
			else pending.put(key, new Hold(incoming.visibleBefore(), total - incoming.visibleBefore(), incoming.until(), 0));
		});
		previous.clear();
		previous.putAll(current);

		for (Hold hold : pending.values()) due = Math.min(due, hold.until());
		for (java.util.List<Hold> list : holds.values()) for (Hold hold : list) due = Math.min(due, hold.until());
		allowance.clear();
		pending.forEach((key, hold) -> setAllowance(key, hold.visibleBefore(), hold.amount()));
		holds.forEach((key, list) -> {
			int before = Integer.MAX_VALUE;
			long amount = 0;
			for (Hold hold : list) {
				before = Math.min(before, hold.visibleBefore());
				amount += hold.amount();
			}
			setAllowance(key, before, amount);
		});
		// Give the units already drawn in each slot first claim on the visible count. Moving or splitting a stack
		// can change the slot carrying the hidden units, but cannot expose extra units of the reward.
		for (int slot = 0; slot < SLOTS; slot++) {
			String key = slotKeys[slot];
			Integer remaining = allowance.get(key);
			int visible = counts[slot];
			if (remaining != null) {
				visible = key.equals(lastKeys[slot]) ? Math.min(remaining, Math.min(visible, shownCounts[slot])) : 0;
				allowance.put(key, remaining - visible);
			}
			lastKeys[slot] = key;
			shownCounts[slot] = visible;
		}
		if (allowance.isEmpty()) return;
		for (int slot = 0; slot < SLOTS; slot++) {
			String key = slotKeys[slot];
			int remaining = allowance.getOrDefault(key, 0);
			int extra = Math.min(remaining, counts[slot] - shownCounts[slot]);
			if (extra == 0) continue;
			shownCounts[slot] += extra;
			allowance.put(key, remaining - extra);
		}
	}

	private void setAllowance(String key, int before, long amount) {
		int total = current.getOrDefault(key, 0);
		int visible = (int) Math.max(before, total - amount);
		if (total > visible) allowance.put(key, visible);
	}

	ItemStack visible(Inventory inventory, int slot, ItemStack stack) {
		if (owner != inventory || slot < 0 || slot >= SLOTS || shownCounts[slot] >= counts[slot]) return stack;
		if (shownCounts[slot] == 0) return ItemStack.EMPTY;
		ItemStack visible = stack.copyWithCount(shownCounts[slot]);
		visible.setPopTime(0);
		return visible;
	}

	void clear() {
		touched = true;
		if (owner == null) return;
		owner = null;
		previous.clear();
		holds.clear();
		pending.clear();
		Arrays.fill(lastKeys, null);
	}

	private static String lootKey(ItemStack stack) {
		String id = SbKey.idOf(stack);
		if (id.equals("ENCHANTED_BOOK")) {
			SbKey priced = SbKey.of(stack);
			if (priced != null && priced.auction() != null) id = priced.auction();
		}
		id = DianaRewards.canonicalKey(id);
		return DianaRollLoot.eligible(id) ? id : null;
	}
}
