package nzlz;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class VeinsTest {
    @Test void matchingColorsNeverMergeDistinctIds() {
        var choices = new Preferences();
        choices.add("mod:a");
        choices.add("mod:b");
        choices.update("mod:b", choices.blocks().get("mod:a"));
        assertEquals(choices.blocks().get("mod:a").color(), choices.blocks().get("mod:b").color());
        var veins = new Veins<String>(0, 0, 0, 32);
        int x = -1;
        for (String id : choices.blocks().keySet()) {
            veins.add(new Veins.Run<>(id, x, x, -1, -1));
            x++;
        }
        assertEquals(2, veins.groups().size());
        assertEquals("mod:a", veins.groupAt(-1, -1, -1).type());
        assertEquals("mod:b", veins.groupAt(0, -1, -1).type());
    }

    @Test void aBridgeOutsideTheSphereDoesNotJoinVisibleEnds() {
        // Two vertical columns at X = ±1 connect only at Z = 9.
        for (int range : new int[]{8, 10, 8}) {
            var map = new Veins<String>(.5, .5, .5, range);
            for (int x : new int[]{-1, 1}) for (int z = 6; z <= 8; z++)
                map.add(new Veins.Run<>("ore", x, x, 0, z));
            map.add(new Veins.Run<>("ore", -1, 1, 0, 9));
            var groups = map.groups();
            if (range == 8) {
                assertEquals(2, groups.size());
                assertNull(map.groupAt(0, 0, 9));
                assertNotSame(map.groupAt(-1, 0, 6), map.groupAt(1, 0, 6));
            } else {
                assertEquals(1, groups.size());
                assertEquals(9, groups.getFirst().count());
            }
        }
    }

    @Test void aimingThroughTheHoleOfAnLDoesNotSelectIt() {
        var map = new Veins<String>(0, 0, 0, 32);
        map.add(new Veins.Run<>("ore", 1, 3, 0, 8));
        map.add(new Veins.Run<>("ore", 3, 3, 1, 8));
        var vein = map.groups().getFirst();
        assertNull(map.groupAt(1, 1, 8));
        assertNull(map.groupAt(2, 1, 8));
        assertSame(vein, map.groupAt(2, 0, 8));
        assertSame(vein, map.groupAt(3, 1, 8));
    }

    @Test void targetingDistinguishesAnEnclosedVeinOfTheSameType() {
        var map = new Veins<String>(0, 0, 0, 32);
        for (int y : new int[]{-2, 2}) map.add(new Veins.Run<>("ore", -2, 2, y, -8));
        for (int y = -1; y <= 1; y++) {
            map.add(new Veins.Run<>("ore", 2, 2, y, -8));
            map.add(new Veins.Run<>("ore", -2, -2, y, -8));
        }
        map.add(new Veins.Run<>("ore", 0, 0, 0, -8));
        assertEquals(2, map.groups().size());
        assertEquals(1, map.groupAt(0, 0, -8).count());
        assertEquals(16, map.groupAt(-2, 0, -8).count());
        assertNull(map.groupAt(-1, 0, -8));
        assertNull(map.groupAt(0, 0, 8));
    }

    @Test void rangeAndTypeBoundariesApplyToTargeting() {
        var map = new Veins<String>(.5, .5, .5, 8);
        map.add(new Veins.Run<>("ore", -16, -1, 0, 0));
        map.add(new Veins.Run<>("other", 0, 15, 0, 0));
        map.groups();
        assertNull(map.groupAt(-9, 0, 0));
        assertNull(map.groupAt(9, 0, 0));
        assertEquals("ore", map.groupAt(-8, 0, 0).type());
        assertEquals("other", map.groupAt(8, 0, 0).type());
    }

    @Test void acrossChunksAndDiagonalLinks() {
        var map = new Veins<String>(15.5, 65, 16, 32);
        map.add(new Veins.Run<>("ore", 16, 19, 64, 15));
        map.add(new Veins.Run<>("ore", 13, 15, 64, 15));
        map.add(new Veins.Run<>("ore", 20, 20, 65, 16));
        map.add(new Veins.Run<>("ore", 20, 20, 66, 17));
        var all = map.groups();
        assertEquals(1, all.size());
        assertEquals(new Veins.Group<>("ore", 9, 13, 64, 15, 20, 66, 17), all.getFirst());
        assertSame(all.getFirst(), map.groupAt(13, 64, 15));
        assertSame(all.getFirst(), map.groupAt(20, 66, 17));
    }

    @Test void adjacentTypesAndSeparatePockets() {
        var map = new Veins<String>(0, -32, 0, 32);
        map.add(new Veins.Run<>("ore", -4, -2, -32, -1));
        map.add(new Veins.Run<>("deepslate", -1, -1, -32, -1));
        map.add(new Veins.Run<>("ore", 0, 0, -32, -1));
        map.add(new Veins.Run<>("ore", 0, 1, -32, 0));
        assertEquals(java.util.List.of(1,3,3), map.groups().stream().map(Veins.Group::count).sorted().toList());
    }

    @Test void countOnlyInsideRadiusAndDoNotFillGaps() {
        var map = new Veins<Integer>(0.5, 0.5, 0.5, 8);
        map.add(new Veins.Run<>(42, -16, 15, 0, 0));
        map.add(new Veins.Run<>(42, -16, 15, 0, 1));
        map.add(new Veins.Run<>(42, 0, 15, 9, 1));
        assertEquals(new Veins.Group<>(42, 32, -8, 0, 0, 8, 0, 1), map.groups().getFirst());
    }

    @Test void multiplePathsDoNotCountAnyBlockTwice() {
        var map = new Veins<Integer>(0, 0, 0, 64);
        for (int y = -8; y < 8; y++)
            for (int z = -8; z < 8; z++) map.add(new Veins.Run<>(1, -8, 7, y, z));
        var groups = map.groups();
        assertEquals(1, groups.size());
        assertEquals(4096, groups.getFirst().count());
    }
}
