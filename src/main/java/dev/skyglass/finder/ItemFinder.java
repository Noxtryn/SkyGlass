package dev.skyglass.finder;

import dev.skyglass.pace.Beat;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.nav.Navigator;
import dev.skyglass.util.Rx;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where the item list takes you (6.12.2026): the place you chose opens - a backpack or an Ender Chest page, the wardrobe, the Pets menu, the
 * sacks, the museum ({@code /warp museum}), your inventory - or, for chests on your island, a walkable way in the navigator's rainbow
 * band leads to the nearest, and each chest glows in the rainbow, filled, until you open it ("Show all": every chest that holds the item).
 * In whatever menu the item shows, its slot wears the rainbow instead of its rarity tile until it is in your inventory.
 */
public final class ItemFinder {
	private ItemFinder() {
	}

	/** What is looked for: the item's marks, the place chosen, the chests still to open, how many you had when it started. */
	private static final class Target {
		final ItemIndex.Place place;
		final String uuid, id, name;
		final long had, since;
		final List<List<BlockPos>> chests = new ArrayList<>();

		Target(ItemIndex.Entry e, ItemIndex.Place place, long had) {
			this.place = place;
			this.uuid = e.uuid;
			this.id = e.id;
			this.name = e.name;
			this.had = had;
			this.since = System.currentTimeMillis();
		}
	}

	private static final int PINK = 0xFF6AD5;
	private static final String WAY = "Chest: ";
	/** Looking is given up after this long. */
	private static final long FORGET = 15 * 60_000;
	private static Target target;
	private static boolean wayStarted;
	/** The inventory was opened for the item (it shines there until the inventory closes). */
	private static boolean inventoryOpened;
	private static final Map<ItemStack, Boolean> MATCH = new WeakHashMap<>();
	private static int ticks = dev.skyglass.pace.Beat.phase();

	public static void init() {
		Beat.end("finder.ItemFinder", ItemFinder::tick);
	}

	/** A click on one place of an item: it opens, or the way to its chest starts. What to say back (null: nothing went). */
	public static String go(ItemIndex.Entry e, ItemIndex.Place p) {
		Minecraft mc = Minecraft.getInstance();
		if (p == null || mc.player == null) return null;
		begin(e, p);
		if (p.source() == ItemIndex.Source.ISLAND) target.chests.add(IslandChests.blocks(p.key()));
		int page = ItemIndex.page(p.key());
		switch (p.source()) {
			case INVENTORY -> {
				inventoryOpened = true;
				mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
				return null; // it shines in the inventory that is open now
			}
			case STORAGE -> {
				mc.gui.setScreen(null);
				boolean ec = p.key().startsWith("ec:");
				mc.player.connection.sendCommand((ec ? "enderchest " : "backpack ") + page);
				return null; // the page opens with the item shining
			}
			case WARDROBE -> {
				mc.gui.setScreen(null);
				mc.player.connection.sendCommand("wardrobe");
				return page > 1 ? p.label() + " - turn to page " + page + "." : null;
			}
			case PETS -> {
				mc.gui.setScreen(null);
				mc.player.connection.sendCommand("pets");
				return page > 1 ? e.name + " is on page " + page + " of the Pets menu." : null;
			}
			case SACKS -> {
				mc.gui.setScreen(null);
				mc.player.connection.sendCommand("sacks");
				return null;
			}
			case MUSEUM -> {
				mc.gui.setScreen(null);
				mc.player.connection.sendCommand("warp museum");
				return e.name + " is in your museum (" + IslandChests.museumSection(p.key()) + ").";
			}
			case ISLAND -> {
				mc.gui.setScreen(null);
				return chestsSaid(e);
			}
		}
		return null;
	}

	/** "Show all": every chest on your island that holds the item glows; the way leads to the nearest. */
	public static String goChests(ItemIndex.Entry e, List<ItemIndex.Place> chests) {
		Minecraft mc = Minecraft.getInstance();
		if (chests.isEmpty() || mc.player == null) return null;
		begin(e, chests.get(0));
		for (ItemIndex.Place p : chests) target.chests.add(IslandChests.blocks(p.key()));
		mc.gui.setScreen(null);
		return chestsSaid(e);
	}

	private static String chestsSaid(ItemIndex.Entry e) {
		if (IslandChests.onOwnIsland()) {
			startWay();
			return null; // the way and the glow say it
		}
		return e.name + " is in " + (target.chests.size() > 1 ? target.chests.size() + " chests" : "a chest") + " on your island - the way starts when you are there.";
	}

	private static void begin(ItemIndex.Entry e, ItemIndex.Place p) {
		stopWay();
		MATCH.clear();
		target = new Target(e, p, inInventory(e.uuid, e.id, e.name));
		wayStarted = false;
		inventoryOpened = false;
	}

	/** Nothing is looked for any more (a new search, or /sg find stop). */
	public static void stop() {
		stopWay();
		target = null;
		MATCH.clear();
	}

	/** Whether something is looked for. */
	public static boolean active() {
		return target != null;
	}

	private static boolean ours(Navigator.Target t) {
		return t != null && t.name().startsWith(WAY);
	}

	private static void stopWay() {
		if (ours(Navigator.target())) Navigator.stop();
	}

	private static Vec3 centre(List<BlockPos> b) {
		double x = 0, z = 0;
		for (BlockPos p : b) {
			x += p.getX() + 0.5;
			z += p.getZ() + 0.5;
		}
		return new Vec3(x / b.size(), b.get(0).getY(), z / b.size());
	}

