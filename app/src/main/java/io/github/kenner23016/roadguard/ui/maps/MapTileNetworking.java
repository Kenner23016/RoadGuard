package io.github.kenner23016.roadguard.ui.maps;

import java.io.File;
import java.util.concurrent.TimeUnit;
import okhttp3.Cache;
import okhttp3.OkHttpClient;
import org.maplibre.android.module.http.HttpRequestUtil;

/** Separate map HTTP client, with application identification and normal HTTP caching. */
public final class MapTileNetworking {
    private static OkHttpClient client;

    private MapTileNetworking() {}

    public static synchronized void install(File cacheDirectory, String version) {
        if (client == null) {
            client = createClient(new File(cacheDirectory, "osm-http"), version);
            HttpRequestUtil.setOkHttpClient(client);
        }
    }

    public static OkHttpClient createClient(File cacheDirectory, String version) {
        String userAgent = "RoadGuard/" + version + " (io.github.kenner23016.roadguard; Android)";
        return new OkHttpClient.Builder()
                .cache(new Cache(cacheDirectory, 32L * 1024 * 1024))
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .addInterceptor(
                        chain ->
                                chain.proceed(
                                        chain.request()
                                                .newBuilder()
                                                .header("User-Agent", userAgent)
                                                .build()))
                .build();
    }
}
