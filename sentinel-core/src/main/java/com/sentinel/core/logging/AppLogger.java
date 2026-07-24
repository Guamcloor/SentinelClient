package com.sentinel.core.logging;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class AppLogger implements AutoCloseable {
    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path logDirectory;
    private PrintWriter writer;

    public AppLogger(Path logDirectory) {
        this.logDirectory = logDirectory;
    }

    public synchronized void start() throws IOException {
        Files.createDirectories(logDirectory);
        Path dailyLog = logDirectory.resolve(LocalDate.now() + ".log");
        BufferedWriter bufferedWriter = Files.newBufferedWriter(
                dailyLog,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
        );
        writer = new PrintWriter(bufferedWriter, true);
    }

    public synchronized void info(String message) {
        write("INFO", message, null);
    }

    public synchronized void error(String message, Throwable throwable) {
        write("ERROR", message, throwable);
    }

    public Path logDirectory() {
        return logDirectory.toAbsolutePath();
    }

    private void write(String level, String message, Throwable throwable) {
        if (writer == null) return;
        writer.printf("[%s] [%s] %s%n",
                LocalDateTime.now().format(TIMESTAMP), level, message);
        if (throwable != null) throwable.printStackTrace(writer);
    }

    @Override
    public synchronized void close() {
        if (writer != null) {
            writer.flush();
            writer.close();
            writer = null;
        }
    }
}
