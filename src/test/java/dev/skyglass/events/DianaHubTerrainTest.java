package dev.skyglass.events;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DianaHubTerrainTest {
    @Test void unknownTerrainNeverVerified() {
        var terrain = new DianaHubTerrain();
        assertFalse(terrain.verified(42, false));
        assertFalse(terrain.verified(42, true));
    }
    @Test void confirmedGrassRemainsKnownAndOverhangIsNotSurface() {
        var terrain = new DianaHubTerrain();
        terrain.observe(1, true, true);
        terrain.observe(2, true, false);
        assertTrue(terrain.verified(1, true));
        assertTrue(terrain.verified(2, false));
        assertFalse(terrain.verified(2, true));
        terrain.observe(1, false, false);
        assertFalse(terrain.verified(1, false));
    }
    @Test void cacheDoesNotCrossWorlds() {
        var terrain = new DianaHubTerrain();
        long chunk = DianaHubTerrain.chunkKey(-2, 3);
        terrain.scannedChunk(chunk);
        terrain.observe(5, true, true);
        assertTrue(terrain.scanned(chunk));
        assertFalse(terrain.scanned(DianaHubTerrain.chunkKey(3, -2)));
        terrain.clear();
        assertFalse(terrain.scanned(chunk));
        assertFalse(terrain.verified(5, true));
    }
    @Test void unknownIslandChunkIsVisibleUntilTerrainIsKnown() {
        var terrain = new DianaHubTerrain();
        assertTrue(terrain.allowsUnloaded(-240,70,80,42));
        terrain.observe(42,false,false);
        assertFalse(terrain.allowsUnloaded(-240,70,80,42));
        terrain.observe(42,true,false);
        assertTrue(terrain.allowsUnloaded(-240,70,80,42));
    }
    @Test void fullyScannedChunkRejectsUnknownBlocksButKeepsGrass() {
        var terrain = new DianaHubTerrain();
        terrain.scannedChunk(DianaHubTerrain.chunkKey(-15,5));
        assertFalse(terrain.allowsUnloaded(-240,70,80,43));
        terrain.observe(43,true,false);
        assertTrue(terrain.allowsUnloaded(-240,70,80,43));
    }
    @Test void footprintExcludesNeighborRingAndGap() {
        var terrain = new DianaHubTerrain();
        assertTrue(terrain.allowsUnloaded(0,70,-200,1));
        assertFalse(terrain.allowsUnloaded(160,70,-200,2));
        assertFalse(terrain.allowsUnloaded(-120,70,150,3));
        assertTrue(terrain.allowsUnloaded(180,70,80,4)); // the fairy forest since the Hub update
        assertFalse(terrain.allowsUnloaded(206,70,80,8)); // past its east end
        assertFalse(terrain.allowsUnloaded(150,70,20,9)); // where the colosseum was
        assertFalse(terrain.allowsUnloaded(0,111,0,5));
        assertFalse(terrain.allowsUnloaded(0,51,0,6));
        assertTrue(terrain.allowsUnloaded(-207,109,88,7));
    }
}
