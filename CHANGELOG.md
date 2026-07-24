# Changelog

## Unreleased

- Prepared the public GitHub repository structure.
- Added automated Maven verification.
- Added security, contribution, architecture, and roadmap documentation.

## 0.7.1

- Added the missing length-prefixed byte-array read/write methods to `PacketBuffer`.
- Fixed compilation of Encryption Response and Encryption Request parsing.

## 0.7.0

- Added Encryption Request parsing.
- Added Minecraft SHA-1 session hash generation.
- Added Mojang session-server join request.
- Added RSA/PKCS#1 shared-secret and verify-token encryption.
- Added AES/CFB8 encrypted packet streams.
- Added compressed packet framing with zlib.
- Added Set Compression handling.
- Added encrypted Login Success parsing.
- Added the `connect` command.

## 0.6.0

- Added status and login protocol diagnostics.
