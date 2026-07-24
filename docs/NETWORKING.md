# Sentinel Protocol 47 encrypted login

## Online-mode sequence

1. Handshake, next state Login.
2. Login Start with the authenticated Minecraft profile name.
3. Parse Encryption Request:
   - server ID
   - DER-encoded RSA public key
   - verify token
4. Generate a 16-byte AES shared secret.
5. Compute Minecraft's signed SHA-1 server hash.
6. POST the Minecraft access token, UUID and hash to the session server.
7. RSA-encrypt the shared secret and verify token.
8. Send Encryption Response.
9. Enable AES/CFB8 in both directions, using the shared secret as key and IV.
10. Handle optional Set Compression.
11. Parse encrypted Login Success.

Encryption is continuous across packet boundaries. Cipher state is not reset
for each packet.

Once compression is enabled, every later packet includes a Data Length
VarInt and is zlib-compressed only when it meets the negotiated threshold.
