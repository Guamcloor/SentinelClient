package com.sentinel.network.connection;

public final class HexDump {
    private HexDump() {}

    public static String format(byte[] bytes, int maximumBytes) {
        int length = Math.min(bytes.length, Math.max(0, maximumBytes));
        StringBuilder result = new StringBuilder(length * 3 + 32);

        for (int index = 0; index < length; index++) {
            if (index > 0) result.append(' ');
            result.append(String.format("%02X", bytes[index] & 0xFF));
        }

        if (bytes.length > length) {
            result.append(" ... (+")
                    .append(bytes.length - length)
                    .append(" bytes)");
        }
        return result.toString();
    }
}
