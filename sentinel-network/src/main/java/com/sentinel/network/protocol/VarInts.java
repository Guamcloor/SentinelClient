package com.sentinel.network.protocol;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public final class VarInts {
    private VarInts() {}

    public static int read(InputStream input) throws IOException {
        int value = 0;
        int position = 0;

        while (true) {
            int current = input.read();
            if (current == -1) {
                throw new EOFException("Connection closed while reading VarInt.");
            }

            value |= (current & 0x7F) << position;

            if ((current & 0x80) == 0) {
                return value;
            }

            position += 7;
            if (position >= 35) {
                throw new IOException("VarInt is too large.");
            }
        }
    }

    public static void write(OutputStream output, int value) throws IOException {
        while ((value & ~0x7F) != 0) {
            output.write((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        output.write(value);
    }

    public static byte[] encode(int value) {
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream(5);
            write(output, value);
            return output.toByteArray();
        } catch (IOException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
