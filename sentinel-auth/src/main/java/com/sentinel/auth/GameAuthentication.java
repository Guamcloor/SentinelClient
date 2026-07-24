package com.sentinel.auth;

import java.time.OffsetDateTime;

public record GameAuthentication(
        String userHash,
        String xboxUserToken,
        OffsetDateTime xboxUserTokenExpiresAt,
        String xstsToken,
        OffsetDateTime xstsTokenExpiresAt,
        String minecraftAccessToken,
        long minecraftAccessTokenExpiresIn,
        MinecraftProfile profile
) {}
