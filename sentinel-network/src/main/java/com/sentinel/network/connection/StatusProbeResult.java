package com.sentinel.network.connection;

public record StatusProbeResult(
        String rawJson,
        String versionName,
        int protocol,
        String description,
        int onlinePlayers,
        int maximumPlayers
) {}
