package com.sentinel.launcher;

import com.sentinel.auth.*;
import com.sentinel.core.config.*;
import com.sentinel.core.console.Ansi;
import com.sentinel.core.logging.AppLogger;
import com.sentinel.network.NetworkModule;
import com.sentinel.network.connection.LoginProbe;
import com.sentinel.network.connection.LoginProbeResult;
import com.sentinel.network.connection.StatusProbe;
import com.sentinel.network.connection.StatusProbeResult;
import com.sentinel.network.connection.OnlineLoginClient;
import com.sentinel.network.connection.OnlineLoginResult;

import java.nio.file.Path;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Scanner;

public final class SentinelApplication {
    public static final String VERSION = "0.7.1";

    private SentinelApplication() {}

    public static void main(String[] args) {
        Path workingDirectory = Path.of("").toAbsolutePath();
        AppLogger logger = new AppLogger(workingDirectory.resolve("logs"));

        try {
            printBanner();

            ConfigManager configManager =
                    new ConfigManager(workingDirectory.resolve("config"));

            startupLine("Configuration", () -> configManager.loadOrCreate());
            startupLine("Logger", () -> { logger.start(); return null; });

            AuthenticationStore authenticationStore = new AuthenticationStore(
                    workingDirectory.resolve("config").resolve("authentication.json")
            );
            AuthenticationService authentication =
                    new AuthenticationService(authenticationStore);

            System.out.print("  Microsoft account  ");
            var restored = authentication.restoreSilently();
            if (restored.isPresent()) {
                System.out.println(Ansi.green("RESTORED"));
                System.out.println("  Signed in as       " +
                        Ansi.cyan(restored.get().accountUsername()));
            } else if (authentication.hasSavedCache()) {
                System.out.println(Ansi.yellow("LOGIN REQUIRED"));
            } else {
                System.out.println(Ansi.yellow("NOT SIGNED IN"));
            }

            logger.info("Sentinel v" + VERSION + " started.");
            System.out.println();
            System.out.println(Ansi.green("System Ready."));
            System.out.println("Type " + Ansi.cyan("help") +
                    " for available commands.");
            System.out.println();

            runConsole(configManager, authentication, logger);
        } catch (Exception exception) {
            System.err.println(Ansi.red(
                    "Sentinel failed to start: " + rootMessage(exception)
            ));
            logger.error("Fatal startup failure.", exception);
            System.exit(1);
        } finally {
            logger.close();
        }
    }

    private static void runConsole(
            ConfigManager configManager,
            AuthenticationService authentication,
            AppLogger logger
    ) {
        try (Scanner scanner = new Scanner(System.in)) {
            boolean running = true;
            while (running) {
                System.out.print(Ansi.cyan("> "));
                if (!scanner.hasNextLine()) break;

                String input = scanner.nextLine().trim();
                if (input.isEmpty()) continue;

                String command = input.toLowerCase(Locale.ROOT);
                try {
                    switch (command) {
                        case "help" -> printHelp();
                        case "status" -> printStatus(configManager, authentication);
                        case "login" -> login(authentication, logger);
                        case "logout" -> logout(authentication, logger);
                        case "authenticate", "minecraft-login" ->
                                authenticateMinecraft(authentication, logger);
                        case "probe", "connect-test" -> probeServer(configManager, authentication, logger);
                        case "ping", "status-probe" -> statusProbe(configManager, logger);
                        case "connect", "online-login" ->
                                connectOnline(configManager, authentication, logger);
                        case "reload" -> {
                            configManager.loadOrCreate();
                            System.out.println(Ansi.green("Configuration reloaded."));
                        }
                        case "logs" ->
                                System.out.println("Logs: " + logger.logDirectory());
                        case "clear" -> clearConsole();
                        case "exit", "quit" -> {
                            logger.info("Clean shutdown requested.");
                            System.out.println(Ansi.yellow("Shutting down Sentinel..."));
                            running = false;
                        }
                        default -> System.out.println(Ansi.yellow(
                                "Minecraft networking is not active yet. " +
                                "Use 'help' to see Sentinel commands."
                        ));
                    }
                } catch (Exception exception) {
                    logger.error("Command failed: " + command, exception);
                    System.out.println(Ansi.red(
                            "Command failed: " + rootMessage(exception)
                    ));
                }
            }
        }
    }

