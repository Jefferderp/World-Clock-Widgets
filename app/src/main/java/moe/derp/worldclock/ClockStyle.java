package moe.derp.worldclock;

import android.content.*;
import android.graphics.*;
import android.util.TypedValue;
import android.widget.RemoteViews;
import java.time.*;

final class ClockStyle {
    static final String[] FACES = {"Sans", "Condensed", "Serif", "Mono"};
    static final String[] WEIGHTS = {"Light", "Regular", "Medium", "Bold"};
    private static final String[] FAMILIES = {"sans-serif", "sans-serif-condensed", "serif", "monospace"};
    private static final int[] VALUES = {300, 400, 500, 700};
    private static final int[][] LAYOUTS = {
        {R.layout.widget_sans_300, R.layout.widget_sans_400, R.layout.widget_sans_500, R.layout.widget_sans_700},
        {R.layout.widget_narrow_300, R.layout.widget_narrow_400, R.layout.widget_narrow_500, R.layout.widget_narrow_700},
        {R.layout.widget_serif_300, R.layout.widget_serif_400, R.layout.widget_serif_500, R.layout.widget_serif_700},
        {R.layout.widget_mono_300, R.layout.widget_mono_400, R.layout.widget_mono_500, R.layout.widget_mono_700}
    };

    int face, weight, size;
    boolean twelve;

    ClockStyle(SharedPreferences p) {
        face = p.getInt("face", 0);
        weight = p.getInt("weight", 1);
        size = p.getInt("size", 32);
        twelve = p.getBoolean("twelve", false);
    }

    void save(SharedPreferences p) {
        p.edit().putInt("face", face).putInt("weight", weight)
                .putInt("size", size).putBoolean("twelve", twelve).apply();
    }

    RemoteViews render(Context context, ZoneId zone, String custom, float width, float height) {
        Instant now = Instant.now();
        String code = custom.isEmpty() ? Zones.code(now, zone) : custom;
        String label = code + "  " + Zones.delta(now, ZoneId.systemDefault(), zone);
        String pattern = twelve ? "h:mm a" : "HH:mm";
        RemoteViews views = new RemoteViews(context.getPackageName(), LAYOUTS[face][weight]);
        views.setString(R.id.time, "setTimeZone", zone.getId());
        views.setCharSequence(R.id.time, "setFormat12Hour", pattern);
        views.setCharSequence(R.id.time, "setFormat24Hour", pattern);
        views.setTextViewText(R.id.info, label);
        views.setContentDescription(R.id.info, Zones.city(zone.getId()) + ", " + label);

        // Measure the widest clock, not the current minute: no jumps or clipping at 12:00.
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTypeface(Typeface.create(Typeface.create(FAMILIES[face], Typeface.NORMAL), VALUES[weight], false));
        paint.setTextSize(100);
        float timeWidth = paint.measureText("88:88") / 100;
        if (twelve) {
            for (String marker : java.text.DateFormatSymbols.getInstance().getAmPmStrings()) {
                timeWidth = Math.max(timeWidth, paint.measureText("88:88 " + marker) / 100);
            }
        }
        float infoWidth = paint.measureText(label) / 100;
        float line = paint.getFontSpacing() / 100 + .04f;
        float available = Math.max(30, width - 6);
        float time = Math.min(size, available / timeWidth);
        float info = Math.min(Math.max(12, size * .44f), available / infoWidth);
        float fit = Math.min(1, Math.max(28, height - 4) / (line * (time + info)));
        views.setTextViewTextSize(R.id.time, TypedValue.COMPLEX_UNIT_DIP, time * fit);
        views.setTextViewTextSize(R.id.info, TypedValue.COMPLEX_UNIT_DIP, info * fit);
        return views;
    }
}
