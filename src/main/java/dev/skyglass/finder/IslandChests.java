package dev.skyglass.finder;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.PageData;
import dev.skyglass.data.PageStore;
import dev.skyglass.util.Rx;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

/**
 * What the item finder learns by itself (6.12.2026): the chests on your Private Island - each time you open one, what lies in it, under
 * the chest's place - and the pages of the Pets menu. Both go into the storage cache of the profile you are on ({@link PageStore}, keys
 * "chest:x,y,z" - with the other half of a large chest after a ";" - and "pets:page"), so they are kept like the backpacks. A chest
 * that is gone from your island when you come by is forgotten.
 */
public final class IslandChests {
	private IslandChests() {
	}

	static final String PREFIX = "chest:";
	/** 6.12.2026: the museum's sections ("Museum ➜ Combat"), as "museum:combat:1". */
	static final String MUSEUM = "museum:";
	/** "(1/3) Pets", or "Pets" with one page. */
	private static final Pattern PETS = Pattern.compile("^(?:\\((\\d+)/(\\d+)\\) )?Pets$");
	/** A section of your museum: "Museum ➜ Combat", with its page in front or behind when it has more than one. */
	private static final Pattern MUSEUM_MENU = Pattern.compile("^(?:\\((\\d+)/\\d+\\) )?Museum ➜ (.+?)(?: \\((\\d+)/\\d+\\))?$");

	/** The museum section of a key ("museum:special_items:1" -> "Special Items"). */
	static String museumSection(String key) {
		String[] p = key.split(":");
		if (p.length < 2) return "";
		StringBuilder b = new StringBuilder();
		for (String w : p[1].split("_")) {
			if (w.isEmpty()) continue;
			if (b.length() > 0) b.append(' ');
			b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		}
		return b.toString();
	}

	/** The cache key of a museum section's page from its menu title, or null for another menu. */
	static String museumKey(String title) {
		Matcher m = MUSEUM_MENU.matcher(title);
		if (!m.matches()) return null;
		String page = m.group(1) != null ? m.group(1) : m.group(3) != null ? m.group(3) : "1";
		return MUSEUM + m.group(2).strip().toLowerCase(java.util.Locale.ROOT).replace(' ', '_') + ":" + page;
	}
	/** The chest you just clicked (and its other half), until its menu opens. */
	private static BlockPos pending, pendingOther;
	private static long pendingAt;
	private static int ticks;

