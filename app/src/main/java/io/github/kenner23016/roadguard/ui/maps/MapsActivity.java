package io.github.kenner23016.roadguard.ui.maps;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import io.github.kenner23016.roadguard.BuildConfig;
import io.github.kenner23016.roadguard.R;
import org.maplibre.android.MapLibre;
import org.maplibre.android.annotations.MarkerOptions;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;

public class MapsActivity extends AppCompatActivity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private MapView mapView;
    private MapLibreMap map;
    private TextView status;
    private View retry;
    private View statusPanel;
    private boolean styleLoaded;
    private boolean rendered;
    private final Runnable loadingTimeout =
            () -> {
                if (!rendered) {
                    showMapError();
                }
            };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        MapLibre.getInstance(getApplicationContext());
        MapTileNetworking.install(getCacheDir(), BuildConfig.VERSION_NAME);
        setContentView(R.layout.activity_maps);
        Toolbar toolbar = findViewById(R.id.toolbarMaps);
        setSupportActionBar(toolbar);
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
        toolbar.setNavigationOnClickListener(view -> finish());
        status = findViewById(R.id.mapStatus);
        statusPanel = findViewById(R.id.mapStatusPanel);
        retry = findViewById(R.id.btnRetryMap);
        retry.setOnClickListener(view -> loadMapStyle());
        findViewById(R.id.mapAttribution)
                .setOnClickListener(
                        view ->
                                startActivity(
                                        new Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse(OfficeMap.COPYRIGHT_URL))));
        mapView = findViewById(R.id.mapView);
        mapView.onCreate(state);
        mapView.addOnDidFinishRenderingMapListener(
                fully -> {
                    if (fully && styleLoaded) {
                        rendered = true;
                        statusPanel.setVisibility(View.GONE);
                        retry.setVisibility(View.GONE);
                        handler.removeCallbacks(loadingTimeout);
                    }
                });
        mapView.addOnDidFailLoadingMapListener(error -> showMapError());
        mapView.getMapAsync(
                readyMap -> {
                    map = readyMap;
                    map.setPrefetchZoomDelta(0);
                    map.setMinZoomPreference(0);
                    map.setMaxZoomPreference(19);
                    // The visible attribution below the map remains available in both themes.
                    map.getUiSettings().setAttributionEnabled(false);
                    map.getUiSettings().setCompassEnabled(true);
                    if (state == null) {
                        map.setCameraPosition(
                                new CameraPosition.Builder()
                                        .target(office())
                                        .zoom(OfficeMap.ZOOM)
                                        .build());
                    }
                    loadMapStyle();
                });
    }

    private LatLng office() {
        return new LatLng(OfficeMap.LATITUDE, OfficeMap.LONGITUDE);
    }

    private void loadMapStyle() {
        if (map == null) {
            return;
        }
        styleLoaded = false;
        rendered = false;
        statusPanel.setVisibility(View.VISIBLE);
        status.setText(R.string.map_loading);
        status.setVisibility(View.VISIBLE);
        retry.setVisibility(View.GONE);
        handler.removeCallbacks(loadingTimeout);
        handler.postDelayed(loadingTimeout, 25000);
        map.setStyle(
                new Style.Builder().fromJson(OfficeMap.styleJson()),
                style -> {
                    map.clear();
                    map.addMarker(
                            new MarkerOptions()
                                    .position(office())
                                    .title(getString(R.string.office_title))
                                    .snippet(getString(R.string.office_address)));
                    styleLoaded = true;
                });
    }

    private void showMapError() {
        if (status != null && !isFinishing()) {
            statusPanel.setVisibility(View.VISIBLE);
            status.setText(R.string.map_connection_error);
            status.setVisibility(View.VISIBLE);
            retry.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_tipo_mapa, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (map == null) {
            return super.onOptionsItemSelected(item);
        }
        if (item.getItemId() == R.id.map_center) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(office(), OfficeMap.ZOOM));
            return true;
        }
        if (item.getItemId() == R.id.map_zoom_in) {
            map.animateCamera(CameraUpdateFactory.zoomIn());
            return true;
        }
        if (item.getItemId() == R.id.map_zoom_out) {
            map.animateCamera(CameraUpdateFactory.zoomOut());
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onStart() {
        super.onStart();
        mapView.onStart();
    }

    @Override
    protected void onResume() {
        super.onResume();
        mapView.onResume();
    }

    @Override
    protected void onPause() {
        mapView.onPause();
        super.onPause();
    }

    @Override
    protected void onStop() {
        mapView.onStop();
        super.onStop();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        mapView.onLowMemory();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        mapView.onSaveInstanceState(state);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        mapView.onDestroy();
        super.onDestroy();
    }
}
