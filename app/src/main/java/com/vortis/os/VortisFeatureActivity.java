package com.vortis.os;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Presentation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

public final class VortisFeatureActivity extends Activity {
    private static final int WALLPAPER_REQUEST = 43;
    private static final int FILE_REQUEST = 44;

    private LauncherPreferences preferences;
    private ThemePalette palette;
    private String feature;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        preferences = new LauncherPreferences(this);
        palette = ThemePalette.named(preferences.getTheme());
        feature = getIntent().getStringExtra("feature");
        if (feature == null) feature = "hub";

        getWindow().setStatusBarColor(palette.background);
        getWindow().setNavigationBarColor(palette.background);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(palette.background);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(24), dp(22), dp(24), dp(28));

        addBrand(page);
        addSpace(page, 12);
        addText(page, featureTitle(feature), 30, palette.text, true);
        addText(page, featureSubtitle(feature), 14, palette.muted, false);
        addSpace(page, 20);

        buildFeature(page);

        scroll.addView(page);
        root.addView(scroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == WALLPAPER_REQUEST && resultCode == RESULT_OK
                && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri,
                        data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION);
                preferences.setWallpaperUri(uri.toString());
                Toast.makeText(this, "Wallpaper updated", Toast.LENGTH_SHORT).show();
            } catch (SecurityException exception) {
                Toast.makeText(this, "Vortis could not keep this wallpaper",
                        Toast.LENGTH_LONG).show();
            }
        }
        if (requestCode == FILE_REQUEST && resultCode == RESULT_OK
                && data != null && data.getData() != null) {
            Toast.makeText(this, "Selected: " + data.getData().getLastPathSegment(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void buildFeature(LinearLayout page) {
        if ("hub".equals(feature)) {
            buildHub(page);
        } else if ("agent".equals(feature) || "personalities".equals(feature)
                || "memory".equals(feature)) {
            buildAgent(page);
        } else if ("search".equals(feature)) {
            buildSearch(page);
        } else if ("widgets".equals(feature)) {
            buildBriefing(page);
        } else if ("theme".equals(feature) || "theme_studio".equals(feature)) {
            buildThemeStudio(page);
        } else if ("dock".equals(feature)) {
            buildDock(page);
        } else if ("multitask".equals(feature)) {
            buildMultitask(page);
        } else if ("notifications".equals(feature) || "island".equals(feature)) {
            buildNotifications(page);
        } else if ("automate".equals(feature)) {
            buildAutomate(page);
        } else if ("translate".equals(feature)) {
            buildTranslate(page);
        } else if ("briefing".equals(feature)) {
            buildBriefing(page);
        } else if ("wallpapers".equals(feature)) {
            buildWallpapers(page);
        } else if ("icons".equals(feature)) {
            buildIcons(page);
        } else if ("lock".equals(feature)) {
            buildLock(page);
        } else if ("files".equals(feature)) {
            buildFiles(page);
        } else if ("notes".equals(feature)) {
            buildNotes(page);
        } else if ("monitor".equals(feature)) {
            buildMonitor(page);
        } else if ("discover".equals(feature)) {
            buildDiscover(page);
        } else if ("aware".equals(feature)) {
            buildAware(page);
        } else if ("secondscreen".equals(feature)) {
            buildSecondScreen(page);
        } else {
            buildHub(page);
        }
    }

    private void buildHub(LinearLayout page) {
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE ? 4 : 3);
        String[] features = {
                "widgets", "search", "agent", "personalities", "island",
                "theme_studio", "dock", "multitask", "notifications",
                "automate", "memory", "translate", "briefing",
                "wallpapers", "icons", "lock", "files", "notes",
                "monitor", "discover", "aware", "secondscreen"
        };
        for (String item : features) {
            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER);
            tile.setPadding(dp(8), dp(16), dp(8), dp(16));
            tile.setBackground(shape(palette.panel, dp(18), palette.border));
            TextView glyph = addText(tile, featureGlyph(item), 18, palette.accent, true);
            glyph.setGravity(Gravity.CENTER);
            TextView label = addText(tile, featureTitle(item), 11, palette.text, true);
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(2);
            tile.setOnClickListener(v -> openFeature(item));

            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = 0;
            params.height = dp(96);
            params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            params.setMargins(dp(4), dp(4), dp(4), dp(8));
            grid.addView(tile, params);
        }
        page.addView(grid, matchWrap());
    }

    private void buildSearch(LinearLayout page) {
        EditText input = editText("Search installed apps");
        page.addView(input, matchWrap());
        addSpace(page, 10);
        LinearLayout results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        page.addView(results, matchWrap());
        List<AppItem> apps = getApps();
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                showAppResults(results, apps, s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        showAppResults(results, apps, "");
    }

    private void buildDock(LinearLayout page) {
        addText(page, "Use long-press drag-and-drop on the home Dock.",
                13, palette.muted, false);
        addSpace(page, 10);
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE ? 5 : 4);
        for (AppItem app : getApps()) {
            LinearLayout tile = appTile(app);
            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = 0;
            params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            params.setMargins(dp(4), dp(4), dp(4), dp(8));
            grid.addView(tile, params);
        }
        page.addView(grid, matchWrap());
    }

    private void buildMultitask(LinearLayout page) {
        addText(page, "Recently launchable applications", 12, palette.accent, true);
        addSpace(page, 10);
        for (AppItem app : getApps()) {
            LinearLayout row = appRow(app);
            row.setOnClickListener(v -> launchApp(app));
            page.addView(row, listParams());
        }
    }

    private void buildNotifications(LinearLayout page) {
        boolean enabled = IslandNotificationListenerService.isAccessEnabled(this);
        addText(page, enabled ? "Notification Access enabled"
                        : "Notification Access is not enabled",
                16, palette.text, true);
        addText(page, enabled
                        ? "Vortis Island can read permitted live media and notification data."
                        : "Enable it to allow media, timer and notification previews.",
                13, palette.muted, false);
        addSpace(page, 14);
        IslandNotificationListenerService.IslandState island =
                IslandNotificationListenerService.getState();
        if (!island.notifications.isEmpty()) {
            addText(page, "Notification previews", 12, palette.accent, true);
            for (String notification : island.notifications) {
                addText(page, notification, 13, palette.text, false);
                addSpace(page, 4);
            }
            addSpace(page, 8);
        }
        TextView open = button("Open Notification Access settings",
                () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        page.addView(open, matchWrap());
    }

    private void buildAutomate(LinearLayout page) {
        addText(page, "Local routines", 13, palette.accent, true);
        addSpace(page, 8);
        addRoutine(page, "Morning briefing", "prepare_briefing");
        addRoutine(page, "Low battery warning", "battery_warning");
        addRoutine(page, "Charging connected", "charging_notice");
    }

    private void addRoutine(LinearLayout page, String title, String key) {
        SharedPreferences prefs = getSharedPreferences("vortis_routines",
                Context.MODE_PRIVATE);
        boolean enabled = prefs.getBoolean(key, false);
        LinearLayout row = panel();
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        addText(row, title, 15, palette.text, true)
                .setLayoutParams(new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView toggle = addText(row, enabled ? "ON" : "OFF",
                12, enabled ? palette.accent : palette.muted, true);
        toggle.setPadding(dp(10), dp(8), dp(10), dp(8));
        row.setOnClickListener(v -> {
            boolean newValue = !prefs.getBoolean(key, false);
            prefs.edit().putBoolean(key, newValue).apply();
            toggle.setText(newValue ? "ON" : "OFF");
            toggle.setTextColor(newValue ? palette.accent : palette.muted);
        });
        page.addView(row, listParams());
    }

    private void buildAgent(LinearLayout page) {
        SharedPreferences memory = getSharedPreferences("vortis_agent",
                Context.MODE_PRIVATE);
        addText(page, "Personality", 12, palette.accent, true);
        String[] personalities = {"Balanced", "Concise", "Friendly", "Technical"};
        String current = memory.getString("personality", "Balanced");
        TextView personality = addText(page, current, 16, palette.text, true);
        personality.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("VortisAgent personality")
                .setItems(personalityNames(personalities), (dialog, which) -> {
                    memory.edit().putString("personality",
                            personalities[which]).apply();
                    personality.setText(personalities[which]);
                }).show());
        addSpace(page, 12);
        addText(page, "User memory", 12, palette.accent, true);
        EditText memoryText = editText("Stored locally on this device");
        memoryText.setMinLines(3);
        memoryText.setText(memory.getString("memory", ""));
        memoryText.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                memory.edit().putString("memory", s.toString()).apply();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        page.addView(memoryText, matchWrap());
        addSpace(page, 14);
        addText(page, "Conversation", 12, palette.accent, true);
        LinearLayout conversation = new LinearLayout(this);
        conversation.setOrientation(LinearLayout.VERTICAL);
        page.addView(conversation, matchWrap());
        EditText prompt = editText("Ask VortisOS");
        page.addView(prompt, matchWrap());
        addSpace(page, 8);
        page.addView(button("Add message", () -> {
            String value = prompt.getText().toString().trim();
            if (value.isEmpty()) return;
            addText(conversation, value, 13, palette.text, true);
            addText(conversation, "VortisAgent is ready for a configured AI backend. "
                    + "No remote AI service is claimed or enabled.", 13,
                    palette.muted, false);
            prompt.setText("");
        }), matchWrap());
    }

    private void buildTranslate(LinearLayout page) {
        addText(page, "Translation engine", 12, palette.accent, true);
        addText(page, "No online translation backend is configured.",
                14, palette.text, true);
        addText(page, "Text and copy controls are available, but this screen "
                        + "does not claim translation results.",
                13, palette.muted, false);
        addSpace(page, 12);
        EditText source = editText("Text to translate");
        source.setMinLines(4);
        page.addView(source, matchWrap());
        addSpace(page, 10);
        page.addView(button("Copy source text", () -> {
            android.content.ClipboardManager clipboard =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText(
                    "VortisOS", source.getText().toString()));
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
        }), matchWrap());
    }

    private void buildBriefing(LinearLayout page) {
        BatteryManager manager = (BatteryManager) getSystemService(BATTERY_SERVICE);
        int battery = manager == null ? -1
                : manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        StatFs stat = new StatFs(Environment.getDataDirectory().getPath());
        addText(page, "DEVICE BRIEFING", 12, palette.accent, true);
        addSpace(page, 10);
        addMetric(page, "Battery",
                battery >= 0 ? battery + "%" : "Unavailable");
        addMetric(page, "Available storage",
                formatBytes(stat.getAvailableBytes()));
        addMetric(page, "Local time",
                new SimpleDateFormat("h:mm a", Locale.getDefault()).format(new Date()));
        addMetric(page, "Launchable apps",
                String.valueOf(getApps().size()));
    }

    private void buildWallpapers(LinearLayout page) {
        addText(page, "Choose an image through Android's document picker.",
                14, palette.muted, false);
        addSpace(page, 12);
        page.addView(button("Choose wallpaper", this::chooseWallpaper), matchWrap());
        if (!preferences.getWallpaperUri().isEmpty()) {
            addSpace(page, 8);
            page.addView(button("Remove wallpaper", () -> {
                preferences.setWallpaperUri("");
                Toast.makeText(this, "Wallpaper removed", Toast.LENGTH_SHORT).show();
            }), matchWrap());
        }
    }

    private void buildIcons(LinearLayout page) {
        addText(page, "Icon shape", 12, palette.accent, true);
        String[] choices = {"Rounded", "Circle", "Square"};
        int selected = "Circle".equals(preferences.getIconShape()) ? 1
                : "Square".equals(preferences.getIconShape()) ? 2 : 0;
        for (int i = 0; i < choices.length; i++) {
            final int index = i;
            TextView row = button(choices[i], () -> {
                preferences.setIconShape(choices[index]);
                Toast.makeText(this, "Icon shape updated", Toast.LENGTH_SHORT).show();
            });
            if (i == selected) row.setBackground(shape(palette.accent,
                    dp(18), palette.accent));
            page.addView(row, listParams());
        }
    }

    private void buildLock(LinearLayout page) {
        addText(page, "VortisOS cannot replace Android lock-screen security.",
                14, palette.text, true);
        addText(page, "Use this control to open the system lock settings.",
                13, palette.muted, false);
        addSpace(page, 12);
        page.addView(button("Open lock settings",
                () -> startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS))),
                matchWrap());
    }

    private void buildFiles(LinearLayout page) {
        addText(page, "Open a document with Android's file provider.",
                13, palette.muted, false);
        addSpace(page, 12);
        page.addView(button("Browse files", () -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(intent, FILE_REQUEST);
        }), matchWrap());
    }

    private void buildNotes(LinearLayout page) {
        SharedPreferences prefs = getSharedPreferences("vortis_notes",
                Context.MODE_PRIVATE);
        EditText notes = editText("Write a local note");
        notes.setMinLines(8);
        notes.setText(prefs.getString("note", ""));
        notes.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                prefs.edit().putString("note", s.toString()).apply();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        page.addView(notes, matchWrap());
    }

    private void buildMonitor(LinearLayout page) {
        addMetric(page, "Android",
                android.os.Build.VERSION.RELEASE + " (API "
                        + android.os.Build.VERSION.SDK_INT + ")");
        addMetric(page, "Model",
                android.os.Build.MODEL);
        addMetric(page, "Manufacturer",
                android.os.Build.MANUFACTURER);
        Runtime runtime = Runtime.getRuntime();
        addMetric(page, "Runtime memory",
                formatBytes(runtime.totalMemory() - runtime.freeMemory()));
        addMetric(page, "Memory limit",
                formatBytes(Runtime.getRuntime().maxMemory()));
    }

    private void buildDiscover(LinearLayout page) {
        addText(page, "Launchable applications", 12, palette.accent, true);
        addSpace(page, 8);
        for (AppItem app : getApps()) {
            LinearLayout row = appRow(app);
            row.setOnClickListener(v -> launchApp(app));
            page.addView(row, listParams());
        }
    }

    private void buildAware(LinearLayout page) {
        Intent batteryIntent = registerReceiver(null,
                new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int status = batteryIntent == null ? -1
                : batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        addMetric(page, "Device state",
                status == BatteryManager.BATTERY_STATUS_CHARGING
                        ? "Charging" : "Not charging");
        addMetric(page, "Power profile",
                getResources().getConfiguration().orientation
                        == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                        ? "Landscape" : "Portrait");
        addMetric(page, "Screen width",
                getResources().getDisplayMetrics().widthPixels + " px");
        addMetric(page, "Screen height",
                getResources().getDisplayMetrics().heightPixels + " px");
    }

    private void buildSecondScreen(LinearLayout page) {
        addText(page, "Supported external displays", 12, palette.accent, true);
        addSpace(page, 8);
        DisplayManager manager = (DisplayManager) getSystemService(DISPLAY_SERVICE);
        Display[] displays = manager == null ? new Display[0] : manager.getDisplays();
        if (displays.length <= 1) {
            addText(page, "No external display detected.", 14, palette.muted, false);
        } else {
            for (Display display : displays) {
                if (display.getDisplayId() == Display.DEFAULT_DISPLAY) continue;
                TextView row = button(display.getName(), () -> {
                    Presentation presentation = new VortisPresentation(this, display);
                    presentation.show();
                });
                page.addView(row, listParams());
            }
        }
    }

    private void buildThemeStudio(LinearLayout page) {
        String[] themes = {"Obsidian", "Quantum", "Arctic", "Emerald"};
        for (String name : themes) {
            ThemePalette item = ThemePalette.named(name);
            TextView row = button(name, () -> {
                preferences.setTheme(name);
                recreate();
            });
            row.setTextColor(item.text);
            row.setBackground(shape(item.panel, dp(18),
                    name.equals(preferences.getTheme()) ? item.accent : item.border));
            page.addView(row, listParams());
        }
    }

    private void chooseWallpaper() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(intent, WALLPAPER_REQUEST);
    }

    private void openFeature(String item) {
        startActivity(new Intent(this, VortisFeatureActivity.class)
                .putExtra("feature", item));
    }

    private void showAppResults(LinearLayout results, List<AppItem> apps, String query) {
        results.removeAllViews();
        String normalized = query.trim().toLowerCase(Locale.getDefault());
        int count = 0;
        for (AppItem app : apps) {
            if (!normalized.isEmpty()
                    && !app.label.toLowerCase(Locale.getDefault()).contains(normalized)) continue;
            LinearLayout row = appRow(app);
            row.setOnClickListener(v -> launchApp(app));
            results.addView(row, listParams());
            count++;
            if (count >= 40) break;
        }
        if (count == 0) addText(results, "No matching applications",
                14, palette.muted, false);
    }

    private LinearLayout appRow(AppItem app) {
        LinearLayout row = panel();
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.ImageView icon = new android.widget.ImageView(this);
        icon.setImageDrawable(getPackageManager().getApplicationIcon(app.info));
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        icon.setPadding(dp(4), dp(4), dp(4), dp(4));
        row.addView(icon);
        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setPadding(dp(12), 0, 0, 0);
        addText(labels, app.label, 15, palette.text, true);
        addText(labels, app.packageName, 11, palette.muted, false);
        row.addView(labels, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private LinearLayout appTile(AppItem app) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(5), dp(12), dp(5), dp(12));
        tile.setBackground(shape(palette.panel, dp(18), palette.border));
        android.widget.ImageView icon = new android.widget.ImageView(this);
        icon.setImageDrawable(getPackageManager().getApplicationIcon(app.info));
        tile.addView(icon, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView label = addText(tile, app.label, 11, palette.text, false);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        tile.setOnClickListener(v -> launchApp(app));
        return tile;
    }

    private void launchApp(AppItem app) {
        Intent intent = getPackageManager().getLaunchIntentForPackage(app.packageName);
        if (intent == null) {
            Toast.makeText(this, "This app cannot be opened", Toast.LENGTH_SHORT).show();
            return;
        }
        startActivity(intent);
    }

    private List<AppItem> getApps() {
        PackageManager manager = getPackageManager();
        List<AppItem> apps = new ArrayList<>();
        for (ApplicationInfo info : manager.getInstalledApplications(0)) {
            if (getPackageName().equals(info.packageName)
                    || manager.getLaunchIntentForPackage(info.packageName) == null) continue;
            CharSequence label = manager.getApplicationLabel(info);
            apps.add(new AppItem(info, label == null ? info.packageName : label.toString()));
        }
        Collections.sort(apps, (first, second)
                -> first.label.compareToIgnoreCase(second.label));
        return apps;
    }

    private void addMetric(LinearLayout page, String title, String value) {
        LinearLayout row = panel();
        row.setOrientation(LinearLayout.VERTICAL);
        addText(row, title.toUpperCase(Locale.getDefault()), 10, palette.accent, true);
        addText(row, value, 22, palette.text, true);
        page.addView(row, listParams());
    }

    private LinearLayout panel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(14), dp(16), dp(14));
        panel.setBackground(shape(palette.panel, dp(18), palette.border));
        return panel;
    }

    private TextView button(String label, Runnable action) {
        TextView button = new TextView(this);
        button.setText(label);
        button.setTextSize(14);
        button.setTextColor(palette.accent);
        button.setTypeface(null, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(14), dp(12), dp(14), dp(12));
        button.setBackground(shape(palette.panel, dp(18), palette.border));
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private EditText editText(String hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setTextColor(palette.text);
        input.setHintTextColor(palette.muted);
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        input.setBackground(shape(palette.panel, dp(18), palette.border));
        return input;
    }

    private void addBrand(LinearLayout parent) {
        addText(parent, "V O R T I S", 12, palette.accent, true);
    }

    private TextView addText(LinearLayout parent, String value, int size,
                             int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(null, Typeface.BOLD);
        parent.addView(text, matchWrap());
        return text;
    }

    private void addSpace(LinearLayout parent, int dp) {
        parent.addView(new View(this), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(dp)));
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams listParams() {
        LinearLayout.LayoutParams params = matchWrap();
        params.bottomMargin = dp(8);
        return params;
    }

    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private String formatBytes(long bytes) {
        if (bytes >= 1024L * 1024L * 1024L) {
            return String.format(Locale.getDefault(), "%.1f GB",
                    bytes / (1024d * 1024d * 1024d));
        }
        return String.format(Locale.getDefault(), "%.0f MB",
                bytes / (1024d * 1024d));
    }

    private String[] personalityNames(String[] names) {
        return names;
    }

    private String featureTitle(String feature) {
        if ("theme_studio".equals(feature)) return "Theme Studio";
        if ("wallpapers".equals(feature)) return "Wallpaper Studio";
        if ("icons".equals(feature)) return "Icon Studio";
        if ("secondscreen".equals(feature)) return "SecondScreen";
        if ("personalities".equals(feature)) return "VortisAgent Personalities";
        if ("lock".equals(feature)) return "Vortis Lock";
        if ("discover".equals(feature)) return "Vortis Discover";
        if ("agent".equals(feature)) return "VortisAgent";
        return "Vortis " + feature.substring(0, 1).toUpperCase(Locale.getDefault())
                + feature.substring(1);
    }

    private String featureSubtitle(String feature) {
        if ("agent".equals(feature) || "personalities".equals(feature)
                || "memory".equals(feature)) {
            return "Personality and local memory, with a backend-ready conversation interface.";
        }
        if ("translate".equals(feature)) {
            return "Translation requires a configured backend.";
        }
        if ("lock".equals(feature)) {
            return "Android security remains authoritative.";
        }
        if ("secondscreen".equals(feature)) {
            return "Present on supported Android external displays.";
        }
        return "A connected VortisOS local experience.";
    }

    private String featureGlyph(String feature) {
        if ("search".equals(feature)) return "⌕";
        if ("widgets".equals(feature) || "briefing".equals(feature)) return "◫";
        if ("agent".equals(feature) || "personalities".equals(feature)) return "◇";
        if ("island".equals(feature)) return "◉";
        if ("theme_studio".equals(feature)) return "◐";
        if ("dock".equals(feature)) return "▦";
        if ("multitask".equals(feature)) return "▣";
        if ("notifications".equals(feature)) return "!";
        if ("automate".equals(feature)) return "↻";
        if ("memory".equals(feature)) return "◎";
        if ("translate".equals(feature)) return "Aa";
        if ("wallpapers".equals(feature)) return "▧";
        if ("icons".equals(feature)) return "◆";
        if ("lock".equals(feature)) return "▱";
        if ("files".equals(feature)) return "□";
        if ("notes".equals(feature)) return "≡";
        if ("monitor".equals(feature)) return "⌁";
        if ("discover".equals(feature)) return "◌";
        if ("aware".equals(feature)) return "◍";
        if ("secondscreen".equals(feature)) return "▥";
        return "·";
    }

    private static final class AppItem {
        final ApplicationInfo info;
        final String label;
        final String packageName;

        AppItem(ApplicationInfo info, String label) {
            this.info = info;
            this.label = label;
            this.packageName = info.packageName;
        }
    }

    private final class VortisPresentation extends Presentation {
        VortisPresentation(Context context, Display display) {
            super(context, display);
        }

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            LinearLayout panel = new LinearLayout(VortisFeatureActivity.this);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setGravity(Gravity.CENTER);
            panel.setBackgroundColor(palette.background);
            panel.setPadding(dp(32), dp(32), dp(32), dp(32));
            TextView brand = new TextView(VortisFeatureActivity.this);
            brand.setText("VORTISOS");
            brand.setTextColor(palette.accent);
            brand.setTypeface(null, Typeface.BOLD);
            brand.setTextSize(24);
            brand.setGravity(Gravity.CENTER);
            TextView clock = new TextView(VortisFeatureActivity.this);
            clock.setText(new SimpleDateFormat("h:mm", Locale.getDefault()).format(new Date()));
            clock.setTextColor(palette.text);
            clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            clock.setTextSize(72);
            clock.setGravity(Gravity.CENTER);
            panel.addView(brand);
            panel.addView(clock);
            setContentView(panel);
        }
    }
}