	public static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide()) clicked(level, hit.getBlockPos());
			return InteractionResult.PASS;
		});
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?> cs)) return;
			if (pending != null && System.currentTimeMillis() - pendingAt < 3000 && screen instanceof ContainerScreen) {
				BlockPos a = pending, b = pendingOther;
				pending = null;
				ItemFinder.chestOpened(a, b);
				if (GlassConfig.get().finderChests) follow(cs, chest(a, b));
				return;
			}
			String title = Rx.noCodes(screen.getTitle().getString()).strip();
			Matcher m = PETS.matcher(title);
			if (m.matches() && GlassConfig.get().finderPets) follow(cs, "pets:" + (m.group(1) == null ? 1 : Integer.parseInt(m.group(1))));
			String museum = museumKey(title);
			if (museum != null && GlassConfig.get().finderMuseum) follow(cs, museum);
		});
		ClientTickEvents.END_CLIENT_TICK.register(IslandChests::tick);
	}

	/** Your own island: the board's place says "Your Island" (visiting someone, it names their island) - only its chests are yours. */
	static boolean onOwnIsland() {
		if (BoardReader.island() != Island.PRIVATE) return false;
		dev.skyglass.board.BoardState st = BoardReader.state();
		return st != null && st.location != null && st.location.toLowerCase(java.util.Locale.ROOT).contains("your island");
	}

	/** A block was clicked on your island: a chest's menu is about to open. */
	private static void clicked(Level level, BlockPos pos) {
		if (!onOwnIsland()) return;
		BlockState st = level.getBlockState(pos);
		if (!(st.getBlock() instanceof ChestBlock)) return;
		pending = pos.immutable();
		pendingOther = st.hasProperty(ChestBlock.TYPE) && st.getValue(ChestBlock.TYPE) != ChestType.SINGLE
				? pos.relative(ChestBlock.getConnectedDirection(st)).immutable() : null;
		pendingAt = System.currentTimeMillis();
	}

	/** The cache key of a chest: its place, and the other half's for a large one - always in the same order. */
	static String chest(BlockPos a, BlockPos b) {
		if (b != null && b.asLong() < a.asLong()) {
			BlockPos t = a;
			a = b;
			b = t;
		}
		return PREFIX + a.getX() + "," + a.getY() + "," + a.getZ() + (b == null ? "" : ";" + b.getX() + "," + b.getY() + "," + b.getZ());
	}

	/** The blocks of a chest's key (one, or two for a large chest); empty for another key. */
	static List<BlockPos> blocks(String key) {
		List<BlockPos> out = new ArrayList<>();
		if (!key.startsWith(PREFIX)) return out;
		for (String part : key.substring(PREFIX.length()).split(";")) {
			String[] c = part.split(",");
			if (c.length != 3) continue;
			try {
				out.add(new BlockPos(Integer.parseInt(c[0].strip()), Integer.parseInt(c[1].strip()), Integer.parseInt(c[2].strip())));
			} catch (NumberFormatException ignored) {
				// not a place
			}
		}
		return out;
	}

	/** The first block of a chest's key as {x, y, z}, or null. */
	static int[] posOf(String key) {
		List<BlockPos> b = blocks(key);
		return b.isEmpty() ? null : new int[] {b.get(0).getX(), b.get(0).getY(), b.get(0).getZ()};
	}

	/** While the menu is open (and once more when it closes) its contents go into the cache under the key. */
	private static void follow(AbstractContainerScreen<?> screen, String key) {
		if (key.startsWith(PREFIX)) forgetOverlapping(key);
		ScreenEvents.afterTick(screen).register(s -> snap(screen, key));
		ScreenEvents.remove(screen).register(s -> {
			snap(screen, key);
			if (key.startsWith("pets:") || key.startsWith(MUSEUM)) ItemFinder.menuClosed(screen.getMenu());
		});
	}

	/** A chest that became a large one (or the other way round) had another key: the old one goes. */
	private static void forgetOverlapping(String key) {
		List<BlockPos> mine = blocks(key);
		PageStore store = PageStore.get();
		boolean removed = store.all().keySet().removeIf(k -> {
			if (!k.startsWith(PREFIX) || k.equals(key)) return false;
			for (BlockPos p : blocks(k)) if (mine.contains(p)) return true;
			return false;
		});
		if (removed) store.markDirty();
	}

	private static void snap(AbstractContainerScreen<?> screen, String key) {
		AbstractContainerMenu menu = screen.getMenu();
		int rows = menu instanceof ChestMenu cm ? cm.getRowCount() : 0;
		if (rows <= 0) return;
		ItemStack[] fresh = new ItemStack[rows * 9];
		for (int i = 0; i < fresh.length; i++) fresh[i] = menu.getSlot(i).getItem();
		PageStore store = PageStore.get();
		PageData d = store.getOrCreate(key, rows);
		int page = key.startsWith("pets:") || key.startsWith(MUSEUM) ? ItemIndex.page(key) : 1;
		if (d.update(fresh, screen.getTitle().getString(), page, 1, rows)) store.markDirty();
	}

	/** On your island, now and then: a chest whose place is loaded and holds no chest any more is forgotten. */
	private static void tick(Minecraft mc) {
		if (++ticks % 100 != 0 || mc.level == null || !onOwnIsland()) return;
		PageStore store = PageStore.get();
		boolean removed = store.all().keySet().removeIf(k -> {
			if (!k.startsWith(PREFIX)) return false;
			List<BlockPos> b = blocks(k);
			if (b.isEmpty()) return true;
			for (BlockPos p : b) if (!mc.level.isLoaded(p) || mc.level.getBlockState(p).getBlock() instanceof ChestBlock) return false;
			return true;
		});
		if (removed) store.markDirty();
	}
}
