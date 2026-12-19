package dev.skyglass.rift;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RiftVisualTest {
	@Test void trailFollowsArc() {
		Vec3 a = new Vec3(1,2,3), b = new Vec3(5,4,7);
		assertEquals(a, RiftLight.interpolate(a,b,0,1.25));
		assertEquals(b, RiftLight.interpolate(a,b,1,1.25));
		assertEquals(new Vec3(3,4.25,5), RiftLight.interpolate(a,b,.5,1.25));
	}
	@Test void motionLoops() {
		assertEquals(0, RiftLight.phase(1600));
		assertEquals(.5, RiftLight.phase(800));
		assertTrue(RiftLight.phase(-1) < 1 && RiftLight.phase(-1) > 0);
	}
	@Test void avoidsDoubleCountingMania() {
		RiftFight f = new RiftFight();
		f.sample(true,false,0);
		f.sample(true,true,500);
		f.sample(true,false,900);
		f.sample(true,true,1500);
		assertEquals("Mania 1 · 0:01", f.phase(1500));
		f.sample(true,false,2400);
		f.sample(true,true,2600);
		assertEquals(2, f.count());
		f.sample(false,false,4700);
		assertEquals("",f.phase(4700));
		assertEquals(0, f.count());
	}
}
