package com.yuegchat.app.utils;

import android.util.Base64;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class CryptoUtils {
    private static final String AES_ALGORITHM = "AES/CBC/PKCS5Padding";
    private static final String AES_KEY_ALGORITHM = "AES";
    private static final int IV_SIZE = 16;
    private static String masterKey = "YUegChat@2024!Secure#Key";

    public static void setMasterKey(String str) {
        masterKey = str;
    }

    public static String getMasterKey() {
        return masterKey;
    }

    public static String encrypt(String str) throws Exception {
        byte[] bArr = new byte[16];
        new SecureRandom().nextBytes(bArr);
        IvParameterSpec ivParameterSpec = new IvParameterSpec(bArr);
        SecretKeySpec secretKeySpec = new SecretKeySpec(deriveKey(masterKey, 32), AES_KEY_ALGORITHM);
        Cipher cipher = Cipher.getInstance(AES_ALGORITHM);
        cipher.init(1, secretKeySpec, ivParameterSpec);
        byte[] doFinal = cipher.doFinal(str.getBytes("UTF-8"));
        byte[] bArr2 = new byte[doFinal.length + 16];
        System.arraycopy(bArr, 0, bArr2, 0, 16);
        System.arraycopy(doFinal, 0, bArr2, 16, doFinal.length);
        return Base64.encodeToString(bArr2, 2);
    }

    public static String decrypt(String str) throws Exception {
        byte[] decode = Base64.decode(str, 2);
        byte[] bArr = new byte[16];
        int length = decode.length - 16;
        byte[] bArr2 = new byte[length];
        System.arraycopy(decode, 0, bArr, 0, 16);
        System.arraycopy(decode, 16, bArr2, 0, length);
        SecretKeySpec secretKeySpec = new SecretKeySpec(deriveKey(masterKey, 32), AES_KEY_ALGORITHM);
        IvParameterSpec ivParameterSpec = new IvParameterSpec(bArr);
        Cipher cipher = Cipher.getInstance(AES_ALGORITHM);
        cipher.init(2, secretKeySpec, ivParameterSpec);
        return new String(cipher.doFinal(bArr2), "UTF-8");
    }

    public static String sha256(String str) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(str.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                String hexString = Integer.toHexString(b & 255);
                if (hexString.length() == 1) {
                    sb.append('0');
                }
                sb.append(hexString);
            }
            return sb.toString();
        } catch (Exception unused) {
            return str;
        }
    }

    public static String encryptMessage(String str, String str2) throws Exception {
        String str3 = masterKey;
        masterKey = str2;
        String encrypt = encrypt(str);
        masterKey = str3;
        return encrypt;
    }

    public static String decryptMessage(String str, String str2) throws Exception {
        String str3 = masterKey;
        masterKey = str2;
        String decrypt = decrypt(str);
        masterKey = str3;
        return decrypt;
    }

    private static byte[] deriveKey(String str, int i) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(str.getBytes("UTF-8"));
        byte[] bArr = new byte[i];
        System.arraycopy(digest, 0, bArr, 0, Math.min(digest.length, i));
        return bArr;
    }

    public static String generateVerificationCode() {
        return String.valueOf(new SecureRandom().nextInt(900000) + 100000);
    }
}