    private static void login(
            AuthenticationService authentication,
            AppLogger logger
    ) throws Exception {
        System.out.println("Opening your default browser for Microsoft sign-in...");
        AuthSession session = authentication.loginInteractively();
        logger.info("Microsoft sign-in completed for " +
                session.accountUsername());
        System.out.println(Ansi.green("Microsoft sign-in successful."));
        System.out.println("Account : " + Ansi.cyan(session.accountUsername()));
        System.out.println("Expires : " + session.accessTokenExpiresAt());
        System.out.println();
        System.out.println(Ansi.green(
                "Xbox OAuth scopes were accepted successfully."
        ));
        System.out.println();
        authenticateMinecraft(authentication, logger);
    }





    private static void connectOnline(
            ConfigManager configManager,
            AuthenticationService authentication,
            AppLogger logger
    ) throws Exception {
        AppConfig config = configManager.loadOrCreate();

        System.out.println("Starting authenticated Protocol 47 login to "
                + config.server().address() + ":" + config.server().port() + "...");

        OnlineLoginResult result = new OnlineLoginClient().login(
                config.server().address(),
                config.server().port(),
                authentication,
                Duration.ofSeconds(15),
                line -> {
                    System.out.println(Ansi.cyan("[TRACE] ") + line);
                    logger.info("[NETWORK TRACE] " + line);
                }
        );

        System.out.println();
        System.out.println(Ansi.green("Encrypted Minecraft login succeeded."));
        System.out.println("Minecraft user : " + Ansi.cyan(result.username()));
        System.out.println("Minecraft UUID : " + result.uuid());
        System.out.println("Compression    : "
                + (result.compressionThreshold() >= 0
                ? "threshold " + result.compressionThreshold()
                : "disabled"));
        System.out.println(Ansi.yellow(
                "Sentinel reached Play state. Play packets are the next milestone."));
    }

    private static void statusProbe(
            ConfigManager configManager,
            AppLogger logger
    ) throws Exception {
        AppConfig config = configManager.loadOrCreate();

        System.out.println("Probing server status at "
                + config.server().address() + ":" + config.server().port() + "...");

        StatusProbeResult result = new StatusProbe().probe(
                config.server().address(),
                config.server().port(),
                Duration.ofSeconds(10),
                line -> {
                    System.out.println(Ansi.cyan("[TRACE] ") + line);
                    logger.info("[NETWORK TRACE] " + line);
                }
        );

        System.out.println();
        System.out.println(Ansi.green("Status protocol succeeded."));
        System.out.println("Reported version : " + result.versionName());
        System.out.println("Protocol number  : " + result.protocol());
        System.out.println("Players          : "
                + result.onlinePlayers() + "/" + result.maximumPlayers());
        System.out.println("Description      : " + result.description());
        System.out.println("Raw JSON         : " + result.rawJson());
    }

    private static void probeServer(
            ConfigManager configManager,
            AuthenticationService authentication,
            AppLogger logger
    ) throws Exception {
        AppConfig config = configManager.loadOrCreate();
        String username = authentication.currentGameAuthentication()
                .map(game -> game.profile().name())
                .orElse("SentinelProbe");

        System.out.println("Opening Protocol 47 connection to "
                + config.server().address() + ":" + config.server().port() + "...");
        System.out.println("Probe username : " + username);

        LoginProbeResult result = new LoginProbe().probe(
                config.server().address(),
                config.server().port(),
                username,
                Duration.ofSeconds(10),
                line -> {
                    System.out.println(Ansi.cyan("[TRACE] ") + line);
                    logger.info("[NETWORK TRACE] " + line);
                }
        );

        logger.info("Login probe result: " + result.outcome()
                + " packetId=" + result.packetId());

        switch (result.outcome()) {
            case ENCRYPTION_REQUEST -> {
                System.out.println(Ansi.green(
                        "Protocol 47 handshake and Login Start succeeded."));
                System.out.println(Ansi.green(
                        "The server requested encrypted online-mode login."));
            }
            case DISCONNECTED -> {
                System.out.println(Ansi.yellow(
                        "Server returned a login disconnect packet."));
                System.out.println("Reason JSON: " + result.message());
            }
            case LOGIN_SUCCESS -> System.out.println(Ansi.green(
                    "Server accepted the login without encryption."));
            case COMPRESSION_ENABLED -> System.out.println(Ansi.yellow(
                    result.message()));
            case UNKNOWN_PACKET -> System.out.println(Ansi.yellow(
                    result.message()));
        }
    }