	/** The way to the nearest chest still to open. */
	private static void startWay() {
		Minecraft mc = Minecraft.getInstance();
		Target t = target;
		if (t == null || mc.player == null) return;
		Vec3 best = null;
		double bd = Double.MAX_VALUE;
		for (List<BlockPos> c : t.chests) {
			if (c.isEmpty()) continue;
			Vec3 v = centre(c);
			double d = v.distanceToSqr(mc.player.position());
			if (d < bd) {
				bd = d;
				best = v;
			}
		}
		if (best == null) return;
		Navigator.Target nt = new Navigator.Target(WAY + t.name, best, PINK, 2.5, false);
		Navigator.walk(nt); // on foot, over the island's ground
		Navigator.plain(nt); // the chest's own rainbow glow marks it, not the navigator's box
		Navigator.go(nt);
		wayStarted = true;
	}

	/** A chest's menu opened ({@link IslandChests}): that chest stops glowing; the way goes on to the next one, if any. */
	static void chestOpened(BlockPos a, BlockPos b) {
		Target t = target;
		if (t == null || t.chests.isEmpty()) return;
		boolean removed = t.chests.removeIf(c -> c.contains(a) || b != null && c.contains(b));
		if (!removed) return;
		stopWay();
		wayStarted = false; // the next tick leads on to the nearest one left (outside this menu)
	}

	/** The Pets menu or a museum section closed or turned its page: if the item was on it, you saw it shine - looking ends. */
	static void menuClosed(AbstractContainerMenu menu) {
		Target t = target;
		if (t == null || t.place.source() != ItemIndex.Source.PETS && t.place.source() != ItemIndex.Source.MUSEUM) return;
		int n = Math.min(54, menu.slots.size());
		for (int i = 0; i < n; i++) {
			if (matches(menu.getSlot(i).getItem())) {
				stop();
				return;
			}
		}
	}

	/** How many of the item are in your inventory now. */
	private static long inInventory(String uuid, String id, String name) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return 0;
		long n = 0;
		var inv = mc.player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (!s.isEmpty() && same(s, uuid, id, name)) n += s.getCount();
		}
		return n;
	}

	private static boolean same(ItemStack s, String uuid, String id, String name) {
		if (!uuid.isEmpty()) return uuid.equals(ItemIndex.uuid(s));
		return id.equals(SbKey.idOf(s)) && name.equals(Rx.noCodes(s.getHoverName().getString()).strip());
	}

	/** Whether this stack is the one looked for (worked out once per stack). */
	static boolean matches(ItemStack s) {
		Target t = target;
		if (t == null || s == null || s.isEmpty()) return false;
		Boolean m = MATCH.get(s);
		if (m == null) {
			m = same(s, t.uuid, t.id, t.name);
			MATCH.put(s, m);
		}
		return m;
	}

	private static void tick(Minecraft mc) {
		Target t = target;
		if (t == null || mc.player == null || ++ticks % 10 != 0) return;
		long now = System.currentTimeMillis();
		if (now - t.since > FORGET) {
			stop();
			return;
		}
		if (t.place.source() == ItemIndex.Source.INVENTORY) {
			// it shines while the inventory opened for it is open
			boolean open = mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen;
			if (inventoryOpened && !open && now - t.since > 1000 || now - t.since > 60_000) stop();
			return;
		}
		// taken: more of it in your inventory than when it started
		if (inInventory(t.uuid, t.id, t.name) > t.had) {
			stop();
			LuckShow.say("Got it: " + t.name, PINK);
			return;
		}
		if (!t.chests.isEmpty()) {
			if (IslandChests.onOwnIsland()) {
				if (!wayStarted && mc.gui.screen() == null) startWay(); // you came to your island (or opened one chest of several)
			} else {
				wayStarted = false; // the navigator lets the way go on another island; it starts again when you are back
			}
		} else if (t.place.source() == ItemIndex.Source.ISLAND && mc.gui.screen() == null && now - t.since > 2000) {
			stop(); // every chest was opened and closed again without taking it: it shone in them - looking ends
		}
	}

	/** The rainbow at a moment, {@code shift} along the colours (0 .. 1). */
	private static int rainbow(double shift) {
		double hue = System.currentTimeMillis() / 2400.0 + shift;
		return java.awt.Color.HSBtoRGB((float) (hue - Math.floor(hue)), 0.8f, 1f) & 0xFFFFFF;
	}

	/**
	 * The tile behind an item in a menu or an overlay: the rainbow for the item looked for (instead of its rarity tile). True when it was
	 * painted - the rarity tile is left out then.
	 */
	public static boolean tile(GuiGraphicsExtractor g, ItemStack s, int x, int y, int w, int h) {
		if (!wanted(s)) return false;
		Glass.round(g, x, y, w, h, 2, Glass.argb(0xE0, rainbow(0)), Glass.argb(0xA0, rainbow(0.33)));
		Glass.outline(g, x, y, w, h, 2, Glass.argb(0xFF, rainbow(0.66)));
		return true;
	}

	/** Whether this is the item looked for. */
	public static boolean wanted(ItemStack s) {
		return target != null && matches(s);
	}

	/** In the world, once per frame: the chests still to open in the rainbow, filled (a large chest as one box). */
	public static void emit() {
		Target t = target;
		if (t == null || t.chests.isEmpty() || !IslandChests.onOwnIsland()) return;
		int edge = rainbow(0), fill = rainbow(0.5);
		for (List<BlockPos> b : t.chests) {
			if (b.isEmpty()) continue;
			AABB box = new AABB(b.get(0));
			for (int i = 1; i < b.size(); i++) box = box.minmax(new AABB(b.get(i)));
			Gizmos.cuboid(box.inflate(0.03), GizmoStyle.strokeAndFill(0xFF000000 | edge, 3.0f, 0x66000000 | fill)).setAlwaysOnTop();
		}
	}
}
