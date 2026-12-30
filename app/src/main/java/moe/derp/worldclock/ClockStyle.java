package moe.derp.worldclock;

import android.content.*;
import android.graphics.*;
import android.util.TypedValue;
import android.widget.RemoteViews;
import java.time.*;

final class ClockStyle {
    // Stored as indices in SharedPreferences. Append new faces, never reorder.
    static final String[] FACES = {"Sans", "Condensed", "Serif", "Mono",
            "Google Sans Flex", "Flex Rounded", "Nunito", "Outfit",
            "Manrope", "DM Sans", "Space Grotesk", "Exo 2"};
    static final String[] WEIGHTS = {"Light", "Regular", "Medium", "Bold"};
    private static final int[][] FONTS = {
        {R.font.sans_300, R.font.sans_400, R.font.sans_500, R.font.sans_700},
        {R.font.narrow_300, R.font.narrow_400, R.font.narrow_500, R.font.narrow_700},
        {R.font.serif_300, R.font.serif_400, R.font.serif_500, R.font.serif_700},
        {R.font.mono_300, R.font.mono_400, R.font.mono_500, R.font.mono_700},
        {R.font.flex_300, R.font.flex_400, R.font.flex_500, R.font.flex_700},
        {R.font.rounded_300, R.font.rounded_400, R.font.rounded_500, R.font.rounded_700},
        {R.font.nunito_300, R.font.nunito_400, R.font.nunito_500, R.font.nunito_700},
        {R.font.outfit_300, R.font.outfit_400, R.font.outfit_500, R.font.outfit_700},
        {R.font.manrope_300, R.font.manrope_400, R.font.manrope_500, R.font.manrope_700},
        {R.font.dmsans_300, R.font.dmsans_400, R.font.dmsans_500, R.font.dmsans_700},
        {R.font.spacegrotesk_300, R.font.spacegrotesk_400, R.font.spacegrotesk_500, R.font.spacegrotesk_700},
        {R.font.exo2_300, R.font.exo2_400, R.font.exo2_500, R.font.exo2_700}
    };
    private static final int[][] LAYOUTS = {
        {R.layout.widget_sans_300, R.layout.widget_sans_400, R.layout.widget_sans_500, R.layout.widget_sans_700},
        {R.layout.widget_narrow_300, R.layout.widget_narrow_400, R.layout.widget_narrow_500, R.layout.widget_narrow_700},
        {R.layout.widget_serif_300, R.layout.widget_serif_400, R.layout.widget_serif_500, R.layout.widget_serif_700},
        {R.layout.widget_mono_300, R.layout.widget_mono_400, R.layout.widget_mono_500, R.layout.widget_mono_700}
    };

    int face, weight, size, labelSize;
    boolean twelve;

    ClockStyle(SharedPreferences p) {
        face = p.getInt("face", 0);
        weight = p.getInt("weight", 1);
        size = p.getInt("size", 32);
        labelSize = p.getInt("labelSize", 0);
        twelve = p.getBoolean("twelve", false);
    }

    void save(SharedPreferences p) {
        p.edit().putInt("face", face).putInt("weight", weight)
                .putInt("labelSize", labelSize).putInt("size", size).putBoolean("twelve", twelve).apply();
    }

    static Typeface font(Context context, int face, int weight) {
        return context.getResources().getFont(FONTS[face][weight]);
    }

    boolean customLetters(Context c) {
        // Android 12/12L can revoke exact alarms without notifying the provider.
        // Never depend on an alarm for ticking on those releases.
        int sdk = android.os.Build.VERSION.SDK_INT;
        return (face != 0 || weight != 1) && (sdk < 31 || (sdk >= 33 &&
                c.getSystemService(android.app.AlarmManager.class).canScheduleExactAlarms()));
    }

