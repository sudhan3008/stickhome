package com.stick.home;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.net.*;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity {
    private static final double LAT = 13.0827, LON = 80.2707; // Chennai
    private static final String PREFS = "stickhome";
    private LinearLayout favRow;
    private GridView grid;
    private TextView weatherText;
    private View bg;
    private final List<ResolveInfo> apps = new ArrayList<>();
    private SharedPreferences prefs;
    private PackageManager pm;

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        pm = getPackageManager();
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        FrameLayout frame = new FrameLayout(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(48), dp(32), dp(48), dp(24));
        bg = root;
        frame.addView(root, new FrameLayout.LayoutParams(-1, -1));

        TextClock time = clock(72, "h:mm", "HH:mm");
        time.setTypeface(android.graphics.Typeface.create("sans-serif-light", 0));
        root.addView(time);

        LinearLayout dateRow = new LinearLayout(this);
        dateRow.setOrientation(LinearLayout.HORIZONTAL);
        dateRow.addView(clock(20, "EEEE, d MMMM", "EEEE, d MMMM"));
        weatherText = new TextView(this);
        weatherText.setTextSize(20);
        weatherText.setTextColor(Color.WHITE);
        weatherText.setPadding(dp(16), 0, 0, 0);
        dateRow.addView(weatherText);
        root.addView(dateRow);

        TextView favLabel = label(16, "Favourites");
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-2, -2);
        flp.topMargin = dp(28);
        root.addView(favLabel, flp);

        favRow = new LinearLayout(this);
        favRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams frlp = new LinearLayout.LayoutParams(-1, -2);
        frlp.topMargin = dp(8);
        root.addView(favRow, frlp);

        TextView allLabel = label(16, "All apps  \u00B7 long-press to hide");
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, -2);
        alp.topMargin = dp(20);
        root.addView(allLabel, alp);

        grid = new GridView(this);
        grid.setNumColumns(5);
        grid.setVerticalSpacing(dp(16));
        grid.setHorizontalSpacing(dp(16));
        grid.setSelector(tile(Color.TRANSPARENT, Color.parseColor("#F2B84B")));
        grid.setDrawSelectorOnTop(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1);
        lp.topMargin = dp(16);
        root.addView(grid, lp);

        // Settings gear, pinned top-right
        TextView settings = new TextView(this);
        settings.setText("\u2699");
        settings.setTextSize(26);
        settings.setTextColor(Color.WHITE);
        settings.setGravity(Gravity.CENTER);
        settings.setBackground(circle());
        settings.setFocusable(true);
        settings.setClickable(true);
        settings.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_SETTINGS)));
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(dp(56), dp(56));
        slp.gravity = Gravity.TOP | Gravity.END;
        slp.topMargin = dp(28);
        slp.rightMargin = dp(32);
        frame.addView(settings, slp);

        setContentView(frame);
        applyWallpaper();
        fetchWeather();
    }

    private GradientDrawable circle() {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(Color.parseColor("#33FFFFFF"));
        return d;
    }

    private void applyWallpaper() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        boolean day = hour >= 6 && hour < 18;
        int[] colors = day
            ? new int[]{Color.parseColor("#4A90D9"), Color.parseColor("#F2B84B")}
            : new int[]{Color.parseColor("#0B1E33"), Color.parseColor("#1F4E5F")};
        bg.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors));
    }

    private void fetchWeather() {
        new Thread(() -> {
            String result = "";
            try {
                URL url = new URL("https://api.open-meteo.com/v1/forecast?latitude=" + LAT
                        + "&longitude=" + LON + "&current=temperature_2m,weather_code");
                HttpURLConnection c = (HttpURLConnection) url.openConnection();
                c.setConnectTimeout(5000);
                BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
                r.close();
                double temp = Double.parseDouble(sb.toString().replaceAll(".*\"temperature_2m\":([0-9.\\-]+).*", "$1"));
                result = Math.round(temp) + "\u00B0C";
            } catch (Exception e) {
                result = "";
            }
            String finalResult = result;
            runOnUiThread(() -> weatherText.setText(finalResult));
        }).start();
    }

    private void launch(ResolveInfo r) {
        String pkg = r.activityInfo.packageName;
        Intent intent = pm.getLaunchIntentForPackage(pkg);
        if (intent == null) {
            intent = new Intent(Intent.ACTION_MAIN)
                    .setClassName(pkg, r.activityInfo.name);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
            prefs.edit().putInt("count_" + pkg, prefs.getInt("count_" + pkg, 0) + 1).apply();
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't open that app", Toast.LENGTH_SHORT).show();
        }
    }

    private void hide(ResolveInfo r) {
        prefs.edit().putBoolean("hidden_" + r.activityInfo.packageName, true).apply();
        Toast.makeText(this, r.loadLabel(pm) + " hidden", Toast.LENGTH_SHORT).show();
        refreshApps();
    }

    private TextClock clock(int size, String f12, String f24) {
        TextClock c = new TextClock(this);
        c.setTextSize(size);
        c.setTextColor(Color.WHITE);
        c.setFormat12Hour(f12);
        c.setFormat24Hour(f24);
        return c;
    }

    private TextView label(int size, String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        t.setAlpha(0.7f);
        return t;
    }

    private GradientDrawable tile(int fill, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(10));
        d.setStroke(dp(3), stroke);
        return d;
    }

    private View appTile(ResolveInfo r) {
        TextView t = new TextView(this);
        Drawable icon = r.loadIcon(pm);
        icon.setBounds(0, 0, dp(48), dp(48));
        t.setCompoundDrawables(null, icon, null, null);
        t.setText(r.loadLabel(pm));
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setPadding(dp(8), dp(14), dp(8), dp(12));
        t.setBackground(tile(Color.parseColor("#26FFFFFF"), Color.TRANSPARENT));
        t.setFocusable(true);
        t.setClickable(true);
        t.setOnClickListener(v -> launch(r));
        t.setOnLongClickListener(v -> { hide(r); return true; });
        return t;
    }

    @Override protected void onResume() {
        super.onResume();
        applyWallpaper();
        refreshApps();
    }

    private void refreshApps() {
        apps.clear();
        Set<String> seen = new HashSet<>();
        seen.add(getPackageName());
        for (String cat : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER})
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) {
                String pkg = r.activityInfo.packageName;
                if (prefs.getBoolean("hidden_" + pkg, false)) continue;
                if (seen.add(pkg)) apps.add(r);
            }
        apps.sort((x, y) -> x.loadLabel(pm).toString().compareToIgnoreCase(y.loadLabel(pm).toString()));

        List<ResolveInfo> favs = new ArrayList<>(apps);
        favs.sort((x, y) -> prefs.getInt("count_" + y.activityInfo.packageName, 0)
                - prefs.getInt("count_" + x.activityInfo.packageName, 0));
        favRow.removeAllViews();
        int shown = 0;
        for (ResolveInfo r : favs) {
            if (prefs.getInt("count_" + r.activityInfo.packageName, 0) == 0) continue;
            if (shown >= 5) break;
            View v = appTile(r);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(90), 1);
            lp.rightMargin = dp(12);
            favRow.addView(v, lp);
            shown++;
        }
        favRow.setVisibility(shown > 0 ? View.VISIBLE : View.GONE);

        grid.setAdapter(new BaseAdapter() {
            public int getCount() { return apps.size(); }
            public Object getItem(int i) { return apps.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup parent) { return appTile(apps.get(i)); }
        });
        grid.requestFocus();
    }

    @Override public void onBackPressed() {}
}
