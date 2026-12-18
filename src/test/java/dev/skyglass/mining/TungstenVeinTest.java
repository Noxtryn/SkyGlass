package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashSet;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class TungstenVeinTest {
	@Test
	void followsTheInteriorAndDiagonalBeyondTheOldLimits() {
		var vein = new HashSet<BlockPos>();
		for (int x = 0; x < 20; x++) for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++)
			vein.add(new BlockPos(x, y, z));
		vein.add(new BlockPos(20, 3, 3));
		var separate = new BlockPos(22, 3, 3);
		var found = CommissionVein.connectedVein(BlockPos.ZERO, true, p -> vein.contains(p) || p.equals(separate));
		assertEquals(vein, new HashSet<>(found));
		assertEquals(96, CommissionVein.connectedVein(BlockPos.ZERO, false, vein::contains).size());
	}
}
