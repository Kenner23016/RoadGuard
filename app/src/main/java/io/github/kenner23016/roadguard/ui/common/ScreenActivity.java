package io.github.kenner23016.roadguard.ui.common;

import android.os.Bundle;
import android.content.Intent;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import io.github.kenner23016.roadguard.R;

public abstract class ScreenActivity extends AppCompatActivity {
    protected LinearLayout body;
    protected String uid;

    protected boolean screen(String title, int selected) {
        uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            startActivity(
                    new Intent(this, io.github.kenner23016.roadguard.ui.auth.MainActivity.class));
            finish();
            return false;
        }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(getColor(R.color.rg_bg));
        setContentView(root);
        Toolbar toolbar = new Toolbar(this);
        toolbar.setTitle(title);
        toolbar.setTitleTextColor(getColor(R.color.rg_navy));
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
        toolbar.setNavigationOnClickListener(v -> finish());
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, dp(56)));
        TextView syncStatus = new TextView(this);
        syncStatus.setTextColor(getColor(R.color.rg_muted));
        syncStatus.setPadding(dp(24), 0, dp(24), dp(8));
        root.addView(syncStatus, new LinearLayout.LayoutParams(-1, -2));
        androidx.work.WorkManager.getInstance(this)
                .getWorkInfosForUniqueWorkLiveData("roadguard_sync_" + uid)
                .observe(
                        this,
                        work -> {
                            String status =
                                    io.github.kenner23016.roadguard.data.sync.SyncStatus.read(
                                            this, uid);
                            syncStatus.setText(status);
                            syncStatus.setVisibility(status.isEmpty() ? View.GONE : View.VISIBLE);
                        });
        ScrollView scroll = new ScrollView(this);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(24), dp(12), dp(24), dp(24));
        scroll.addView(body);
        Navigation.add(this, root, selected);
        return true;
    }

    protected int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    protected TextView text(String label, int size) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(size);
        t.setTextColor(getColor(R.color.rg_navy));
        t.setPadding(0, dp(8), 0, dp(8));
        body.addView(t);
        return t;
    }

    protected void heading(String s) {
        TextView t = text(s, 25);
        t.setTypeface(null, Typeface.BOLD);
    }

    protected TextView card(String s) {
        TextView t = text(s, 16);
        t.setPadding(dp(18), dp(18), dp(18), dp(18));
        t.setBackgroundResource(R.drawable.bg_panel);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(12);
        t.setLayoutParams(p);
        return t;
    }

    protected MaterialButton button(String s, Runnable r) {
        MaterialButton b = new MaterialButton(this);
        b.setText(s);
        b.setAllCaps(false);
        body.addView(b, new LinearLayout.LayoutParams(-1, -2));
        b.setOnClickListener(v -> r.run());
        return b;
    }

    protected EditText field(String label, String value, int type) {
        text(label, 14);
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setInputType(type);
        e.setText(value);
        e.setMinHeight(dp(52));
        body.addView(e, new LinearLayout.LayoutParams(-1, -2));
        return e;
    }

    protected void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
