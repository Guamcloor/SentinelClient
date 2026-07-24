package com.sentinel.network.protocol;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class PacketBuffer {
    private final ByteArrayOutputStream output;
    private final InputStream input;

    private PacketBuffer(ByteArrayOutputStream output, InputStream input) {
        this.output = output;
        this.input = input;
    }

    public static PacketBuffer writing() {
        return new PacketBuffer(new ByteArrayOutputStream(), null);
    }

    public static PacketBuffer reading(byte[] data) {
        return new PacketBuffer(null, new ByteArrayInputStream(data));
    }

    public PacketBuffer writeVarInt(int value) throws IOException {
        requireOutput();
        VarInts.write(output, value);
        return this;
    }

    public PacketBuffer writeUnsignedShort(int value) {
        requireOutput();
        if (value < 0 || value > 65535) {
            throw new IllegalArgumentException("Unsigned short out of range: " + value);
        }
        output.write((value >>> 8) & 0xFF);
        output.write(value & 0xFF);
        return this;
    }


    public PacketBuffer writeByteArray(byte[] value) throws IOException {
        requireOutput();
        if (value == null) {
            throw new IllegalArgumentException("Byte array must not be null.");
        }
        writeVarInt(value.length);
        output.write(value);
        return this;
    }

    public PacketBuffer writeString(String value) throws IOException {
        requireOutput();
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > 32767) {
            throw new IOException("String is too long for a Minecraft packet.");
        }
        writeVarInt(bytes.length);
        output.write(bytes);
        return this;
    }

    public int readVarInt() throws IOException {
        requireInput();
        return VarInts.read(input);
    }


    public byte[] readByteArray(int maximumLength) throws IOException {
        requireInput();
        if (maximumLength < 0) {
            throw new IllegalArgumentException(
                    "Maximum byte-array length must not be negative."
            );
        }

        int length = readVarInt();
        if (length < 0 || length > maximumLength) {
            throw new IOException("Invalid byte-array length: " + length);
        }

        byte[] value = input.readNBytes(length);
        if (value.length != length) {
            throw new EOFException(
                    "Connection closed while reading byte array."
            );
        }
        return value;
    }

    public String readString(int maxCharacters) throws IOException {
        requireInput();
        int byteLength = readVarInt();
        if (byteLength < 0 || byteLength > maxCharacters * 4) {
            throw new IOException("Invalid string byte length: " + byteLength);
        }
        byte[] bytes = input.readNBytes(byteLength);
        if (bytes.length != byteLength) {
            throw new EOFException("Connection closed while reading string.");
        }
        String value = new String(bytes, StandardCharsets.UTF_8);
        if (value.length() > maxCharacters) {
            throw new IOException("Decoded string exceeded maximum length.");
        }
        return value;
    }

    public byte[] toByteArray() {
        requireOutput();
        return output.toByteArray();
    }

    private void requireOutput() {
        if (output == null) {
            throw new IllegalStateException("PacketBuffer is in read mode.");
        }
    }

    private void requireInput() {
        if (input == null) {
            throw new IllegalStateException("PacketBuffer is in write mode.");
        }
    }
}
