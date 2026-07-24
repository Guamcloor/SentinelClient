package com.sentinel.network.connection;

public record LoginProbeResult(
        Outcome outcome,
        int packetId,
        String message
) {
    public enum Outcome {
        ENCRYPTION_REQUEST,
        DISCONNECTED,
        LOGIN_SUCCESS,
        COMPRESSION_ENABLED,
        UNKNOWN_PACKET
    }
}
