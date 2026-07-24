package com.sentinel.network.connection;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigInteger;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;

public final class MinecraftCrypto {
    private MinecraftCrypto() {}

    public static byte[] generateSharedSecret() throws Exception {
        KeyGenerator generator = KeyGenerator.getInstance("AES");
        generator.init(128);
        SecretKey key = generator.generateKey();
        return key.getEncoded();
    }

    public static PublicKey decodeRsaPublicKey(byte[] encoded) throws Exception {
        return KeyFactory.getInstance("RSA")
                .generatePublic(new X509EncodedKeySpec(encoded));
    }

    public static byte[] rsaEncrypt(
            PublicKey publicKey,
            byte[] value
    ) throws Exception {
        Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        cipher.init(Cipher.ENCRYPT_MODE, publicKey);
        return cipher.doFinal(value);
    }

    public static Cipher createAesCipher(
            int mode,
            byte[] sharedSecret
    ) throws Exception {
        SecretKeySpec key = new SecretKeySpec(sharedSecret, "AES");
        Cipher cipher = Cipher.getInstance("AES/CFB8/NoPadding");
        cipher.init(mode, key, new IvParameterSpec(sharedSecret));
        return cipher;
    }

    public static String serverHash(
            String serverId,
            byte[] sharedSecret,
            byte[] publicKey
    ) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        digest.update(serverId.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
        digest.update(sharedSecret);
        digest.update(publicKey);
        return new BigInteger(digest.digest()).toString(16);
    }
}
