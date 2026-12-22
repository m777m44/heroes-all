package com.heroes.gpt;

import android.graphics.Bitmap;
import android.graphics.Color;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.net.Socket;

/**
 * عميل RFB (VNC) مصغّر — بروتوكول 3.8، أمان None، ترميز Raw فقط.
 * كافٍ لعرض سطح مكتب x11vnc المحلي والتحكم به باللمس.
 */
final class RfbClient {

    interface Frame {
        void onFrame(Bitmap bmp);
        void onError(String msg);
        void onReady(int width, int height);
    }

    private final String host;
    private final int port;
    private final Frame cb;
    private Socket sock;
    private DataInputStream in;
    private DataOutputStream out;
    private volatile boolean running;
    private Bitmap bmp;
    private int fbW, fbH;
    private int[] pixels;

    RfbClient(String host, int port, Frame cb) {
        this.host = host;
        this.port = port;
        this.cb = cb;
    }

    void start() {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    connectAndLoop();
                } catch (Throwable t) {
                    cb.onError("RFB: " + t.getClass().getSimpleName() + " — " + t.getMessage());
                }
            }
        }, "rfb").start();
    }

    private void connectAndLoop() throws Exception {
        sock = new Socket(host, port);
        sock.setTcpNoDelay(true);
        in = new DataInputStream(sock.getInputStream());
        out = new DataOutputStream(sock.getOutputStream());

        // 1) إصدار البروتوكول
        byte[] ver = new byte[12];
        in.readFully(ver);
        out.write("RFB 003.008\n".getBytes("US-ASCII"));
        out.flush();

        // 2) أنواع الأمان
        int count = in.readUnsignedByte();
        if (count == 0) {
            int len = in.readInt();
            byte[] reason = new byte[Math.min(len, 200)];
            in.readFully(reason);
            throw new Exception("رفض: " + new String(reason, "UTF-8"));
        }
        byte[] types = new byte[count];
        in.readFully(types);
        int chosen = 0;
        for (byte b : types) if (b == 1) chosen = 1;   // None
        if (chosen == 0) throw new Exception("السيرفر يحتاج كلمة سر — شغّل x11vnc بـ -nopw");
        out.writeByte(chosen);
        out.flush();

        int secResult = in.readInt();
        if (secResult != 0) throw new Exception("فشل الأمان");

        out.writeByte(1);   // ClientInit: shared
        out.flush();

        // 3) ServerInit
        fbW = in.readUnsignedShort();
        fbH = in.readUnsignedShort();
        in.skipBytes(16);   // pixel format
        int nameLen = in.readInt();
        if (nameLen > 0) in.skipBytes(nameLen);

        pixels = new int[fbW * fbH];
        for (int i = 0; i < pixels.length; i++) pixels[i] = Color.BLACK;
        bmp = Bitmap.createBitmap(fbW, fbH, Bitmap.Config.ARGB_8888);
        cb.onReady(fbW, fbH);

        // 4) SetPixelFormat: 32bpp, depth 24, little-endian, true-colour
        out.writeByte(0);
        out.write(new byte[]{0, 0, 0});           // padding
        out.writeByte(32); out.writeByte(24);     // bpp, depth
        out.writeByte(0); out.writeByte(1);       // big-endian flag, true-colour flag
        out.writeShort(255); out.writeShort(255); out.writeShort(255);
        out.writeByte(16); out.writeByte(8); out.writeByte(0);  // shifts R,G,B
        out.write(new byte[]{0, 0, 0});
        out.flush();

        // 5) SetEncodings: Raw فقط
        out.writeByte(2);
        out.writeByte(0);
        out.writeShort(1);
        out.writeInt(0);
        out.flush();

        running = true;
        while (running) {
            requestUpdate();
            int msg = in.readUnsignedByte();
            if (msg == 0) {                    // FramebufferUpdate
                in.readUnsignedByte();          // padding
                int rects = in.readUnsignedShort();
                for (int r = 0; r < rects; r++) {
                    int x = in.readUnsignedShort();
                    int y = in.readUnsignedShort();
                    int w = in.readUnsignedShort();
                    int h = in.readUnsignedShort();
                    int enc = in.readInt();
                    if (enc != 0) { in.skipBytes(w * h * 4); continue; }   // غير مدعوم
                    int[] row = new int[w];
                    for (int j = 0; j < h; j++) {
                        for (int i = 0; i < w; i++) {
                            int p = in.readInt();
                            row[i] = 0xFF000000 | ((p & 0xFF) << 16) | (p & 0xFF00) | ((p >> 16) & 0xFF);
                        }
                        int yy = y + j;
                        if (yy >= 0 && yy < fbH) {
                            int base = yy * fbW;
                            for (int i = 0; i < w; i++) {
                                int xx = x + i;
                                if (xx >= 0 && xx < fbW) pixels[base + xx] = row[i];
                            }
                        }
                    }
                }
                bmp.setPixels(pixels, 0, fbW, 0, 0, fbW, fbH);
                cb.onFrame(bmp);
            } else if (msg == 1) {             // SetColourMapEntries
                in.readUnsignedByte();
                int n = in.readUnsignedShort();
                in.skipBytes(n * 6);
            } else if (msg == 2) {             // Bell
            } else if (msg == 3) {             // ServerCutText
                in.skipBytes(3);
                int len = in.readInt();
                if (len > 0) in.skipBytes(len);
            } else {
                break;
            }
        }
    }

    private void requestUpdate() throws Exception {
        out.writeByte(3);                 // FramebufferUpdateRequest
        out.writeByte(0);                 // incremental
        out.writeShort(0); out.writeShort(0);
        out.writeShort(fbW); out.writeShort(fbH);
        out.flush();
    }

    /** إرسال حدث مؤشر — x,y بإحداثيات الإطار. */
    void pointer(int x, int y, boolean down) {
        try {
            if (!running || out == null) return;
            out.writeByte(5);
            out.writeByte(down ? 1 : 0);
            out.writeShort(Math.max(0, Math.min(fbW - 1, x)));
            out.writeShort(Math.max(0, Math.min(fbH - 1, y)));
            out.flush();
        } catch (Throwable ignored) { }
    }

    void stop() {
        running = false;
        try { if (sock != null) sock.close(); } catch (Throwable ignored) { }
    }

    /** إرسال زر مؤشر محدد (1 يسار · 2 وسط · 4 يمين). */
    void pointerButton(int x, int y, int buttonMask, boolean down) {
        try {
            if (!running || out == null) return;
            out.writeByte(5);
            out.writeByte(down ? buttonMask : 0);
            out.writeShort(Math.max(0, Math.min(fbW - 1, x)));
            out.writeShort(Math.max(0, Math.min(fbH - 1, y)));
            out.flush();
        } catch (Throwable ignored) { }
    }

}
