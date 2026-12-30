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
    private boolean picker, light, adding;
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
            adding = state.getBoolean("adding"); picker = state.getBoolean("picker");
        } else if (id > 0) {
            zone = ClockWidget.prefs(this).getString("zone" + id, null);
            custom = ClockWidget.code(this,id);
            picker = zone == null;
        }
        if (picker) choose(); else if (adding || id > 0) editor(); else home();
    }
    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("zone", zone); b.putString("custom", custom); b.putString("query", query);
        b.putBoolean("light", light); b.putBoolean("adding", adding); b.putBoolean("picker", picker);
    }
    @Override protected void onResume() {
        super.onResume();
        if (!picker && !adding && id <= 0) {
            ClockWidget.refresh(this);
            home();
        }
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
        preview = null; picker = false;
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
        preview.addView(style.render(this, ZoneId.of(zone), custom, 260, 136).apply(this,preview));
    }
    void update() {
        style.save(ClockWidget.prefs(this)); render(); ClockWidget.refresh(this);
    }
    void home() {
        clear(false); adding = false;
        int[] ids = ClockWidget.ids(this);
        zone = ids.length == 0 ? "Asia/Tokyo" : ClockWidget.zone(this,ids[0]).getId();
        custom = ids.length == 0 ? "" : ClockWidget.code(this,ids[0]);
        LinearLayout box = scrolling();
        box.addView(text("World Clock Widgets", 28));
        preview(box);
        TextView caption = text(Zones.city(zone) + "   ·   Offset from your phone", 15);
        caption.setGravity(Gravity.CENTER); box.addView(caption);
        box.addView(button("Add widget", true, () -> { adding = true; zone = null; custom = ""; choose(); }));
        TextView section = text("Appearance for all widgets", 19);
        section.setTextColor(color(androidx.appcompat.R.attr.colorPrimary)); box.addView(section);
        MaterialSwitch format = new MaterialSwitch(this); format.setText("12-hour time"); format.setTextSize(17);
        format.setPadding(dp(4),0,dp(4),0); format.setMinHeight(dp(56)); format.setChecked(style.twelve);
        format.setOnCheckedChangeListener((v,on) -> { style.twelve = on; update(); });
        box.addView(format);
        option(box, "Font", ClockStyle.FACES, style.face, true);
        option(box, "Weight", ClockStyle.WEIGHTS, style.weight, false);
        TextView label = text("Font size   ·   " + style.size, 17); box.addView(label);
        Slider slider = new Slider(this); slider.setValueFrom(16); slider.setValueTo(72);
        slider.setStepSize(1); slider.setTickVisible(false); slider.setValue(style.size); slider.setContentDescription("Clock size");
        slider.addOnChangeListener((v,value,user) -> {
            style.size = Math.round(value); label.setText("Font size   ·   " + style.size); render();
            style.save(ClockWidget.prefs(this));
            root.removeCallbacks(sync); root.postDelayed(sync, 180);
        });
        box.addView(slider);
        box.addView(button("Reset appearance", false, () -> {
            style.face = 0; style.weight = 1; style.size = 32; update(); home();
        }));
    }
    private final Runnable sync = () -> ClockWidget.refresh(this);
    void option(LinearLayout box, String title, String[] values, int selected, boolean face) {
        MaterialButton b = button(title + "   ·   " + values[selected], false, () -> {});
        b.setIconResource(R.drawable.arrow_down);
        b.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_END);
        b.setOnClickListener(v -> new MaterialAlertDialogBuilder(this).setTitle(title)
                .setSingleChoiceItems(values, face ? style.face : style.weight, (d,n) -> {
                    if (face) style.face = n; else style.weight = n;
                    b.setText(title + "   ·   " + values[n]); update(); d.dismiss();
                }).show());
        box.addView(b);
    }
    void choose() {
        clear(true); picker = true;
        root.addView(text("Choose time zone", 26));
        EditText search = new EditText(this); search.setSingleLine(); search.setHint("City, country or code");
        search.setText(query); search.setSelection(query.length()); root.addView(search);
        ListView list = new ListView(this); list.setDivider(null);
        results = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>()) {
            @Override public View getView(int pos, View reuse, ViewGroup parent) {
                TextView v = (TextView)super.getView(pos,reuse,parent);
                v.setSingleLine(false); v.setPadding(dp(6),dp(12),dp(6),dp(12));
                ZonePicker.Row row = getItem(pos);
                SpannableString s = new SpannableString(row.toString());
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
        TextView empty = text(index == null ? "Loading time zones…" : "No matching time zones",16);
        root.addView(empty); list.setEmptyView(empty);
        root.addView(button("Cancel", false, back::handleOnBackPressed));
        search.addTextChangedListener(new Watch() {
            @Override public void afterTextChanged(Editable s) { query = s.toString(); filter(); list.setSelection(0); }
        });
        if (index != null) filter();
        else WORKER.execute(() -> {
            List<ZonePicker.Row> data = ZonePicker.load();
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                index = data; empty.setText("No matching time zones"); if (picker) filter();
            });
        });
    }
    void filter() {
        if (index == null) return;
        String q = ZonePicker.fold(query);
        List<ZonePicker.Row> matches = new ArrayList<>();
        for (ZonePicker.Row row : index) if (row.key.contains(q)) matches.add(row);
        results.setNotifyOnChange(false); results.clear(); results.addAll(matches); results.notifyDataSetChanged();
    }
    void editor() {
        clear(true); query = "";
        LinearLayout box = scrolling();
        box.addView(text(Zones.city(zone), 28)); preview(box);
        box.addView(button("Change time zone", false, this::choose));
        box.addView(text("Three-letter code",17));
        EditText field = new EditText(this); field.setSingleLine(); field.setText(custom);
        field.setHint("Automatic • " + Zones.code(Instant.now(),ZoneId.of(zone)));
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
