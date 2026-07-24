# Sentinel authentication chain

## Stage 1: Microsoft OAuth

Sentinel uses Authorization Code + PKCE with the Xbox scopes and stores only
the Microsoft refreshable session in `config/authentication.json`.

## Stage 2: Xbox User Token

Sentinel posts the Microsoft access token to:

```text
https://user.auth.xboxlive.com/user/authenticate
```

The RPS ticket is sent as `d=<Microsoft access token>`.

## Stage 3: XSTS

Sentinel exchanges the Xbox User Token at:

```text
https://xsts.auth.xboxlive.com/xsts/authorize
```

with sandbox `RETAIL` and relying party:

```text
rp://api.minecraftservices.com/
```

## Stage 4: Minecraft Services

Sentinel creates:

```text
XBL3.0 x=<user hash>;<XSTS token>
```

and sends it to Minecraft Services. The resulting Minecraft access token is
used to fetch the Java profile.

## Persistence policy

Microsoft OAuth tokens are persisted for silent restoration. Xbox, XSTS and
Minecraft tokens are kept in memory only.
