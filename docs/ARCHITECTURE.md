# Architecture

Sentinel is a multi-module Maven project.

## Modules

### `sentinel-core`

Shared application infrastructure:

- configuration loading and validation;
- console formatting;
- file logging.

### `sentinel-auth`

Identity and account services:

- Microsoft OAuth 2.0 Authorization Code with PKCE;
- local token persistence;
- Xbox User Token and XSTS exchanges;
- Minecraft Services and profile requests;
- session-server join requests.

### `sentinel-network`

Minecraft Java Edition 1.8.9 networking:

- Protocol 47 packet framing;
- VarInt and packet-buffer utilities;
- status and login probes;
- RSA and AES/CFB8 login encryption;
- packet compression.

### `sentinel-launcher`

The console entry point and command dispatcher.

## Design principles

- Keep authentication independent from transport logic.
- Keep the launcher thin.
- Validate all untrusted network lengths and data.
- Never log reusable credentials or cryptographic secrets.
- Preserve compatibility with headless VPS environments.
