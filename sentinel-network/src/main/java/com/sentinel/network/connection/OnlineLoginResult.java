package com.sentinel.network.connection;

public record OnlineLoginResult(
        String uuid,
        String username,
        int compressionThreshold
) {}
