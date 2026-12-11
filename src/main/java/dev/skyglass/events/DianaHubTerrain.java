package dev.skyglass.events;

import java.util.HashSet;
import java.util.Set;

/** Measured main-Hub chunk footprint plus observed block-level terrain. */
final class DianaHubTerrain {
    // The Hub after Hypixel's Hub update (December 2026): the colosseum on the east side is gone, the new fairy forest has grass east
    // to x 203. Chunk ranges of the island and where burrows were dug, measured by SkyblockOverhaul (11.12.2026); see diana.NOTICE.txt.
    // Before (November): the island ended at x 174 - a burrow in the fairy forest was not seen and the guess went to a wrong block.
    static final int MIN_Y = 52, MAX_Y = 110, MAX_X = 204;
    private static final int[][] ROWS = {
        {-10,0}, {-10,2}, {-11,4}, {-12,6}, {-13,8}, {-13,9}, {-13,9},
        {-13,8}, {-14,8}, {-14,8}, {-15,8}, {-15,8}, {-15,6}, {-15,6},
        {-16,6}, {-17,7}, {-18,7}, {-18,9}, {-18,12}, {-18,13}, {-17,13},
        {-17,12}, {-17,-11,-5,12}, {-3,11}, {2,9}, {3,8}
    };
    static boolean islandChunk(int cx, int cz) {
        int row = cz + 13;
        if (row < 0 || row >= ROWS.length) return false;
        int[] ranges = ROWS[row];
        for (int i = 0; i < ranges.length; i += 2)
            if (cx >= ranges[i] && cx <= ranges[i+1]) return true;
        return false;
    }
    static boolean inside(int x, int y, int z) {
        return x >= -283 && x <= MAX_X && z >= -208 && z < 208 && y >= MIN_Y && y <= MAX_Y
                && islandChunk(x >> 4, z >> 4);
    }
    private final Set<Long> grass = new HashSet<>(), surface = new HashSet<>(), chunks = new HashSet<>(), invalid = new HashSet<>();
    void clear() { grass.clear(); surface.clear(); chunks.clear(); invalid.clear(); }
    void observe(long block, boolean diggable, boolean top) {
        if (diggable) { grass.add(block); invalid.remove(block); }
        else { grass.remove(block); invalid.add(block); }
        if (diggable && top) surface.add(block); else surface.remove(block);
    }
    boolean verified(long block, boolean top) { return (top ? surface : grass).contains(block); }
    boolean scanned(long chunk) { return chunks.contains(chunk); }
    void scannedChunk(long chunk) { chunks.add(chunk); }
    /** Unknown positions inside the footprint are provisional; measured non-grass is not. */
    boolean allowsUnloaded(int x, int y, int z, long block) {
        return inside(x,y,z) && (grass.contains(block) || !invalid.contains(block) && !scanned(chunkKey(x >> 4, z >> 4)));
    }
    static long chunkKey(int x, int z) { return ((long) x << 32) ^ (z & 0xffffffffL); }
}
