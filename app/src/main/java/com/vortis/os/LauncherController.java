package com.vortis.os;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.animation.ValueAnimator;
import android.view.Gravity;
import android.view.View;
import android.view.MotionEvent;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class LauncherController {
    private static final int WALLPAPER_REQUEST = 41;
    private static final int FEATURE_WALLPAPER_REQUEST = 42;
    private static final String[] THEMES = {
            "Obsidian", "Quantum", "Arctic", "Emerald"
    };

    private final Activity activity;
    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            updateClock();
            refreshIslandContent();
            clockHandler.postDelayed(this, 60000L);
        }
    };

    private final LauncherPreferences preferences;
    private ThemePalette palette;
    private Bitmap wallpaperBitmap;
    private String cachedWallpaperUri;
    private TextView clockView;
    private TextView dateView;
    private String currentScreen = "home";
    private FrameLayout islandContainer;
    private LinearLayout islandCompact;
    private LinearLayout islandExpanded;
    private TextView islandCompactStatus;
    private TextView homeBatteryValue;
    private TextView homeBatteryCaption;
    private TextView notificationAccessSummary;
    private boolean islandExpandedState;
    private ValueAnimator islandAnimator;
    private final LinkedHashSet<String> recentPackages = new LinkedHashSet<>();
    private final Handler gestureHandler = new Handler(Looper.getMainLooper());
    private FrameLayout screenRoot;
    private boolean islandReceiverRegistered;
    private final BroadcastReceiver islandReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshIslandContent();
        }
    };

    LauncherController(Activity activity) {
        this.activity = activity;
        this.preferences = new LauncherPreferences(activity);
        this.palette = ThemePalette.named(preferences.getTheme());
    }

    boolean start() {
        showScreen("home");
        return true;
    }

    void onResume() {
        clockHandler.removeCallbacks(clockTick);
        updateClock();
        clockHandler.post(clockTick);
        if (!islandReceiverRegistered) {
            IntentFilter filter = new IntentFilter(
                    IslandNotificationListenerService.ACTION_UPDATED);
            filter.addAction(Intent.ACTION_BATTERY_CHANGED);
            activity.registerReceiver(islandReceiver, filter);
            islandReceiverRegistered = true;
        }
        refreshIslandContent();
        if (notificationAccessSummary != null) {
            notificationAccessSummary.setText(notificationAccessSummaryText());
        }
    }

    void onPause() {
        clockHandler.removeCallbacks(clockTick);
        if (islandReceiverRegistered) {
            activity.unregisterReceiver(islandReceiver);
            islandReceiverRegistered = false;
        }
        gestureHandler.removeCallbacksAndMessages(null);
    }

    void onConfigurationChanged() {
        showScreen(currentScreen);
    }

    void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode != WALLPAPER_REQUEST || resultCode != Activity.RESULT_OK
                || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            int grantFlags = data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION;
            activity.getContentResolver().takePersistableUriPermission(uri, grantFlags);
            preferences.setWallpaperUri(uri.toString());
            showScreen("settings");
        } catch (SecurityException exception) {
            android.util.Log.w("VortisOS", "Wallpaper permission was not granted", exception);
            Toast.makeText(activity, "Vortis couldn't keep access to that image",
                    Toast.LENGTH_LONG).show();
        }
    }

    private String notificationAccessSummaryText() {
        return IslandNotificationListenerService.isAccessEnabled(activity)
                ? "Notification Access is enabled"
                : "Optional · grant Notification Access";
    }

    private void showScreen(String screen) {
        currentScreen = screen;
        palette = ThemePalette.named(preferences.getTheme());
        if (isFeatureScreen(screen)) {
            activity.startActivity(new Intent(activity, VortisFeatureActivity.class)
                    .putExtra("feature", screen));
            return;
        }
        clockView = null;
        dateView = null;
        homeBatteryValue = null;
        homeBatteryCaption = null;
        notificationAccessSummary = null;
        if (islandAnimator != null) islandAnimator.cancel();
        if (islandContainer != null) islandContainer.animate().cancel();
        updateSystemBars();

        FrameLayout root = new FrameLayout(activity);
        screenRoot = root;
        root.setBackgroundColor(palette.background);
        addWallpaperLayer(root);
        if ("home".equals(screen)) addHomeAmbientLayer(root);

        LinearLayout shell = new LinearLayout(activity);
        shell.setOrientation(LinearLayout.VERTICAL);
        root.addView(shell, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        FrameLayout stage = new FrameLayout(activity);
        shell.addView(stage, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        stage.addView(scroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(20), dp(20), dp(24));
        scroll.addView(page);

        if ("apps".equals(screen)) {
            buildAppsPage(page);
        } else if ("search".equals(screen)) {
            buildSearchPage(page);
        } else if ("widgets".equals(screen)) {
            buildWidgetsPage(page);
        } else if ("settings".equals(screen)) {
            buildSettingsPage(page);
        } else {
            buildHomePage(page);
        }

        shell.addView(buildNavigation(), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44)));
        addDynamicIsland(root);
        root.setAlpha(0f);
        root.setTranslationY(dp(8));
        activity.setContentView(root);
        root.animate().alpha(1f).translationY(0f).setDuration(180L).start();
        if ("home".equals(screen)) animateHomeEntrance(page);
    }

    private void updateSystemBars() {
        activity.getWindow().setStatusBarColor(palette.background);
        activity.getWindow().setNavigationBarColor(palette.background);
        int flags = activity.getWindow().getDecorView().getSystemUiVisibility();
        flags &= ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        flags |= View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
        if (palette.light) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        activity.getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    private void addWallpaperLayer(FrameLayout frame) {
        String wallpaper = preferences.getWallpaperUri();
        if (wallpaper.isEmpty()) return;
        ImageView image = new ImageView(activity);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setAlpha(0.78f);
        try {
            if (!wallpaper.equals(cachedWallpaperUri)) {
                wallpaperBitmap = loadWallpaper(Uri.parse(wallpaper));
                cachedWallpaperUri = wallpaper;
            }
            if (wallpaperBitmap != null) {
                image.setImageBitmap(wallpaperBitmap);
                frame.addView(image, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT));
                View contrast = new View(activity);
                contrast.setBackground(shape(
                        Color.argb(palette.light ? 72 : 118,
                                Color.red(palette.background),
                                Color.green(palette.background),
                                Color.blue(palette.background)),
                        0, Color.TRANSPARENT));
                frame.addView(contrast, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT));
            }
        } catch (IOException | SecurityException | IllegalArgumentException exception) {
            android.util.Log.w("VortisOS", "Unable to load saved wallpaper", exception);
            Toast.makeText(activity, "Saved wallpaper is unavailable",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private Bitmap loadWallpaper(Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        InputStream boundsStream = activity.getContentResolver().openInputStream(uri);
        if (boundsStream == null) return null;
        try {
            BitmapFactory.decodeStream(boundsStream, null, bounds);
        } finally {
            boundsStream.close();
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
        int targetWidth = Math.max(1,
                activity.getResources().getDisplayMetrics().widthPixels);
        int targetHeight = Math.max(1,
                activity.getResources().getDisplayMetrics().heightPixels);
        int sampleSize = 1;
        while (bounds.outWidth / sampleSize > targetWidth
                || bounds.outHeight / sampleSize > targetHeight) {
            sampleSize *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSize;
        InputStream imageStream = activity.getContentResolver().openInputStream(uri);
        if (imageStream == null) return null;
        try {
            return BitmapFactory.decodeStream(imageStream, null, options);
        } finally {
            imageStream.close();
        }
    }

    private void addDynamicIsland(FrameLayout root) {
        islandContainer = new FrameLayout(activity);
        islandContainer.setElevation(dp(12));
        islandContainer.setBackground(glassDrawable(dp(26)));
        islandContainer.setClipToOutline(true);
        islandContainer.setOnClickListener(v -> animateIsland(!islandExpandedState));
        islandContainer.setOnLongClickListener(v -> {
            if (!islandExpandedState) animateIsland(true);
            else animateIsland(false);
            return true;
        });

        islandCompact = new LinearLayout(activity);
        islandCompact.setOrientation(LinearLayout.HORIZONTAL);
        islandCompact.setGravity(Gravity.CENTER_VERTICAL);
        islandCompact.setPadding(dp(14), dp(8), dp(16), dp(8));
        TextView islandMark = addTextToLinear(islandCompact, "V",
                12, palette.accent, true);
        islandMark.setGravity(Gravity.CENTER);
        islandMark.setBackground(shape(palette.accent, dp(9), palette.accent));
        islandMark.setPadding(dp(5), dp(1), dp(5), dp(1));
        islandMark.setLayoutParams(new LinearLayout.LayoutParams(
                dp(25), dp(25)));
        islandCompactStatus = addTextToLinear(islandCompact, "",
                12, palette.text, true);
        islandCompactStatus.setPadding(dp(9), 0, 0, 0);
        islandCompactStatus.setSingleLine(true);
        islandCompactStatus.setEllipsize(android.text.TextUtils.TruncateAt.END);
        islandCompactStatus.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        islandExpanded = new LinearLayout(activity);
        islandExpanded.setOrientation(LinearLayout.VERTICAL);
        islandExpanded.setPadding(dp(18), dp(14), dp(18), dp(14));
        islandExpanded.setVisibility(View.GONE);
        islandContainer.addView(islandCompact, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        islandContainer.addView(islandExpanded, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                dp(228), dp(46), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        params.topMargin = dp(10);
        islandContainer.setLayoutParams(params);
        root.addView(islandContainer);
        islandExpandedState = false;
        refreshIslandContent();
    }

    private void refreshIslandContent() {
        if (islandCompactStatus == null || islandExpanded == null) return;
        IslandNotificationListenerService.IslandState state =
                IslandNotificationListenerService.getState();
        int battery = batteryLevel();
        String compact = state.mediaTitle != null
                ? "Now playing · " + state.mediaTitle
                : state.timerText != null ? state.timerText
                : battery < 0 ? "Vortis Island"
                : batteryCaption().equals("Charging") ? battery + "% · Charging"
                : battery + "% · Vortis";
        islandCompactStatus.setText(compact);
        if (homeBatteryValue != null) {
            homeBatteryValue.setText(battery < 0 ? "N/A" : battery + "%");
        }
        if (homeBatteryCaption != null) homeBatteryCaption.setText(batteryCaption());
        if (!islandExpandedState) return;

        islandExpanded.removeAllViews();
        LinearLayout heading = new LinearLayout(activity);
        heading.setOrientation(LinearLayout.HORIZONTAL);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = addTextToLinear(heading, "VORTIS ISLAND",
                10, palette.accent, true);
        title.setLetterSpacing(0.1f);
        title.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        heading.addView(new View(activity),
                new LinearLayout.LayoutParams(0, 1, 1f));
        TextView close = addTextToLinear(heading, "×", 20, palette.muted, false);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(10), 0, 0, 0);
        close.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        close.setOnClickListener(v -> animateIsland(false));
        islandExpanded.addView(heading, matchWrap());

        LinearLayout clockLine = new LinearLayout(activity);
        clockLine.setOrientation(LinearLayout.HORIZONTAL);
        clockLine.setGravity(Gravity.CENTER_VERTICAL);
        TextView localTime = addTextToLinear(clockLine,
                new SimpleDateFormat("h:mm", Locale.getDefault()).format(new Date()),
                22, palette.text, true);
        localTime.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView localDate = addTextToLinear(clockLine,
                new SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(new Date()),
                11, palette.muted, false);
        clockLine.addView(localDate);
        islandExpanded.addView(clockLine, matchWrap());

        LinearLayout deviceLine = new LinearLayout(activity);
        deviceLine.setOrientation(LinearLayout.HORIZONTAL);
        deviceLine.setGravity(Gravity.CENTER_VERTICAL);
        TextView batteryText = addTextToLinear(deviceLine,
                (battery < 0 ? "Battery unavailable" : battery + "% battery"),
                13, palette.text, true);
        batteryText.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView batteryState = addTextToLinear(deviceLine,
                batteryCaption(), 12, palette.muted, false);
        batteryState.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        islandExpanded.addView(deviceLine, matchWrap());

        if (state.mediaTitle != null) {
            addSpace(islandExpanded, 8);
            LinearLayout mediaRow = new LinearLayout(activity);
            mediaRow.setOrientation(LinearLayout.HORIZONTAL);
            mediaRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout mediaLabels = new LinearLayout(activity);
            mediaLabels.setOrientation(LinearLayout.VERTICAL);
            TextView mediaTitle = addTextToLinear(mediaLabels,
                    state.mediaTitle, 14, palette.text, true);
            mediaTitle.setSingleLine(true);
            mediaTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
            TextView subtitle = addTextToLinear(mediaLabels,
                    state.mediaSubtitle == null ? "Media" : state.mediaSubtitle,
                    11, palette.muted, false);
            subtitle.setSingleLine(true);
            subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
            mediaRow.addView(mediaLabels, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            if (state.mediaControllable) {
                TextView previous = addTextToLinear(mediaRow,
                        "‹", 17, palette.muted, true);
                previous.setPadding(dp(8), dp(5), dp(8), dp(5));
                previous.setOnClickListener(v ->
                        IslandNotificationListenerService.previousTrack());
                TextView playPause = addTextToLinear(mediaRow,
                        state.playing ? "Ⅱ" : "▶", 17, palette.accent, true);
                playPause.setGravity(Gravity.CENTER);
                playPause.setPadding(dp(14), dp(5), dp(5), dp(5));
                playPause.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
                playPause.setOnClickListener(v ->
                        IslandNotificationListenerService.togglePlayback());
                TextView next = addTextToLinear(mediaRow,
                        "›", 17, palette.muted, true);
                next.setPadding(dp(8), dp(5), dp(8), dp(5));
                next.setOnClickListener(v ->
                        IslandNotificationListenerService.nextTrack());
            }
            islandExpanded.addView(mediaRow, matchWrap());
        }
        if (state.timerText != null) {
            addSpace(islandExpanded, 6);
            addTextToLinear(islandExpanded, state.timerLabel + "  ·  "
                    + state.timerText,
                    12, palette.text, true);
        }
        for (String item : state.notifications) {
            addSpace(islandExpanded, 5);
            TextView notification = addTextToLinear(islandExpanded, item,
                    12, palette.muted, false);
            notification.setMaxLines(1);
            notification.setEllipsize(android.text.TextUtils.TruncateAt.END);
        }
        if (!IslandNotificationListenerService.isAccessEnabled(activity)) {
            addSpace(islandExpanded, 7);
            TextView enable = addTextToLinear(islandExpanded,
                    "Enable media, timer & notification updates", 11,
                    palette.accent, true);
            enable.setOnClickListener(v -> openNotificationAccessSettings());
        }
    }

    private void animateIsland(boolean expand) {
        if (islandContainer == null || islandExpandedState == expand) return;
        if (islandAnimator != null) islandAnimator.cancel();
        islandCompact.animate().cancel();
        islandExpanded.animate().cancel();
        islandExpandedState = expand;
        if (expand) {
            refreshIslandContent();
            islandExpanded.setVisibility(View.VISIBLE);
            islandExpanded.setAlpha(0f);
            islandExpanded.setTranslationY(dp(8));
            islandCompact.animate().alpha(0f).setDuration(90L)
                    .withEndAction(() -> islandCompact.setVisibility(View.GONE)).start();
        } else {
            islandCompact.setVisibility(View.VISIBLE);
            islandCompact.setAlpha(0f);
            islandExpanded.animate().alpha(0f).translationY(dp(6))
                    .setDuration(100L).withEndAction(() -> {
                        islandExpanded.setVisibility(View.GONE);
                        islandExpanded.setAlpha(1f);
                        islandExpanded.setTranslationY(0f);
                    }).start();
        }
        int width = activity.getResources().getDisplayMetrics().widthPixels;
        int compactWidth = dp(228);
        int expandedWidth = Math.max(dp(280), Math.min(dp(390), width - dp(36)));
        int compactHeight = dp(46);
        int expandedHeight = dp(218);
        int startWidth = expand ? compactWidth : expandedWidth;
        int endWidth = expand ? expandedWidth : compactWidth;
        int startHeight = expand ? compactHeight : expandedHeight;
        int endHeight = expand ? expandedHeight : compactHeight;
        islandAnimator = ValueAnimator.ofFloat(0f, 1f);
        islandAnimator.setDuration(250L);
        islandAnimator.setInterpolator(new DecelerateInterpolator());
        islandAnimator.addUpdateListener(value -> {
            float fraction = (float) value.getAnimatedValue();
            FrameLayout.LayoutParams params =
                    (FrameLayout.LayoutParams) islandContainer.getLayoutParams();
            params.width = (int) (startWidth + (endWidth - startWidth) * fraction);
            params.height = (int) (startHeight + (endHeight - startHeight) * fraction);
            islandContainer.setLayoutParams(params);
        });
        islandAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (islandExpandedState != expand) return;
                if (expand) {
                    islandExpanded.animate().alpha(1f).translationY(0f)
                            .setDuration(120L).start();
                } else {
                    islandCompact.animate().alpha(1f).setDuration(100L).start();
                }
            }
        });
        islandAnimator.start();
    }

    private int batteryLevel() {
        BatteryManager manager = (BatteryManager)
                activity.getSystemService(Context.BATTERY_SERVICE);
        int level = manager == null ? -1
                : manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        return level >= 0 ? level : -1;
    }

    private void openNotificationAccessSettings() {
        try {
            activity.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(activity, "Notification Access settings are unavailable",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void attachGestureNavigation(View gestureZone) {
        gestureZone.setOnTouchListener(new View.OnTouchListener() {
            float startX;
            float startY;
            boolean holding;
            final Runnable holdAction = () -> {
                holding = true;
                showRecentApps();
            };

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    startX = event.getX();
                    startY = event.getY();
                    holding = false;
                    gestureHandler.removeCallbacks(holdAction);
                    gestureHandler.postDelayed(holdAction, 420L);
                    return true;
                }
                if (event.getAction() == MotionEvent.ACTION_MOVE) {
                    if (Math.abs(event.getY() - startY) > dp(12)
                            || Math.abs(event.getX() - startX) > dp(12)) {
                        gestureHandler.removeCallbacks(holdAction);
                    }
                    return true;
                }
                if (event.getAction() == MotionEvent.ACTION_UP
                        || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    gestureHandler.removeCallbacks(holdAction);
                    if (holding) return true;
                    float dx = event.getX() - startX;
                    float dy = event.getY() - startY;
                    if (Math.abs(dx) > dp(70) && Math.abs(dx) > Math.abs(dy)) {
                        switchRecentApp(dx < 0);
                    } else if (dy < -dp(48)) {
                        showScreen("home");
                    }
                    return true;
                }
                return event.getAction() == MotionEvent.ACTION_CANCEL;
            }
        });
    }

    private void switchRecentApp(boolean forward) {
        List<LauncherApp> candidates = getRecentApps();
        if (candidates.isEmpty()) return;
        List<String> packages = new ArrayList<>();
        for (LauncherApp app : candidates) packages.add(app.packageName);
        int index = packages.indexOf(activity.getPackageName());
        if (index < 0) index = forward ? -1 : 0;
        int next = forward
                ? (index + 1) % packages.size()
                : (index - 1 + packages.size()) % packages.size();
        for (LauncherApp app : candidates) {
            if (app.packageName.equals(packages.get(next))) {
                launchApp(app);
                return;
            }
        }
    }

    private void showRecentApps() {
        List<LauncherApp> apps = getRecentApps();
        if (apps.isEmpty()) {
            Toast.makeText(activity, "Open an app from Vortis to add it to Recents",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        FrameLayout overlay = new FrameLayout(activity);
        overlay.setBackgroundColor(Color.argb(210, 8, 11, 18));
        overlay.setClickable(true);
        overlay.setOnClickListener(v -> dismissRecentOverlay(overlay));

        LinearLayout panel = createGlassPanel();
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(22), dp(22), dp(22), dp(18));
        panel.setOnClickListener(v -> { });
        addTextToLinear(panel, "Recent Apps", 24, palette.text, true);
        addTextToLinear(panel, "Swipe horizontally to switch", 12,
                palette.muted, false);

        HorizontalScrollView recents = new HorizontalScrollView(activity);
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        recents.addView(row);
        panel.addView(recents, matchWrap());

        int shown = 0;
        for (LauncherApp app : apps) {
            if (shown >= 10) break;
            LinearLayout card = new LinearLayout(activity);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding(dp(12), dp(12), dp(12), dp(12));
            card.addView(createAppIcon(app, dp(54)),
                    new LinearLayout.LayoutParams(dp(54), dp(54)));
            TextView label = addTextToLinear(card, app.label, 12,
                    palette.text, false);
            label.setMaxLines(1);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            card.setOnClickListener(v -> {
                launchApp(app);
                dismissRecentOverlay(overlay);
            });
            row.addView(card, new LinearLayout.LayoutParams(dp(92), dp(112)));
            shown++;
        }

        TextView close = addTextToLinear(panel, "Close", 13, palette.accent, true);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(12), dp(10), dp(12), dp(10));
        close.setOnClickListener(v -> dismissRecentOverlay(overlay));

        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
                Math.min(dp(440), activity.getResources().getDisplayMetrics().widthPixels
                        - dp(40)), FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        overlay.addView(panel, panelParams);
        if (screenRoot != null) screenRoot.addView(overlay,
                new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT));
    }

    private List<LauncherApp> getRecentApps() {
        List<LauncherApp> installed = getLaunchableApps();
        List<LauncherApp> result = new ArrayList<>();
        for (String packageName : recentPackages) {
            for (LauncherApp app : installed) {
                if (app.packageName.equals(packageName)) {
                    result.add(0, app);
                    break;
                }
            }
        }
        return result;
    }

    private void dismissRecentOverlay(FrameLayout overlay) {
        if (overlay.getParent() instanceof FrameLayout) {
            ((FrameLayout) overlay.getParent()).removeView(overlay);
        }
    }

    private TextView addTextToLinear(LinearLayout parent, String value, int size,
                                     int color, boolean bold) {
        TextView text = new TextView(activity);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(null, Typeface.BOLD);
        parent.addView(text, matchWrap());
        return text;
    }

    private void buildHomePage(LinearLayout page) {
        boolean landscape = activity.getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE;

        if (landscape) {
            page.setPadding(dp(36), dp(54), dp(36), dp(18));
            page.setGravity(Gravity.CENTER);
            page.setOrientation(LinearLayout.HORIZONTAL);

            LinearLayout hero = buildHomeHero(true);
            page.addView(hero, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.42f));

            LinearLayout desktop = new LinearLayout(activity);
            desktop.setOrientation(LinearLayout.VERTICAL);
            desktop.setPadding(dp(28), 0, 0, 0);
            buildHomeDesktopContent(desktop);
            page.addView(desktop, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.58f));
        } else {
            page.setPadding(dp(30), 0, dp(30), dp(22));
            page.setOrientation(LinearLayout.VERTICAL);
            addSpace(page, 68);
            page.addView(buildHomeHero(false), matchWrap());
            addSpace(page, 34);
            buildHomeDesktopContent(page);
        }
    }

    private LinearLayout buildHomeHero(boolean landscape) {
        LinearLayout hero = new LinearLayout(activity);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setGravity(landscape ? Gravity.CENTER_VERTICAL | Gravity.START : Gravity.CENTER);

        if (!landscape) {
            TextView eyebrow = addText(hero, "V O R T I S   /   H O M E", 11,
                    palette.accent, true);
            eyebrow.setGravity(Gravity.CENTER);
            eyebrow.setLetterSpacing(0.08f);
            addSpace(hero, 14);
        }

        TextView greeting = addText(hero, greeting(), 15, palette.muted, false);
        greeting.setGravity(landscape ? Gravity.START : Gravity.CENTER);
        clockView = addText(hero, "", landscape ? 92 : 96, palette.text, false);
        clockView.setGravity(landscape ? Gravity.START : Gravity.CENTER);
        clockView.setIncludeFontPadding(false);
        clockView.setLetterSpacing(-0.06f);
        clockView.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        dateView = addText(hero, "", landscape ? 16 : 17, palette.muted, false);
        dateView.setGravity(landscape ? Gravity.START : Gravity.CENTER);
        dateView.setPadding(0, dp(2), 0, 0);
        updateClock();
        return hero;
    }

    private void buildHomeDesktopContent(LinearLayout parent) {
        LinearLayout sectionHeader = new LinearLayout(activity);
        sectionHeader.setOrientation(LinearLayout.HORIZONTAL);
        sectionHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView statusTitle = addText(sectionHeader, "A moment, at a glance",
                17, palette.text, true);
        statusTitle.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView statusCaption = addText(sectionHeader, "DEVICE", 10,
                palette.muted, true);
        statusCaption.setLetterSpacing(0.12f);
        statusCaption.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        parent.addView(sectionHeader, matchWrap());
        addSpace(parent, 10);

        LinearLayout widgetRow = new LinearLayout(activity);
        widgetRow.setOrientation(LinearLayout.HORIZONTAL);
        widgetRow.addView(buildHomeMetricCard("BATTERY", batteryPercentage(),
                batteryCaption(), "◌"), new LinearLayout.LayoutParams(0,
                dp(148), 1f));
        LinearLayout.LayoutParams storageParams = new LinearLayout.LayoutParams(
                0, dp(148), 1f);
        storageParams.leftMargin = dp(12);
        widgetRow.addView(buildHomeMetricCard("AVAILABLE", formatStorage(
                new StatFs(Environment.getDataDirectory().getPath())
                        .getAvailableBytes()), "Device storage", "⌑"), storageParams);
        parent.addView(widgetRow, matchWrap());

        addSpace(parent, 26);
        LinearLayout dockHeader = new LinearLayout(activity);
        dockHeader.setOrientation(LinearLayout.HORIZONTAL);
        dockHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView dockTitle = addText(dockHeader, "Favourites", 17,
                palette.text, true);
        dockTitle.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView libraryLink = addText(dockHeader, "APP LIBRARY  ↗", 10,
                palette.accent, true);
        libraryLink.setLetterSpacing(0.06f);
        libraryLink.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        libraryLink.setOnClickListener(v -> showScreen("apps"));
        parent.addView(dockHeader, matchWrap());
        addSpace(parent, 10);
        parent.addView(buildDock(), matchWrap());

        addSpace(parent, 14);
        LinearLayout shortcuts = new LinearLayout(activity);
        shortcuts.setOrientation(LinearLayout.HORIZONTAL);
        shortcuts.setGravity(Gravity.CENTER);
        addHomeShortcut(shortcuts, "⌕", "Search", "search");
        addHomeShortcut(shortcuts, "▦", "Widgets", "widgets");
        addHomeShortcut(shortcuts, "◉", "Theme Studio", "settings");
        addHomeShortcut(shortcuts, "◇", "Vortis Hub", "hub");
        parent.addView(shortcuts, matchWrap());
    }

    private View buildHomeMetricCard(String title, String value, String detail,
                                     String glyph) {
        LinearLayout card = createGlassPanel();
        card.setPadding(dp(19), dp(16), dp(19), dp(15));
        card.setElevation(dp(9));
        LinearLayout heading = new LinearLayout(activity);
        heading.setOrientation(LinearLayout.HORIZONTAL);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = addText(heading, title, 10, palette.muted, true);
        label.setLetterSpacing(0.1f);
        label.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView mark = addText(heading, glyph, 16, palette.accent, true);
        mark.setGravity(Gravity.CENTER);
        mark.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        card.addView(heading, matchWrap());
        View accentLine = new View(activity);
        accentLine.setBackground(shape(palette.accent, dp(2), palette.accent));
        LinearLayout.LayoutParams accentParams =
                new LinearLayout.LayoutParams(dp(34), dp(3));
        accentParams.topMargin = dp(10);
        card.addView(accentLine, accentParams);
        TextView number = addText(card, value, 34, palette.text, false);
        number.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        number.setPadding(0, dp(8), 0, dp(2));
        TextView caption = addText(card, detail, 12, palette.muted, false);
        caption.setSingleLine(true);
        caption.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if ("BATTERY".equals(title)) {
            homeBatteryValue = number;
            homeBatteryCaption = caption;
        }
        return card;
    }

    private void addHomeShortcut(LinearLayout row, String glyph, String label,
                                 String target) {
        LinearLayout shortcut = new LinearLayout(activity);
        shortcut.setOrientation(LinearLayout.VERTICAL);
        shortcut.setGravity(Gravity.CENTER);
        TextView icon = addText(shortcut, glyph, 19, palette.accent, true);
        icon.setGravity(Gravity.CENTER);
        TextView text = addText(shortcut, label, 11, palette.muted, false);
        text.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, dp(50), 1f);
        row.addView(shortcut, params);
        shortcut.setOnClickListener(v -> showScreen(target));
    }

    private String batteryPercentage() {
        BatteryManager manager = (BatteryManager)
                activity.getSystemService(Context.BATTERY_SERVICE);
        int percent = manager == null ? -1
                : manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        return percent >= 0 ? percent + "%" : "N/A";
    }

    private String batteryCaption() {
        Intent statusIntent = activity.registerReceiver(null,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int status = statusIntent == null ? -1
                : statusIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        if (status == BatteryManager.BATTERY_STATUS_CHARGING) return "Charging";
        if (status == BatteryManager.BATTERY_STATUS_FULL) return "Fully charged";
        return "Battery level";
    }

    private void buildAppsPage(LinearLayout page) {
        addBrand(page);
        addSpace(page, 18);
        addText(page, "Applications", 28, palette.text, true);
        addText(page, "Installed apps, ready when you are.", 14, palette.muted, false);
        addSpace(page, 18);
        EditText filter = searchInput("Filter applications");
        page.addView(filter, matchWrap());
        addSpace(page, 14);
        GridLayout grid = new GridLayout(activity);
        grid.setColumnCount(getColumnCount());
        page.addView(grid, matchWrap());
        List<LauncherApp> apps = getLaunchableApps();
        populateAppGrid(grid, apps, "");
        filter.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                populateAppGrid(grid, apps, s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) { }
        });
    }

    private void buildSearchPage(LinearLayout page) {
        addBrand(page);
        addSpace(page, 22);
        addText(page, "Search", 30, palette.text, true);
        addText(page, "Find and open an installed application.", 14, palette.muted, false);
        addSpace(page, 18);
        EditText search = searchInput("Search installed apps");
        page.addView(search, matchWrap());
        addSpace(page, 14);
        LinearLayout results = new LinearLayout(activity);
        results.setOrientation(LinearLayout.VERTICAL);
        page.addView(results, matchWrap());
        List<LauncherApp> apps = getLaunchableApps();
        populateSearchResults(results, apps, "");
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                populateSearchResults(results, apps, s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) { }
        });
        search.post(() -> {
            search.requestFocus();
            InputMethodManager input = (InputMethodManager) activity
                    .getSystemService(Context.INPUT_METHOD_SERVICE);
            if (input != null) {
                input.showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
            }
        });
    }

    private void buildWidgetsPage(LinearLayout page) {
        addBrand(page);
        addSpace(page, 20);
        addText(page, "Your widgets", 28, palette.text, true);
        addText(page, "At-a-glance information from this device.", 14, palette.muted, false);
        addSpace(page, 20);
        page.addView(buildClockCard(), matchWrap());
        addSpace(page, 12);
        page.addView(buildBatteryCard(), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(118)));
        addSpace(page, 12);
        page.addView(buildStorageCard(), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(118)));
    }

    private void buildSettingsPage(LinearLayout page) {
        addBrand(page);
        addSpace(page, 20);
        addText(page, "Settings", 28, palette.text, true);
        addText(page, "Make Vortis feel like yours.", 14, palette.muted, false);
        addSpace(page, 22);
        addSectionTitle(page, "Appearance");
        addThemeChooser(page);
        addSpace(page, 10);
        addSettingRow(page, "Application grid",
                preferences.getGridColumns() == 0 ? "Automatic, adapts to your screen"
                        : preferences.getGridColumns() + " columns",
                () -> chooseOption("Application grid",
                        new String[]{"Automatic", "3 columns", "4 columns", "5 columns"},
                        gridOptionIndex(), value -> {
                            int[] values = {0, 3, 4, 5};
                            preferences.setGridColumns(values[Integer.parseInt(value)]);
                        }));
        addSettingRow(page, "App icon size", preferences.getIconSize() + " dp",
                () -> chooseOption("App icon size",
                        new String[]{"Small · 44 dp", "Medium · 56 dp", "Large · 68 dp"},
                        iconSizeIndex(), value -> {
                            int[] values = {44, 56, 68};
                            preferences.setIconSize(values[Integer.parseInt(value)]);
                        }));
        addSettingRow(page, "Icon shape", preferences.getIconShape(),
                () -> chooseOption("Icon shape",
                        new String[]{"Rounded", "Circle", "Square"},
                        shapeOptionIndex(), value -> {
                            String[] values = {"Rounded", "Circle", "Square"};
                            preferences.setIconShape(values[Integer.parseInt(value)]);
                        }));

        addSpace(page, 22);
        addSectionTitle(page, "Vortis Island");
        notificationAccessSummary = addSettingRow(page,
                "Live media, timers & notifications",
                notificationAccessSummaryText(), this::openNotificationAccessSettings);

        addSpace(page, 22);
        addSectionTitle(page, "Wallpaper");
        addSettingRow(page, "Choose wallpaper",
                preferences.getWallpaperUri().isEmpty()
                        ? "Use an image stored on this device"
                        : "Launcher wallpaper selected",
                this::openWallpaperPicker);
        if (!preferences.getWallpaperUri().isEmpty()) {
            addSettingRow(page, "Remove custom wallpaper",
                    "Return to the theme background", () -> {
                        preferences.setWallpaperUri("");
                        showScreen("settings");
                    });
        }
        addSpace(page, 22);
        addSectionTitle(page, "Vortis Dock");
        addText(page, "Long-press an app in Applications to add or remove it from the Dock. "
                + "Up to five apps can be pinned.", 14, palette.muted, false);
        addSpace(page, 24);
        addText(page, "VortisOS · Android 9 and newer", 12, palette.muted, false);
    }

    private void addThemeChooser(LinearLayout page) {
        HorizontalScrollView scroll = new HorizontalScrollView(activity);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout choices = new LinearLayout(activity);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        for (String theme : THEMES) {
            ThemePalette themePalette = ThemePalette.named(theme);
            TextView choice = new TextView(activity);
            choice.setText(theme);
            choice.setTextColor(themePalette.text);
            choice.setTextSize(13);
            choice.setTypeface(null, Typeface.BOLD);
            choice.setGravity(Gravity.CENTER);
            choice.setPadding(dp(16), dp(12), dp(16), dp(12));
            choice.setBackground(shape(themePalette.panel, dp(18),
                    theme.equals(preferences.getTheme())
                            ? themePalette.accent : themePalette.border));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    dp(122), dp(52));
            params.rightMargin = dp(8);
            choices.addView(choice, params);
            choice.setOnClickListener(v -> {
                preferences.setTheme(theme);
                showScreen("settings");
            });
        }
        scroll.addView(choices);
        page.addView(scroll, matchWrap());
    }

    private View buildBatteryCard() {
        LinearLayout card = createPanel();
        addText(card, "BATTERY", 11, palette.accent, true);
        BatteryManager manager = (BatteryManager)
                activity.getSystemService(Context.BATTERY_SERVICE);
        int percent = manager == null ? -1
                : manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        addText(card, percent >= 0 ? percent + "%" : "Unavailable",
                24, palette.text, true);
        Intent batteryIntent = activity.registerReceiver(null,
                new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int status = batteryIntent == null ? -1
                : batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL;
        addText(card, charging ? "Charging" : "Device charge",
                12, palette.muted, false);
        return card;
    }

    private View buildStorageCard() {
        LinearLayout card = createPanel();
        addText(card, "STORAGE", 11, palette.accent, true);
        StatFs storage = new StatFs(Environment.getDataDirectory().getPath());
        addText(card, formatStorage(storage.getAvailableBytes()), 22, palette.text, true);
        addText(card, "Available space", 12, palette.muted, false);
        return card;
    }

    private View buildClockCard() {
        LinearLayout card = createPanel();
        addText(card, "LOCAL TIME", 11, palette.accent, true);
        addText(card, new SimpleDateFormat("h:mm a", Locale.getDefault())
                .format(new Date()), 28, palette.text, true);
        addText(card, new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
                .format(new Date()), 14, palette.muted, false);
        return card;
    }

    private View buildDock() {
        LinearLayout dock = createGlassPanel();
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER);
        dock.setPadding(dp(14), dp(11), dp(14), dp(11));
        dock.setElevation(dp(12));
        List<LauncherApp> apps = getLaunchableApps();
        Set<String> chosen = preferences.hasCustomDock()
                ? preferences.getDockPackages() : defaultDockPackages(apps);
        List<LauncherApp> pinned = new ArrayList<>();
        List<String> dockOrder = preferences.getDockOrder();
        if (dockOrder.isEmpty()) {
            for (LauncherApp app : apps) {
                if (chosen.contains(app.packageName)) pinned.add(app);
            }
        } else {
            for (String packageName : dockOrder) {
                if (!chosen.contains(packageName)) continue;
                for (LauncherApp app : apps) {
                    if (app.packageName.equals(packageName)) {
                        pinned.add(app);
                        break;
                    }
                }
            }
            for (LauncherApp app : apps) {
                if (chosen.contains(app.packageName) && !containsPackage(pinned, app.packageName)) {
                    pinned.add(app);
                }
            }
        }
        if (pinned.isEmpty()) {
            TextView empty = addText(dock, "Pin apps from the drawer", 13, palette.muted, false);
            empty.setGravity(Gravity.CENTER);
        } else {
            for (LauncherApp app : pinned) {
                dock.addView(createDockItem(app), new LinearLayout.LayoutParams(
                        0, dp(76), 1f));
            }
        }
        return dock;
    }

    private View createDockItem(LauncherApp app) {
        LinearLayout item = new LinearLayout(activity);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setTag(app.packageName);
        item.addView(createAppIcon(app, dp(48)), new LinearLayout.LayoutParams(
                dp(52), dp(52)));
        TextView label = addText(item, app.label, 10, palette.text, false);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        item.setOnClickListener(v -> {
            item.animate().scaleX(0.94f).scaleY(0.94f)
                    .setDuration(75L).withEndAction(() ->
                            item.animate().scaleX(1f).scaleY(1f)
                                    .setDuration(100L).start()).start();
            launchApp(app);
        });
        item.setOnLongClickListener(v -> {
            android.content.ClipData data = android.content.ClipData.newPlainText(
                                    "VortisDock", app.packageName);
            v.startDragAndDrop(data, new View.DragShadowBuilder(v),
                                    app.packageName, 0);
            return true;
        });
        item.setOnDragListener((view, event) -> {
            if (event.getAction() != android.view.DragEvent.ACTION_DROP) return true;
            Object source = event.getLocalState();
            String sourcePackage = source == null ? null : source.toString();
            Object targetTag = view.getTag();
            if (sourcePackage == null || targetTag == null
                                    || sourcePackage.equals(targetTag.toString())) return true;
            reorderDock(sourcePackage, targetTag.toString());
            showScreen("home");
            return true;
        });
        return item;
    }

    private LinearLayout buildNavigation() {
        LinearLayout nav = new LinearLayout(activity);
        nav.setOrientation(LinearLayout.VERTICAL);
        nav.setGravity(Gravity.CENTER);
        nav.setPadding(0, dp(3), 0, dp(6));
        FrameLayout gestureZone = new FrameLayout(activity);
        gestureZone.setClickable(true);
        View indicator = new View(activity);
        indicator.setBackground(shape(Color.argb(220, Color.red(palette.text),
                Color.green(palette.text), Color.blue(palette.text)), dp(3),
                Color.argb(150, Color.red(palette.text),
                        Color.green(palette.text), Color.blue(palette.text))));
        FrameLayout.LayoutParams marker = new FrameLayout.LayoutParams(
                dp(112), dp(5), Gravity.CENTER);
        gestureZone.addView(indicator, marker);
        nav.addView(gestureZone, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(34)));
        attachGestureNavigation(gestureZone);
        return nav;
    }

    private void populateAppGrid(GridLayout grid, List<LauncherApp> apps, String query) {
        grid.removeAllViews();
        grid.setColumnCount(getColumnCount());
        String normalized = query.trim().toLowerCase(Locale.getDefault());
        int count = 0;
        for (LauncherApp app : apps) {
            if (!app.label.toLowerCase(Locale.getDefault()).contains(normalized)) continue;
            LinearLayout tile = createAppTile(app);
            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = 0;
            params.height = GridLayout.LayoutParams.WRAP_CONTENT;
            params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            params.setMargins(dp(4), dp(4), dp(4), dp(8));
            grid.addView(tile, params);
            count++;
        }
        if (count == 0) {
            TextView empty = addText(grid, "No matching applications", 14, palette.muted, false);
            empty.setGravity(Gravity.CENTER);
            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = GridLayout.LayoutParams.MATCH_PARENT;
            params.height = dp(80);
            params.columnSpec = GridLayout.spec(0, getColumnCount());
            empty.setLayoutParams(params);
        }
    }

    private void populateSearchResults(LinearLayout results,
                                      List<LauncherApp> apps, String query) {
        results.removeAllViews();
        String normalized = query.trim().toLowerCase(Locale.getDefault());
        if (normalized.isEmpty()) {
            addText(results, "Type to search your applications.", 14, palette.muted, false);
            return;
        }
        int count = 0;
        for (LauncherApp app : apps) {
            if (!app.label.toLowerCase(Locale.getDefault()).contains(normalized)) continue;
            LinearLayout row = createPanel();
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(createAppIcon(app, dp(42)), new LinearLayout.LayoutParams(
                    dp(48), dp(48)));
            LinearLayout labels = new LinearLayout(activity);
            labels.setOrientation(LinearLayout.VERTICAL);
            labels.setPadding(dp(12), 0, 0, 0);
            addText(labels, app.label, 15, palette.text, true);
            addText(labels, app.packageName, 11, palette.muted, false);
            row.addView(labels, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.setOnClickListener(v -> launchApp(app));
            row.setOnLongClickListener(v -> {
                showDockDialog(app);
                return true;
            });
            LinearLayout.LayoutParams params = matchWrap();
            params.bottomMargin = dp(8);
            results.addView(row, params);
            count++;
        }
        if (count == 0) {
            addText(results, "No apps match that search.", 14, palette.muted, false);
        }
    }

    private LinearLayout createAppTile(LauncherApp app) {
        LinearLayout tile = new LinearLayout(activity);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(5), dp(12), dp(5), dp(12));
        tile.setBackground(shape(palette.panel, dp(18), palette.border));
        int iconSize = dp(preferences.getIconSize());
        tile.addView(createAppIcon(app, iconSize), new LinearLayout.LayoutParams(
                iconSize + dp(8), iconSize + dp(8)));
        TextView label = addText(tile, app.label, 12, palette.text, false);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setPadding(dp(2), dp(8), dp(2), 0);
        tile.setOnClickListener(v -> launchApp(app));
        tile.setOnLongClickListener(v -> {
            showDockDialog(app);
            return true;
        });
        return tile;
    }

    private ImageView createAppIcon(LauncherApp app, int size) {
        ImageView icon = new ImageView(activity);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int radius = "Circle".equals(preferences.getIconShape())
                ? size / 2 : ("Square".equals(preferences.getIconShape()) ? dp(5) : dp(15));
        icon.setBackground(shape(palette.panel, radius, palette.border));
        icon.setPadding(dp(7), dp(7), dp(7), dp(7));
        icon.setClipToOutline(true);
        icon.setImageDrawable(activity.getPackageManager().getApplicationIcon(app.info));
        return icon;
    }

    private void showDockDialog(LauncherApp app) {
        Set<String> dock = preferences.hasCustomDock()
                ? preferences.getDockPackages() : defaultDockPackages(getLaunchableApps());
        boolean alreadyPinned = dock.contains(app.packageName);
        String action = alreadyPinned ? "Remove from Vortis Dock" : "Add to Vortis Dock";
        new AlertDialog.Builder(activity)
                .setTitle(app.label)
                .setItems(new String[]{action, "Open app"}, (dialog, which) -> {
                    if (which == 1) {
                        launchApp(app);
                    } else if (alreadyPinned) {
                        dock.remove(app.packageName);
                        preferences.setDockPackages(dock);
                        showScreen(currentScreen);
                    } else if (dock.size() >= 5) {
                        Toast.makeText(activity, "The Vortis Dock holds up to five apps",
                                Toast.LENGTH_SHORT).show();
                    } else {
                        dock.add(app.packageName);
                        preferences.setDockPackages(dock);
                        showScreen(currentScreen);
                    }
                })
                .show();
    }

    private Set<String> defaultDockPackages(List<LauncherApp> apps) {
        Set<String> result = new HashSet<>();
        for (int i = 0; i < apps.size() && i < 5; i++) {
            result.add(apps.get(i).packageName);
        }
        return result;
    }

    private void reorderDock(String sourcePackage, String targetPackage) {
        List<String> order = preferences.getDockOrder();
        if (order.isEmpty()) {
            List<LauncherApp> apps = getLaunchableApps();
            Set<String> selected = preferences.hasCustomDock()
                    ? preferences.getDockPackages() : defaultDockPackages(apps);
            order = new ArrayList<>();
            for (LauncherApp app : apps) {
                if (selected.contains(app.packageName)) order.add(app.packageName);
            }
        }
        if (!order.contains(sourcePackage) || !order.contains(targetPackage)) return;
        order.remove(sourcePackage);
        int targetIndex = order.indexOf(targetPackage);
        if (targetIndex < 0) targetIndex = order.size();
        order.add(targetIndex, sourcePackage);
        preferences.setDockOrder(order);
    }

    private boolean containsPackage(List<LauncherApp> apps, String packageName) {
        for (LauncherApp app : apps) {
            if (app.packageName.equals(packageName)) return true;
        }
        return false;
    }

    private void launchApp(LauncherApp app) {
        try {
            Intent launch = activity.getPackageManager()
                    .getLaunchIntentForPackage(app.packageName);
            if (launch == null) {
                Toast.makeText(activity, "This app cannot be opened",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            activity.startActivity(launch);
            recentPackages.remove(app.packageName);
            recentPackages.add(app.packageName);
            while (recentPackages.size() > 10) {
                recentPackages.remove(recentPackages.iterator().next());
            }
        } catch (ActivityNotFoundException | SecurityException exception) {
            android.util.Log.w("VortisOS", "Unable to launch " + app.packageName, exception);
            Toast.makeText(activity, "Unable to open " + app.label, Toast.LENGTH_SHORT).show();
        }
    }

    private List<LauncherApp> getLaunchableApps() {
        PackageManager manager = activity.getPackageManager();
        List<LauncherApp> result = new ArrayList<>();
        for (ApplicationInfo info : manager.getInstalledApplications(0)) {
            if (activity.getPackageName().equals(info.packageName)
                    || manager.getLaunchIntentForPackage(info.packageName) == null) continue;
            CharSequence label = manager.getApplicationLabel(info);
            result.add(new LauncherApp(info, label == null
                    ? info.packageName : label.toString()));
        }
        Collections.sort(result, new Comparator<LauncherApp>() {
            @Override
            public int compare(LauncherApp first, LauncherApp second) {
                return first.label.compareToIgnoreCase(second.label);
            }
        });
        return result;
    }

    private int getColumnCount() {
        int configured = preferences.getGridColumns();
        if (configured > 0) return configured;
        int widthDp = activity.getResources().getConfiguration().screenWidthDp;
        return widthDp >= 720 ? 5 : widthDp >= 540 ? 4 : 3;
    }

    private void openWallpaperPicker() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        pick.setType("image/*");
        pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            activity.startActivityForResult(pick, WALLPAPER_REQUEST);
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(activity, "No image picker is available on this device",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void chooseOption(String title, String[] choices, int checked,
                              PreferenceSetter setter) {
        new AlertDialog.Builder(activity)
                .setTitle(title)
                .setSingleChoiceItems(choices, checked, (dialog, which) -> {
                    setter.set(String.valueOf(which));
                    dialog.dismiss();
                    showScreen(currentScreen);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private TextView addSettingRow(LinearLayout parent, String title, String summary,
                                   Runnable action) {
        LinearLayout row = createPanel();
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout labels = new LinearLayout(activity);
        labels.setOrientation(LinearLayout.VERTICAL);
        addText(labels, title, 15, palette.text, true);
        TextView summaryView = addText(labels, summary, 12, palette.muted, false);
        row.addView(labels, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView arrow = addText(row, "›", 24, palette.accent, false);
        arrow.setGravity(Gravity.CENTER);
        row.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams params = matchWrap();
        params.bottomMargin = dp(8);
        parent.addView(row, params);
        return summaryView;
    }

    private EditText searchInput(String hint) {
        EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setTextSize(15);
        input.setTextColor(palette.text);
        input.setHintTextColor(palette.muted);
        input.setHint(hint);
        input.setPadding(dp(16), dp(12), dp(16), dp(12));
        input.setBackground(shape(palette.panel, dp(18), palette.border));
        return input;
    }

    private LinearLayout createPanel() {
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(14), dp(16), dp(14));
        panel.setBackground(shape(palette.panel, dp(20), palette.border));
        return panel;
    }

    private LinearLayout createGlassPanel() {
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(14), dp(16), dp(14));
        panel.setBackground(glassDrawable(dp(26)));
        panel.setElevation(dp(9));
        panel.setClipToOutline(true);
        return panel;
    }

    private void addHomeAmbientLayer(FrameLayout root) {
        int glow = Color.argb(palette.light ? 30 : 42,
                Color.red(palette.accent), Color.green(palette.accent),
                Color.blue(palette.accent));
        GradientDrawable ambientDrawable = new GradientDrawable();
        ambientDrawable.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        ambientDrawable.setGradientRadius(dp(420));
        ambientDrawable.setGradientCenter(0.5f, 0.28f);
        ambientDrawable.setColors(new int[]{glow, Color.TRANSPARENT});
        View ambient = new View(activity);
        ambient.setBackground(ambientDrawable);
        root.addView(ambient, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
    }

    private GradientDrawable glassDrawable(int radius) {
        int base = palette.panel;
        int surface = Color.argb(palette.light ? 198 : 154,
                Color.red(base), Color.green(base), Color.blue(base));
        int border = Color.argb(palette.light ? 180 : 118,
                Color.red(palette.border), Color.green(palette.border),
                Color.blue(palette.border));
        return shape(surface, radius, border);
    }

    private void animateHomeEntrance(LinearLayout page) {
        page.post(() -> {
            for (int i = 0; i < page.getChildCount(); i++) {
                View child = page.getChildAt(i);
                child.setAlpha(0f);
                child.setTranslationY(dp(12));
                child.animate().alpha(1f).translationY(0f)
                        .setStartDelay(Math.min(i * 42L, 250L))
                        .setDuration(280L).setInterpolator(new DecelerateInterpolator())
                        .start();
            }
        });
    }

    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private TextView button(String label, Runnable action) {
        TextView text = new TextView(activity);
        text.setText(label);
        text.setTextSize(12);
        text.setTextColor(palette.accent);
        text.setPadding(dp(8), dp(5), 0, dp(5));
        text.setOnClickListener(v -> action.run());
        return text;
    }

    private void addBrand(LinearLayout parent) {
        TextView brand = addText(parent, "V O R T I S", 12, palette.accent, true);
        brand.setLetterSpacing(0.08f);
    }

    private void addSectionTitle(LinearLayout parent, String title) {
        addText(parent, title.toUpperCase(Locale.getDefault()),
                12, palette.accent, true);
        addSpace(parent, 8);
    }

    private TextView addText(LinearLayout parent, String value, int size,
                             int color, boolean bold) {
        TextView text = new TextView(activity);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(null, Typeface.BOLD);
        parent.addView(text, matchWrap());
        return text;
    }

    private TextView addText(GridLayout parent, String value, int size,
                             int color, boolean bold) {
        TextView text = new TextView(activity);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(null, Typeface.BOLD);
        parent.addView(text);
        return text;
    }

    private void addSpace(LinearLayout parent, int heightDp) {
        parent.addView(new View(activity), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(heightDp)));
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return (int) (value * activity.getResources().getDisplayMetrics().density + 0.5f);
    }

    private String greeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour < 12) return "Good morning.";
        if (hour < 18) return "Good afternoon.";
        return "Good evening.";
    }

    private void updateClock() {
        Date now = new Date();
        if (clockView != null) {
            clockView.setText(new SimpleDateFormat("h:mm", Locale.getDefault()).format(now));
        }
        if (dateView != null) {
            dateView.setText(new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
                    .format(now));
        }
    }

    private String formatStorage(long bytes) {
        if (bytes >= 1024L * 1024L * 1024L) {
            return String.format(Locale.getDefault(), "%.1f GB",
                    bytes / (1024d * 1024d * 1024d));
        }
        return String.format(Locale.getDefault(), "%.0f MB", bytes / (1024d * 1024d));
    }

    private int gridOptionIndex() {
        int columns = preferences.getGridColumns();
        return columns == 3 ? 1 : columns == 4 ? 2 : columns == 5 ? 3 : 0;
    }

    private int iconSizeIndex() {
        int size = preferences.getIconSize();
        return size <= 44 ? 0 : size >= 68 ? 2 : 1;
    }

    private int shapeOptionIndex() {
        String shape = preferences.getIconShape();
        return "Circle".equals(shape) ? 1 : "Square".equals(shape) ? 2 : 0;
    }

    private boolean isFeatureScreen(String screen) {
        return "hub".equals(screen) || "agent".equals(screen)
                || "personalities".equals(screen) || "multitask".equals(screen)
                || "notifications".equals(screen) || "automate".equals(screen)
                || "memory".equals(screen) || "translate".equals(screen)
                || "briefing".equals(screen) || "wallpapers".equals(screen)
                || "icons".equals(screen) || "lock".equals(screen)
                || "files".equals(screen) || "notes".equals(screen)
                || "monitor".equals(screen) || "discover".equals(screen)
                || "aware".equals(screen) || "secondscreen".equals(screen)
                || "dock".equals(screen);
    }

    private static final class LauncherApp {
        final ApplicationInfo info;
        final String label;
        final String packageName;

        LauncherApp(ApplicationInfo info, String label) {
            this.info = info;
            this.label = label;
            this.packageName = info.packageName;
        }
    }

    private interface PreferenceSetter {
        void set(String value);
    }
}
