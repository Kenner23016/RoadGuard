package io.github.kenner23016.roadguard.data.remote;

import java.io.IOException;

public interface SessionTokens {
    void requireCurrentUser() throws IOException;

    String token(boolean forceRefresh) throws IOException;
}
