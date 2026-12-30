package moe.derp.worldclock;

/** Sizes in dp. Widths and line spacing are measured at one unit of text size. */
final class ClockFit {
    final float time, info;

    static float label(int time, int override) {
        return override == 0 ? Math.max(12, Math.round(time * .44f)) : override;
    }

    ClockFit(int size, int labelSize, float width, float height,
             float timeWidth, float infoWidth, float lineHeight) {
        float available = Math.max(1, width - 6);
        float top = Math.min(size, available / timeWidth);
        float bottom = Math.min(label(size, labelSize), available / infoWidth);
        float scale = Math.min(1, Math.max(1, height - 4) / (lineHeight * (top + bottom)));
        time = top * scale;
        info = bottom * scale;
    }
}
