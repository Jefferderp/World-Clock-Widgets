package moe.derp.worldclock;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.*;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;
import java.time.*;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import static android.view.ViewGroup.LayoutParams.*;

public class MainActivity extends AppCompatActivity {
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private LinearLayout root;
    private FrameLayout preview;
    private ClockStyle style;
    private int id;
    private String zone, custom, query = "";
    private boolean picker, light, adding, styling;
    private com.google.android.material.snackbar.Snackbar undo;
    private List<ZonePicker.Row> index;
    private ArrayAdapter<ZonePicker.Row> results;
    private final OnBackPressedCallback back = new OnBackPressedCallback(false) {
        @Override public void handleOnBackPressed() {
            if (picker && zone != null) editor();
            else if (id > 0) finish();
            else home();
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setResult(RESULT_CANCELED);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        boolean day = (getResources().getConfiguration().uiMode & 0x30) == 0x10;
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        bars.setAppearanceLightStatusBars(day);
        bars.setAppearanceLightNavigationBars(day);
        root = column();
        root.setFocusableInTouchMode(true);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v,insets) -> {
            androidx.core.graphics.Insets b = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            int pad = Math.max(dp(20), (v.getWidth() - dp(580)) / 2);
            v.setPadding(b.left + pad,b.top + dp(8),b.right + pad,b.bottom + dp(8));
            return insets;
        });
        setContentView(root);
        getOnBackPressedDispatcher().addCallback(this, back);
        style = new ClockStyle(ClockWidget.prefs(this));
        id = getIntent().getIntExtra(ClockWidget.ID, -1);
        if (id > 0 && !ClockWidget.owns(this, id)) { finish(); return; }
        if (state != null) {
            zone = state.getString("zone"); custom = state.getString("custom", "");
            light = state.getBoolean("light"); query = state.getString("query", "");
            styling = state.getBoolean("styling"); adding = state.getBoolean("adding"); picker = state.getBoolean("picker");
        } else if (id > 0) {
            zone = ClockWidget.prefs(this).getString("zone" + id, null);
            custom = ClockWidget.code(this,id);
            picker = zone == null;
        }
        if (picker) choose(); else if (adding || id > 0) editor(); else if (styling) appearance();
    }
    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("zone", zone); b.putString("custom", custom); b.putString("query", query);
        b.putBoolean("styling", styling); b.putBoolean("light", light); b.putBoolean("adding", adding); b.putBoolean("picker", picker);
    }
    private final BroadcastReceiver clockChanges = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            // Keep the open screen and any unsaved edits intact. The manifest
            // receiver updates pinned widgets even when this activity is closed.
            root.removeCallbacks(tick);
            tick.run();
        }
    };
    @Override protected void onResume() {
        super.onResume();
        IntentFilter changes = new IntentFilter(Intent.ACTION_TIME_CHANGED);
        changes.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        changes.addAction(Intent.ACTION_DATE_CHANGED);
        androidx.core.content.ContextCompat.registerReceiver(this, clockChanges, changes,
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED);
        ClockWidget.refresh(this);
        style = new ClockStyle(ClockWidget.prefs(this));
        if (!picker && !adding && !styling && id <= 0) home();
        if (styling) for (Runnable paint : samples) paint.run();
        tick.run();
    }
    @Override protected void onPause() {
        root.removeCallbacks(tick);
        unregisterReceiver(clockChanges);
        super.onPause();
    }
    int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    int color(int attr) { return MaterialColors.getColor(root, attr); }
    TextView text(String title, int size) {
        TextView v = new TextView(this);
        v.setText(title); v.setTextSize(size);
        v.setTextColor(color(com.google.android.material.R.attr.colorOnSurface));
        v.setPadding(dp(4), dp(10), dp(4), dp(8));
        if (size >= 20) v.setAccessibilityHeading(true);
        return v;
    }
    MaterialButton button(String label, boolean filled, Runnable callback) {
        MaterialButton b = filled ? new MaterialButton(this) : new MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(label); b.setMinHeight(dp(56)); b.setOnClickListener(v -> callback.run());
        return b;
    }
    void clear(boolean canBack) {
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
        root.removeAllViews(); root.requestFocus(); back.setEnabled(canBack);
        if (undo != null) { undo.dismiss(); undo = null; }
        live.clear(); samples.clear(); detailSize = null; empty = null;
        preview = null; picker = false; styling = false; results = null;
    }
    LinearLayout scrolling() {
        ScrollView s = new ScrollView(this);
        LinearLayout box = column(); s.addView(box, MATCH_PARENT, WRAP_CONTENT);
        root.addView(s, new LinearLayout.LayoutParams(MATCH_PARENT,0,1));
        return box;
    }
    void preview(LinearLayout box) {
        preview = new FrameLayout(this);
        preview.setContentDescription("Preview. Tap to switch between light and dark backgrounds.");
        preview.setOnClickListener(v -> { light = !light; render(); });
        LinearLayout.LayoutParams frame = new LinearLayout.LayoutParams(MATCH_PARENT, dp(144));
        frame.bottomMargin = dp(8);
        box.addView(preview, frame);
        render();
    }
    void render() {
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                light ? new int[]{Color.WHITE,Color.WHITE} : new int[]{0xff135161,0xff182039});
        bg.setCornerRadius(dp(28)); preview.setBackground(bg);
        preview.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        float width = preview.getWidth() > 0 ? preview.getWidth() / density
                : Math.min(580, getResources().getConfiguration().screenWidthDp - 40);
        preview.addView(style.render(this, ZoneId.of(zone), custom, Math.min(width - 12, 260), 132)
                .apply(getApplicationContext(), preview));
    }
    void update() {
        style.save(ClockWidget.prefs(this)); render(); ClockWidget.refresh(this);
    }
