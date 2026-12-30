package moe.derp.worldclock;

/** Widths and vertical bounds are measured at one unit of text size. */
final class ClockFit {
    final float time, info, inset, gap;

    static float label(int time, int override) {
        return override == 0 ? Math.max(12, Math.round(time * .44f)) : override;
    }

    ClockFit(int size, int labelSize, float width, float height,
             float timeWidth, float infoWidth, float lineHeight) {
        this(size, labelSize, width, height, timeWidth, infoWidth, lineHeight, lineHeight);
    }

    ClockFit(int size, int labelSize, float width, float height,
             float timeWidth, float infoWidth, float timeHeight, float infoHeight) {
        float available = Math.max(1, width - 6);
        float top = available / timeWidth;
        float bottom = available / infoWidth;
        if (size != 0) top = Math.min(size, top);
        if (labelSize != 0 || size != 0) bottom = Math.min(label(size, labelSize), bottom);
        float scale = Math.min(1, Math.max(1, height - 10) / (timeHeight * top + infoHeight * bottom));
        time = top * scale;
        info = bottom * scale;
        float spare = height - time * timeHeight - info * infoHeight;
        // Keep the lines together in unusually tall cells or when manually sized.
        gap = Math.min(spare - 6, size == 0 ? Math.max(4, width * .25f) : 4);
        inset = (spare - gap) / 2;
    }
}
