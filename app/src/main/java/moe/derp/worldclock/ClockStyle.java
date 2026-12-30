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
        // The previous default was a fixed 32dp. Preserve explicit sizes, including
        // 32dp selected with the new slider, after switching to adaptive sizing.
        size = p.getInt("size", 0);
        if (size == 32 && !p.contains("adaptive")) size = 0;
        labelSize = p.getInt("labelSize", 0);
        twelve = p.getBoolean("twelve", false);
    }

    void save(SharedPreferences p) {
        p.edit().putBoolean("adaptive", true).putInt("face", face).putInt("weight", weight)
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

    private static Rect bounds(Paint paint, String text) {
        Rect r = new Rect();
        paint.getTextBounds(text, 0, text.length(), r);
        return r;
    }

    RemoteViews render(Context c, ZoneId zone, String custom, float width, float height) {
        return render(c, zone, custom, width, height, Instant.now(), ZoneId.systemDefault(), 160000);
    }

    RemoteViews render(Context c, ZoneId zone, String custom, float width, float height,
                       Instant now, ZoneId local, int pixels) {
        String code = custom.isEmpty() ? Zones.code(now, zone) : custom;
        String label = code + "  " + Zones.delta(now, local, zone);
        String pattern = twelve ? "h:mm a" : "HH:mm";
        boolean bitmap = customLetters(c);
        boolean trim = bitmap || android.os.Build.VERSION.SDK_INT >= 31;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        if (bitmap) paint.setTypeface(font(c, face, weight));
        else {
            String[] families = {"sans-serif", "sans-serif-condensed", "serif", "monospace"};
            int[] weights = {300, 400, 500, 700};
            Typeface family = Typeface.create(families[face < families.length ? face : 0], Typeface.NORMAL);
            paint.setTypeface(Typeface.create(family, weights[weight], false));
        }
        // Measure visible ink rather than stacking two full ascent/descent boxes.
        // Reserve room for both day periods and all digits across minute changes.
        paint.setTextSize(100);
        Rect digits = bounds(paint, "0123456789:");
        float timeWidth = paint.measureText("88:88");
        if (twelve) {
            for (String marker : java.text.DateFormatSymbols.getInstance().getAmPmStrings()) {
                digits.union(bounds(paint, marker));
                timeWidth = Math.max(timeWidth, paint.measureText("88:88 " + marker));
            }
        }
        Rect detail = bounds(paint, label);
        float line = paint.getFontSpacing() / 100 + .04f;
        width = Math.max(1, width);
        height = Math.max(1, height);
        ClockFit fit = new ClockFit(size, labelSize, width, height, timeWidth / 100,
                paint.measureText(label) / 100, trim ? digits.height() / 100f : line,
                trim ? detail.height() / 100f : line);
        String city = Zones.city(zone.getId());
        if (bitmap) {
            String time = java.time.format.DateTimeFormatter.ofPattern(pattern, java.util.Locale.getDefault())
                    .format(now.atZone(zone));
            // Restricted launchers may replace even packaged typefaces. Bound the
            // combined payload for all orientations; draw in host dp coordinates.
            float scale = Math.min(c.getResources().getDisplayMetrics().density,
                    (float)Math.sqrt(pixels / (width * height)));
            Bitmap image = Bitmap.createBitmap((int)Math.ceil(width * scale),
                    (int)Math.ceil(height * scale), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(image);
            canvas.scale(scale, scale);
            paint.setColor(Color.WHITE);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setShadowLayer(1.35f, 0, .7f, 0xfa000000);
            paint.setTextSize(fit.time);
            canvas.drawText(time, width / 2, fit.inset - digits.top * fit.time / 100, paint);
            paint.setTextSize(fit.info);
            canvas.drawText(label, width / 2, height - fit.inset - detail.bottom * fit.info / 100, paint);
            RemoteViews view = new RemoteViews(c.getPackageName(), R.layout.lettering);
            view.setImageViewBitmap(R.id.lettering, image);
            view.setContentDescription(R.id.lettering, city + ", " + time + ", " + label);
            return view;
        }
        RemoteViews views = new RemoteViews(c.getPackageName(), nativeLayout(face, weight));
        views.setString(R.id.time, "setTimeZone", zone.getId());
        views.setCharSequence(R.id.time, "setFormat12Hour", pattern);
        views.setCharSequence(R.id.time, "setFormat24Hour", pattern);
        views.setTextViewText(R.id.info, label);
        views.setContentDescription(R.id.info, city + ", " + label);
        int dp = TypedValue.COMPLEX_UNIT_DIP;
        views.setTextViewTextSize(R.id.time, dp, fit.time);
        views.setTextViewTextSize(R.id.info, dp, fit.info);
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            // Cancel unused leading above and below the glyphs, not the shadow.
            float ascent = paint.ascent(), descent = paint.descent();
            views.setViewLayoutMargin(R.id.time, RemoteViews.MARGIN_TOP,
                    (ascent - digits.top) * fit.time / 100, dp);
            views.setViewLayoutMargin(R.id.info, RemoteViews.MARGIN_TOP, fit.gap
                    - (descent - digits.bottom) * fit.time / 100
                    + (ascent - detail.top) * fit.info / 100, dp);
            views.setViewLayoutMargin(R.id.info, RemoteViews.MARGIN_BOTTOM,
                    (detail.bottom - descent) * fit.info / 100, dp);
        }
        return views;
    }

    static int nativeLayout(int face, int weight) {
        // TextClock can only use system families. All additional faces are sans.
        return LAYOUTS[face < LAYOUTS.length ? face : 0][weight];
    }
}
