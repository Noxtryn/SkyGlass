package dev.skyglass.garden;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.data.SbKey;
import dev.skyglass.garden.GreenhousePlan.Cell;
import dev.skyglass.garden.GreenhousePlan.Plant;
import dev.skyglass.garden.GreenhousePlan.Soil;
import dev.skyglass.garden.GreenhousePlan.Tile;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Observes the selected plot on the client and shows a marker for one planned field. */
public final class Greenhouse {
	private Greenhouse() { }
	private record Region(BlockPos origin, int width, int depth) {
		BlockPos at(Tile tile) { return origin.offset(tile.x(), 0, tile.z()); }
	}
	private static ClientLevel world;
	private static BlockPos first;
	private static Screen scanReturn;
	private static boolean selecting;
	private static Region region;
	private static Cell[][] snapshot;
	private static final Map<Tile, Plant> corrections = new HashMap<>();
	private static BlockPos marker;
	private static int markerColor;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (world != null && (mc.level != world || mc.player == null)) reset();
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			Minecraft mc = Minecraft.getInstance();
			if (!selecting || hand != InteractionHand.MAIN_HAND || !level.isClientSide() || level != world || player != mc.player) {
				return InteractionResult.PASS;
			}
			mark(mc, hit.getBlockPos());
			return InteractionResult.FAIL;
		});
	}

	public static Screen screen(Screen parent) {
		selecting = false;
		first = null;
		scanReturn = null;
		if (Minecraft.getInstance().level != world) reset();
		refresh();
		return new GreenhouseScreen(parent);
	}

	static boolean inGarden() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level != null && mc.player != null && BoardReader.island() == Island.GARDEN;
	}

	static void beginScan(Screen parent) {
		Minecraft mc = Minecraft.getInstance();
		if (!inGarden()) return;
		if (mc.level != world) reset();
		world = mc.level;
		selecting = true;
		first = null;
		marker = null;
		scanReturn = parent;
		mc.gui.setScreen(null);
		message(mc, "Right-click a corner of your Greenhouse bed.");
	}

	private static void mark(Minecraft mc, BlockPos hit) {
		if (soil(world.getBlockState(hit)) == Soil.BLOCKED) hit = hit.below();
		if (soil(world.getBlockState(hit)) == Soil.BLOCKED) {
			message(mc, "Choose a planting tile in the Greenhouse.");
			return;
		}
		if (first == null) {
			first = hit.immutable();
			message(mc, "Right-click the diagonally opposite corner of the bed.");
			return;
		}
		int width = Math.abs(hit.getX() - first.getX()) + 1, depth = Math.abs(hit.getZ() - first.getZ()) + 1;
		if (hit.getY() != first.getY() || width > GreenhousePlan.MAX_SIDE || depth > GreenhousePlan.MAX_SIDE) {
			message(mc, "Choose the opposite corner on the same level, up to 10 × 10.");
			return;
		}
		BlockPos origin = new BlockPos(Math.min(hit.getX(), first.getX()), hit.getY(), Math.min(hit.getZ(), first.getZ()));
		region = new Region(origin, width, depth);
		corrections.clear();
		Screen parent = scanReturn;
		selecting = false;
		first = null;
		scanReturn = null;
		mc.execute(() -> mc.gui.setScreen(screen(parent)));
	}

	private static void message(Minecraft mc, String text) {
		dev.skyglass.gui.LuckShow.alert("Greenhouse", text, dev.skyglass.ui.Ui.MINT);
	}

	static Cell[][] bed() {
		if (snapshot == null) return null;
		Cell[][] bed = new Cell[snapshot.length][];
		for (int row = 0; row < snapshot.length; row++) bed[row] = snapshot[row].clone();
		corrections.forEach((tile, plant) -> {
			Cell cell = snapshot[tile.z()][tile.x()];
			if (cell.soil() != Soil.BLOCKED) bed[tile.z()][tile.x()] = new Cell(cell.soil(), plant);
		});
		return bed;
	}

	static void correct(Tile tile, Plant plant) {
		if (plant == null) corrections.remove(tile);
		else corrections.put(tile, plant);
	}

	static boolean corrected(Tile tile) { return corrections.containsKey(tile); }

	static void refresh() {
		Minecraft mc = Minecraft.getInstance();
		if (region == null || world == null || mc.level != world) return;
		Map<Tile, Plant> displays = new HashMap<>();
		BlockPos origin = region.origin();
		AABB area = new AABB(origin.getX(), origin.getY() - 0.1, origin.getZ(), origin.getX() + region.width(),
				origin.getY() + 2.5, origin.getZ() + region.depth());
		for (Display.ItemDisplay display : world.getEntitiesOfClass(Display.ItemDisplay.class, area)) {
			observe(displays, display.blockPosition(), display.getSlot(0).get(), true);
		}
		for (ArmorStand stand : world.getEntitiesOfClass(ArmorStand.class, area)) {
			ItemStack head = stand.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
			observe(displays, stand.blockPosition(), head, false);
		}
		snapshot = new Cell[region.depth()][region.width()];
		for (int z = 0; z < region.depth(); z++) {
			for (int x = 0; x < region.width(); x++) {
				Tile tile = new Tile(x, z);
				BlockPos position = region.at(tile);
				Soil soil = world.hasChunkAt(position) ? soil(world.getBlockState(position)) : Soil.BLOCKED;
				Plant plant = soil == Soil.BLOCKED ? Plant.UNKNOWN : plantAt(position.above(), displays.get(tile));
				snapshot[z][x] = new Cell(soil, plant);
			}
		}
	}

	private static void observe(Map<Tile, Plant> displays, BlockPos position, ItemStack stack, boolean mayBeCrop) {
		if (stack.isEmpty()) return;
		int x = position.getX() - region.origin().getX(), z = position.getZ() - region.origin().getZ();
		if (x < 0 || z < 0 || x >= region.width() || z >= region.depth()) return;
		Plant plant = GreenhousePlan.identify(SbKey.idOf(stack));
		var model = stack.get(DataComponents.ITEM_MODEL);
		if (plant == Plant.UNKNOWN && model != null && model.getNamespace().equals("hypixel_skyblock")) {
			for (String segment : model.getPath().split("/")) {
				plant = GreenhousePlan.identify(segment);
				if (plant != Plant.UNKNOWN) break;
			}
			mayBeCrop |= model.getPath().contains("greenhouse");
		}
		if (plant == Plant.UNKNOWN && stack.has(DataComponents.CUSTOM_NAME)) plant = GreenhousePlan.identify(stack.getHoverName().getString());
		if (plant != Plant.UNKNOWN || mayBeCrop) displays.merge(new Tile(x, z), plant, (first, next) -> first == Plant.UNKNOWN ? next : first);
	}

	private static Plant plantAt(BlockPos position, Plant display) {
		if (display != null && display != Plant.UNKNOWN) return display;
		BlockState state = world.getBlockState(position);
		if (world.getBlockEntity(position) instanceof SkullBlockEntity skull && skull.getOwnerProfile() != null) {
			Plant plant = GreenhousePlan.identify(skull.getOwnerProfile().partialProfile().name());
			if (plant != Plant.UNKNOWN) return plant;
		}
		if (state.isAir()) return display == null ? Plant.EMPTY : Plant.UNKNOWN;
		if (state.is(Blocks.CARROTS)) return Plant.CARROT;
		if (state.is(Blocks.POTATOES)) return Plant.POTATO;
		if (state.is(Blocks.DEAD_BUSH)) return Plant.DEAD_PLANT;
		return GreenhousePlan.identify(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath());
	}

	private static Soil soil(BlockState state) {
		if (state.is(Blocks.FARMLAND)) return Soil.FARMLAND;
		if (state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT)) return Soil.DIRT;
		if (state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)) return Soil.SAND;
		if (state.is(Blocks.SOUL_SAND)) return Soil.SOUL_SAND;
		if (state.is(Blocks.MYCELIUM)) return Soil.MYCELIUM;
		if (state.is(Blocks.END_STONE)) return Soil.END_STONE;
		return Soil.BLOCKED;
	}

	static void show(Tile tile, int color) {
		marker = region == null ? null : region.at(tile);
		markerColor = color;
	}

	static void clearMarker() { marker = null; }

	public static void emit() {
		if (marker == null || Minecraft.getInstance().level != world || !inGarden()) return;
		AABB box = new AABB(marker.getX() + 0.03, marker.getY() + 1.01, marker.getZ() + 0.03,
				marker.getX() + 0.97, marker.getY() + 1.06, marker.getZ() + 0.97);
		Gizmos.cuboid(box, GizmoStyle.strokeAndFill(0xE0000000 | markerColor, 2f, 0x30000000 | markerColor));
	}

	private static void reset() {
		world = null;
		first = null;
		scanReturn = null;
		selecting = false;
		region = null;
		snapshot = null;
		corrections.clear();
		marker = null;
	}
}
