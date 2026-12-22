package com.heroes.gpt;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * v86.0: نسخ احتياطي مشفّر — AES-256-GCM بكلمة مرور المستخدم.
 * الملف الناتج: [salt 16][iv 12][ciphertext].
 */
final class SecureBackup {

    private static final int ITER = 120_000;
    private static final int KEY_BITS = 256;
    private static final int SALT = 16;
    private static final int IV = 12;
    private static final int TAG = 128;

    private SecureBackup() { }

    static File encrypt(Context c, File plain, String password) {
        try {
            byte[] data = readAll(plain);
            byte[] salt = new byte[SALT];
            byte[] iv = new byte[IV];
            SecureRandom rnd = new SecureRandom();
            rnd.nextBytes(salt);
            rnd.nextBytes(iv);

            SecretKey key = derive(password, salt);
            Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
            ci.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG, iv));
            byte[] enc = ci.doFinal(data);

            File out = new File(plain.getParentFile(),
                    plain.getName().replace(".zip", "") + ".enc");
            FileOutputStream os = new FileOutputStream(out);
            os.write(salt);
            os.write(iv);
            os.write(enc);
            os.close();
            Events.state("encrypted backup " + Helpers.size(out.length()));
            return out;
        } catch (Throwable t) { return null; }
    }

    static File decrypt(File enc, String password) {
        try {
            byte[] all = readAll(enc);
            if (all.length < SALT + IV + 16) return null;
            byte[] salt = new byte[SALT];
            byte[] iv = new byte[IV];
            byte[] body = new byte[all.length - SALT - IV];
            System.arraycopy(all, 0, salt, 0, SALT);
            System.arraycopy(all, SALT, iv, 0, IV);
            System.arraycopy(all, SALT + IV, body, 0, body.length);

            SecretKey key = derive(password, salt);
            Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
            ci.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG, iv));
            byte[] plain = ci.doFinal(body);

            File out = new File(enc.getParentFile(),
                    enc.getName().replace(".enc", "") + ".restored.zip");
            FileOutputStream os = new FileOutputStream(out);
            os.write(plain);
            os.close();
            return out;
        } catch (Throwable t) { return null; }   // كلمة مرور خاطئة أو تلف
    }

    private static SecretKey derive(String password, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(
                (password == null ? "" : password).toCharArray(), salt, ITER, KEY_BITS);
        SecretKeyFactory f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        byte[] k = f.generateSecret(spec).getEncoded();
        spec.clearPassword();
        return new SecretKeySpec(k, "AES");
    }

    private static byte[] readAll(File f) throws Exception {
        byte[] b = new byte[(int) f.length()];
        FileInputStream in = new FileInputStream(f);
        int off = 0;
        while (off < b.length) {
            int n = in.read(b, off, b.length - off);
            if (n <= 0) break;
            off += n;
        }
        in.close();
        return b;
    }

    /** بصمة الملف للتحقق. */
    static String sha256(File f) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] b = readAll(f);
            byte[] d = md.digest(b);
            StringBuilder sb = new StringBuilder();
            for (byte x : d) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Throwable t) { return ""; }
    }

    static boolean isEncrypted(File f) {
        return f != null && f.getName().endsWith(".enc");
    }
}
