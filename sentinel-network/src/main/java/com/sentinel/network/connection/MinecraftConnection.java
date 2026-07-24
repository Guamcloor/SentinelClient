package com.sentinel.network.connection;

import com.sentinel.network.packet.ProtocolState;
import com.sentinel.network.packet.ServerPacket;
import com.sentinel.network.protocol.PacketBuffer;
import com.sentinel.network.protocol.VarInts;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.Duration;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

public final class MinecraftConnection implements Closeable {
    public static final int PROTOCOL_VERSION = 47;
    private static final int MAX_PACKET_SIZE = 2_097_152;

    private final Socket socket;
    private InputStream input;
    private OutputStream output;
    private final Consumer<String> trace;
    private int compressionThreshold = -1;

    private MinecraftConnection(
            Socket socket,
            Consumer<String> trace
    ) throws IOException {
        this.socket = socket;
        this.input = new BufferedInputStream(socket.getInputStream());
        this.output = new BufferedOutputStream(socket.getOutputStream());
        this.trace = trace == null ? ignored -> {} : trace;
    }

    public static MinecraftConnection connect(
            String host,
            int port,
            Duration timeout,
            Consumer<String> trace
    ) throws IOException {
        Socket socket = new Socket();
        int timeoutMillis = Math.toIntExact(timeout.toMillis());

        long started = System.nanoTime();
        trace.accept("TCP CONNECT " + host + ":" + port);
        socket.connect(new InetSocketAddress(host, port), timeoutMillis);
        socket.setSoTimeout(timeoutMillis);
        socket.setTcpNoDelay(true);

        long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
        trace.accept("TCP CONNECTED in " + elapsedMs + " ms"
                + " | local=" + socket.getLocalAddress().getHostAddress()
                + ":" + socket.getLocalPort()
                + " | remote=" + socket.getRemoteSocketAddress());

        return new MinecraftConnection(socket, trace);
    }

    public void sendHandshake(
            String host,
            int port,
            ProtocolState nextState
    ) throws IOException {
        PacketBuffer payload = PacketBuffer.writing()
                .writeVarInt(0x00)
                .writeVarInt(PROTOCOL_VERSION)
                .writeString(host)
                .writeUnsignedShort(port)
                .writeVarInt(nextState.id());
        sendFramed("Handshake -> " + nextState, payload.toByteArray());
    }

    public void sendStatusRequest() throws IOException {
        sendPacket("Status Request", 0x00, new byte[0]);
    }

    public void sendLoginStart(String username) throws IOException {
        PacketBuffer data = PacketBuffer.writing().writeString(username);
        sendPacket("Login Start username=" + username, 0x00, data.toByteArray());
    }

    public void sendEncryptionResponse(
            byte[] encryptedSecret,
            byte[] encryptedVerifyToken
    ) throws IOException {
        PacketBuffer data = PacketBuffer.writing()
                .writeByteArray(encryptedSecret)
                .writeByteArray(encryptedVerifyToken);
        sendPacket("Encryption Response", 0x01, data.toByteArray());
    }

    public void enableEncryption(
            Cipher decryptCipher,
            Cipher encryptCipher
    ) {
        input = new CipherInputStream(input, decryptCipher);
        output = new CipherOutputStream(output, encryptCipher);
        trace.accept("ENCRYPTION ENABLED AES/CFB8");
    }

    public void enableCompression(int threshold) {
        compressionThreshold = threshold;
        trace.accept("COMPRESSION ENABLED threshold=" + threshold);
    }

