package com.myroom.fpsunlocker;

import android.app.Activity;
import android.os.Bundle;
import android.provider.Settings;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.view.Display;
import android.view.Window;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

public class MainActivity extends Activity {
    private LinearLayout root;
    private TextView status;
    private TextView modes;
    private static final int BG = Color.rgb(16,17,22);
    private static final int PANEL = Color.rgb(27,29,37);
    private static final int WHITE = Color.rgb(242,244,248);
    private static final int MUTED = Color.rgb(170,176,190);
    private static final int BLUE = Color.rgb(72,145,255);

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildUi();
        refreshInfo();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(28), dp(20), dp(28));
        scroll.addView(root);
        setContentView(scroll);

        TextView title = text("FPS UNLOCKER", 25, WHITE, true);
        root.addView(title);
        TextView sub = text("POCO C71 • экран до 120 Гц", 14, MUTED, false);
        sub.setPadding(0, dp(5), 0, dp(18)); root.addView(sub);

        status = text("Проверяю экран…", 17, WHITE, true);
        panel(status);
        modes = text("", 14, MUTED, false);
        panel(modes);

        TextView permission = text("Чтобы менять системную частоту, Android может запросить разрешение «Изменение системных настроек». Без него приложение покажет доступные режимы, но не сможет записать настройки.", 14, MUTED, false);
        panel(permission);
        addButton("Разрешить изменение настроек", v -> {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception e) { status.setText("Не удалось открыть настройки разрешений."); }
        });

        TextView choose = text("ВЫБОР ЧАСТОТЫ", 13, MUTED, true);
        choose.setPadding(0, dp(18), 0, dp(8)); root.addView(choose);
        addButton("120 Гц — максимум", v -> setRefresh(120));
        addButton("90 Гц", v -> setRefresh(90));
        addButton("60 Гц — экономия батареи", v -> setRefresh(60));
        addButton("Автоматический режим", v -> setAuto());

        TextView gameTitle = text("ПОМОЩЬ С FPS В ИГРАХ", 13, MUTED, true);
        gameTitle.setPadding(0, dp(22), 0, dp(8)); root.addView(gameTitle);
        TextView tips = text("• В настройках игры выбери самый высокий доступный FPS.\n\n• Для более стабильного FPS поставь графику на «Плавно» или «Низкая».\n\n• Закрой тяжёлые приложения перед запуском игры.\n\n• Не играй во время зарядки, если телефон сильно нагревается: перегрев снижает производительность.\n\n• Включи системный игровой режим, если он есть в прошивке.\n\n• Для проверки герцовки открой параметры разработчика Android и включи «Показывать частоту обновления». ", 14, WHITE, false);
        panel(tips);
        TextView disclaimer = text("Важно: 120 Гц — частота обновления экрана, а не гарантия 120 FPS в игре. POCO указывает до 120 Гц для поддерживаемых приложений. Ограничения FPS самой игры и производительность процессора/GPU это приложение не обходит.", 13, MUTED, false);
        panel(disclaimer);
    }

    private void setRefresh(int hz) {
        if (!Settings.System.canWrite(this)) {
            status.setText("Сначала разреши изменение системных настроек выше.");
            return;
        }
        try {
            Set<Integer> supported = getSupportedRates();
            int selected = nearestSupported(supported, hz);
            if (selected == 0) {
                status.setText("Не удалось определить поддерживаемые режимы экрана.");
                return;
            }
            // Android/OEM firmware may ignore these global hints or override them per app.
            boolean a = Settings.System.putString(getContentResolver(), "peak_refresh_rate", String.format(Locale.US, "%.1f", (float) selected));
            boolean b = Settings.System.putString(getContentResolver(), "min_refresh_rate", String.format(Locale.US, "%.1f", (float) selected));
            status.setText((a && b ? "Команда отправлена: " : "Не удалось записать обе настройки. ") + selected + " Гц. Прошивка может её ограничить.");
            refreshInfo();
        } catch (Exception e) {
            status.setText("Прошивка не разрешила изменить частоту: " + e.getMessage());
        }
    }

    private void setAuto() {
        if (!Settings.System.canWrite(this)) {
            status.setText("Сначала разреши изменение системных настроек выше."); return;
        }
        try {
            Settings.System.putString(getContentResolver(), "min_refresh_rate", "60.0");
            Settings.System.putString(getContentResolver(), "peak_refresh_rate", "120.0");
            status.setText("Запрошен автоматический диапазон 60–120 Гц. Решение о частоте остаётся за Android.");
            refreshInfo();
        } catch (Exception e) { status.setText("Не удалось вернуть автоматический режим."); }
    }

    private void refreshInfo() {
        Set<Integer> rates = getSupportedRates();
        StringBuilder s = new StringBuilder("Режимы, которые сообщает Android: ");
        if (rates.isEmpty()) s.append("не удалось прочитать");
        else {
            boolean first = true;
            for (Integer r : rates) { if (!first) s.append(" / "); s.append(r).append(" Гц"); first = false; }
        }
        s.append("\n\nРазрешение на запись настроек: ").append(Settings.System.canWrite(this) ? "выдано" : "не выдано");
        modes.setText(s.toString());
    }

    @Override protected void onResume() { super.onResume(); if (modes != null) refreshInfo(); }

    private Set<Integer> getSupportedRates() {
        Set<Integer> out = new TreeSet<>();
        try {
            Display d = getWindowManager().getDefaultDisplay();
            for (Display.Mode m : d.getSupportedModes()) out.add(Math.round(m.getRefreshRate()));
        } catch (Exception ignored) { }
        return out;
    }
    private int nearestSupported(Set<Integer> rates, int target) {
        int best = 0;
        for (int r : rates) if (r <= target && r > best) best = r;
        if (best == 0 && !rates.isEmpty()) best = rates.iterator().next();
        return best;
    }
    private void panel(View v) {
        v.setBackgroundColor(PANEL);
        v.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(10); root.addView(v, lp);
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        return t;
    }
    private void addButton(String label, View.OnClickListener click) {
        Button b = new Button(this); b.setText(label); b.setTextColor(WHITE); b.setAllCaps(false);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(BLUE));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(54)); lp.bottomMargin = dp(8);
        root.addView(b, lp); b.setOnClickListener(click);
    }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
