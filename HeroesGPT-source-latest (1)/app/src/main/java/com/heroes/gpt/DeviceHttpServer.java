package com.heroes.gpt;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Collections;
import java.util.List;

/**
 * سيرفر الجهاز: كل موبايل يشغّل سيرفره الخاص على الشبكة المحلية.
 * هوية فريدة + توكن اختياري + معلومات حيّة. يعمل في الخلفية بلا واجهة.
 */
final class DeviceHttpServer {

    static final int PORT = 8787;

    private static volatile ServerSocket socket;
    private static volatile boolean running;

    private DeviceHttpServer() { }

    static synchronized void ensureStarted(final Context c) {
        if (running) return;
        running = true;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    ServerSocket ss = new ServerSocket(PORT, 16, InetAddress.getByName("0.0.0.0"));
                    socket = ss;
                    while (running) {
                        final Socket s = ss.accept();
                        new Thread(new Runnable() {
                            @Override public void run() { handle(c, s); }
                        }, "device-http").start();
                    }
                } catch (Throwable t) {
                    running = false;
                }
            }
        }, "device-server").start();
    }

    static void stop() {
        running = false;
        try { if (socket != null) socket.close(); } catch (Throwable ignored) { }
        socket = null;
    }

    static boolean isRunning() { return running; }

    /** عنوان الجهاز على الشبكة المحلية. */
    static String lanAddress() {
        try {
            List<NetworkInterface> ifs = Collections.list(NetworkInterface.getNetworkInterfaces());
            for (NetworkInterface ni : ifs) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (!a.isLoopbackAddress() && a.getHostAddress() != null
                            && a.getHostAddress().indexOf(':') < 0) {
                        return "http://" + a.getHostAddress() + ":" + PORT;
                    }
                }
            }
        } catch (Throwable ignored) { }
        return "http://127.0.0.1:" + PORT;
    }

    private static void handle(Context c, Socket s) {
        try {
            s.setSoTimeout(6000);
            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
            String request = in.readLine();
            String token = null;
            String line;
            while ((line = in.readLine()) != null && !line.isEmpty()) {
                String l = line.toLowerCase();
                if (l.startsWith("x-heroes-token:")) token = line.substring(line.indexOf(':') + 1).trim();
            }
            if (request == null) { s.close(); return; }

            String required = DeviceServer.token(c);
            String body;
            int code = 200;
            if (!required.isEmpty() && !required.equals(token)) {
                code = 401;
                body = "{\"error\":\"unauthorized\"}";
            } else if (request.contains("/health")) {
                body = "{\"ok\":true,\"port\":" + PORT + "}";

            } else if (request.contains("/build")) {
                if (required.isEmpty()) { code = 403; body = "{\"error\":\"set_a_token_first\"}"; }
                else {
                    String proj = queryParam(request, "project");
                    if (proj == null || !proj.matches("[A-Za-z0-9_-]{1,64}")) {
                        code = 400; body = "{\"error\":\"bad_project_name\"}";
                    } else {
                        body = runBuild(c, proj);
                    }
                }
            } else if (request.contains("/projects")) {
                // يتطلب توكنًا إلزاميًا
                if (required.isEmpty()) { code = 403; body = "{\"error\":\"set_a_token_first\"}"; }
                else {
                    body = listProjects(c);
                }
            } else if (request.contains("/file")) {
                if (required.isEmpty()) { code = 403; body = "{\"error\":\"set_a_token_first\"}"; }
                else {
                    String path = queryParam(request, "path");
                    body = readWorkspaceFile(c, path);
                    if (body == null) { code = 404; body = "{\"error\":\"not_found_or_outside_workspace\"}"; }
                }
            } else {
                body = "{"
                        + "\"app\":\"HEROES\","
                        + "\"version\":\"" + Updater.currentVersionName(c) + "\","
                        + "\"deviceId\":\"" + DeviceServer.deviceId(c) + "\","
                        + "\"accountKey\":\"" + DeviceServer.accountKey(c) + "\","
                        + "\"lan\":\"" + lanAddress() + "\","
                        + "\"secured\":" + (!required.isEmpty())
                        + "}";
            }
            byte[] b = body.getBytes("UTF-8");
            OutputStream out = s.getOutputStream();
            out.write(("HTTP/1.1 " + code + (code == 200 ? " OK" : " Unauthorized") + "\r\n"
                    + "Content-Type: application/json; charset=utf-8\r\n"
                    + "Content-Length: " + b.length + "\r\n"
                    + "Connection: close\r\n\r\n").getBytes("UTF-8"));
            out.write(b);
            out.flush();
            s.close();
        } catch (Throwable ignored) {
            try { s.close(); } catch (Throwable ignored2) { }
        }
    }

    /** قائمة مجلدات مساحة العمل. */
    private static String listProjects(Context c) {
        try {
            java.io.File root = new java.io.File(c.getFilesDir(), "workspace");
            if (!root.exists()) root = c.getFilesDir();
            java.io.File[] kids = root.listFiles();
            StringBuilder sb = new StringBuilder("{\"root\":\"").append(esc(root.getAbsolutePath())).append("\",\"projects\":[");
            boolean first = true;
            if (kids != null) {
                for (java.io.File f : kids) {
                    if (!f.isDirectory()) continue;
                    if (!first) sb.append(',');
                    sb.append("\"").append(esc(f.getName())).append("\"");
                    first = false;
                }
            }
            sb.append("]}");
            return sb.toString();
        } catch (Throwable t) {
            return "{\"error\":\"list_failed\"}";
        }
    }

    /** قراءة ملف نصي داخل مساحة العمل فقط — ممنوع الخروج بـ .. */
    private static String readWorkspaceFile(Context c, String rel) {
        try {
            if (rel == null || rel.isEmpty()) return null;
            if (rel.contains("..")) return null;
            java.io.File root = new java.io.File(c.getFilesDir(), "workspace");
            if (!root.exists()) root = c.getFilesDir();
            java.io.File f = new java.io.File(root, rel);
            String rootPath = root.getCanonicalPath();
            String filePath = f.getCanonicalPath();
            if (!filePath.startsWith(rootPath)) return null;
            if (!f.isFile()) return null;
            if (f.length() > 256 * 1024) return "{\"error\":\"file_too_large\"}";
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            String text = new String(out.toByteArray(), "UTF-8");
            return "{\"path\":\"" + esc(rel) + "\",\"bytes\":" + f.length()
                    + ",\"content\":\"" + esc(text) + "\"}";
        } catch (Throwable t) {
            return null;
        }
    }

    private static String queryParam(String request, String key) {
        try {
            int q = request.indexOf('?');
            if (q < 0) return null;
            String query = request.substring(q + 1);
            for (String pair : query.split("&")) {
                int eq = pair.indexOf('=');
                if (eq <= 0) continue;
                if (pair.substring(0, eq).equals(key)) {
                    return java.net.URLDecoder.decode(pair.substring(eq + 1), "UTF-8");
                }
            }
        } catch (Throwable ignored) { }
        return null;
    }

    private static String esc(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '"') sb.append("\\\"");
            else if (ch == '\\') sb.append("\\\\");
            else if (ch == '\n') sb.append("\\n");
            else if (ch == '\r') sb.append("\\r");
            else if (ch == '\t') sb.append("\\t");
            else if (ch < 0x20) sb.append(' ');
            else sb.append(ch);
        }
        return sb.toString();
    }


    /** بناء مشروع بأمر ثابت محدد مسبقًا — لا أوامر عشوائية. */
    private static String runBuild(Context c, String project) {
        try {
            java.io.File root = new java.io.File(c.getFilesDir(), "workspace");
            if (!root.exists()) root = c.getFilesDir();
            java.io.File dir = new java.io.File(root, project);
            if (!dir.isDirectory()) return "{\"error\":\"project_not_found\"}";

            boolean flutter = new java.io.File(dir, "pubspec.yaml").isFile();
            boolean gradle = new java.io.File(dir, "build.gradle").isFile()
                    || new java.io.File(dir, "build.gradle.kts").isFile();
            String cmd;
            if (flutter) {
                cmd = "cd /workspace/" + project
                        + " && proot -0 -r /workspace/debian -b /dev -b /proc -b /sys -w /root"
                        + " /bin/sh -c 'cd /workspace/" + project + " && flutter build apk --debug 2>&1 | tail -40'";
            } else if (gradle) {
                cmd = "cd /workspace/" + project
                        + " && proot -0 -r /workspace/debian -b /dev -b /proc -b /sys -w /root"
                        + " /bin/sh -c 'cd /workspace/" + project + " && ./gradlew assembleDebug 2>&1 | tail -40'";
            } else {
                return "{\"error\":\"unsupported_project\",\"hint\":\"pubspec.yaml or build.gradle required\"}";
            }

            LinuxSandbox.Exec r = LinuxSandbox.runScript(c, cmd, null, null, 10 * 60 * 1000L, null, null);
            if (r == null) return "{\"error\":\"run_failed\"}";
            if (r.setupError != null)
                return "{\"error\":\"env\",\"detail\":\"" + esc(r.setupError) + "\"}";
            String out = r.output == null ? "" : r.output;
            if (out.length() > 3000) out = out.substring(out.length() - 3000);
            return "{\"project\":\"" + esc(project) + "\",\"kind\":\""
                    + (flutter ? "flutter" : "gradle") + "\",\"exit\":" + r.exitCode
                    + ",\"timedOut\":" + r.timedOut
                    + ",\"output\":\"" + esc(out) + "\"}";
        } catch (Throwable t) {
            return "{\"error\":\"build_failed\"}";
        }
    }

}