private static final java.time.format.DateTimeFormatter DATE =
            java.time.format.DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH);
    private final List<Runnable> live = new ArrayList<>();
    private final Runnable sync = () -> ClockWidget.refresh(this);
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            for (Runnable bind : live) bind.run();
            if (picker && results != null) { results.notifyDataSetChanged(); refreshIndex(); }
            if (preview != null) render();
            root.postDelayed(this, 60050 - System.currentTimeMillis() % 60000);
        }
    };
    int accent() { return color(androidx.appcompat.R.attr.colorPrimary); }
    int secondary() { return color(com.google.android.material.R.attr.colorOnSurfaceVariant); }
    TextView line(String title, int size, int ink) {
        TextView t = text(title, size);
        t.setPadding(0,0,0,0); t.setTextColor(ink); t.setAccessibilityHeading(false);
        return t;
    }
    TextView section(String title) {
        TextView t = text(title, 16); t.setTextColor(accent()); t.setAccessibilityHeading(true);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }
    LinearLayout row() {
        LinearLayout r = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }
    LinearLayout.LayoutParams share() { return new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1); }
    void panel(LinearLayout box, View card, boolean primary) {
        GradientDrawable bg = new GradientDrawable(); bg.setCornerRadius(dp(24));
        bg.setColor(color(primary ? com.google.android.material.R.attr.colorPrimaryContainer
                : com.google.android.material.R.attr.colorSurfaceContainer));
        card.setBackground(bg); card.setPadding(dp(20),dp(16),dp(20),dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.bottomMargin = dp(8); box.addView(card, lp);
    }
    String dateLine(Instant now, ZoneId target) {
        return Zones.day(now, ZoneId.systemDefault(), target) + "  ·  " + DATE.format(now.atZone(target));
    }
    String clockTime(Instant now, ZoneId target) {
        return java.time.format.DateTimeFormatter.ofPattern(style.twelve ? "h:mm a" : "HH:mm",
                Locale.getDefault()).format(now.atZone(target));
    }
    void clockRow(LinearLayout box, int widget) {
        boolean phone = widget == -1;
        LinearLayout card = row(); panel(box, card, phone);
        int ink = color(phone ? com.google.android.material.R.attr.colorOnPrimaryContainer
                : com.google.android.material.R.attr.colorOnSurface);
        LinearLayout left = column(), right = column(); right.setGravity(Gravity.END);
        TextView name = line("", 20, ink), day = line("", 14, phone ? ink : secondary());
        TextView time = line("", 30, ink), info = line("", 15, phone ? ink : accent());
        time.setFontFeatureSettings("tnum");
        day.setPadding(0,dp(5),dp(6),0); left.addView(name); left.addView(day);
        right.addView(time); right.addView(info);
        if (getResources().getConfiguration().screenWidthDp < 300 * getResources().getConfiguration().fontScale) {
            card.setOrientation(LinearLayout.VERTICAL); card.addView(left); right.setGravity(Gravity.START); card.addView(right);
        } else {
            card.addView(left, share()); card.addView(right, WRAP_CONTENT, WRAP_CONTENT);
        }
        if (!phone) {
            android.util.TypedValue ripple = new android.util.TypedValue();
            getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
            card.setForeground(androidx.appcompat.content.res.AppCompatResources.getDrawable(this, ripple.resourceId));
            card.setFocusable(true);
            card.setOnClickListener(v -> startActivity(new Intent(this, MainActivity.class)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).putExtra(ClockWidget.ID, widget)));
        }
        Runnable bind = () -> {
            Instant now = Instant.now(); ZoneId local = ZoneId.systemDefault();
            ZoneId target = phone ? local : ClockWidget.zone(this, widget);
            String override = phone ? "" : ClockWidget.code(this, widget);
            String code = override.isEmpty() ? Zones.code(now, target) : override;
            name.setText(phone ? "This phone" : Zones.city(target.getId()));
            day.setText(phone ? DATE.format(now.atZone(local)) : dateLine(now, target));
            time.setText(clockTime(now, target));
            info.setText(phone ? code : code + "   " + Zones.delta(now, local, target));
        };
        live.add(bind); bind.run();
    }
    void home() {
        clear(false); adding = false; query = "";
        int[] ids = ClockWidget.ids(this);
        zone = ids.length == 0 ? "Asia/Tokyo" : ClockWidget.zone(this,ids[0]).getId();
        custom = ids.length == 0 ? "" : ClockWidget.code(this,ids[0]);
        LinearLayout box = scrolling();
        box.addView(text("World Clock Widgets", 28));
        clockRow(box,-1);
        if (ids.length == 0) {
            box.addView(section("Widget preview")); preview(box);
            box.addView(text("Choose a city to add your first clock. Offsets are relative to this phone.",16));
        } else {
            box.addView(section("Home screen"));
            for (int widget : ids) clockRow(box,widget);
            box.addView(text("Tap to edit. Offsets are relative to this phone.",14));
        }
        root.addView(button("Appearance", false, this::appearance));
        root.addView(button("Add widget", true, () -> { adding = true; zone = null; custom = ""; choose(); }));
    }

    void appearance() {
        clear(true); styling = true;
        boolean tall = getResources().getConfiguration().screenHeightDp >= 620;
        root.addView(text("Appearance", 28));
        if (tall) preview(root);
        LinearLayout box = scrolling();
        if (!tall) preview(box);
        TextView caption = line("All widgets  ·  Tap preview to change background",14,secondary());
        caption.setGravity(Gravity.CENTER); box.addView(caption);
        MaterialSwitch format = new MaterialSwitch(this); format.setText(R.string.twelve); format.setTextSize(17);
        format.setPadding(dp(4),0,dp(4),0); format.setMinHeight(dp(56)); format.setChecked(style.twelve);
        format.setOnCheckedChangeListener((v,on) -> { style.twelve = on; update(); });
        box.addView(format);
        samples(box, true); samples(box, false);
        sizeControl(box, true); sizeControl(box, false);
        box.addView(button("Reset appearance", false, () -> {
            ClockStyle previous = new ClockStyle(ClockWidget.prefs(this));
            style.face = 0; style.weight = 1; style.size = 0; style.labelSize = 0; style.twelve = false;
            update(); appearance();
            undo = com.google.android.material.snackbar.Snackbar.make(root, "Appearance reset", 6000)
                    .setAction("Undo", v -> { style = previous; update(); appearance(); });
            undo.show();
        }));
        root.addView(button("Done", true, this::home));
    }
    void samples(LinearLayout box, boolean face) {
        String title = face ? "Font" : "Weight";
        String[] labels = face ? ClockStyle.FACES : ClockStyle.WEIGHTS;
        box.addView(section(title));
        android.content.res.Configuration config = getResources().getConfiguration();
        float available = Math.min(580, config.screenWidthDp - 40) / Math.max(1f, config.fontScale);
        int count = face ? (available >= 520 ? 4 : available >= 390 ? 3 : available >= 260 ? 2 : 1)
                : (available >= 380 ? 4 : available >= 180 ? 2 : 1);
        LinearLayout choices = row();
        for (int n = 0; n < labels.length; n++) {
            if (n % count == 0) { choices = row(); box.addView(choices); }
            final int index = n;
            MaterialButton b = button(labels[n], false, () -> {});
            b.setCheckable(true); b.setTextSize(13); b.setAllCaps(false); b.setLetterSpacing(0);
            b.setMaxLines(4);
            b.setMinWidth(0); b.setMinimumWidth(0); b.setPadding(dp(2),dp(6),dp(2),dp(6));
            b.setCornerRadius(dp(18));
            b.setOnClickListener(v -> {
                if (face) style.face = index; else style.weight = index;
                update(); for (Runnable paint : samples) paint.run();
            });
            Runnable paint = () -> {
                boolean selected = (face ? style.face : style.weight) == index;
                b.setChecked(selected);
                b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color(selected ?
                        com.google.android.material.R.attr.colorSecondaryContainer : com.google.android.material.R.attr.colorSurfaceContainer)));
                b.setTextColor(color(selected ? com.google.android.material.R.attr.colorOnSecondaryContainer : com.google.android.material.R.attr.colorOnSurface));
                b.setStrokeWidth(selected ? dp(2) : 0);
                b.setStrokeColor(android.content.res.ColorStateList.valueOf(accent()));
                SpannableString sample = new SpannableString("12:48\n" + labels[index]);
                sample.setSpan(new android.text.style.TypefaceSpan(ClockStyle.font(this, face ? index : style.face,
                        face ? style.weight : index)),0,5,0);
                sample.setSpan(new android.text.style.RelativeSizeSpan(1.45f),0,5,0);
                b.setTypeface(Typeface.DEFAULT); b.setText(sample); b.setContentDescription(title + ": " + labels[index]);
            };
            samples.add(paint); paint.run();
            LinearLayout.LayoutParams lp = share(); lp.setMargins(dp(2),0,dp(2),0); choices.addView(b,lp);
        }
    }
    private final List<Runnable> samples = new ArrayList<>();
    private TextView detailSize;
    void sizeControl(LinearLayout box, boolean time) {
        String title = time ? "Time size" : "Code and offset";
        LinearLayout header = row(); header.addView(section(title),share());
        TextView value = line("",15,secondary()); header.addView(value); box.addView(header);
        if (!time) detailSize = value;
        Slider slider = new Slider(this); slider.setValueFrom(time ? 15 : 9); slider.setValueTo(time ? 120 : 60);
        slider.setStepSize(1); slider.setTickVisible(false);
        int current = time ? style.size : style.labelSize;
        slider.setValue(current == 0 ? slider.getValueFrom() : current);
        slider.setContentDescription(title);
        slider.setLabelFormatter(x -> x == slider.getValueFrom() ? "Auto" : Integer.toString(Math.round(x)));
        Runnable refresh = () -> {
            if (time) value.setText(style.size == 0 ? "Auto" : Integer.toString(style.size));
            if (detailSize != null) detailSize.setText(style.labelSize == 0 && style.size == 0 ? "Auto"
                    : style.labelSize == 0 ? getString(R.string.auto_size,
                    (int) ClockFit.label(style.size, 0)) : Integer.toString(style.labelSize));
        };
        refresh.run();
        slider.addOnChangeListener((v,x,user) -> {
            int selected = x == slider.getValueFrom() ? 0 : Math.round(x);
            if (time) style.size = selected; else style.labelSize = selected;
            refresh.run(); render(); style.save(ClockWidget.prefs(this));
            root.removeCallbacks(sync); root.postDelayed(sync, 180);
        });
        box.addView(slider);
    }    void choose() {
        clear(true); picker = true; query = query.trim();
        root.addView(text("Choose time zone", 26));
        EditText search = new EditText(this); search.setSingleLine(); search.setHint("City, country, code or UTC offset");
        search.setText(query); search.setSelection(query.length()); root.addView(search);
        ListView list = new ListView(this); list.setDivider(null);
        results = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>()) {
            @Override public View getView(int pos, View reuse, ViewGroup parent) {
                TextView v = (TextView)super.getView(pos,reuse,parent);
                v.setSingleLine(false); v.setPadding(dp(6),dp(12),dp(6),dp(12));
                ZonePicker.Row row = getItem(pos);
                ZoneId target = ZoneId.of(row.id);
                Instant now = Instant.now();
                String relative = Zones.delta(now, ZoneId.systemDefault(), target);
                SpannableString s = new SpannableString(row.title + "\n" + clockTime(now,target)
                        + "  ·  " + Zones.day(now, ZoneId.systemDefault(), target) + "  ·  " + relative
                        + " from phone\n" + row.detail);
                int start = row.title.length()+1;
                s.setSpan(new android.text.style.RelativeSizeSpan(.8f), start,s.length(),0);
                s.setSpan(new android.text.style.ForegroundColorSpan(color(com.google.android.material.R.attr.colorOnSurfaceVariant)),start,s.length(),0);
                v.setText(s); return v;
            }
        };
        list.setAdapter(results);
        list.setOnItemClickListener((p,v,n,l) -> {
            String selected = results.getItem(n).id;
            if (!selected.equals(zone)) custom = "";
            zone = selected; query = ""; editor();
        });
        root.addView(list,new LinearLayout.LayoutParams(MATCH_PARENT,0,1));
        empty = text(index == null ? "Loading time zones…" : "No matching time zones",16);
        root.addView(empty); list.setEmptyView(empty);
        root.addView(button("Cancel", false, back::handleOnBackPressed));
        search.requestFocus();
        search.post(() -> { if (search.isAttachedToWindow()) getSystemService(InputMethodManager.class).showSoftInput(search,0); });
        search.addTextChangedListener(new Watch() {
            @Override public void afterTextChanged(Editable s) { query = s.toString(); filter(); list.setSelection(0); }
        });
        if (index != null) filter();
        refreshIndex();
    }
    private TextView empty;
    private long indexedMinute = -1;
    void refreshIndex() {
        long minute = System.currentTimeMillis() / 60000;
        if (indexedMinute == minute) return;
        indexedMinute = minute;
        WORKER.execute(() -> {
            List<ZonePicker.Row> data = ZonePicker.load();
            runOnUiThread(() -> {
                if (isDestroyed() || indexedMinute != minute) return;
                index = data;
                if (picker) { empty.setText("No matching time zones"); filter(); }
            });
        });
    }
    void filter() {
        if (index == null) return;
        String[] terms = ZonePicker.fold(query).split("\\s+");
        List<ZonePicker.Row> matches = new ArrayList<>();
        for (ZonePicker.Row row : index) if (ZonePicker.matches(row.key, terms)) matches.add(row);
        results.setNotifyOnChange(false); results.clear(); results.addAll(matches); results.notifyDataSetChanged();
    }
    void editor() {
        clear(true); query = "";
        LinearLayout box = scrolling();
        box.addView(text(Zones.city(zone), 28)); preview(box);
        TextView when = text("", 16); when.setGravity(Gravity.CENTER); box.addView(when);
        Runnable bind = () -> {
            Instant now = Instant.now(); ZoneId selected = ZoneId.of(zone);
            when.setText(getString(R.string.date_detail,dateLine(now, selected),
                    Zones.delta(now, ZoneId.systemDefault(), selected)));
        };
        live.add(bind); bind.run();
        box.addView(button("Change time zone", false, this::choose));
        box.addView(text("Three-letter code",17));
        EditText field = new EditText(this); field.setSingleLine(); field.setText(custom);
        Runnable hint = () -> field.setHint("Automatic • " + Zones.code(Instant.now(),ZoneId.of(zone)));
        live.add(hint); hint.run();
        field.setFilters(new InputFilter[]{new InputFilter.AllCaps(Locale.ROOT),new InputFilter.LengthFilter(3)});
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setContentDescription("Optional three-letter code"); box.addView(field);
        box.addView(text("Leave blank to follow seasonal changes. Some zones use a city code instead.", 15));
        MaterialButton save = button(adding || !ClockWidget.prefs(this).contains("zone"+id) ? "Add widget" : "Save",true,this::commit);
        field.addTextChangedListener(new Watch() {
            @Override public void afterTextChanged(Editable e) {
                String s = e.toString(); boolean valid = s.isEmpty() || s.matches("[A-Z]{3}");
                save.setEnabled(valid); custom = s;
                if (valid) render();
            }
        });
        save.setEnabled(custom.isEmpty() || custom.matches("[A-Z]{3}"));
        box.addView(save); box.addView(button("Cancel",false,back::handleOnBackPressed));
    }
    void commit() {
        if (id > 0) {
            if (ClockWidget.owns(this,id)) {
                ClockWidget.save(this,id,zone,custom);
                setResult(RESULT_OK,new Intent().putExtra(ClockWidget.ID,id));
            }
            finish(); return;
        }
        AppWidgetManager m = AppWidgetManager.getInstance(this);
        ComponentName provider = new ComponentName(this, ClockWidget.class);
        Intent result = new Intent(this,ClockWidget.class).setAction(ClockWidget.PIN)
                .putExtra("zone",zone).putExtra("code",custom);
        PendingIntent callback = PendingIntent.getBroadcast(this, UUID.randomUUID().hashCode(),result,
                PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_MUTABLE);
        Bundle options = new Bundle();
        options.putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW,style.render(this,ZoneId.of(zone),custom,150,68));
        if (m.isRequestPinAppWidgetSupported() && m.requestPinAppWidget(provider,options,callback)) home();
        else new MaterialAlertDialogBuilder(this).setTitle("Add from the home screen")
                .setMessage("Touch and hold an empty space, open Widgets, then drag World Clock Widgets onto the home screen.")
                .setPositiveButton("OK",null).show();
    }
    abstract static class Watch implements TextWatcher {
        public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
        public void onTextChanged(CharSequence s,int start,int before,int count) {}
    }
}
