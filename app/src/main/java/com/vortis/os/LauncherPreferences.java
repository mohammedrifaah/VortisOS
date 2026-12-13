package com.vortis.os;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

final class LauncherPreferences {
    private static final String FILE_NAME = "vortis_launcher";
    private final SharedPreferences values;

    LauncherPreferences(Context context) {
        values = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE);
    }

    String getTheme() {
        return values.getString("theme", "Obsidian");
    }

    void setTheme(String theme) {
        values.edit().putString("theme", theme).apply();
    }

    int getGridColumns() {
        return values.getInt("grid_columns", 0);
    }

    void setGridColumns(int columns) {
        values.edit().putInt("grid_columns", columns).apply();
    }

    int getIconSize() {
        return values.getInt("icon_size", 56);
    }

    void setIconSize(int size) {
        values.edit().putInt("icon_size", size).apply();
    }

    String getIconShape() {
        return values.getString("icon_shape", "Rounded");
    }

    void setIconShape(String shape) {
        values.edit().putString("icon_shape", shape).apply();
    }

    String getWallpaperUri() {
        return values.getString("wallpaper_uri", "");
    }

    void setWallpaperUri(String uri) {
        values.edit().putString("wallpaper_uri", uri).apply();
    }

    boolean hasCustomDock() {
        return values.contains("dock_packages");
    }

    Set<String> getDockPackages() {
        Set<String> packages = values.getStringSet("dock_packages", null);
        return packages == null ? new HashSet<String>() : new HashSet<>(packages);
    }

    void setDockPackages(Set<String> packages) {
        values.edit().putStringSet("dock_packages", new HashSet<>(packages)).apply();
    }

    java.util.List<String> getDockOrder() {
        String value = values.getString("dock_order", "");
        java.util.List<String> result = new java.util.ArrayList<>();
        if (value.isEmpty()) return result;
        for (String packageName : value.split(",")) {
            if (!packageName.isEmpty()) result.add(packageName);
        }
        return result;
    }

    void setDockOrder(java.util.List<String> packages) {
        values.edit().putString("dock_order", android.text.TextUtils.join(",", packages)).apply();
        values.edit().putStringSet("dock_packages",
                new HashSet<>(packages)).apply();
    }
}
