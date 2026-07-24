package com.sentinel.auth;

import java.util.List;

public final class AuthConstants {
    public static final String CLIENT_ID = "19025685-ecfc-45f2-9c09-23574e1e1b35";
    public static final String AUTHORIZE_ENDPOINT =
            "https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize";
    public static final String TOKEN_ENDPOINT =
            "https://login.microsoftonline.com/consumers/oauth2/v2.0/token";
    public static final List<String> SCOPES =
            List.of("XboxLive.signin", "XboxLive.offline_access");

    public static final String XBOX_USER_AUTH_ENDPOINT =
            "https://user.auth.xboxlive.com/user/authenticate";
    public static final String XSTS_ENDPOINT =
            "https://xsts.auth.xboxlive.com/xsts/authorize";
    public static final String MINECRAFT_LOGIN_ENDPOINT =
            "https://api.minecraftservices.com/authentication/login_with_xbox";
    public static final String MINECRAFT_PROFILE_ENDPOINT =
            "https://api.minecraftservices.com/minecraft/profile";
    public static final String SESSION_JOIN_ENDPOINT =
            "https://sessionserver.mojang.com/session/minecraft/join";

    private AuthConstants() {}
}
