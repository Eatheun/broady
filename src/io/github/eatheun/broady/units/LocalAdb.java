package io.github.eatheun.broady.units;

import android.content.Context;
import android.provider.Settings;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import javax.crypto.Cipher;

/**
 * Shell commands through the head unit's own ADB (adbd on 127.0.0.1:5555), without a computer. Used for things that
 * need shell rights, such as the NWD launcher property. It only works when USB debugging is on and adbd listens on
 * port 5555 (common on Android 10 head units). When adbd asks for authentication, Broady uses its own RSA key, which
 * is allowed once through the "Allow USB debugging?" dialog.
 *
 * The protocol and its authentication are adapted from KlikDash's Tweaks.java (MIT, github.com/ashafizullah/klikdash).
 */
public final class LocalAdb {
    private static final int CNXN = 0x4e584e43, OPEN = 0x4e45504f, OKAY = 0x59414b4f,
            WRTE = 0x45545257, CLSE = 0x45534c43, AUTH = 0x48545541;
    private static final int AUTH_TOKEN = 1, AUTH_SIGNATURE = 2, AUTH_RSAPUBLICKEY = 3;

    /** The result of {@link #run}. */
    public static final int DONE = 0, NO_ADB = 1, NOT_ALLOWED = 2;

    public interface Result {
        public void done(int result, String output);
    }

    /** adbd asked for authentication and Broady's key is not (or is no longer) allowed. */
    private static final class NotAllowed extends IOException {
        public NotAllowed() { super("adbd asked for authentication"); }
    }

    private static KeyPair key;

    private LocalAdb() { }

    public static boolean debuggingOn(Context c) {
        return Settings.Global.getInt(c.getContentResolver(), Settings.Global.ADB_ENABLED, 0) == 1;
    }

    /**
     * Run {@code cmd} in the background. When adbd does not know Broady's key yet, Android shows a permission dialog;
     * {@code onAsk} is called at that point. Both are called on a background thread.
     */
    public static void run(Context c, String cmd, Runnable onAsk, Result done) {
        final File dir = c.getApplicationContext().getFilesDir();
        new Thread(() -> {
            int r = DONE;
            String out = "";
            try {
                out = exec(dir, cmd, onAsk);
            } catch (NotAllowed e) {
                r = NOT_ALLOWED;
            } catch (IOException e) {
                r = NO_ADB;
            }
            done.done(r, out);
        }, "local-adb").start();
    }

