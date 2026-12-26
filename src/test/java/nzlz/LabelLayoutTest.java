package nzlz;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LabelLayoutTest {
    @Test void fractionalCameraMotionIsNeverSmoothedOrRounded() {
        for (int i = 0; i < 80; i++) {
            float shift = i / 1024f;
            var a = LabelLayout.above(-.25f + shift, .25f + shift, shift, 256, 256, 31, 21);
            assertEquals(112.5f + i * .125f, a.x());
            assertEquals(107 - i * .125f, a.y());
        }
    }

    @Test void widerCountsStayCentered() {
        for (int width : new int[]{31, 37, 43, 61}) {
            var a = LabelLayout.above(-.2f, .2f, .5f, 427, 240, width, 21);
            assertEquals(213.5f, a.x() + a.width() * .5f);
            assertEquals(39f, a.y());
        }
    }

    @Test void oversizedVeinUsesOnlyItsVisibleWidth() {
        var a = LabelLayout.above(-4, .5f, 1.1f, 400, 240, 32, 21);
        assertEquals(150f, a.x() + a.width() * .5f);
        assertEquals(2f, a.y());
    }

    @Test void fractionalViewportDoesNotShiftTheBadge() {
        var a = LabelLayout.above(-.25f, .25f, 0, 427.5f, 240.5f, 31, 21);
        assertEquals(198.25f, a.x());
        assertEquals(99.25f, a.y());
    }
}