    // Restricted launcher contexts can silently replace even packaged font resources.
    // Rasterize only the ink, once for all host sizes; centerInside handles tiny cells.
    private RemoteViews lettering(Context c, String city, String time, String label) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTypeface(font(c, face, weight));
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        float density = c.getResources().getDisplayMetrics().density;
        paint.setTextSize(size * density);
        float width = paint.measureText(time);
        Paint.FontMetrics top = paint.getFontMetrics();
        paint.setTextSize(ClockFit.label(size, labelSize) * density);
        width = Math.max(width, paint.measureText(label));
        Paint.FontMetrics bottom = paint.getFontMetrics();
        float pad = 4 * density;
        float height = top.descent - top.ascent + bottom.descent - bottom.ascent + 2 * pad;
        width += 2 * pad;
        // Bound binder payloads even for a large widget and long localized AM/PM.
        float scale = Math.min(1, (float)Math.sqrt(160000f / (width * height)));
        Bitmap bitmap = Bitmap.createBitmap((int)Math.ceil(width * scale),
                (int)Math.ceil(height * scale), Bitmap.Config.ARGB_8888);
        bitmap.setDensity(c.getResources().getDisplayMetrics().densityDpi);
        Canvas canvas = new Canvas(bitmap);
        canvas.scale(scale, scale);
        paint.setShadowLayer(1.35f * density, 0, .7f * density, 0xfa000000);
        float baseline = pad - top.ascent;
        canvas.drawText(label, width / 2, baseline + top.descent - bottom.ascent, paint);
        paint.setTextSize(size * density);
        canvas.drawText(time, width / 2, baseline, paint);
        RemoteViews view = new RemoteViews(c.getPackageName(), R.layout.lettering);
        view.setImageViewBitmap(R.id.lettering, bitmap);
        view.setContentDescription(R.id.lettering, city + ", " + time + ", " + label);
        return view;
    }

    RemoteViews render(Context context, ZoneId zone, String custom, float width, float height) {
        Instant now = Instant.now();
        String code = custom.isEmpty() ? Zones.code(now, zone) : custom;
        String label = code + "  " + Zones.delta(now, ZoneId.systemDefault(), zone);
        String pattern = twelve ? "h:mm a" : "HH:mm";
        if (customLetters(context)) {
            String time = java.time.format.DateTimeFormatter.ofPattern(pattern, java.util.Locale.getDefault())
                    .format(now.atZone(zone));
            return lettering(context, Zones.city(zone.getId()), time, label);
        }
        RemoteViews views = new RemoteViews(context.getPackageName(), nativeLayout(face, weight));
        views.setString(R.id.time, "setTimeZone", zone.getId());
        views.setCharSequence(R.id.time, "setFormat12Hour", pattern);
        views.setCharSequence(R.id.time, "setFormat24Hour", pattern);
        views.setTextViewText(R.id.info, label);
        views.setContentDescription(R.id.info, Zones.city(zone.getId()) + ", " + label);

        // Measure the widest clock, not the current minute: no jumps or clipping at 12:00.
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTypeface(Typeface.DEFAULT);
        paint.setTextSize(100);
        float timeWidth = paint.measureText("88:88") / 100;
        if (twelve) {
            for (String marker : java.text.DateFormatSymbols.getInstance().getAmPmStrings()) {
                timeWidth = Math.max(timeWidth, paint.measureText("88:88 " + marker) / 100);
            }
        }
        float infoWidth = paint.measureText(label) / 100;
        float line = paint.getFontSpacing() / 100 + .04f;
        ClockFit fit = new ClockFit(size, labelSize, width, height, timeWidth, infoWidth, line);
        views.setTextViewTextSize(R.id.time, TypedValue.COMPLEX_UNIT_DIP, fit.time);
        views.setTextViewTextSize(R.id.info, TypedValue.COMPLEX_UNIT_DIP, fit.info);
        return views;
    }

    static int nativeLayout(int face, int weight) {
        // TextClock can only use system families. All additional faces are sans.
        return LAYOUTS[face < LAYOUTS.length ? face : 0][weight];
    }
}
