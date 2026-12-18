package dev.skyglass.mining;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;

final class CommissionVein {
	static List<BlockPos> connectedVein(BlockPos start, boolean tungsten, Predicate<BlockPos> matches) {
		// Follow tungsten across the whole local scan. Keep dense materials like Glacite bounded.
		int radius = tungsten ? CommissionGuide.AREA_R : 14;
		List<BlockPos> out = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>();
		ArrayDeque<BlockPos> open = new ArrayDeque<>();
		open.add(start);
		seen.add(start);
		while (!open.isEmpty() && (tungsten || out.size() < 96)) {
			BlockPos p = open.poll();
			out.add(p);
			for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dy == 0 && dz == 0) continue;
				BlockPos n = p.offset(dx, dy, dz);
				if (Math.abs(n.getX() - start.getX()) > radius || Math.abs(n.getY() - start.getY()) > radius || Math.abs(n.getZ() - start.getZ()) > radius) continue;
				if (seen.add(n) && matches.test(n)) open.add(n);
			}
		}
		return out;
	}
}
