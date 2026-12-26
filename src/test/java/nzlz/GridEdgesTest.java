package nzlz;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class GridEdgesTest {
    @Test void cubeAndSharedFace() {
        GridEdges grid = new GridEdges();
        grid.cube(0,0,0,0xFFFFFF);
        assertEquals(12, grid.finish().length);
        grid.cube(-1,0,0,0xFFFFFF);
        grid.cube(0,0,0,0xFFFFFF);
        long[] runs = grid.finish();
        assertEquals(12, runs.length);
        assertEquals(16, Arrays.stream(runs).mapToInt(GridEdges::length).sum());
        assertEquals(4, Arrays.stream(runs).filter(line -> GridEdges.length(line) == 2).count());
        assertTrue(grid.isEmpty());
    }

    @Test void densePrismHasNoInternalGrid() {
        GridEdges grid = new GridEdges();
        for (int x = -2; x < 3; x++)
            for (int y = -1; y < 3; y++)
                for (int z = -4; z < 2; z++) grid.cube(x, y, z, 0);
        long[] lines = grid.finish();
        assertEquals(12, lines.length);
        assertEquals(60, Arrays.stream(lines).mapToInt(GridEdges::length).sum());
    }

    @Test void insideCornerAndDiagonalContactRemainVisible() {
        GridEdges grid = new GridEdges();
        for (int count : new int[]{2, 3}) {
            grid.cube(0,0,0,0);
            grid.cube(1,1,0,0);
            if (count == 3) grid.cube(1,0,0,0);
            assertTrue(Arrays.stream(grid.finish()).anyMatch(e -> GridEdges.axis(e) == 2 &&
                GridEdges.x(e) == 1 && GridEdges.y(e) == 1 && GridEdges.z(e) == 0));
        }
    }

    @Test void colorsAndGapsDoNotMerge() {
        GridEdges grid = new GridEdges();
        for (int z = -64; z <= 64; z++) grid.add(65, -63, z, 2, 0xABCDEF);
        grid.add(65,-63,-1,2,0);
        grid.add(65,-63,1,2,0);
        long[] runs = grid.finish();
        assertEquals(3, runs.length);
        long line = Arrays.stream(runs).filter(u -> GridEdges.rgb(u) == 0xABCDEF).findFirst().orElseThrow();
        assertEquals(129, GridEdges.length(line));
        assertEquals(65, GridEdges.x(line));
        assertEquals(-63, GridEdges.y(line));
        assertEquals(-64, GridEdges.z(line));
        assertEquals(2, GridEdges.axis(line));
    }
}
