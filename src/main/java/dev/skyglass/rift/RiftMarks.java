package dev.skyglass.rift;

import dev.skyglass.board.BoardReader;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.world.Soft;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import dev.skyglass.mining.BlockGlow;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class RiftMarks {
	private RiftMarks() {}
	private record Terminal(String color, double x, double y, double z, int rgb) {
		Vec3 pos() { return new Vec3(x, y, z); }
	}
	// West Village terminal positions, also documented in SkyHanni's KloonTerminal.
	private static final List<Terminal> TERMINALS = List.of(
			new Terminal("RED", -69,65,-63,0xFF5757), new Terminal("ORANGE",-44,71,-62,0xFFA04A),
			new Terminal("YELLOW",-39,71,-95,0xFFE551), new Terminal("GREEN",-62,71,-83,0x60F997),
			new Terminal("AQUA",-33,70,-134.5,0x53F5F5), new Terminal("BLUE",-66.5,72,-119,0x669AFF),
			new Terminal("PURPLE",-89,73,-115,0xB084FF), new Terminal("PINK",-110,73,-107,0xFF86CF));
	private record Mark(BlockPos pos, int rgb) {}
	private static final Map<String, List<Vec3>> targets = new HashMap<>();
	private static final List<Mark> nearby = new ArrayList<>();
	private static final Map<BlockPos, Long> timite = new HashMap<>();
	private static Terminal terminal;
	private static MirrorRoute.Step step;
	public static MirrorRoute.Step route() { return step; }
	private static BlockPos lastOre, movedOre, pane, mushroom;
	private static long oreUntil, since, nextScan;
	private static boolean mining, metal;
	public static boolean validColor(String s) { return TERMINALS.stream().anyMatch(t -> t.color.equals(s)); }
	public static Vec3 destination(String key) {
		var player = Minecraft.getInstance().player;
		if (player == null) return null;
		return targets.getOrDefault(key, List.of()).stream()
				.min(Comparator.comparingDouble(p -> p.distanceToSqr(player.position()))).orElse(null);
	}
	static boolean available(String key, Vec3 point) {
		return targets.getOrDefault(key, List.of()).stream().anyMatch(p -> p.distanceToSqr(point) < 1);
	}

	public static void clear() {
		targets.clear();
		RiftPath.stop();
		BlockGlow.clear("rift");
		nearby.clear();
		timite.clear();
		step = null;
		terminal = null;
		lastOre = movedOre = pane = mushroom = null;
		oreUntil = since = nextScan = 0;
		mining = metal = false;
	}

	// #full
	public static void tick(Minecraft mc, String tool, Map<String, List<Vec3>> observed) {
		scan(mc, tool);
		targets.clear();
		targets.putAll(observed);
		if (terminal != null) targets.put("terminal", List.of(terminal.pos()));
		Map<BlockPos, Integer> blocks = new HashMap<>();
		var c = GlassConfig.get();
		for (Mark m : nearby) {
			var state = mc.level.getBlockState(m.pos);
			if (metal && state.is(Blocks.LAPIS_ORE)) {
				blocks.put(m.pos, m.rgb);
				targets.computeIfAbsent("metal", k -> new ArrayList<>()).add(Vec3.atCenterOf(m.pos));
			} else if (c.riftMirror && state.is(Blocks.BARRIER)) blocks.put(m.pos, m.rgb);
		}
		long now = System.currentTimeMillis();
		if (metal && movedOre != null && now < oreUntil && mc.level.getBlockState(movedOre).is(Blocks.LAPIS_ORE))
			blocks.put(movedOre, 0x73FFCA);
		if (mushroom != null) {
			var s = mc.level.getBlockState(mushroom);
			if (s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.BROWN_MUSHROOM))
				blocks.put(mushroom, s.is(Blocks.RED_MUSHROOM) ? 0xFF765F : 0x6CE1FF);
		}
		for (Vec3 b : targets.getOrDefault("berberis", List.of())) blocks.put(BlockPos.containing(b), 0xD083FF);
		RiftQuests.update(mc, tool, targets, blocks, now);
		if (blocks.isEmpty()) BlockGlow.clear("rift");
		else BlockGlow.show("rift", blocks);
		RiftPath.update();
		if (step != null) {
			var points = step.route().points();
			int i = step.next();
			if (i + 1 < points.size()) RiftLight.trail(points.get(i), points.get(i + 1), 0x72FFE1, !step.route().name().equals("Lava maze"), now);
		}
	}

	private static void scan(Minecraft mc, String tool) {
		var c = GlassConfig.get();
		var st = BoardReader.state();
		String area = st == null ? "" : st.location.toLowerCase(Locale.ROOT);
		Vec3 me = mc.player.position();
		step = c.riftRoutes && me.x < -72 && me.x > -320 && me.z > -140 && me.z < -75
				? MirrorRoute.locate(me, step) : null;
		long now = System.currentTimeMillis();
		terminal = null;
		if (c.riftTerminals && area.contains("west village")) {
			double best = 80 * 80;
			for (Terminal t : TERMINALS) {
				double d = t.pos().distanceToSqr(me);
				if (d < best && !RiftRun.hacked(t.color)) { best = d; terminal = t; }
			}
		}
		mining = c.riftTimite && "TIME_GUN".equals(tool);
		metal = c.riftMetal && area.contains("living");
		timite.entrySet().removeIf(e -> now > e.getValue() + 2000);
		if (!mining) pane = null;
		if (!metal) lastOre = movedOre = null;
		if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
			BlockPos p = hit.getBlockPos();
			BlockState s = mc.level.getBlockState(p);
			if (mining && (s.is(Blocks.STAINED_GLASS_PANE.blue()) || s.is(Blocks.STAINED_GLASS_PANE.lightBlue()))) pane = p;
			if (metal && s.is(Blocks.LAPIS_ORE)) lastOre = p;
			if (c.riftCaps && "FARMING_WAND".equals(tool) && (area.contains("dreadfarm") || area.contains("west village"))
					&& s.is(Blocks.BROWN_MUSHROOM) && !p.equals(mushroom)) { mushroom = p; since = now; }
		}
		if (mushroom != null && (now - since > 20000 || !c.riftCaps || me.distanceToSqr(Vec3.atCenterOf(mushroom)) > 144))
			mushroom = null;
		if (now < nextScan) return;
		nextScan = now + 500;
		nearby.clear();
		boolean mirror = c.riftMirror && area.contains("mirror");
		boolean cave = metal;
		if (!mirror && !cave) return;
		BlockPos feet = mc.player.blockPosition();
		for (int dy = -3; dy <= 2; dy++) for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
			BlockPos p = feet.offset(dx, dy, dz);
			BlockState b = mc.level.getBlockState(p);
			if (mirror && b.is(Blocks.BARRIER) && mc.level.getBlockState(p.above()).isAir()
					&& mc.level.getBlockState(p.above(2)).isAir()) nearby.add(new Mark(p, 0x70D8FF));
			else if (metal && b.is(Blocks.LAPIS_ORE)) nearby.add(new Mark(p, 0x6594FF));
		}
		nearby.sort(Comparator.comparingDouble(m -> m.pos.distToCenterSqr(me)));
		if (nearby.size() > 24) nearby.subList(24, nearby.size()).clear();
	}

	public static void changed(BlockPos p, BlockState state) {
		if ((!mining && !metal) || !Soft.on() || !RiftRun.here()) return;
		long now = System.currentTimeMillis();
		if (mining && p.equals(pane) && state.isAir()) {
			if (timite.size() < 64) timite.put(p.immutable(), now + 31000);
			pane = null;
		}
		if (metal && lastOre != null) {
			if (p.equals(lastOre) && !state.is(Blocks.LAPIS_ORE)) oreUntil = now + 4000;
			else if (now < oreUntil && state.is(Blocks.LAPIS_ORE) && p.distSqr(lastOre) <= 144) {
				movedOre = p.immutable();
				lastOre = null;
			}
		}
	}

	public static String closestColor() { return terminal == null ? "" : terminal.color; }

	public static void emit() {
		if (!Soft.on() || !RiftRun.here()) return;
		var mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		long now = System.currentTimeMillis();
		if (step != null && GlassConfig.get().riftRoutes) drawRoute(step);
		if (GlassConfig.get().riftPuffGlow) highlightNearest("puff", "Puff", 0x79E6FF, mc.player.position());
		if (GlassConfig.get().riftBacte) highlightNearest("blob", "Blobbercyst", 0x75FFAF, mc.player.position());
		RiftQuests.emit(mc, now);
		if (terminal != null) {
			Vec3 pos = terminal.pos();
			int distance = (int)Math.round(mc.player.position().distanceTo(pos));
			label(pos.add(0, 1, 0), terminal.color + " · " + distance + "m", terminal.rgb);
		}
		if (mining) timite.forEach((p, end) -> {
			long seconds = Math.max(0, (end - now + 999) / 1000);
			show(p, seconds == 0 ? "Check Timite" : "~" + seconds + "s", seconds < 6 ? 0x66F4B1 : 0x77CCFF);
		});
		if (metal && movedOre != null && now < oreUntil && mc.level.getBlockState(movedOre).is(Blocks.LAPIS_ORE))
			show(movedOre, "Living Metal", 0x73FFCA);
		if (mushroom != null) {
			BlockState b = mc.level.getBlockState(mushroom);
			if (b.is(Blocks.RED_MUSHROOM)) show(mushroom, "Click!", 0xFF765F);
			else if (b.is(Blocks.BROWN_MUSHROOM)) show(mushroom, (now - since) / 100 / 10.0 + "s", 0x6CE1FF);
		}

	}

	private static void highlightNearest(String key, String name, int color, Vec3 player) {
		Vec3 goal = destination(key);
		if (goal == null || goal.distanceToSqr(player) > 48 * 48) return;
		boolean active = RiftPath.active(key);
		RiftLight.halo(goal.add(0, .1, 0), active ? .62 : .42, color, true);
		if (!active) label(goal.add(0, .85, 0), name + " · " + Math.round(goal.distanceTo(player)) + "m", color);
	}

	private static void drawRoute(MirrorRoute.Step current) {
		var points = current.route().points();
		int first = current.next();
		int limit = Math.clamp(GlassConfig.get().riftPreview, 2, 8);
		boolean jump = !current.route().name().equals("Lava maze");
		for (int i = first; i < Math.min(points.size(), first + limit); i++) {
			Vec3 at = points.get(i);
			int rgb = i == first ? 0x58FFD1 : 0xAC9AFF;
			if (i > first) RiftLight.ribbon(points.get(i - 1), at, i == first + 1 ? 0x64EAD9 : rgb, jump);
			RiftLight.halo(at, current.route().size() * .42, rgb, i == first);
			if (i == first) label(at.add(0, .45, 0), current.label() + " · " + Math.round(current.distance()) + "m", rgb);
		}
	}

	private static void show(BlockPos p, String text, int color) {
		if (Minecraft.getInstance().level.getBlockState(p).isAir())
			RiftLight.halo(Vec3.atCenterOf(p), .34, color, false);
		if (!text.isEmpty()) label(Vec3.atCenterOf(p).add(0, .8, 0), text, color);
	}
	static void label(Vec3 pos, String text, int color) {
		Gizmos.billboardText(text, pos, TextGizmo.Style.forColorAndCentered(0xFF000000 | color).withScale(.58f)).setAlwaysOnTop();
	}
	// #end
}
