package com.a21s.fm;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import java.util.Locale;

/** Applies the stored language (auto/en/ar) and theme (auto/day/night) by
 *  forcing the locale + night-mode qualifiers on the base context, so
 *  resources (strings, values-night colors, layoutDirection) resolve
 *  correctly from the very first frame of every Activity/Service. */
final class LocaleHelper {
    private LocaleHelper() { }

    static Context wrap(Context base) {
        try {
            SharedPreferences p = base.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE);
            String lang = p.getString("lang", "auto");
            String th = p.getString("theme", "auto");
            Configuration cfg = new Configuration(base.getResources().getConfiguration());
            // Always resolve to an explicit locale (system locale for auto) so
            // repeated wrapping of an already-wrapped context never sticks.
            Locale systemLocale = android.content.res.Resources.getSystem()
                    .getConfiguration().getLocales().get(0);
            Locale pick = ("en".equals(lang) || "ar".equals(lang))
                    ? new Locale(lang) : systemLocale;
            cfg.setLocale(pick);
            // layoutDirection="locale" resolves from the DEFAULT locale.
            Locale.setDefault(pick);
            if ("day".equals(th)) {
                cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                        | Configuration.UI_MODE_NIGHT_NO;
            } else if ("night".equals(th)) {
                cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                        | Configuration.UI_MODE_NIGHT_YES;
            } else {
                int sysNight = android.content.res.Resources.getSystem()
                        .getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
                cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | sysNight;
            }
            return base.createConfigurationContext(cfg);
        } catch (Throwable t) {
            return base;
        }
    }

    static boolean isNight(Context c) {
        try {
            String th = c.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)
                    .getString("theme", "auto");
            if ("day".equals(th)) return false;
            if ("night".equals(th)) return true;
            return (c.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        } catch (Throwable t) {
            return true;
        }
    }

    static int appTheme(Context c) {
        return isNight(c) ? R.style.AppTheme : R.style.AppThemeLight;
    }

    static int dialogTheme(Context c) {
        return isNight(c) ? R.style.DialogTheme : R.style.DialogThemeLight;
    }

    /** True when this (already-created) Activity's config no longer matches
     *  the stored prefs, e.g. MainActivity returning from Settings. */
    static boolean needsRecreate(Context c) {
        try {
            SharedPreferences p = c.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE);
            String lang = p.getString("lang", "auto");
            String want = ("en".equals(lang) || "ar".equals(lang))
                    ? lang : Locale.getDefault().getLanguage();
            String cur = c.getResources().getConfiguration().locale.getLanguage();
            if (!want.equals(cur)) return true;
            String th = p.getString("theme", "auto");
            boolean curNight = (c.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            if ("day".equals(th) && curNight) return true;
            if ("night".equals(th) && !curNight) return true;
            return false;
        } catch (Throwable t) {
            return false;
        }
    }
}