    public ServerPacket readPacket(String label) throws IOException {
        trace.accept("WAIT " + label);
        long started = System.nanoTime();

        int frameLength = VarInts.read(input);
        long firstByteMs = (System.nanoTime() - started) / 1_000_000L;
        if (frameLength < 1 || frameLength > MAX_PACKET_SIZE) {
            throw new IOException("Invalid packet frame length: " + frameLength);
        }

        byte[] frame = readExactly(input, frameLength);
        byte[] packetData;

        if (compressionThreshold >= 0) {
            ByteArrayInputStream framedInput = new ByteArrayInputStream(frame);
            int uncompressedLength = VarInts.read(framedInput);
            byte[] remaining = framedInput.readAllBytes();

            if (uncompressedLength == 0) {
                packetData = remaining;
            } else {
                if (uncompressedLength < compressionThreshold
                        || uncompressedLength > MAX_PACKET_SIZE) {
                    throw new IOException(
                            "Invalid compressed packet length: " + uncompressedLength);
                }
                packetData = inflate(remaining, uncompressedLength);
            }
        } else {
            packetData = frame;
        }

        ByteArrayInputStream packetInput = new ByteArrayInputStream(packetData);
        int packetId = VarInts.read(packetInput);
        byte[] payload = packetInput.readAllBytes();

        trace.accept("RECV " + label
                + " | frameLength=" + frameLength
                + " | packetId=0x" + String.format("%02X", packetId)
                + " | firstByte=" + firstByteMs + " ms"
                + " | compression=" + compressionThreshold);
        trace.accept("RECV HEX " + HexDump.format(frame, 256));

        return new ServerPacket(packetId, payload);
    }

    public boolean isOpen() {
        return socket.isConnected() && !socket.isClosed();
    }

    public int compressionThreshold() {
        return compressionThreshold;
    }

    private void sendPacket(
            String label,
            int packetId,
            byte[] data
    ) throws IOException {
        ByteArrayOutputStream packet = new ByteArrayOutputStream();
        VarInts.write(packet, packetId);
        packet.write(data);
        sendFramed(label, packet.toByteArray());
    }

    private void sendFramed(String label, byte[] packetData) throws IOException {
        byte[] framedPayload;

        if (compressionThreshold >= 0) {
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            if (packetData.length >= compressionThreshold) {
                VarInts.write(body, packetData.length);
                body.write(deflate(packetData));
            } else {
                VarInts.write(body, 0);
                body.write(packetData);
            }
            framedPayload = body.toByteArray();
        } else {
            framedPayload = packetData;
        }

        ByteArrayOutputStream wire = new ByteArrayOutputStream();
        VarInts.write(wire, framedPayload.length);
        wire.write(framedPayload);
        byte[] complete = wire.toByteArray();

        trace.accept("SEND " + label
                + " | packetLength=" + packetData.length
                + " | wireLength=" + complete.length
                + " | compression=" + compressionThreshold);
        trace.accept("SEND HEX " + HexDump.format(complete, 256));

        output.write(complete);
        output.flush();
    }

    private static byte[] readExactly(InputStream input, int length)
            throws IOException {
        byte[] result = input.readNBytes(length);
        if (result.length != length) {
            throw new EOFException("Connection closed during packet payload.");
        }
        return result;
    }

    private static byte[] deflate(byte[] input) throws IOException {
        Deflater deflater = new Deflater();
        deflater.setInput(input);
        deflater.finish();
        ByteArrayOutputStream output = new ByteArrayOutputStream(input.length);
        byte[] buffer = new byte[4096];

        try {
            while (!deflater.finished()) {
                int count = deflater.deflate(buffer);
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        } finally {
            deflater.end();
        }
    }

    private static byte[] inflate(byte[] input, int expectedLength)
            throws IOException {
        Inflater inflater = new Inflater();
        inflater.setInput(input);
        byte[] output = new byte[expectedLength];

        try {
            int offset = 0;
            while (!inflater.finished() && offset < expectedLength) {
                int count;
                try {
                    count = inflater.inflate(output, offset, expectedLength - offset);
                } catch (java.util.zip.DataFormatException exception) {
                    throw new IOException("Invalid zlib packet data.", exception);
                }
                if (count == 0 && inflater.needsInput()) break;
                offset += count;
            }

            if (offset != expectedLength || !inflater.finished()) {
                throw new IOException(
                        "Compressed packet length mismatch. Expected "
                                + expectedLength + ", decoded " + offset + ".");
            }
            return output;
        } finally {
            inflater.end();
        }
    }

    @Override
    public void close() throws IOException {
        trace.accept("TCP CLOSE");
        socket.close();
    }
}
