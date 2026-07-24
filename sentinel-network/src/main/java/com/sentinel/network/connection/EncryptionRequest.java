package com.sentinel.network.connection;

public record EncryptionRequest(
        String serverId,
        byte[] publicKey,
        byte[] verifyToken
) {}
