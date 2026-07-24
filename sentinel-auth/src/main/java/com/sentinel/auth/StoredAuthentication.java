package com.sentinel.auth;

import java.time.OffsetDateTime;

public record StoredAuthentication(
        String refreshToken,
        String accessToken,
        OffsetDateTime accessTokenExpiresAt,
        OffsetDateTime savedAt
) {}
