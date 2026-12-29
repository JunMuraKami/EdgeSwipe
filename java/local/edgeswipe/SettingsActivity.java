package local.edgeswipe;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** 設定画面。値はすぐに保存され、動作中のサービスへ反映される。開いている間は帯に色が付く。 */
public final class SettingsActivity extends Activity {
    private final List<Runnable> refreshers = new ArrayList<>();
    private SharedPreferences prefs;
    private LinearLayout list;
    private TextView status;
    private Button enable;
    private float density;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        prefs = Prefs.open(this);
        density = getResources().getDisplayMetrics().density;

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        // 左右の帯がスライダーに重ならないよう、余白を広く取る
        list.setPadding(dp(48), dp(16), dp(48), dp(64));
        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.addView(list);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsets.CONSUMED;
        });

        text(R.string.app_name, 28);
        status = text(R.string.status_on, 14);
        enable = button(R.string.open_accessibility,
                () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        side(R.string.left, Zone.LEFT, R.string.long_left);
        side(R.string.right, Zone.RIGHT, R.string.long_right);
        band(R.string.bottom, Zone.BOTTOM, R.string.position_horizontal);
        slider(R.string.home_distance, R.string.unit_dp, Setting.BOTTOM_SHORT_DP);
        slider(R.string.recents_distance, R.string.unit_dp, Setting.BOTTOM_LONG_DP);
        slider(R.string.recents_hold, R.string.unit_ms, Setting.BOTTOM_HOLD_MS);
        slider(R.string.switch_distance, R.string.unit_dp, Setting.BOTTOM_SIDE_DP);

        button(R.string.reset, () -> new AlertDialog.Builder(this)
                .setMessage(R.string.reset_question)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.reset, (d, w) -> {
                    prefs.edit().clear().apply();
                    refresh();
                })
                .show());
        setContentView(scroll);
    }

    @Override protected void onStart() {
        super.onStart();
        SwipeService.setPreview(true);
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override protected void onStop() {
        SwipeService.setPreview(false);
        super.onStop();
    }

    private void refresh() {
        boolean on = SwipeService.running() != null;
        status.setText(on ? R.string.status_on : R.string.status_off);
        enable.setVisibility(on ? View.GONE : View.VISIBLE);
        for (Runnable r : refreshers) r.run();
    }

    private void side(int title, Zone zone, int longLabel) {
        band(title, zone, R.string.position_vertical);
        slider(R.string.back_distance, R.string.unit_dp, zone.shortDp);
        slider(longLabel, R.string.unit_dp, zone.longDp);
        slider(R.string.hold_time, R.string.unit_ms, zone.holdMs);
    }

    private void band(int title, Zone zone, int positionLabel) {
        header(title);
        slider(R.string.thickness, R.string.unit_px, zone.thickness);
        slider(R.string.length, R.string.unit_percent, zone.length);
        slider(positionLabel, R.string.unit_percent, zone.position);
    }

    private void header(int title) {
        TextView view = text(title, 18);
        view.setTypeface(null, android.graphics.Typeface.BOLD);
        view.setPadding(0, dp(28), 0, dp(4));
        view.setAccessibilityHeading(true);
    }

    private void slider(int label, int unit, Setting setting) {
        TextView title = text(label, 14);
        title.setPadding(0, dp(8), 0, 0);
        SeekBar bar = new SeekBar(this);
        bar.setMax((setting.max - setting.min) / setting.step);
        bar.setContentDescription(getString(label));

        Runnable refresh = () -> {
            int value = value(setting);
            title.setText(getString(R.string.value, getString(label), getString(unit, value)));
            bar.setProgress(Math.round((value - setting.min) / (float) setting.step));
        };
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int progress, boolean fromUser) {
                if (fromUser) save(setting, setting.min + progress * setting.step, refresh);
            }
            @Override public void onStartTrackingTouch(SeekBar b) {}
            @Override public void onStopTrackingTouch(SeekBar b) {}
        });

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(step("−", R.string.decrease, label, () -> save(setting, value(setting) - setting.step, refresh)));
        row.addView(bar, new LinearLayout.LayoutParams(0, dp(48), 1));
        row.addView(step("+", R.string.increase, label, () -> save(setting, value(setting) + setting.step, refresh)));
        list.addView(row);
        refreshers.add(refresh);
    }

    private int value(Setting setting) { return Prefs.value(prefs, setting); }

    private void save(Setting setting, int value, Runnable refresh) {
        prefs.edit().putInt(setting.name(), setting.clamp(value)).apply();
        refresh.run();
    }

    private View step(String sign, int description, int label, Runnable action) {
        Button view = new Button(this, null, android.R.attr.borderlessButtonStyle);
        view.setText(sign);
        view.setTextSize(20);
        view.setMinWidth(0);
        view.setMinimumWidth(0);
        view.setPadding(0, 0, 0, 0);
        view.setContentDescription(getString(description, getString(label)));
        view.setOnClickListener(v -> action.run());
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        return view;
    }

    private TextView text(int text, int size) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        list.addView(view);
        return view;
    }

    private Button button(int text, Runnable action) {
        Button view = new Button(this);
        view.setText(text);
        view.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(24);
        list.addView(view, params);
        return view;
    }

    private int dp(int value) { return Math.round(value * density); }
}
