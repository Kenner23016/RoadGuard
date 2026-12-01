package io.github.kenner23016.roadguard.ui.common;

import android.content.Intent;
import android.widget.LinearLayout;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import io.github.kenner23016.roadguard.R;
import io.github.kenner23016.roadguard.ui.modules.ModulesActivity;

public final class Navigation {
    public static void add(AppCompatActivity a, LinearLayout root, int selected) {
        BottomNavigationView bar = new BottomNavigationView(a);
        bar.setLabelVisibilityMode(
                com.google.android.material.navigation.NavigationBarView.LABEL_VISIBILITY_LABELED);
        bar.setBackgroundColor(a.getColor(R.color.rg_bg));
        String[] names = {"Inicio", "Servicios", "Gastos", "Viajes", "Avisos"};
        int[] icons = {
            R.drawable.ic_home,
            R.drawable.ic_service,
            R.drawable.ic_expense,
            R.drawable.ic_trip,
            R.drawable.ic_notice
        };
        for (int i = 0; i < 5; i++) bar.getMenu().add(0, 100 + i, i, names[i]).setIcon(icons[i]);
        bar.setSelectedItemId(100 + selected);
        bar.setOnItemSelectedListener(
                item -> {
                    int n = item.getItemId() - 100;
                    if (n == selected) return true;
                    Intent in;
                    if (n == 0)
                        in =
                                new Intent(
                                        a,
                                        io.github.kenner23016.roadguard.ui.home.HomeActivity.class);
                    else if (n == 1)
                        in =
                                new Intent(
                                        a,
                                        io.github.kenner23016.roadguard.ui.maintenance
                                                .MaintenanceActivity.class);
                    else in = new Intent(a, ModulesActivity.class).putExtra("module", n);
                    if (n < 2)
                        in.addFlags(
                                Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    a.startActivity(in);
                    if (selected != 0) a.finish();
                    return true;
                });
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
    }

    public static void attach(AppCompatActivity a, int selected) {
        LinearLayout root =
                (LinearLayout)
                        ((android.view.ViewGroup) a.findViewById(android.R.id.content))
                                .getChildAt(0);
        android.view.View last = root.getChildAt(root.getChildCount() - 1);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, 0, 1);
        last.setLayoutParams(p);
        add(a, root, selected);
    }
}
