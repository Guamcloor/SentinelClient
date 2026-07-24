package com.sentinel.auth;

import com.google.gson.annotations.SerializedName;

public record OAuthToken(
        @SerializedName("token_type") String tokenType,
        @SerializedName("scope") String scope,
        @SerializedName("expires_in") long expiresIn,
        @SerializedName("access_token") String accessToken,
        @SerializedName("refresh_token") String refreshToken
) {}
