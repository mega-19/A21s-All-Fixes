package com.a21s.fm;

import android.app.Application;
import android.content.Context;

/** Wraps the application context with the stored language/theme so
 *  Services and background code (Fm, FmService) resolve the same
 *  strings/colors as the Activities. */
public class FmApp extends Application {
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }
}
