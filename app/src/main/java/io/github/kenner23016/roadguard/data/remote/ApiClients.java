package io.github.kenner23016.roadguard.data.remote;

import com.google.firebase.auth.FirebaseAuth;
import io.github.kenner23016.roadguard.BuildConfig;

public final class ApiClients {
    private static final RoadGuardApi SERVICE =
            RoadGuardApiClient.service(BuildConfig.ROADGUARD_API_URL);

    private ApiClients() {}

    public static RoadGuardApiClient forUser(String uid) {
        return new RoadGuardApiClient(
                SERVICE, new FirebaseSessionTokens(FirebaseAuth.getInstance(), uid), uid);
    }
}
