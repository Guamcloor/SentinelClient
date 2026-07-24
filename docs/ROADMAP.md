# Roadmap

## Completed

- Multi-module Maven structure
- Configuration and file logging
- Microsoft OAuth with PKCE
- Local refresh-token persistence
- Xbox User Token and XSTS exchanges
- Minecraft Services request pipeline
- Protocol 47 status handshake
- Login Start and Encryption Request handling
- RSA, AES/CFB8, and compression foundations
- Network diagnostics and packet traces

## Blocked externally

- Minecraft Services application approval and allowlisting

The current Azure application reaches Minecraft Services but receives
`HTTP 403: Invalid app registration`.

## In progress

- Encrypted online-mode login validation
- Play-state packet loop
- Join Game handling
- Keep Alive replies
- Disconnect and chat decoding

## Planned

- Manual command sending
- Automatic reconnect
- Position acknowledgement
- AFK reliability controls
- Linux/VPS service packaging
- Optional management interface
