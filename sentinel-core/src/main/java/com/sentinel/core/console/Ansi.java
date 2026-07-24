package com.sentinel.core.console;

public final class Ansi {
    private static final String RESET = "\u001B[0m";
    private Ansi() {}

    public static String red(String value) { return "\u001B[31m" + value + RESET; }
    public static String green(String value) { return "\u001B[32m" + value + RESET; }
    public static String yellow(String value) { return "\u001B[33m" + value + RESET; }
    public static String cyan(String value) { return "\u001B[36m" + value + RESET; }
    public static String bold(String value) { return "\u001B[1m" + value + RESET; }
}
