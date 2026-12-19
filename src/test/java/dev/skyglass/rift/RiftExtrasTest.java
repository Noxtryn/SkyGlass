package dev.skyglass.rift;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class RiftExtrasTest {
	@Test void stages() {
		assertEquals(1,RiftSignals.boss("[Lv10] B 1,000/1,000"));
		assertEquals(2,RiftSignals.boss("Ba 800/1000"));
		assertEquals(3,RiftSignals.boss("Bac 600/1,000"));
		assertEquals(4,RiftSignals.boss("Bact 400/1,000"));
		assertEquals(5,RiftSignals.boss("Bacte 200/1,000"));
		assertEquals(0,RiftSignals.boss("Bacte 0/1,000"));
		assertEquals(0,RiftSignals.boss("Blobbercyst 400/1000"));
	}
	@Test void onlyServerGrowthMessages() {
		assertEquals(2,RiftSignals.growth("B is growing into Ba!"));
		assertEquals(5,RiftSignals.growth("Bact is growing into Bacte!"));
		assertEquals(0,RiftSignals.growth("Player: B is growing into Ba!"));
		assertEquals(0,RiftSignals.growth("B is growing into Bacte!"));
	}
	@Test void phaseDoesNotRepeatOrGoBack() {
		var s = new RiftSignals();
		assertTrue(s.phase(2,100));
		assertFalse(s.phase(2,600));
		assertFalse(s.phase(1,800));
		assertEquals("2/5 · 0:01",s.stage(1100));
		assertTrue(s.phase(3,1200));
		assertEquals("",s.stage(20000));
		assertTrue(s.phase(1,22000));
	}
	@Test void puffWindow() {
		var s = new RiftSignals();
		assertTrue(s.puff(100));
		assertFalse(s.puff(25099));
		assertTrue(s.puff(25100));
		assertEquals("Puff now!",s.mountain(25100));
		assertTrue(RiftSignals.isPuff("[Lv7] Puff 100"));
		assertFalse(RiftSignals.isPuff("Pufferfish"));
	}
	@Test void gravityExpires() {
		var s = new RiftSignals();
		s.gravity(500);
		assertEquals("Gravity ~10:00",s.mountain(500));
		assertEquals("",s.mountain(600500));
	}
	@Test void separateCaches() {
		assertTrue(RiftStorage.included("rift:ec:3",2));
		assertTrue(RiftStorage.included("rift:bp:2",0));
		assertFalse(RiftStorage.included("bp:2",2));
		assertFalse(RiftStorage.included("rift:overview",0));
		assertFalse(RiftStorage.included("rift:inventory",2));
		assertTrue(RiftStorage.included("rift:inventory",1));
	}
	@Test void layoutRoundTrip() {
		assertTrue(RiftSignals.validLayout(RiftSignals.layout(true,false)));
		assertTrue(RiftSignals.validLayout(RiftSignals.layout(false,true)));
		assertFalse(RiftSignals.validLayout("SG-RIFT-1/grid/unknown"));
	}
	@Test void ranksAndMissingValues() {
		var rows = RiftWeight.parse("""
			{"entries":[{"username":"Star"},{"username":"Moon","weight":14.1},{"username":"STAR"},{"username":"!"}]}
			""");
		assertEquals(2,rows.size());
		assertEquals("",rows.getFirst().score());
		assertEquals("14.10",rows.getLast().score());
		assertEquals(2,rows.getLast().rank());
		assertTrue(RiftWeight.parse("{}").isEmpty());
	}
	@Test void manualRankingOrder() {
		var rows = RiftWeight.parse("""
			[{"username":"Test","rank":9},{"username":"Example","rank":2}]
			""");
		assertEquals("Example",rows.getFirst().name());
	}
}
