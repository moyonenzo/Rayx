package nzlz;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;

/** Integer grid edges relative to the player. The maximum display radius is 64.
 * Bits 0..23: Z, Y, X biased by 128. Then axis (2), RGB (24) and length minus one (8).
 * The bias lets a contiguous run cross zero without carrying into another field.
 */
public final class GridEdges {
    private final Long2ByteOpenHashMap edges = new Long2ByteOpenHashMap();
    private boolean large;
    public void add(int x, int y, int z, int axis, int rgb) {
        mark(x, y, z, axis, rgb, 16);
    }
    private void mark(int x, int y, int z, int axis, int rgb, int side) {
        long key = ((long)rgb << 26) | ((long)axis << 24) | ((x+128) << 16) | ((y+128) << 8) | (z+128);
        edges.put(key, (byte)(edges.get(key) | side));
    }
    public void cube(int x, int y, int z, int color) {
        for (int a = 0; a <= 1; a++) {
            for (int b = 0; b <= 1; b++) {
                int side = 1 << (2 * a + b);
                mark(x, y + a, z + b, 0, color, side);
                mark(x + a, y, z + b, 1, color, side);
                mark(x + a, y + b, z, 2, color, side);
            }
        }
    }
    public boolean isEmpty() { return edges.isEmpty(); }
    public void release() {
        edges.clear();
        if (large) {
            edges.trim(512);
            large = false;
        }
    }
    public static int x(long edge) { return ((int)(edge >> 16) & 255) - 128; }
    public static int y(long edge) { return ((int)(edge >> 8) & 255) - 128; }
    public static int z(long edge) { return ((int)edge & 255) - 128; }
    public static int axis(long edge) { return (int)(edge >> 24) & 3; }
    public static int rgb(long edge) { return (int)(edge >> 26) & 0xFFFFFF; }
    public static int length(long edge) { return (int)(edge >> 50) + 1; }

    // Each grid edge has four possible incident cubes. A flat pair or a
    // fully enclosed edge has no crease. Keep diagonal pairs and inside bends.
    private static boolean crease(int mask) {
        return switch (mask) {
            case 0, 3, 5, 10, 12, 15 -> false;
            default -> true;
        };
    }

    /** Merge collinear segments on the boundary of the union. */
    public long[] finish() {
        large |= edges.size() > 4096;
        LongArrayList runs = new LongArrayList();
        var it = edges.long2ByteEntrySet().fastIterator();
        while (it.hasNext()) {
            var entry = it.next();
            if (!crease(entry.getByteValue())) continue;
            long edge = entry.getLongKey();
            long step = 1L << (16 - 8 * axis(edge));
            if (crease(edges.get(edge - step))) continue;
            long extra = 0;
            while (crease(edges.get(edge + (extra + 1) * step))) extra++;
            runs.add(edge | (extra << 50));
        }
        edges.clear();
        return runs.toLongArray();
    }
}
