package com.sentinel.network.connection;

import com.sentinel.auth.AuthenticationService;
import com.sentinel.auth.GameAuthentication;
import com.sentinel.network.packet.ProtocolState;
import com.sentinel.network.packet.ServerPacket;
import com.sentinel.network.protocol.PacketBuffer;

import javax.crypto.Cipher;
import java.security.PublicKey;
import java.time.Duration;
import java.util.function.Consumer;

public final class OnlineLoginClient {
    public OnlineLoginResult login(
            String host,
            int port,
            AuthenticationService authentication,
            Duration timeout,
            Consumer<String> trace
    ) throws Exception {
        GameAuthentication game = authentication.currentGameAuthentication()
                .orElseThrow(() -> new IllegalStateException(
                        "Minecraft authentication is not ready. "
                                + "Run 'authenticate' first."));

        try (MinecraftConnection connection =
                     MinecraftConnection.connect(host, port, timeout, trace)) {
            connection.sendHandshake(host, port, ProtocolState.LOGIN);
            connection.sendLoginStart(game.profile().name());

            ServerPacket first = connection.readPacket("Encryption Request");
            if (first.id() == 0x00) {
                String reason = PacketBuffer.reading(first.payload())
                        .readString(32767);
                throw new IllegalStateException(
                        "Server disconnected during login: " + reason);
            }
            if (first.id() != 0x01) {
                throw new IllegalStateException(
                        "Expected Encryption Request 0x01, received 0x"
                                + Integer.toHexString(first.id()).toUpperCase() + ".");
            }

            EncryptionRequest request = parseEncryptionRequest(first);
            byte[] sharedSecret = MinecraftCrypto.generateSharedSecret();
            PublicKey publicKey =
                    MinecraftCrypto.decodeRsaPublicKey(request.publicKey());

            String serverHash = MinecraftCrypto.serverHash(
                    request.serverId(),
                    sharedSecret,
                    request.publicKey()
            );
            trace.accept("SESSION HASH " + serverHash);

            authentication.joinServerSession(serverHash);
            trace.accept("SESSION JOIN ACCEPTED");

            byte[] encryptedSecret =
                    MinecraftCrypto.rsaEncrypt(publicKey, sharedSecret);
            byte[] encryptedVerifyToken =
                    MinecraftCrypto.rsaEncrypt(publicKey, request.verifyToken());

            connection.sendEncryptionResponse(
                    encryptedSecret,
                    encryptedVerifyToken
            );
            connection.enableEncryption(
                    MinecraftCrypto.createAesCipher(
                            Cipher.DECRYPT_MODE, sharedSecret),
                    MinecraftCrypto.createAesCipher(
                            Cipher.ENCRYPT_MODE, sharedSecret)
            );

            while (true) {
                ServerPacket packet = connection.readPacket("Login State");

                switch (packet.id()) {
                    case 0x00 -> {
                        String reason = PacketBuffer.reading(packet.payload())
                                .readString(32767);
                        throw new IllegalStateException(
                                "Server disconnected during encrypted login: "
                                        + reason);
                    }
                    case 0x03 -> {
                        int threshold = PacketBuffer.reading(packet.payload())
                                .readVarInt();
                        connection.enableCompression(threshold);
                    }
                    case 0x02 -> {
                        PacketBuffer payload =
                                PacketBuffer.reading(packet.payload());
                        String uuid = payload.readString(36);
                        String username = payload.readString(16);
                        return new OnlineLoginResult(
                                uuid,
                                username,
                                connection.compressionThreshold()
                        );
                    }
                    default -> trace.accept(
                            "IGNORED LOGIN PACKET 0x"
                                    + Integer.toHexString(packet.id())
                                    .toUpperCase()
                    );
                }
            }
        }
    }

    private static EncryptionRequest parseEncryptionRequest(
            ServerPacket packet
    ) throws Exception {
        PacketBuffer payload = PacketBuffer.reading(packet.payload());
        return new EncryptionRequest(
                payload.readString(20),
                payload.readByteArray(16_384),
                payload.readByteArray(1_024)
        );
    }
}