    private static String exec(File dir, String cmd, Runnable onAsk) throws IOException {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", 5555), 3000);
            s.setSoTimeout(15000);
            DataInputStream in = new DataInputStream(s.getInputStream());
            OutputStream out = s.getOutputStream();
            send(out, CNXN, 0x01000000, 4096, "host::broady\0");
            connect(dir, s, in, out, onAsk);
            s.setSoTimeout(15000);
            return service(in, out, "shell:" + cmd);
        }
    }

    /** Open one adb service and collect its output until adbd closes it. */
    private static String service(DataInputStream in, OutputStream out, String service) throws IOException {
        send(out, OPEN, 1, 0, service + "\0");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        while (true) {
            int[] m = recv(in, output);
            if (m[0] == WRTE) {
                send(out, OKAY, 1, m[1], "");
            } else if (m[0] == CLSE) {
                send(out, CLSE, 1, m[1], "");
                return new String(output.toByteArray(), StandardCharsets.UTF_8);
            }
        }
    }

    /**
     * Wait for CNXN from adbd. When authentication is asked for: sign the token; when the key is not known yet, send
     * its public key (Android shows a permission dialog) and wait for the answer for up to 60 seconds.
     */
    private static void connect(File dir, Socket s, DataInputStream in, OutputStream out, Runnable onAsk) throws IOException {
        boolean signed = false, asked = false;
        while (true) {
            ByteArrayOutputStream token = new ByteArrayOutputStream();
            int[] m;
            try {
                m = recv(in, token);
            } catch (IOException e) {
                // The permission dialog was refused, ignored, or adbd closed the connection while waiting.
                if (asked) throw new NotAllowed();
                throw e;
            }
            if (m[0] == CNXN) return;
            if (m[0] != AUTH || m[1] != AUTH_TOKEN) throw new IOException("unknown adbd reply");
            KeyPair k = key(dir);
            if (k == null) throw new NotAllowed();
            if (!signed) {
                send(out, AUTH, AUTH_SIGNATURE, 0, sign(k, token.toByteArray()));
                signed = true;
            } else if (!asked) {
                send(out, AUTH, AUTH_RSAPUBLICKEY, 0, publicKey((RSAPublicKey) k.getPublic()));
                s.setSoTimeout(60_000);
                if (onAsk != null) onAsk.run();
                asked = true;
            } else {
                throw new NotAllowed();
            }
        }
    }

    private static synchronized KeyPair key(File dir) {
        if (key != null) return key;
        try {
            key = load(dir);
        } catch (Exception e) {
            android.util.Log.w("Broady", "adbkey", e);
        }
        return key;
    }

    /**
     * Broady's own 2048-bit RSA key, created once and then kept in {@code dir}. One that is damaged, such as cut short
     * by a power cut, never reads again, so a new one takes its place and Android asks once more whether to allow it.
     */
    static KeyPair load(File dir) throws IOException, GeneralSecurityException {
        File f = new File(dir, "adbkey");
        if (f.exists()) {
            byte[] enc = new byte[(int) f.length()];
            try (DataInputStream i = new DataInputStream(new FileInputStream(f))) {
                i.readFully(enc);
            }
            try {
                KeyFactory kf = KeyFactory.getInstance("RSA");
                RSAPrivateCrtKey priv = (RSAPrivateCrtKey) kf.generatePrivate(new PKCS8EncodedKeySpec(enc));
                return new KeyPair(kf.generatePublic(new RSAPublicKeySpec(priv.getModulus(), priv.getPublicExponent())), priv);
            } catch (GeneralSecurityException | RuntimeException damaged) {
                // Make a new one.
            }
        }
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        KeyPair k = g.generateKeyPair();
        File tmp = new File(dir, "adbkey.tmp");
        try (FileOutputStream o = new FileOutputStream(tmp)) {
            o.write(k.getPrivate().getEncoded());
            // On the disk before it gets its name, or a power cut could leave the name with half a key.
            o.getFD().sync();
        }
        if (!tmp.renameTo(f)) throw new IOException("adbkey was not saved");
        return k;
    }

    /** PKCS#1 v1.5 over the 20 byte token that adbd treats as a SHA-1 hash. */
    private static byte[] sign(KeyPair k, byte[] token) throws IOException {
        byte[] block = new byte[256];
        byte[] sha1 = {0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14};
        int pad = block.length - sha1.length - token.length;
        block[1] = 1;
        for (int i = 2; i < pad - 1; i++) block[i] = (byte) 0xff;
        System.arraycopy(sha1, 0, block, pad, sha1.length);
        System.arraycopy(token, 0, block, pad + sha1.length, token.length);
        try {
            Cipher c = Cipher.getInstance("RSA/ECB/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, k.getPrivate());
            return c.doFinal(block);
        } catch (Exception e) {
            throw new IOException(e);
        }
    }

    /** The adbd public key format (the mincrypt RSAPublicKey struct, base64) followed by the key name. */
    private static byte[] publicKey(RSAPublicKey k) {
        BigInteger n = k.getModulus(), r32 = BigInteger.ONE.shiftLeft(32);
        ByteBuffer b = ByteBuffer.allocate(4 + 4 + 256 + 256 + 4).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(64).putInt(n.mod(r32).modInverse(r32).negate().mod(r32).intValue());
        putLittleEndian(b, n);
        putLittleEndian(b, BigInteger.ONE.shiftLeft(2048).modPow(BigInteger.valueOf(2), n));
        b.putInt(k.getPublicExponent().intValue());
        return (Base64.encodeToString(b.array(), Base64.NO_WRAP) + " broady@" + android.os.Build.MODEL + "\0")
                .getBytes(StandardCharsets.UTF_8);
    }

    private static void putLittleEndian(ByteBuffer b, BigInteger v) {
        byte[] be = v.toByteArray();
        for (int i = 0; i < 256; i++) b.put(i < be.length ? be[be.length - 1 - i] : 0);
    }

    private static void send(OutputStream out, int cmd, int arg0, int arg1, String data) throws IOException {
        send(out, cmd, arg0, arg1, data.getBytes(StandardCharsets.UTF_8));
    }

    private static void send(OutputStream out, int cmd, int arg0, int arg1, byte[] d) throws IOException {
        int sum = 0;
        for (byte b : d) sum += b & 0xff;
        ByteBuffer h = ByteBuffer.allocate(24 + d.length).order(ByteOrder.LITTLE_ENDIAN);
        h.putInt(cmd).putInt(arg0).putInt(arg1).putInt(d.length).putInt(sum).putInt(~cmd).put(d);
        out.write(h.array());
        out.flush();
    }

    /** {command, arg0, arg1}; a WRTE/AUTH payload is appended to {@code sink}. */
    private static int[] recv(DataInputStream in, ByteArrayOutputStream sink) throws IOException {
        byte[] raw = new byte[24];
        in.readFully(raw);
        ByteBuffer h = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        int cmd = h.getInt(), a0 = h.getInt(), a1 = h.getInt(), len = h.getInt();
        byte[] data = new byte[len];
        in.readFully(data);
        if (sink != null && (cmd == WRTE || cmd == AUTH)) sink.write(data, 0, len);
        return new int[]{cmd, a0, a1};
    }
}
