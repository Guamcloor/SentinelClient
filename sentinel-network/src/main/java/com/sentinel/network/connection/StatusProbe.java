package com.sentinel.network.connection;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.sentinel.network.packet.ProtocolState;
import com.sentinel.network.packet.ServerPacket;
import com.sentinel.network.protocol.PacketBuffer;

import java.io.IOException;
import java.time.Duration;
import java.util.function.Consumer;

public final class StatusProbe {
    private static final Gson GSON = new Gson();

    public StatusProbeResult probe(
            String host,
            int port,
            Duration timeout,
            Consumer<String> trace
    ) throws Exception {
        try (MinecraftConnection connection =
                     MinecraftConnection.connect(host, port, timeout, trace)) {
            connection.sendHandshake(host, port, ProtocolState.STATUS);
            connection.sendStatusRequest();

            ServerPacket packet = connection.readPacket("Status Response");
            if (packet.id() != 0x00) {
                throw new IOException("Expected Status Response packet 0x00, got 0x"
                        + Integer.toHexString(packet.id()).toUpperCase() + ".");
            }

            String rawJson = PacketBuffer.reading(packet.payload())
                    .readString(32767);
            return parse(rawJson);
        }
    }

    private static StatusProbeResult parse(String rawJson) throws IOException {
        try {
            JsonObject root = GSON.fromJson(rawJson, JsonObject.class);
            JsonObject version = root.getAsJsonObject("version");
            JsonObject players = root.getAsJsonObject("players");

            String versionName = version != null && version.has("name")
                    ? version.get("name").getAsString()
                    : "Unknown";
            int protocol = version != null && version.has("protocol")
                    ? version.get("protocol").getAsInt()
                    : -1;
            int online = players != null && players.has("online")
                    ? players.get("online").getAsInt()
                    : -1;
            int maximum = players != null && players.has("max")
                    ? players.get("max").getAsInt()
                    : -1;

            return new StatusProbeResult(
                    rawJson,
                    versionName,
                    protocol,
                    flattenDescription(root.get("description")),
                    online,
                    maximum
            );
        } catch (Exception exception) {
            throw new IOException("Unable to parse server status JSON.", exception);
        }
    }

    private static String flattenDescription(JsonElement element) {
        if (element == null || element.isJsonNull()) return "";
        if (element.isJsonPrimitive()) return element.getAsString();

        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            StringBuilder value = new StringBuilder();

            if (object.has("text") && object.get("text").isJsonPrimitive()) {
                value.append(object.get("text").getAsString());
            }

            if (object.has("extra") && object.get("extra").isJsonArray()) {
                for (JsonElement child : object.getAsJsonArray("extra")) {
                    value.append(flattenDescription(child));
                }
            }
            return value.toString();
        }

        if (element.isJsonArray()) {
            StringBuilder value = new StringBuilder();
            for (JsonElement child : element.getAsJsonArray()) {
                value.append(flattenDescription(child));
            }
            return value.toString();
        }

        return element.toString();
    }
}
