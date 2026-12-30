package dev.skyglass.data;

import net.minecraft.world.item.ItemStack;

/** A snapshot of one chest-like menu page (an Ender Chest page, a wardrobe page, ...). */
public final class PageData {
	private static final java.util.concurrent.atomic.AtomicLong VERSIONS = new java.util.concurrent.atomic.AtomicLong(); // pages are also made where the file is read
	public final String key;
	public String title = "";
	/** Total container rows of the menu (including the navigation row). */
	public int rows;
	public int page = 1;
	public int pages = 1;
	public long time;
	/** Another number with every change (never the same for two pages): the store sees by it what is still to be written. */
	long version = VERSIONS.incrementAndGet();
	/** Counts the changes of all pages in the game (never those of a file that is just being read): a part of {@link PageStore#version}. */
	static long updates;
	public ItemStack[] stacks;
	private String[] search;

	public PageData(String key, int rows) {
		this.key = key;
		this.rows = rows;
		this.stacks = new ItemStack[rows * 9];
		java.util.Arrays.fill(stacks, ItemStack.EMPTY);
	}

	public ItemStack get(int slot) {
		return slot >= 0 && slot < stacks.length ? stacks[slot] : ItemStack.EMPTY;
	}

	/** Cached lower-case search text of a slot. */
	public String searchText(int slot) {
		if (search == null) search = new String[stacks.length];
		if (slot < 0 || slot >= stacks.length) return "";
		String s = search[slot];
		if (s == null) {
			s = ItemUtil.computeSearchText(stacks[slot]);
			search[slot] = s;
		}
		return s;
	}

	/** Copies new contents in; returns true if anything changed. */
	public boolean update(ItemStack[] fresh, String title, int page, int pages, int rows) {
		boolean changed = false;
		if (rows != this.rows || fresh.length != stacks.length) {
			this.rows = rows;
			this.stacks = new ItemStack[fresh.length];
			java.util.Arrays.fill(stacks, ItemStack.EMPTY);
			changed = true;
		}
		for (int i = 0; i < fresh.length; i++) {
			if (!ItemStack.matches(stacks[i], fresh[i])) {
				stacks[i] = fresh[i].copy();
				changed = true;
			}
		}
		if (!title.equals(this.title) || page != this.page || pages != this.pages) {
			this.title = title;
			this.page = page;
			this.pages = pages;
			changed = true;
		}
		if (changed) {
			this.search = null;
			this.time = System.currentTimeMillis();
			this.version = VERSIONS.incrementAndGet();
			updates++;
		}
		return changed;
	}

	public boolean hasAnyItem() {
		for (ItemStack s : stacks) {
			if (!ItemUtil.isFiller(s)) return true;
		}
		return false;
	}
}
