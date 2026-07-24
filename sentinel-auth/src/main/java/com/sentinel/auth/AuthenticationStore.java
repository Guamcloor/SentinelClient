package com.sentinel.auth;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.OffsetDateTime;
import java.util.Optional;

public final class AuthenticationStore {
    private final Path file;
    private final Gson gson = new GsonBuilder()
            .registerTypeAdapter(OffsetDateTime.class,
                    (com.google.gson.JsonSerializer<OffsetDateTime>)
                            (value, type, context) ->
                                    new com.google.gson.JsonPrimitive(value.toString()))
            .registerTypeAdapter(OffsetDateTime.class,
                    (com.google.gson.JsonDeserializer<OffsetDateTime>)
                            (json, type, context) ->
                                    OffsetDateTime.parse(json.getAsString()))
            .setPrettyPrinting()
            .create();

    public AuthenticationStore(Path file) {
        this.file = file;
    }

    public synchronized Optional<StoredAuthentication> load() throws IOException {
        if (Files.notExists(file)) return Optional.empty();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return Optional.ofNullable(gson.fromJson(reader, StoredAuthentication.class));
        }
    }

    public synchronized void save(StoredAuthentication authentication)
            throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        try (Writer writer = Files.newBufferedWriter(
                temporary, StandardCharsets.UTF_8)) {
            gson.toJson(authentication, writer);
        }
        try {
            Files.move(temporary, file,
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public synchronized void delete() throws IOException {
        Files.deleteIfExists(file);
    }

    public boolean exists() {
        return Files.exists(file);
    }

    public Path path() {
        return file.toAbsolutePath();
    }
}
