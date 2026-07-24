package com.sentinel.network.connection;

import com.sentinel.network.packet.ProtocolState;
import com.sentinel.network.packet.ServerPacket;
import com.sentinel.network.protocol.PacketBuffer;

import java.time.Duration;
import java.util.function.Consumer;

public final class LoginProbe {
    public LoginProbeResult probe(
            String host,
            int port,
            String username,
            Duration timeout,
            Consumer<String> trace
    ) throws Exception {
        try (MinecraftConnection connection =
                     MinecraftConnection.connect(host, port, timeout, trace)) {
            connection.sendHandshake(host, port, ProtocolState.LOGIN);
            connection.sendLoginStart(username);

            ServerPacket packet = connection.readPacket("Login Response");
            return interpret(packet);
        }
    }

    private static LoginProbeResult interpret(ServerPacket packet)
            throws Exception {
        return switch (packet.id()) {
            case 0x00 -> {
                String reason = PacketBuffer.reading(packet.payload())
                        .readString(32767);
                yield new LoginProbeResult(
                        LoginProbeResult.Outcome.DISCONNECTED,
                        packet.id(),
                        reason
                );
            }
            case 0x01 -> new LoginProbeResult(
                    LoginProbeResult.Outcome.ENCRYPTION_REQUEST,
                    packet.id(),
                    "Server requested encrypted online-mode login."
            );
            case 0x02 -> new LoginProbeResult(
                    LoginProbeResult.Outcome.LOGIN_SUCCESS,
                    packet.id(),
                    "Server accepted the login without encryption."
            );
            case 0x03 -> {
                int threshold = PacketBuffer.reading(packet.payload())
                        .readVarInt();
                yield new LoginProbeResult(
                        LoginProbeResult.Outcome.COMPRESSION_ENABLED,
                        packet.id(),
                        "Server enabled compression at threshold " + threshold + "."
                );
            }
            default -> new LoginProbeResult(
                    LoginProbeResult.Outcome.UNKNOWN_PACKET,
                    packet.id(),
                    "Received unrecognized login packet 0x"
                            + Integer.toHexString(packet.id()).toUpperCase() + "."
            );
        };
    }
}
