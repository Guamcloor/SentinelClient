package com.sentinel.auth;

import java.time.OffsetDateTime;

public record AuthSession(
        String accountUsername,
        String homeAccountId,
        OffsetDateTime accessTokenExpiresAt
) {}
