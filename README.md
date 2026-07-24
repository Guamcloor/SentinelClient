# Sentinel

**A lightweight Minecraft Java Edition 1.8.9 console client.**

[![Maven Build](https://github.com/Guamcloor/SentinelClient/actions/workflows/build.yml/badge.svg)](https://github.com/Guamcloor/SentinelClient/actions/workflows/build.yml)
[![Java](https://img.shields.io/badge/Java-21%2B-blue)](#requirements)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.8.9-blue)](#project-scope)
[![License](https://img.shields.io/badge/License-MIT-white)](LICENSE)

> Sentinel is under active development and is not yet a complete gameplay
> client. Minecraft Services currently rejects the new application
> registration pending review or allowlisting.

## Project scope

Sentinel is designed as a small, headless-friendly client for a licensed
Minecraft Java Edition account. The intended capabilities are:

- browser-based Microsoft sign-in;
- local session restoration;
- Minecraft 1.8.9 Protocol 47 networking;
- server status and login diagnostics;
- console chat and command input;
- keep-alive and automatic reconnect support;
- long-running local or VPS operation.

Sentinel does not collect Microsoft passwords and does not provide cracked or
offline account authentication.

## Current status

| Component | Status |
|---|---|
| Multi-module Maven architecture | Complete |
| Microsoft OAuth 2.0 + PKCE | Complete |
| Refresh-token persistence | Complete |
| Xbox User Token and XSTS | Complete |
| Minecraft Services request | Reaches API; app approval required |
| Protocol 47 status ping | Complete |
| Handshake and Login Start | Complete |
| Encryption and compression foundation | Implemented |
| Play-state packet loop | Planned |
| Chat, commands, and reconnect | Planned |

## Repository structure

```text
SentinelClient/
├── sentinel-core/       Shared configuration, console, and logging
├── sentinel-auth/       Microsoft, Xbox, XSTS, and Minecraft identity
├── sentinel-network/    Minecraft 1.8.9 Protocol 47 implementation
├── sentinel-launcher/   Console application entry point
├── config/              Safe example configuration
├── docs/                Architecture, authentication, networking, roadmap
└── .github/workflows/   Automated Maven build
```

## Requirements

- Java 21 or newer
- Maven 3.9 or newer
- A licensed Minecraft Java Edition account
- A Microsoft Entra public-client application registration

## Build

```bash
mvn clean package
```

The runnable shaded JAR is produced at:

```text
sentinel-launcher/target/Sentinel.jar
```

On Windows, the included scripts can be used:

```cmd
build-sentinel.bat
run-sentinel.bat
```

## Configuration

Edit:

```text
config/config.json
```

Example:

```json
{
  "server": {
    "address": "play.example.net",
    "port": 25565
  },
  "connection": {
    "autoReconnect": true,
    "reconnectDelaySeconds": 5
  },
  "console": {
    "enableColors": true
  },
  "logging": {
    "enabled": true
  },
  "developer": {
    "enabled": false
  }
}
```

## Authentication security

Sentinel opens the system browser for Microsoft sign-in. Passwords are never
entered into Sentinel.

The generated file below contains reusable authentication material:

```text
config/authentication.json
```

Never upload, share, or commit it. It is excluded by `.gitignore`.

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Authentication](docs/AUTHENTICATION.md)
- [Networking](docs/NETWORKING.md)
- [Roadmap](docs/ROADMAP.md)
- [Security policy](SECURITY.md)
- [Contributing](CONTRIBUTING.md)

## Legal

Sentinel is an independent project and is not affiliated with Microsoft,
Mojang Studios, or Minecraft.

Minecraft is a trademark of Microsoft Corporation.

## License

Sentinel is available under the [MIT License](LICENSE).
