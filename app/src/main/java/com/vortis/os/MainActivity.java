
package com.vortis.os;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.content.res.Configuration;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.GridLayout;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private final int background = Color.rgb(9, 12, 22);
    private final int cyan = Color.rgb(0, 220, 255);
    private LauncherController launcherController;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        launcherController = new LauncherController(this);
        if (launcherController.start()) return;

        getWindow().setStatusBarColor(background);
        getWindow().setNavigationBarColor(background);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 28, 24, 20);
        root.setBackgroundColor(background);

        TextView brand = new TextView(this);
        brand.setText("VORTIS");
        brand.setTextColor(cyan);
        brand.setTextSize(15);
        brand.setLetterSpacing(0.25f);
        brand.setTypeface(null, Typeface.BOLD);
        root.addView(brand);

        TextView title = new TextView(this);
        title.setText("Welcome back.");
        title.setTextColor(Color.WHITE);
        title.setTextSize(30);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(0, 18, 0, 4);
        root.addView(title);

        TextView date = new TextView(this);
        date.setText(new SimpleDateFormat(
                "EEEE, dd MMMM",
                Locale.getDefault()
        ).format(new Date()));
        date.setTextColor(Color.LTGRAY);
        date.setTextSize(14);
        root.addView(date);

        TextView section = new TextView(this);
        section.setText("YOUR APPLICATIONS");
        section.setTextColor(cyan);
        section.setTextSize(12);
        section.setTypeface(null, Typeface.BOLD);
        section.setPadding(0, 30, 0, 14);
        root.addView(section);

        ScrollView scroll = new ScrollView(this);
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(3);
        grid.setUseDefaultMargins(true);

        PackageManager pm = getPackageManager();
        List<ApplicationInfo> apps =
                pm.getInstalledApplications(0);

        Collections.sort(apps, new Comparator<ApplicationInfo>() {
            @Override
            public int compare(ApplicationInfo a, ApplicationInfo b) {
                return pm.getApplicationLabel(a).toString()
                        .compareToIgnoreCase(
                                pm.getApplicationLabel(b).toString()
                        );
            }
        });

        int count = 0;

        for (ApplicationInfo app : apps) {
            if (count >= 30) break;

            String packageName = app.packageName;

            if (packageName.equals(getPackageName())) continue;

            Intent launchIntent =
                    pm.getLaunchIntentForPackage(packageName);

            if (launchIntent == null) continue;

            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER);
            tile.setPadding(8, 18, 8, 18);

            GradientDrawable shape = new GradientDrawable();
            shape.setColor(Color.rgb(23, 30, 47));
            shape.setCornerRadius(22);
            shape.setStroke(1, Color.rgb(35, 65, 85));
            tile.setBackground(shape);

            TextView icon = new TextView(this);
            icon.setText("◆");
            icon.setTextColor(cyan);
            icon.setTextSize(27);
            tile.addView(icon);

            TextView name = new TextView(this);
            name.setText(pm.getApplicationLabel(app));
            name.setTextColor(Color.WHITE);
            name.setTextSize(12);
            name.setGravity(Gravity.CENTER);
            name.setMaxLines(2);
            name.setPadding(3, 8, 3, 0);
            tile.addView(name);

            tile.setOnClickListener(v -> {
                try {
                    startActivity(launchIntent);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });

            GridLayout.LayoutParams params =
                    new GridLayout.LayoutParams();
            params.width = 0;
            params.height = GridLayout.LayoutParams.WRAP_CONTENT;
            params.columnSpec =
                    GridLayout.spec(GridLayout.UNDEFINED, 1f);
            params.setMargins(5, 5, 5, 5);

            grid.addView(tile, params);
            count++;
        }

        scroll.addView(grid);
        root.addView(scroll,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        0,
                        1f
                ));

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (launcherController != null) launcherController.onResume();
    }

    @Override
    protected void onPause() {
        if (launcherController != null) launcherController.onPause();
        super.onPause();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (launcherController != null) launcherController.onConfigurationChanged();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (launcherController != null) {
            launcherController.onActivityResult(requestCode, resultCode, data);
        }
    }
}
