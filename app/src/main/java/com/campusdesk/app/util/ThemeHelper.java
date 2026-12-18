package com.campusdesk.app.util;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;

import androidx.appcompat.app.AppCompatDelegate;

import com.campusdesk.app.R;

/**
 * Applies Light/Dark/System theme, custom Accent ThemeOverlays, and Font Size scaling consistently.
 */
public final class ThemeHelper {

    private ThemeHelper() {}

    public static void applyNightMode(Context context) {
        String mode = PrefsManager.getInstance(context).getThemeMode();
        if (PrefsManager.THEME_LIGHT.equals(mode)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if (PrefsManager.THEME_DARK.equals(mode)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        }
    }

    public static void applyAccentOverlay(Activity activity) {
        String accent = PrefsManager.getInstance(activity).getAccentColor();
        int overlay = R.style.ThemeOverlay_CampusDesk_Teal;
        if (PrefsManager.ACCENT_INDIGO.equals(accent)) {
            overlay = R.style.ThemeOverlay_CampusDesk_Indigo;
        } else if (PrefsManager.ACCENT_AMBER.equals(accent)) {
            overlay = R.style.ThemeOverlay_CampusDesk_Amber;
        } else if (PrefsManager.ACCENT_ROSE.equals(accent)) {
            overlay = R.style.ThemeOverlay_CampusDesk_Rose;
        } else if (PrefsManager.ACCENT_EMERALD.equals(accent)) {
            overlay = R.style.ThemeOverlay_CampusDesk_Emerald;
        }
        activity.getTheme().applyStyle(overlay, true);
    }

    public static Context wrapContextWithFontScale(Context base) {
        float scale = PrefsManager.getInstance(base).getFontScaleMultiplier();
        if (Math.abs(scale - 1.0f) < 0.01f) {
            return base;
        }
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.fontScale = scale;
        return base.createConfigurationContext(config);
    }
}
