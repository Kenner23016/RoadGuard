package io.github.kenner23016.roadguard;

import android.app.Application;
import androidx.appcompat.app.AppCompatDelegate;

public class RoadGuardApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(
                getSharedPreferences("appearance", 0)
                        .getInt("mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM));
    }
}