    private static void authenticateMinecraft(
            AuthenticationService authentication,
            AppLogger logger
    ) throws Exception {
        System.out.println("Exchanging Microsoft token for Xbox User Token...");
        GameAuthentication game = authentication.authenticateMinecraft();

        logger.info("Minecraft authentication completed for "
                + game.profile().name());

        System.out.println(Ansi.green("Xbox User Token acquired."));
        System.out.println(Ansi.green("XSTS authorization completed."));
        System.out.println(Ansi.green("Minecraft Services login completed."));
        System.out.println();
        System.out.println("Minecraft user : "
                + Ansi.cyan(game.profile().name()));
        System.out.println("Minecraft UUID : " + game.profile().id());
    }

    private static void logout(
            AuthenticationService authentication,
            AppLogger logger
    ) throws Exception {
        authentication.logout();
        logger.info("Local Microsoft authentication deleted.");
        System.out.println(Ansi.green(
                "Local authentication removed. Type 'login' to sign in again."
        ));
    }

    private static void printStatus(
            ConfigManager configManager,
            AuthenticationService authentication
    ) throws Exception {
        AppConfig config = configManager.loadOrCreate();
        System.out.println(Ansi.cyan("========================================"));
        System.out.println("Sentinel version : " + VERSION);
        System.out.println("Minecraft target : " +
                NetworkModule.MINECRAFT_VERSION +
                " (Protocol " + NetworkModule.MINECRAFT_PROTOCOL + ")");
        System.out.println("Server           : " +
                config.server().address() + ":" + config.server().port());

        authentication.currentSession().ifPresentOrElse(session -> {
            Duration remaining = Duration.between(
                    OffsetDateTime.now(), session.accessTokenExpiresAt());
            long minutes = Math.max(0, remaining.toMinutes());
            System.out.println("Microsoft login  : " +
                    Ansi.green("SIGNED IN"));
            System.out.println("Microsoft user   : " +
                    session.accountUsername());
            System.out.println("Token remaining  : " +
                    minutes + " minutes");
        }, () -> {
            System.out.println("Microsoft login  : " +
                    Ansi.yellow("NOT SIGNED IN"));
            System.out.println("Saved cache      : " +
                    authentication.hasSavedCache());
        });

        authentication.currentGameAuthentication().ifPresentOrElse(game -> {
            System.out.println("Minecraft login  : " + Ansi.green("READY"));
            System.out.println("Minecraft user   : " + game.profile().name());
            System.out.println("Minecraft UUID   : " + game.profile().id());
        }, () -> {
            System.out.println("Minecraft login  : "
                    + Ansi.yellow("NOT AUTHENTICATED"));
        });
        System.out.println("Network status   : Encrypted login client available");
        System.out.println(Ansi.cyan("========================================"));
    }

    private static void printHelp() {
        System.out.println("""
                Available commands:
                  login   Sign in with Microsoft in the system browser
                  authenticate
                           Exchange the restored Microsoft token for Xbox,
                           XSTS and Minecraft Services tokens
                  ping     Run the Minecraft Status protocol and display
                           the server's reported version, MOTD and player count
                  probe    Run a traced Protocol 47 Login handshake and display
                           outbound/inbound packet hex
                  connect  Perform session join, RSA key exchange, AES/CFB8,
                           compression negotiation and Login Success
                  logout  Delete Sentinel's local Microsoft token cache
                  status  Show application and authentication status
                  reload  Reload config/config.json
                  logs    Show the log folder
                  clear   Clear the terminal
                  exit    Close Sentinel
                """);
    }

    private static void printBanner() {
        System.out.println(Ansi.cyan("========================================"));
        System.out.println(Ansi.bold(" Sentinel v" + VERSION));
        System.out.println(" Minecraft 1.8.9 AFK Client");
        System.out.println(Ansi.cyan("========================================"));
        System.out.println();
        System.out.println("Starting Sentinel...");
        System.out.println();
    }

    private static <T> T startupLine(
            String name,
            CheckedSupplier<T> supplier
    ) throws Exception {
        System.out.printf("  %-19s", name);
        T value = supplier.get();
        System.out.println(Ansi.green("OK"));
        return value;
    }

    private static String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) current = current.getCause();
        return current.getMessage() == null
                ? current.getClass().getSimpleName()
                : current.getMessage();
    }

    private static void clearConsole() {
        System.out.print("\033[H\033[2J");
        System.out.flush();
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> {
        T get() throws Exception;
    }
}
