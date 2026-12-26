package nzlz;

/** HUD placement of the single targeted vein, in fractional GUI coordinates. */
public record LabelLayout(float x, float y, int width) {
    public static LabelLayout above(float left, float right, float top, float screenWidth,
                                    float screenHeight, int width, int verticalOffset) {
        float mid = (Math.max(-1, left) + Math.min(1, right)) * .5f;
        float x = (1 + mid) * screenWidth * .5f - width * .5f;
        float y = (1 - top) * screenHeight * .5f - verticalOffset;
        return new LabelLayout(Math.clamp(x, 2f, Math.max(2f, screenWidth - width - 2)),
            Math.max(2f, y), width);
    }
}
