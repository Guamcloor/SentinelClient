package com.sentinel.core.config;

public record AppConfig(
        ServerConfig server,
        ConnectionConfig connection,
        ConsoleConfig console,
        LoggingConfig logging,
        DeveloperConfig developer
) {
    public static AppConfig defaults() {
        return new AppConfig(
                new ServerConfig("play.server.net", 25565),
                new ConnectionConfig(true, 5),
                new ConsoleConfig(true),
                new LoggingConfig(true),
                new DeveloperConfig(false)
        );
    }

    public record ServerConfig(String address, int port) {}
    public record ConnectionConfig(boolean autoReconnect, int reconnectDelaySeconds) {}
    public record ConsoleConfig(boolean enableColors) {}
    public record LoggingConfig(boolean enabled) {}
    public record DeveloperConfig(boolean enabled) {}
}
