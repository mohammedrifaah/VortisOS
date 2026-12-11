package com.vortis.os;

import android.graphics.Color;

final class ThemePalette {
    final String name;
    final int background;
    final int panel;
    final int accent;
    final int secondary;
    final int text;
    final int muted;
    final int border;
    final boolean light;

    private ThemePalette(String name, int background, int panel, int accent,
                         int secondary, int text, int muted, int border,
                         boolean light) {
        this.name = name;
        this.background = background;
        this.panel = panel;
        this.accent = accent;
        this.secondary = secondary;
        this.text = text;
        this.muted = muted;
        this.border = border;
        this.light = light;
    }

    static ThemePalette named(String name) {
        if ("Quantum".equals(name)) {
            return new ThemePalette("Quantum", Color.rgb(10, 10, 26),
                    Color.argb(232, 27, 24, 53), Color.rgb(166, 112, 255),
                    Color.rgb(59, 169, 255), Color.WHITE,
                    Color.rgb(174, 178, 205), Color.rgb(78, 70, 127), false);
        }
        if ("Arctic".equals(name)) {
            return new ThemePalette("Arctic", Color.rgb(230, 237, 246),
                    Color.argb(238, 255, 255, 255), Color.rgb(48, 132, 194),
                    Color.rgb(112, 132, 155), Color.rgb(28, 39, 55),
                    Color.rgb(91, 105, 124), Color.rgb(194, 208, 222), true);
        }
        if ("Emerald".equals(name)) {
            return new ThemePalette("Emerald", Color.rgb(5, 17, 15),
                    Color.argb(232, 17, 38, 33), Color.rgb(103, 240, 183),
                    Color.rgb(49, 174, 135), Color.rgb(239, 255, 249),
                    Color.rgb(157, 190, 178), Color.rgb(39, 91, 72), false);
        }
        return new ThemePalette("Obsidian", Color.rgb(7, 11, 20),
                Color.argb(232, 20, 29, 44), Color.rgb(35, 220, 244),
                Color.rgb(149, 122, 255), Color.rgb(246, 249, 255),
                Color.rgb(164, 177, 195), Color.rgb(44, 75, 96), false);
    }
}
