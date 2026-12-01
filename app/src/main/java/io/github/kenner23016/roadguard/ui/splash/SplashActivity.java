package io.github.kenner23016.roadguard.ui.splash;

import io.github.kenner23016.roadguard.R;
import io.github.kenner23016.roadguard.ui.auth.MainActivity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import androidx.appcompat.app.AppCompatActivity;

public class SplashActivity extends AppCompatActivity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable next =
            () -> {
                startActivity(new Intent(this, MainActivity.class));
                finish();
            };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_splash);
        handler.postDelayed(next, 1400);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(next);
        super.onDestroy();
    }
}
