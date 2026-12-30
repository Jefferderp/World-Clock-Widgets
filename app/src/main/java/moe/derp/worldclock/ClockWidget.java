package moe.derp.worldclock;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.os.*;
import android.util.SizeF;
import android.widget.RemoteViews;
import java.time.*;
import java.time.zone.ZoneOffsetTransition;
import java.util.*;

public class ClockWidget extends AppWidgetProvider {
    static final String ID = AppWidgetManager.EXTRA_APPWIDGET_ID;
    static final String PIN = "moe.derp.worldclock.PIN";
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("clocks", 0); }
    static int[] ids(Context c) {
        return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, ClockWidget.class));
    }
    static boolean owns(Context c, int id) {
        for (int owned : ids(c)) if (id == owned) return true;
        return false;
    }
    static ZoneId zone(Context c, int id) {
        try { return ZoneId.of(prefs(c).getString("zone" + id, "UTC")); }
        catch (DateTimeException ignored) { return ZoneId.of("UTC"); }
    }
    static String code(Context c, int id) { return prefs(c).getString("code" + id, ""); }
    static void save(Context c, int id, String zone, String code) {
        prefs(c).edit().putString("zone" + id, zone).putString("code" + id, code).apply();
        refresh(c);
    }

    private static RemoteViews draw(Context c, int id, float width, float height,
                                    Instant now, ZoneId local, int variants) {
        RemoteViews view = new ClockStyle(prefs(c)).render(c, zone(c, id), code(c, id),
                width, height, now, local, 160000 / variants);
        Intent edit = new Intent(c, MainActivity.class).putExtra(ID, id)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE);
        view.setOnClickPendingIntent(R.id.clock, PendingIntent.getActivity(c, id, edit,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return view;
    }

    private static RemoteViews layout(Context c, int id, Bundle options, Instant now, ZoneId local) {
        if (Build.VERSION.SDK_INT >= 31) {
            ArrayList<SizeF> sizes = options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
            if (sizes != null && !sizes.isEmpty() && sizes.size() <= 16) {
                Map<SizeF,RemoteViews> variants = new HashMap<>();
                for (SizeF size : sizes) {
                    if (size.getWidth() > 0 && size.getHeight() > 0) {
                        variants.put(size, draw(c, id, size.getWidth(), size.getHeight(), now, local, sizes.size()));
                    }
                }
                if (!variants.isEmpty()) return new RemoteViews(variants);
            }
        }
        int w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 144);
        int h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 64);
        return new RemoteViews(draw(c, id, options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w),
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h), now, local, 2),
                draw(c, id, w, h, now, local, 2));
    }

    static void refresh(Context c) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        int[] widgets = ids(c);
        Instant now = Instant.now();
        ZoneId local = ZoneId.systemDefault();
        Set<ZoneId> zones = new HashSet<>();
        for (int id : widgets) {
            zones.add(zone(c, id));
            manager.updateAppWidget(id, layout(c, id, manager.getAppWidgetOptions(id), now, local));
        }
        // All custom clocks share one non-waking alarm. Native clocks need only transitions.
        AlarmManager alarms = c.getSystemService(AlarmManager.class);
        PendingIntent alarm = PendingIntent.getBroadcast(c, 0,
                new Intent(c, ClockWidget.class).setAction("moe.derp.worldclock.TRANSITION"),
                PendingIntent.FLAG_IMMUTABLE);
        if (!zones.isEmpty()) zones.add(local);
        Instant next = !zones.isEmpty() && new ClockStyle(prefs(c)).customLetters(c)
                ? Zones.nextMinute(now) : Instant.MAX;
        for (ZoneId zone : zones) {
            ZoneOffsetTransition change = zone.getRules().nextTransition(now);
            if (change != null && change.getInstant().isBefore(next)) next = change.getInstant();
        }
        if (next.equals(Instant.MAX)) alarms.cancel(alarm);
        else {
            long when = next.toEpochMilli();
            // Update at the boundary without waking a sleeping device. Android 12/12L
            // may deny special access; keep a best-effort update in that case.
            if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
                try {
                    alarms.setExact(AlarmManager.RTC, when, alarm);
                    return;
                } catch (SecurityException revoked) { /* Fall back below. */ }
            }
            alarms.set(AlarmManager.RTC, when, alarm);
        }
    }

    @Override public void onReceive(Context c, Intent i) {
        if (PIN.equals(i.getAction())) {
            int id = i.getIntExtra(ID, -1);
            if (owns(c, id)) save(c, id, i.getStringExtra("zone"), i.getStringExtra("code"));
        } else if (i.getAction() != null && i.getAction().startsWith("android.appwidget.")) {
            super.onReceive(c, i);
        } else refresh(c);
    }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle b) {
        refresh(c);
    }
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { refresh(c); }
    @Override public void onDisabled(Context c) { refresh(c); }
    @Override public void onDeleted(Context c, int[] ids) {
        SharedPreferences.Editor edit = prefs(c).edit();
        for (int id : ids) edit.remove("zone" + id).remove("code" + id);
        edit.apply();
    }
    @Override public void onRestored(Context c, int[] oldIds, int[] newIds) {
        SharedPreferences.Editor edit = prefs(c).edit();
        for (int old : oldIds) edit.remove("zone" + old).remove("code" + old);
        for (int n = 0; n < oldIds.length; n++) {
            edit.putString("zone" + newIds[n], zone(c, oldIds[n]).getId())
                    .putString("code" + newIds[n], code(c, oldIds[n]));
        }
        edit.apply();
    }
}
