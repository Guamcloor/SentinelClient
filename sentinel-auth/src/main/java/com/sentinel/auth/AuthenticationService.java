package com.sentinel.auth;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.awt.Desktop;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public final class AuthenticationService {
    private static final Gson GSON = new Gson();
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AuthenticationStore store;
    private final HttpClient httpClient;
    private volatile AuthSession currentSession;
    private volatile String currentAccessToken;
    private volatile GameAuthentication gameAuthentication;

    public AuthenticationService(AuthenticationStore store) {
        this.store = store;
        this.httpClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public Optional<AuthSession> restoreSilently() {
        try {
            Optional<StoredAuthentication> saved = store.load();
            if (saved.isEmpty() || saved.get().refreshToken() == null
                    || saved.get().refreshToken().isBlank()) {
                clearMemory();
                return Optional.empty();
            }

            StoredAuthentication stored = saved.get();
            OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
            if (stored.accessToken() != null
                    && stored.accessTokenExpiresAt() != null
                    && stored.accessTokenExpiresAt().isAfter(now.plusMinutes(2))) {
                currentAccessToken = stored.accessToken();
                currentSession = session(stored.accessTokenExpiresAt());
                return Optional.of(currentSession);
            }

            OAuthToken refreshed = refresh(stored.refreshToken());
            saveAndActivate(refreshed,
                    refreshed.refreshToken() == null
                            ? stored.refreshToken()
                            : refreshed.refreshToken());
            return Optional.of(currentSession);
        } catch (Exception exception) {
            clearMemory();
            return Optional.empty();
        }
    }

    public AuthSession loginInteractively() throws Exception {
        String verifier = randomUrlSafe(64);
        String challenge = base64Url(
                MessageDigest.getInstance("SHA-256")
                        .digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        String state = randomUrlSafe(32);

        HttpServer callbackServer = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        int port = callbackServer.getAddress().getPort();
        String redirectUri = "http://localhost:" + port;
        CompletableFuture<String> authorizationCode = new CompletableFuture<>();

        callbackServer.createContext("/", exchange ->
                handleCallback(exchange, state, authorizationCode));
        callbackServer.start();

        try {
            String authorizeUrl = AuthConstants.AUTHORIZE_ENDPOINT + "?"
                    + form(Map.of(
                    "client_id", AuthConstants.CLIENT_ID,
                    "response_type", "code",
                    "redirect_uri", redirectUri,
                    "response_mode", "query",
                    "scope", String.join(" ", AuthConstants.SCOPES),
                    "code_challenge", challenge,
                    "code_challenge_method", "S256",
                    "state", state,
                    "prompt", "select_account"
            ));

            openBrowser(URI.create(authorizeUrl));
            String code = authorizationCode.get(5, TimeUnit.MINUTES);
            OAuthToken token = exchangeAuthorizationCode(
                    code, verifier, redirectUri);
            saveAndActivate(token, token.refreshToken());
            return currentSession;
        } finally {
            callbackServer.stop(0);
        }
    }

    public Optional<AuthSession> currentSession() {
        return Optional.ofNullable(currentSession);
    }

    public Optional<String> currentAccessToken() {
        return Optional.ofNullable(currentAccessToken);
    }


    public GameAuthentication authenticateMinecraft() throws Exception {
        String microsoftToken = currentAccessToken().orElseThrow(() ->
                new IllegalStateException(
                        "Microsoft sign-in is required. Use 'login' first."));

        XboxTokenResponse userToken = requestXboxUserToken(microsoftToken);
        XboxTokenResponse xstsToken = requestXstsToken(userToken.token());
        String userHash = xstsToken.userHash();

        MinecraftToken minecraftToken =
                requestMinecraftToken(userHash, xstsToken.token());
        MinecraftProfile profile =
                requestMinecraftProfile(minecraftToken.accessToken());

        gameAuthentication = new GameAuthentication(
                userHash,
                userToken.token(),
                userToken.notAfter(),
                xstsToken.token(),
                xstsToken.notAfter(),
                minecraftToken.accessToken(),
                minecraftToken.expiresIn(),
                profile
        );
        currentSession = new AuthSession(
                profile.name(),
                profile.id(),
                currentSession == null
                        ? OffsetDateTime.now(ZoneOffset.UTC)
                        : currentSession.accessTokenExpiresAt()
        );
        return gameAuthentication;
    }

    public Optional<GameAuthentication> currentGameAuthentication() {
        return Optional.ofNullable(gameAuthentication);
    }

    public void joinServerSession(String serverHash) throws Exception {
        GameAuthentication game = currentGameAuthentication().orElseThrow(() ->
                new IllegalStateException(
                        "Minecraft authentication is not ready. "
                                + "Complete 'authenticate' first."));

        JsonObject body = new JsonObject();
        body.addProperty("accessToken", game.minecraftAccessToken());
        body.addProperty(
                "selectedProfile",
                game.profile().id().replace("-", "")
        );
        body.addProperty("serverId", serverHash);

        HttpRequest request = HttpRequest.newBuilder(
                        URI.create(AuthConstants.SESSION_JOIN_ENDPOINT))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        GSON.toJson(body), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = httpClient.send(
                request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 204) {
            throw new IOException(serviceError(
                    "Minecraft session join",
                    response.statusCode(),
                    response.body()
            ));
        }
    }

    public void logout() throws IOException {
        clearMemory();
        store.delete();
    }

    public boolean hasSavedCache() {
        return store.exists();
    }

    public java.nio.file.Path cachePath() {
        return store.path();
    }


    private XboxTokenResponse requestXboxUserToken(
            String microsoftAccessToken
    ) throws Exception {
        JsonObject properties = new JsonObject();
        properties.addProperty("AuthMethod", "RPS");
        properties.addProperty("SiteName", "user.auth.xboxlive.com");
        properties.addProperty("RpsTicket", "d=" + microsoftAccessToken);

        JsonObject body = new JsonObject();
        body.add("Properties", properties);
        body.addProperty("RelyingParty", "http://auth.xboxlive.com");
        body.addProperty("TokenType", "JWT");

        JsonObject response = postJson(
                AuthConstants.XBOX_USER_AUTH_ENDPOINT, body, true);
        return parseXboxToken(response, "Xbox User Token");
    }

    private XboxTokenResponse requestXstsToken(
            String xboxUserToken
    ) throws Exception {
        JsonArray userTokens = new JsonArray();
        userTokens.add(xboxUserToken);

        JsonObject properties = new JsonObject();
        properties.addProperty("SandboxId", "RETAIL");
        properties.add("UserTokens", userTokens);

        JsonObject body = new JsonObject();
        body.add("Properties", properties);
        body.addProperty(
                "RelyingParty", "rp://api.minecraftservices.com/");
        body.addProperty("TokenType", "JWT");

        JsonObject response = postJson(
                AuthConstants.XSTS_ENDPOINT, body, true);
        return parseXboxToken(response, "XSTS token");
    }

    private MinecraftToken requestMinecraftToken(
            String userHash,
            String xstsToken
    ) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty(
                "identityToken",
                "XBL3.0 x=" + userHash + ";" + xstsToken
        );

        JsonObject response = postJson(
                AuthConstants.MINECRAFT_LOGIN_ENDPOINT, body, false);

        String accessToken = requiredString(
                response, "access_token", "Minecraft access token");
        long expiresIn = response.has("expires_in")
                ? response.get("expires_in").getAsLong()
                : 0L;
        return new MinecraftToken(accessToken, expiresIn);
    }

    private MinecraftProfile requestMinecraftProfile(
            String minecraftAccessToken
    ) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create(AuthConstants.MINECRAFT_PROFILE_ENDPOINT))
                .header("Authorization", "Bearer " + minecraftAccessToken)
                .header("Accept", "application/json")
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(
                request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() / 100 != 2) {
            if (response.statusCode() == 404) {
                throw new IOException(
                        "No Minecraft Java profile was found for this account.");
            }
            throw new IOException(serviceError(
                    "Minecraft profile", response.statusCode(), response.body()));
        }

        JsonObject json = GSON.fromJson(response.body(), JsonObject.class);
        return new MinecraftProfile(
                requiredString(json, "id", "Minecraft UUID"),
                requiredString(json, "name", "Minecraft username")
        );
    }

    private JsonObject postJson(
            String endpoint,
            JsonObject body,
            boolean xboxContractHeader
    ) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(
                        URI.create(endpoint))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        GSON.toJson(body), StandardCharsets.UTF_8));

        if (xboxContractHeader) {
            builder.header("x-xbl-contract-version", "1");
        }

        HttpResponse<String> response = httpClient.send(
                builder.build(), HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() / 100 != 2) {
            throw new IOException(serviceError(
                    endpoint, response.statusCode(), response.body()));
        }

        JsonObject json = GSON.fromJson(response.body(), JsonObject.class);
        if (json == null) {
            throw new IOException(endpoint + " returned an empty response.");
        }
        return json;
    }

    private static XboxTokenResponse parseXboxToken(
            JsonObject response,
            String tokenName
    ) throws IOException {
        String token = requiredString(response, "Token", tokenName);
        OffsetDateTime notAfter = OffsetDateTime.parse(
                requiredString(response, "NotAfter", tokenName + " expiry"));

        String userHash;
        try {
            userHash = response.getAsJsonObject("DisplayClaims")
                    .getAsJsonArray("xui")
                    .get(0).getAsJsonObject()
                    .get("uhs").getAsString();
        } catch (Exception exception) {
            throw new IOException(
                    tokenName + " response did not contain a user hash.",
                    exception);
        }

        return new XboxTokenResponse(token, userHash, notAfter);
    }

    private static String requiredString(
            JsonObject json,
            String field,
            String label
    ) throws IOException {
        if (json == null || !json.has(field)
                || json.get(field).isJsonNull()
                || json.get(field).getAsString().isBlank()) {
            throw new IOException(label + " was missing from the response.");
        }
        return json.get(field).getAsString();
    }

    private static String serviceError(
            String service,
            int status,
            String body
    ) {
        try {
            JsonObject json = GSON.fromJson(body, JsonObject.class);
            if (json != null && json.has("XErr")) {
                return "Xbox authentication failed (HTTP " + status
                        + ", XErr " + json.get("XErr").getAsString() + ").";
            }
            if (json != null && json.has("errorMessage")) {
                return service + " failed (HTTP " + status + "): "
                        + json.get("errorMessage").getAsString();
            }
            if (json != null && json.has("error")) {
                return service + " failed (HTTP " + status + "): "
                        + json.get("error").getAsString();
            }
        } catch (Exception ignored) {
            // Fall through to a bounded raw response.
        }

        String safeBody = body == null ? "" : body.replaceAll("\\s+", " ").trim();
        if (safeBody.length() > 500) {
            safeBody = safeBody.substring(0, 500) + "...";
        }
        return service + " failed (HTTP " + status + ")"
                + (safeBody.isBlank() ? "." : ": " + safeBody);
    }

    private OAuthToken exchangeAuthorizationCode(
            String code, String verifier, String redirectUri) throws Exception {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("client_id", AuthConstants.CLIENT_ID);
        values.put("grant_type", "authorization_code");
        values.put("code", code);
        values.put("redirect_uri", redirectUri);
        values.put("code_verifier", verifier);
        values.put("scope", String.join(" ", AuthConstants.SCOPES));
        return requestToken(values);
    }

    private OAuthToken refresh(String refreshToken) throws Exception {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("client_id", AuthConstants.CLIENT_ID);
        values.put("grant_type", "refresh_token");
        values.put("refresh_token", refreshToken);
        values.put("scope", String.join(" ", AuthConstants.SCOPES));
        return requestToken(values);
    }

    private OAuthToken requestToken(Map<String, String> values) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(
                        AuthConstants.TOKEN_ENDPOINT))
                .header("Content-Type",
                        "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form(values)))
                .build();

        HttpResponse<String> response = httpClient.send(
                request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2) {
            throw new IOException(readOAuthError(response.body(),
                    response.statusCode()));
        }

        OAuthToken token = GSON.fromJson(response.body(), OAuthToken.class);
        if (token == null || token.accessToken() == null
                || token.accessToken().isBlank()) {
            throw new IOException("Microsoft returned no access token.");
        }
        return token;
    }

    private void saveAndActivate(OAuthToken token, String refreshToken)
            throws IOException {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new IOException("Microsoft returned no refresh token.");
        }
        OffsetDateTime expiresAt = OffsetDateTime.now(ZoneOffset.UTC)
                .plusSeconds(Math.max(1, token.expiresIn()));
        store.save(new StoredAuthentication(
                refreshToken,
                token.accessToken(),
                expiresAt,
                OffsetDateTime.now(ZoneOffset.UTC)
        ));
        currentAccessToken = token.accessToken();
        currentSession = session(expiresAt);
    }

    private static AuthSession session(OffsetDateTime expiresAt) {
        return new AuthSession("Microsoft account", "", expiresAt);
    }

    private static void handleCallback(
            HttpExchange exchange,
            String expectedState,
            CompletableFuture<String> result
    ) throws IOException {
        Map<String, String> query = parseQuery(
                exchange.getRequestURI().getRawQuery());

        String html;
        int status;
        if (query.containsKey("error")) {
            String description = query.getOrDefault(
                    "error_description", query.get("error"));
            result.completeExceptionally(
                    new IllegalStateException(description));
            html = page("Sentinel sign-in failed",
                    "Return to Sentinel for the error details.");
            status = 400;
        } else if (!expectedState.equals(query.get("state"))) {
            result.completeExceptionally(
                    new SecurityException("OAuth state validation failed."));
            html = page("Sentinel sign-in failed",
                    "The security state did not match.");
            status = 400;
        } else if (!query.containsKey("code")) {
            result.completeExceptionally(
                    new IllegalStateException(
                            "Microsoft returned no authorization code."));
            html = page("Sentinel sign-in failed",
                    "No authorization code was returned.");
            status = 400;
        } else {
            result.complete(query.get("code"));
            html = page("Sentinel sign-in completed",
                    "You may close this browser tab and return to Sentinel.");
            status = 200;
        }

        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set(
                "Content-Type", "text/html; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static void openBrowser(URI uri) throws Exception {
        if (!Desktop.isDesktopSupported()
                || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            throw new IllegalStateException(
                    "No supported system browser was found. Open this URL manually: "
                            + uri);
        }
        Desktop.getDesktop().browse(uri);
    }

    private static String form(Map<String, String> values) {
        StringBuilder result = new StringBuilder();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            if (!result.isEmpty()) result.append('&');
            result.append(URLEncoder.encode(
                            entry.getKey(), StandardCharsets.UTF_8))
                    .append('=')
                    .append(URLEncoder.encode(
                            entry.getValue(), StandardCharsets.UTF_8));
        }
        return result.toString();
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> values = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) return values;
        for (String part : rawQuery.split("&")) {
            String[] pair = part.split("=", 2);
            String key = URLDecoder.decode(
                    pair[0], StandardCharsets.UTF_8);
            String value = pair.length == 2
                    ? URLDecoder.decode(pair[1], StandardCharsets.UTF_8)
                    : "";
            values.put(key, value);
        }
        return values;
    }

    private static String readOAuthError(String body, int status) {
        try {
            JsonObject json = GSON.fromJson(body, JsonObject.class);
            String error = json.has("error")
                    ? json.get("error").getAsString()
                    : "OAuth error";
            String description = json.has("error_description")
                    ? json.get("error_description").getAsString()
                    : body;
            return "Microsoft OAuth failed (HTTP " + status + "): "
                    + error + " - " + description;
        } catch (Exception ignored) {
            return "Microsoft OAuth failed (HTTP " + status + "): " + body;
        }
    }

    private static String randomUrlSafe(int bytes) {
        byte[] data = new byte[bytes];
        RANDOM.nextBytes(data);
        return base64Url(data);
    }

    private static String base64Url(byte[] data) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(data);
    }

    private static String page(String title, String message) {
        return "<!doctype html><html><head><meta charset=\"utf-8\">"
                + "<title>" + title + "</title></head>"
                + "<body style=\"font-family:Arial,sans-serif;padding:40px\">"
                + "<h2>" + title + "</h2><p>" + message + "</p></body></html>";
    }

    private record XboxTokenResponse(
            String token,
            String userHash,
            OffsetDateTime notAfter
    ) {}

    private record MinecraftToken(
            String accessToken,
            long expiresIn
    ) {}

    private void clearMemory() {
        currentSession = null;
        currentAccessToken = null;
        gameAuthentication = null;
    }
}
