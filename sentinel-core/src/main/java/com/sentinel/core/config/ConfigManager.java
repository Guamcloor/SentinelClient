package com.sentinel.core.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ConfigManager {
    private final Path configDirectory;
    private final Path configFile;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    public ConfigManager(Path configDirectory) {
        this.configDirectory = configDirectory;
        this.configFile = configDirectory.resolve("config.json");
    }

    public AppConfig loadOrCreate() throws IOException {
        Files.createDirectories(configDirectory);
        if (Files.notExists(configFile)) {
            AppConfig defaults = AppConfig.defaults();
            save(defaults);
            return defaults;
        }
        try (Reader reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
            AppConfig config = gson.fromJson(reader, AppConfig.class);
            validate(config);
            return config;
        }
    }

    public void save(AppConfig config) throws IOException {
        validate(config);
        Files.createDirectories(configDirectory);
        try (Writer writer = Files.newBufferedWriter(configFile, StandardCharsets.UTF_8)) {
            gson.toJson(config, writer);
        }
    }

    public Path configFile() {
        return configFile;
    }

    private static void validate(AppConfig config) {
        if (config == null || config.server() == null || config.connection() == null) {
            throw new IllegalArgumentException("config.json is missing required sections.");
        }
        if (config.server().address() == null || config.server().address().isBlank()) {
            throw new IllegalArgumentException("Server address must not be blank.");
        }
        if (config.server().port() < 1 || config.server().port() > 65535) {
            throw new IllegalArgumentException("Server port must be between 1 and 65535.");
        }
        if (config.connection().reconnectDelaySeconds() < 1) {
            throw new IllegalArgumentException("Reconnect delay must be at least one second.");
        }
    }
}
