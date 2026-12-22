package com.heroes.gpt;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * أدوات البناء داخل ساندبوكس PRoot: تثبيت JDK + Gradle + أدوات Android،
 * عشان بناء مشاريع Android/Gradle يشتغل من غير ما تدور على بيئة خارجية.
 */
public class MmBuildToolsActivity extends Activity {

    private static final String SCRIPT =
            "set -e\n"
            + "echo '== HEROES build tools =='\n"
            + "apk update || true\n"
            + "apk add --no-cache openjdk17 gradle git curl unzip bash coreutils findutils\n"
            + "java -version 2>&1 | head -2\n"
            + "gradle --version 2>&1 | head -6\n"
            + "echo '== DONE =='\n";

    /** يبني مشروعًا مُصدّرًا من لوحة الملفات أو أول مشروع Android في مساحة العمل. */
    private static final String BUILD_SCRIPT =
            "set -e\n"
            + "if [ ! -x /workspace/debian/bin/sh ]; then echo 'DEBIAN_REQUIRED: ثبّت Debian من أدوات البناء أولًا'; exit 66; fi\n"
            + "mkdir -p /workspace/.heroes\n"
            + "cat > /workspace/.heroes/build-apk-in-debian.sh <<'HEROES_BUILD'\n"
            + "#!/bin/bash\n"
            + "set -euo pipefail\n"
            + "export ANDROID_HOME=/opt/android-sdk ANDROID_SDK_ROOT=/opt/android-sdk\n"
            + "if [ ! -x \"$ANDROID_HOME/platform-tools/adb\" ] || [ ! -d \"$ANDROID_HOME/platforms\" ]; then echo 'SDK_REQUIRED: ثبّت Android SDK من أدوات البناء أولًا'; exit 68; fi\n"
            + "if ! command -v java >/dev/null 2>&1; then export DEBIAN_FRONTEND=noninteractive; apt-get update; apt-get install -y --no-install-recommends openjdk-17-jdk-headless; fi\n"
            + "PROJECT_REL='@PROJECT_REL@'\n"
            + "if [ -n \"$PROJECT_REL\" ]; then PROJECT=\"/workspace/$PROJECT_REL\"; else SETTINGS=$(find /workspace -path /workspace/debian -prune -o -path /workspace/.heroes -prune -o -type f \\( -name settings.gradle -o -name settings.gradle.kts \\) -print 2>/dev/null | sort | head -1); [ -n \"$SETTINGS\" ] || { echo 'NO_PROJECT: لم أجد مشروع Android في مساحة العمل'; exit 64; }; PROJECT=$(dirname \"$SETTINGS\"); fi\n"
            + "if [ ! -d \"$PROJECT\" ] || { [ ! -f \"$PROJECT/settings.gradle\" ] && [ ! -f \"$PROJECT/settings.gradle.kts\" ]; }; then echo 'NO_PROJECT: مجلد المشروع لا يحتوي settings.gradle'; exit 64; fi\n"
            + "echo \"المشروع: $PROJECT\"; cd \"$PROJECT\"\n"
            + "if [ -x ./gradlew ]; then GRADLE=./gradlew; echo 'باستخدام Gradle Wrapper'; else\n"
            + "  if [ ! -x /opt/gradle/gradle-8.7/bin/gradle ]; then echo 'تنزيل Gradle 8.7…'; apt-get update; apt-get install -y --no-install-recommends curl unzip ca-certificates; mkdir -p /opt/gradle; curl -fL --retry 3 --max-time 900 https://services.gradle.org/distributions/gradle-8.7-bin.zip -o /tmp/gradle-8.7-bin.zip; unzip -q /tmp/gradle-8.7-bin.zip -d /opt/gradle; rm -f /tmp/gradle-8.7-bin.zip; fi; GRADLE=/opt/gradle/gradle-8.7/bin/gradle; fi\n"
            + "echo 'بناء APK قابل للتثبيت (debug)…'; \"$GRADLE\" --no-daemon --console=plain assembleDebug\n"
            + "APK=$(find . -path '*/build/outputs/apk/debug/*.apk' -type f -print 2>/dev/null | sort | tail -1)\n"
            + "if [ -z \"$APK\" ]; then echo 'NO_APK: لم ينتج البناء ملف APK'; exit 65; fi\n"
            + "mkdir -p /workspace/output; cp \"$APK\" /workspace/output/build.apk; echo 'APK_READY=/workspace/output/build.apk'; ls -lh /workspace/output/build.apk\n"
            + "HEROES_BUILD\n"
            + "proot -0 -r /workspace/debian -b /dev -b /proc -b /sys -b /tmp -b /workspace -w /workspace /bin/bash /workspace/.heroes/build-apk-in-debian.sh\n";

    /** تثبيت Flutter SDK — تنزيل كبير (~1.5 جيجا)، بمهلة 40 دقيقة. */
    /**
     * Flutter SDK داخل Debian (glibc) — مش Alpine.
     * سبب فشل التثبيت القديم: SDK بتاع Flutter مبني لـ glibc، وAlpine بتستخدم musl،
     * فـ flutter كان بيرجع "command not found" أو crash. Debian يحل ده جذريًا.
     */
    static final String FLUTTER_SCRIPT =
            "echo '== HEROES Flutter (Debian/glibc) =='\n"
            + "if [ ! -x /bin/sh ]; then echo 'ROOTFS_BAD'; exit 66; fi\n"
            + "if [ -x /opt/flutter/bin/flutter ]; then\n"
            + "  echo 'Flutter مثبّت بالفعل:'; /opt/flutter/bin/flutter --version 2>&1 | head -4; exit 0\n"
            + "fi\n"
            + "echo '1/3 تثبيت المتطلبات (JDK + git + xz)…'\n"
            + "export DEBIAN_FRONTEND=noninteractive\n"
            + "apt-get update || apt-get update\n"
            + "apt-get install -y --no-install-recommends openjdk-17-jdk-headless git curl unzip xz-utils ca-certificates libglu1-mesa || { echo 'فشل تثبيت المتطلبات'; exit 69; }\n"
            + "echo '2/3 تنزيل Flutter SDK…'\n"
            + "curl -fL --retry 3 --max-time 1800 -o /tmp/f.tar.xz https://storage.googleapis.com/flutter_infra_release/releases/stable/linux/flutter_linux_3.24.5-stable.tar.xz || { echo 'فشل تنزيل Flutter'; exit 70; }\n"
            + "mkdir -p /opt && tar -xJf /tmp/f.tar.xz -C /opt && rm -f /tmp/f.tar.xz || { echo 'فشل فك الضغط'; exit 71; }\n"
            + "echo '3/3 تحقق حقيقي…'\n"
            + "git config --global --add safe.directory /opt/flutter 2>/dev/null || true\n"
            + "export PATH=/opt/flutter/bin:$PATH\n"
            + "flutter --version 2>&1 | head -6\n"
            + "dart --version 2>&1 | head -2\n"
            + "grep -qs flutter-sdk /root/.bashrc || printf '%s\\n' 'export PATH=/opt/flutter/bin:$PATH # flutter-sdk' >> /root/.bashrc\n"
            + "echo '== FLUTTER_OK =='\n";

    static final String DEBIAN_SCRIPT =
            "echo '== HEROES Debian =='\n"
            + "apk add --no-cache curl tar xz coreutils findutils busybox 2>/dev/null || true\n"
            + "ARCH=$(uname -m)\n"
            + "case \"$ARCH\" in aarch64|arm64) DARCH=arm64 ;; x86_64|amd64) DARCH=amd64 ;; armv7l|armv8l) DARCH=armhf ;; *) DARCH=arm64 ;; esac\n"
            + "echo \"ARCH=$ARCH DARCH=$DARCH\"\n"
            + "FREE=$(df -k /workspace 2>/dev/null | awk 'NR==2{print $4}')\n"
            + "[ -z \"$FREE\" ] && FREE=$(df -k / | awk 'NR==2{print $4}')\n"
            + "if [ \"${FREE:-0}\" -lt 2600000 ]; then echo \"مساحة غير كافية: $((FREE/1024)) ميجا\"; exit 70; fi\n"
            + "echo \"مساحة كافية: $((FREE/1024)) ميجا\"\n"
            + "if [ -x /workspace/debian/bin/sh ]; then\n"
            + "  echo 'Debian مثبّت بالفعل'\n"
            + "  /workspace/debian/bin/sh -c 'cat /etc/debian_version' 2>/dev/null || true\n"
            + "  echo '== DEBIAN_DONE =='; exit 0\n"
            + "fi\n"
            + "rm -rf /workspace/debian\n"
            + "mkdir -p /workspace/debian /tmp/dlx\n"
            + "OK=0\n"
            + "for MIRROR in \\\n"
            + "  https://images.linuxcontainers.org/images/debian/bookworm/$DARCH/default \\\n"
            + "  https://mirrors.tuna.tsinghua.edu.cn/lxc-images/images/debian/bookworm/$DARCH/default ; do\n"
            + "  LAST=$(curl -fsSL --max-time 25 \"$MIRROR/\" 2>/dev/null | grep -oE '[0-9]{8}_[0-9]{2}:[0-9]{2}' | sort | tail -1)\n"
            + "  [ -z \"$LAST\" ] && continue\n"
            + "  echo \"المصدر: $MIRROR/$LAST\"\n"
            + "  if curl -fL --retry 3 --max-time 1800 \"$MIRROR/$LAST/rootfs.tar.xz\" -o /tmp/dlx/rootfs.tar.xz; then\n"
            + "    SZ=$(wc -c < /tmp/dlx/rootfs.tar.xz)\n"
            + "    echo \"تنزيل: $((SZ/1024/1024)) ميجا\"\n"
            + "    if [ \"$SZ\" -gt 20000000 ]; then OK=1; break; fi\n"
            + "  fi\n"
            + "done\n"
            + "[ \"$OK\" = \"1\" ] || { echo 'تعذّر التنزيل'; exit 66; }\n"
            + "echo 'بفك الضغط…'\n"
            + "if tar -xJf /tmp/dlx/rootfs.tar.xz -C /workspace/debian 2>/dev/null || \\\n"
            + "   xz -dc /tmp/dlx/rootfs.tar.xz 2>/dev/null | tar -xf - -C /workspace/debian 2>/dev/null; then\n"
            + "  echo 'فك الضغط: تم'\n"
            + "else echo 'فك الضغط فشل'; rm -rf /workspace/debian; exit 67; fi\n"
            + "rm -rf /tmp/dlx\n"
            + "printf 'nameserver 8.8.8.8\\nnameserver 1.1.1.1\\n' > /workspace/debian/etc/resolv.conf 2>/dev/null || true\n"
            + "if [ ! -x /workspace/debian/bin/sh ]; then echo 'الجذر تالف'; exit 68; fi\n"
            + "V=$(/workspace/debian/bin/sh -c 'cat /etc/debian_version' 2>/dev/null)\n"
            + "echo \"Debian: ${V:-غير معروف}\"\n"
            + "echo '== DEBIAN_DONE =='\n";

    static final String DESKTOP_SCRIPT =
            "echo '== HEROES Desktop =='\n"
            + "if ! command -v Xvfb >/dev/null 2>&1; then\n"
            + "  echo 'بتثبيت سطح المكتب (10-25 دقيقة)…'\n"
            + "  export DEBIAN_FRONTEND=noninteractive\n"
            + "  apt-get update || apt-get update\n"
            + "  apt-get install -y --no-install-recommends ca-certificates xfce4 xfce4-terminal dbus-x11 xvfb x11vnc novnc websockify procps xauth fonts-noto-core fonts-noto-color-emoji || { echo 'فشل تثبيت الحزم'; exit 69; }\n"
            + "fi\n"
            + "pkill -f Xvfb 2>/dev/null; pkill -f x11vnc 2>/dev/null; pkill -f websockify 2>/dev/null; pkill -f startxfce4 2>/dev/null; sleep 1\n"
            + "rm -f /tmp/.X1-lock /tmp/.X11-unix/X1 2>/dev/null\n"
            + "setsid Xvfb :1 -screen 0 1280x720x24 -ac -nolisten tcp >/tmp/xvfb.log 2>&1 &\n"
            + "sleep 3\n"
            + "export DISPLAY=:1\n"
            + "setsid dbus-launch --exit-with-session startxfce4 >/tmp/xfce.log 2>&1 &\n"
            + "sleep 3\n"
            + "setsid x11vnc -display :1 -forever -shared -nopw -rfbport 5900 -noxdamage -repeat -noshm -o /tmp/x11vnc.log >/tmp/x11vnc.out 2>&1 &\n"
            + "sleep 4\n"
            + "if ! pgrep -f x11vnc >/dev/null; then\n"
            + "  echo 'محاولة 2: مع -auth guess'\n"
            + "  setsid x11vnc -display :1 -auth guess -forever -shared -nopw -rfbport 5900 -noxdamage -repeat -noshm >/tmp/x11vnc2.log 2>&1 &\n"
            + "  sleep 4\n"
            + "fi\n"
            + "if ! pgrep -f x11vnc >/dev/null; then\n"
            + "  echo 'محاولة 3: مع xauth صريح'\n"
            + "  touch /root/.Xauthority 2>/dev/null; xauth generate :1 . trusted 2>/dev/null || true\n"
            + "  setsid x11vnc -display :1 -auth /root/.Xauthority -forever -shared -nopw -rfbport 5900 -noxdamage -noshm >/tmp/x11vnc3.log 2>&1 &\n"
            + "  sleep 4\n"
            + "fi\n"
            + "WEB=$(for d in /usr/share/novnc /usr/share/webapps/novnc; do [ -d \"$d\" ] && { echo $d; break; }; done)\n"
            + "echo \"noVNC: ${WEB:-غير موجود}\"\n"
            + "setsid websockify --web=${WEB:-/usr/share/novnc} 6080 localhost:5900 >/tmp/novnc.log 2>&1 &\n"
            + "sleep 4\n"
            + "echo '--- التحقق ---'\n"
            + "pgrep -f Xvfb >/dev/null && echo XVFB_RUNNING=YES || echo XVFB_RUNNING=NO\n"
            + "pgrep -f x11vnc >/dev/null && echo VNC_RUNNING=YES || echo VNC_RUNNING=NO\n"
            + "pgrep -f websockify >/dev/null && echo NOVNC_RUNNING=YES || echo NOVNC_RUNNING=NO\n"
            + "/bin/bash -c '(echo > /dev/tcp/127.0.0.1/5900) 2>/dev/null && echo PORT_5900=OPEN || echo PORT_5900=CLOSED' 2>/dev/null || echo PORT_5900=UNKNOWN\n"
            + "/bin/bash -c '(echo > /dev/tcp/127.0.0.1/6080) 2>/dev/null && echo PORT_6080=OPEN || echo PORT_6080=CLOSED' 2>/dev/null || echo PORT_6080=UNKNOWN\n"
            + "if ! pgrep -f x11vnc >/dev/null; then echo '--- سجل x11vnc ---'; tail -12 /tmp/x11vnc.log 2>/dev/null; tail -6 /tmp/x11vnc.out 2>/dev/null; fi\n"
            + "echo '== DESKTOP_READY =='\n";

    private static final String PS_SCRIPT =
            "set -e\n"
            + "apk add --no-cache python3 py3-pip py3-requests 2>/dev/null || apk add --no-cache python3 py3-pip\n"
            + "cd /workspace/tools\n"
            + "ok=0; bad=0\n"
            + "for f in *.py; do if python3 -m py_compile \"$f\" 2>/dev/null; then ok=$((ok+1)); else bad=$((bad+1)); echo \"FAIL: $f\"; fi; done\n"
            + "echo \"OK=$ok BAD=$bad\"\n";

    /** Android SDK (cmdline-tools + platform-tools + build-tools + platform 34) داخل Debian. */
    private static final String ANDROID_SDK_SCRIPT =
            "set -e\n"
            + "echo '== HEROES Android SDK =='\n"
            + "if [ ! -x /workspace/debian/bin/sh ]; then echo 'DEBIAN_REQUIRED: اضغط Debian الأول'; exit 66; fi\n"
            + "R='proot -0 -r /workspace/debian -b /dev -b /proc -b /sys -b /tmp -w /root'\n"
            + "if $R /bin/sh -c 'test -x /opt/android-sdk/platform-tools/adb' >/dev/null 2>&1; then\n"
            + "  echo 'SDK مثبّت بالفعل:'; $R /bin/sh -c 'ls /opt/android-sdk' || true; exit 0\n"
            + "fi\n"
            + "echo '1/4 المتطلبات…'\n"
            + "$R /bin/sh -c 'apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends openjdk-17-jdk-headless unzip curl ca-certificates'\n"
            + "echo '2/4 تنزيل commandline-tools…'\n"
            + "$R /bin/sh -c 'curl -fL --retry 3 -o /tmp/cli.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip && rm -rf /tmp/cli && mkdir -p /tmp/cli /opt/android-sdk/cmdline-tools && unzip -q /tmp/cli.zip -d /tmp/cli && rm -rf /opt/android-sdk/cmdline-tools/latest && mv /tmp/cli/cmdline-tools /opt/android-sdk/cmdline-tools/latest && rm -f /tmp/cli.zip'\n"
            + "echo '3/4 قبول التراخيص…'\n"
            + "$R /bin/sh -c 'export ANDROID_HOME=/opt/android-sdk; export PATH=$ANDROID_HOME/cmdline-tools/latest/bin:$PATH; yes | sdkmanager --sdk_root=$ANDROID_HOME --licenses >/dev/null 2>&1 || true'\n"
            + "echo '4/4 تثبيت الحزم…'\n"
            + "$R /bin/sh -c 'export ANDROID_HOME=/opt/android-sdk; export PATH=$ANDROID_HOME/cmdline-tools/latest/bin:$PATH; sdkmanager --sdk_root=$ANDROID_HOME \"platform-tools\" \"platforms;android-34\" \"build-tools;34.0.0\"'\n"
            + "echo '== تحقق =='\n"
            + "$R /bin/sh -c 'ls /opt/android-sdk; /opt/android-sdk/platform-tools/adb version | head -1; cat /opt/android-sdk/platforms/android-34/source.properties | head -2'\n"
            + "$R /bin/sh -c 'grep -qs android-sdk /root/.bashrc || printf \"%s\\n\" \"export ANDROID_HOME=/opt/android-sdk # android-sdk\" \"export PATH=/opt/android-sdk/platform-tools:/opt/android-sdk/cmdline-tools/latest/bin:\\$PATH\" >> /root/.bashrc'\n"
            + "echo '== SDK_OK =='\n";

    /** Playwright داخل Debian (glibc) — Alpine musl لا يدعم حزم manylinux. */
    static final String PLAYWRIGHT_SCRIPT =
            "set -e\n"
            + "echo '== HEROES Playwright =='\n"
            + "if [ ! -x /workspace/debian/bin/sh ]; then echo 'DEBIAN_REQUIRED: اضغط Debian الأول'; exit 66; fi\n"
            + "R='proot -0 -r /workspace/debian -b /dev -b /proc -b /sys -b /tmp -w /root'\n"
            + "if $R /bin/sh -c 'python3 -c \"import playwright; print(playwright.__version__)\"; test -d /root/.cache/ms-playwright' >/dev/null 2>&1; then\n"
            + "  echo 'Playwright مثبّت بالفعل'; $R /bin/sh -c 'python3 -c \"import playwright,sys; print(playwright.__version__)\"'; exit 0\n"
            + "fi\n"
            + "echo '1/3 متطلبات النظام…'\n"
            + "$R /bin/sh -c 'apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends python3 python3-pip ca-certificates libnss3 libatk1.0-0 libatk-bridge2.0-0 libcups2 libdrm2 libxkbcommon0 libxcomposite1 libxdamage1 libxfixes3 libxrandr2 libgbm1 libpango-1.0-0 libcairo2 libasound2 fonts-liberation'\n"
            + "echo '2/3 تثبيت playwright…'\n"
            + "$R /bin/sh -c 'pip3 install --break-system-packages --no-cache-dir playwright 2>/dev/null || pip3 install --no-cache-dir playwright'\n"
            + "echo '3/3 تنزيل Chromium (~300 ميجا)…'\n"
            + "$R /bin/sh -c 'python3 -m playwright install chromium'\n"
            + "echo '== تحقق حقيقي =='\n"
            + "$R /bin/sh -c 'python3 - <<PYEOF\nfrom playwright.sync_api import sync_playwright\nwith sync_playwright() as p:\n    b = p.chromium.launch(args=[\"--no-sandbox\"])\n    pg = b.new_page()\n    pg.set_content(\"<h1>HEROES OK</h1>\")\n    print(\"TITLE_CHECK=\" + pg.inner_text(\"h1\"))\n    b.close()\nPYEOF'\n"
            + "echo '== PLAYWRIGHT_OK =='\n";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView log;
    private ScrollView scroll;
    private boolean running = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(R.layout.activity_mm_buildtools);

        log = (TextView) findViewById(R.id.mm_bt_log);
        scroll = (ScrollView) findViewById(R.id.mm_bt_scroll);

        findViewById(R.id.mm_bt_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.mm_bt_run).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { install(); }
        });
        findViewById(R.id.mm_bt_install_built).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { installBuilt(); }
        });
        findViewById(R.id.mm_bt_playwright).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { installPlaywright(); }
        });
        findViewById(R.id.mm_bt_sdk).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { installSdk(); }
        });
        findViewById(R.id.mm_bt_desktop).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startDesktop(); }
        });
        findViewById(R.id.mm_bt_debian).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { installDebian(); }
        });
        findViewById(R.id.mm_bt_pstools).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { installPsTools(); }
        });
        findViewById(R.id.mm_bt_flutter).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { installFlutter(); }
        });
        findViewById(R.id.mm_bt_build).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { buildApk(); }
        });
        findViewById(R.id.mm_bt_copy).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    android.content.ClipboardManager cm =
                            (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("script", SCRIPT));
                    append("تم نسخ السكربت.\n");
                } catch (Throwable ignored) { }
            }
        });
        append("سكربت التثبيت:\n\n" + SCRIPT);
    }

    private void keepAwake(boolean on) {
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    android.view.View root = findViewById(android.R.id.content);
                    if (root != null) root.setKeepScreenOn(on);
                } catch (Throwable ignored) { }
            }
        });
    }

    @Override public void onBackPressed() {
        if (running) {
            try {
                new android.app.AlertDialog.Builder(this)
                        .setTitle("التنزيل شغّال")
                        .setMessage("لو خرجت، العملية ممكن تتوقف. سيب الشاشة مفتوحة لحد ما يخلص.")
                        .setPositiveButton("أفضل هنا", null)
                        .setNegativeButton("خروج", new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface d, int w) {
                                running = false;
                    keepAwake(false);
                                keepAwake(false);
                                finish();
                            }
                        })
                        .show();
            } catch (Throwable ignored) { }
            return;
        }
        super.onBackPressed();
    }

    private void append(final String s) {
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    log.append(s);
                    scroll.post(new Runnable() {
                        @Override public void run() { scroll.fullScroll(View.FOCUS_DOWN); }
                    });
                } catch (Throwable ignored) { }
            }
        });
    }

    private void buildApk() {
        if (running) return;
        final String projectRelative;
        try {
            projectRelative = requestedProjectRelativePath();
        } catch (Exception invalidProject) {
            append("\nمجلد المشروع غير صالح: " + invalidProject.getMessage() + "\n");
            return;
        }
        running = true;
        keepAwake(true);
        append("\n— بناء APK… (ممكن ياخد دقايق)\n");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    LinuxSandbox.Exec r = LinuxSandbox.runScript(
                            MmBuildToolsActivity.this,
                            BUILD_SCRIPT.replace("@PROJECT_REL@", projectRelative), null, null,
                            20 * 60 * 1000L, new LinuxSandbox.Output() {
                                @Override public void onLine(String line) {
                                    if (line != null && !line.isEmpty()) append(line + "\n");
                                }
                            }, null);
                    if (r == null) append("\nتعذّر التشغيل.\n");
                    else if (r.setupError != null) append("\nخطأ في البيئة: " + r.setupError + "\n");
                    else if (r.exitCode == 0) {
                        append("\n✅ تم — الملف في /workspace/output/build.apk\n");
                        ui.post(new Runnable() {
                            @Override public void run() {
                                try {
                                    android.view.View v = findViewById(R.id.mm_bt_install_built);
                                    if (v != null) v.setVisibility(android.view.View.VISIBLE);
                                } catch (Throwable ignored) { }
                            }
                        });
                    }
                    else if (r.exitCode == 64) append("\nمفيش مشروع Gradle في مساحة العمل.\n");
                    else if (r.exitCode == 65) append("\nالبناء خلص بدون APK — راجع السجل فوق.\n");
                    else if (r.exitCode == 66) append("\nثبّت Debian أولًا من زر أدوات Debian.\n");
                    else if (r.exitCode == 68) append("\nثبّت Android SDK أولًا من زر Android SDK.\n");
                    else append("\nفشل البناء (كود " + r.exitCode + ").\n");
                } catch (Throwable t) {
                    append("\nخطأ: " + t.getClass().getSimpleName() + " — " + t.getMessage() + "\n");
                } finally {
                    running = false;
                    keepAwake(false);
                }
            }
        }, "mm-buildapk").start();
    }

    /** Returns a validated workspace-relative path supplied by ProjectBuildSheet, or empty for auto-discovery. */
    private String requestedProjectRelativePath() throws Exception {
        String requested = getIntent() == null ? null : getIntent().getStringExtra("heroes_build_project");
        if (requested == null || requested.trim().isEmpty()) return "";
        java.io.File workspace = LinuxSandbox.workspaceDir(this).getCanonicalFile();
        java.io.File project = new java.io.File(requested).getCanonicalFile();
        String prefix = workspace.getPath() + java.io.File.separator;
        if (!project.getPath().startsWith(prefix)) throw new java.io.IOException("المجلد خارج مساحة العمل");
        String relative = workspace.toURI().relativize(project.toURI()).getPath();
        if (relative.isEmpty() || relative.startsWith("debian/") || relative.startsWith(".heroes/"))
            throw new java.io.IOException("مسار المشروع غير مسموح");
        if (!relative.matches("[A-Za-z0-9._/-]+") || relative.contains("../"))
            throw new java.io.IOException("اسم المجلد يحتوي محارف غير مدعومة");
        return relative;
    }

    /** ينسخ /workspace/output/build.apk من الساندبوكس ويفتح مثبّت أندرويد. */
    private void installBuilt() {
        try {
            java.io.File built = new java.io.File(
                    new java.io.File(LinuxSandbox.workspaceDir(this), "output"), "build.apk");
            if (!built.exists() || built.length() == 0) {
                append("\nمفيش build.apk — ابنِ الأول.\n");
                return;
            }
            java.io.File dir = Updater.apkFile(this).getParentFile();
            if (dir != null && !dir.exists()) dir.mkdirs();
            java.io.File dest = new java.io.File(dir, "built.apk");
            java.io.FileInputStream in = new java.io.FileInputStream(built);
            java.io.FileOutputStream outF = new java.io.FileOutputStream(dest);
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) outF.write(buf, 0, n);
            in.close();
            outF.close();

            android.net.Uri uri = android.net.Uri.parse("content://com.heroes.gpt.apk/built.apk");
            android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.setClipData(android.content.ClipData.newRawUri("built", uri));
            i.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            append("\n— فتحت مثبّت أندرويد لـ build.apk (" + (dest.length() / 1024) + " كيلو)\n");
        } catch (Throwable t) {
            append("\nتعذّر التثبيت: " + t.getClass().getSimpleName() + " — " + t.getMessage() + "\n");
        }
    }

    private void installPlaywright() {
        if (running) return;
        running = true;
        keepAwake(true);
        append("\n— تثبيت Playwright + Chromium… (~300 ميجا، دقايق)\n");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    LinuxSandbox.Exec r = LinuxSandbox.runScript(
                            MmBuildToolsActivity.this, PLAYWRIGHT_SCRIPT, null, null,
                            40 * 60 * 1000L, new LinuxSandbox.Output() {
                                @Override public void onLine(String line) {
                                    if (line != null && !line.isEmpty()) append(line + "\n");
                                }
                            }, null);
                    if (r == null) append("\nتعذّر التشغيل.\n");
                    else if (r.setupError != null) append("\nخطأ في البيئة: " + r.setupError + "\n");
                    else if (r.exitCode == 0) append("\n✅ Playwright جاهز\n");
                    else append("\nفشل (كود " + r.exitCode + ").\n");
                } catch (Throwable t) {
                    append("\nخطأ: " + t.getClass().getSimpleName() + " — " + t.getMessage() + "\n");
                } finally {
                    running = false;
                    keepAwake(false);
                }
            }
        }, "mm-playwright").start();
    }

    private void installSdk() {
        if (running) return;
        running = true;
        keepAwake(true);
        append("\n— تثبيت Android SDK… (~600 ميجا، دقايق)\n");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    LinuxSandbox.Exec r = LinuxSandbox.runScript(
                            MmBuildToolsActivity.this, ANDROID_SDK_SCRIPT, null, null,
                            40 * 60 * 1000L, new LinuxSandbox.Output() {
                                @Override public void onLine(String line) {
                                    if (line != null && !line.isEmpty()) append(line + "\n");
                                }
                            }, null);
                    if (r == null) append("\nتعذّر التشغيل.\n");
                    else if (r.setupError != null) append("\nخطأ في البيئة: " + r.setupError + "\n");
                    else if (r.exitCode == 0) append("\n✅ Android SDK جاهز في /opt/android-sdk\n");
                    else append("\nفشل (كود " + r.exitCode + ").\n");
                } catch (Throwable t) {
                    append("\nخطأ: " + t.getClass().getSimpleName() + " — " + t.getMessage() + "\n");
                } finally {
                    running = false;
                    keepAwake(false);
                }
            }
        }, "mm-sdk").start();
    }

    private void startDesktop() {
        if (running) return;
        running = true;
        keepAwake(true);
        append("\n— تشغيل سطح مكتب Debian (XFCE)…\n");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    LinuxSandbox.Exec r = LinuxSandbox.runInRootfs(
                            MmBuildToolsActivity.this,
                            new java.io.File(LinuxSandbox.workspaceDir(MmBuildToolsActivity.this), "debian"),
                            DESKTOP_SCRIPT,
                            40 * 60 * 1000L, new LinuxSandbox.Output() {
                                @Override public void onLine(String line) {
                                    if (line != null && !line.isEmpty()) append(line + "\n");
                                }
                            });
                    if (r == null) append("\nتعذّر التشغيل.\n");
                    else if (r.setupError != null) append("\nخطأ في البيئة: " + r.setupError + "\n");
                    else if (r.exitCode == 0) {
                        append("\n✅ سطح المكتب شغّال على المنفذ 6080\n");
                        ui.post(new Runnable() {
                            @Override public void run() {
                                try {
                                    android.content.Intent i = new android.content.Intent(
                                            MmBuildToolsActivity.this, MmDesktopActivity.class);
                                    startActivity(i);
                                } catch (Throwable ignored) { }
                            }
                        });
                    } else append("\nفشل (كود " + r.exitCode + ").\n");
                } catch (Throwable t) {
                    append("\nخطأ: " + t.getClass().getSimpleName() + " — " + t.getMessage() + "\n");
                } finally {
                    running = false;
                    keepAwake(false);
                }
            }
        }, "mm-desktop").start();
    }

    private void installDebian() {
        if (running) return;
        running = true;
        keepAwake(true);
        append("\n— تثبيت Debian bookworm (arm64)… تنزيل ~200 ميجا\n");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    try { ensureProotInWorkspace(MmBuildToolsActivity.this); } catch (Throwable ignored) { }
                    LinuxSandbox.Exec r = LinuxSandbox.runScript(
                            MmBuildToolsActivity.this, DEBIAN_SCRIPT, null, null,
                            40 * 60 * 1000L, new LinuxSandbox.Output() {
                                @Override public void onLine(String line) {
                                    if (line != null && !line.isEmpty()) append(line + "\n");
                                }
                            }, null);
                    if (r == null) append("\nتعذّر التشغيل.\n");
                    else if (r.setupError != null) append("\nخطأ في البيئة: " + r.setupError + "\n");
                    else if (r.exitCode == 0) append("\n✅ Debian جاهز في /workspace/debian\n");
                    else append("\nفشل (كود " + r.exitCode + ").\n");
                } catch (Throwable t) {
                    append("\nخطأ: " + t.getClass().getSimpleName() + " — " + t.getMessage() + "\n");
                } finally {
                    running = false;
                    keepAwake(false);
                }
            }
        }, "mm-debian").start();
    }

    private void installPsTools() {
        if (running) return;
        running = true;
        keepAwake(true);
        append("\n— استخراج أدوات Ps إلى /workspace/tools…\n");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    java.io.File tools = new java.io.File(LinuxSandbox.workspaceDir(MmBuildToolsActivity.this), "tools");
                    if (!tools.exists() && !tools.mkdirs()) append("تعذّر إنشاء المجلد.\n");
                    java.util.zip.ZipInputStream z = new java.util.zip.ZipInputStream(
                            getAssets().open("tools_ps.zip"));
                    java.util.zip.ZipEntry e;
                    int n = 0;
                    byte[] buf = new byte[65536];
                    while ((e = z.getNextEntry()) != null) {
                        String name = e.getName();
                        if (name.contains("..") || name.contains("/")) continue;
                        java.io.FileOutputStream o = new java.io.FileOutputStream(new java.io.File(tools, name));
                        int r;
                        while ((r = z.read(buf)) > 0) o.write(buf, 0, r);
                        o.close();
                        n++;
                    }
                    z.close();
                    append("اتنسخ " + n + " سكربت.\n");
                    LinuxSandbox.Exec res = LinuxSandbox.runScript(
                            MmBuildToolsActivity.this, PS_SCRIPT, null, null,
                            12 * 60 * 1000L, new LinuxSandbox.Output() {
                                @Override public void onLine(String line) {
                                    if (line != null && !line.isEmpty()) append(line + "\n");
                                }
                            }, null);
                    if (res == null) append("\nتعذّر التشغيل.\n");
                    else if (res.setupError != null) append("\nخطأ في البيئة: " + res.setupError + "\n");
                    else if (res.exitCode == 0) append("\n✅ أدوات Ps جاهزة في /workspace/tools\n");
                    else append("\nفشل (كود " + res.exitCode + ").\n");
                } catch (Throwable t) {
                    append("\nخطأ: " + t.getClass().getSimpleName() + " — " + t.getMessage() + "\n");
                } finally {
                    running = false;
                    keepAwake(false);
                }
            }
        }, "mm-pstools").start();
    }

    private void installFlutter() {
        if (running) return;
        running = true;
        keepAwake(true);
        append("\n— تثبيت Flutter SDK… تنزيل ~1.5 جيجا، خلي الشاحن متوصّل.\n");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    LinuxSandbox.Exec r = LinuxSandbox.runInRootfs(
                            MmBuildToolsActivity.this,
                            new java.io.File(LinuxSandbox.workspaceDir(MmBuildToolsActivity.this), "debian"),
                            FLUTTER_SCRIPT,
                            40 * 60 * 1000L, new LinuxSandbox.Output() {
                                @Override public void onLine(String line) {
                                    if (line != null && !line.isEmpty()) append(line + "\n");
                                }
                            });
                    if (r == null) append("\nتعذّر التشغيل.\n");
                    else if (r.setupError != null) append("\nخطأ في البيئة: " + r.setupError + "\n");
                    else if (r.exitCode == 0) append("\n✅ Flutter جاهز — /opt/flutter/bin/flutter\n");
                    else append("\nفشل التثبيت (كود " + r.exitCode + ").\n");
                } catch (Throwable t) {
                    append("\nخطأ: " + t.getClass().getSimpleName() + " — " + t.getMessage() + "\n");
                } finally {
                    running = false;
                    keepAwake(false);
                }
            }
        }, "mm-flutter").start();
    }

    private void install() {
        if (running) return;
        running = true;
        keepAwake(true);
        append("\n— بدء التثبيت… (ممكن ياخد دقايق)\n");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    LinuxSandbox.Exec r = LinuxSandbox.runScript(
                            MmBuildToolsActivity.this, SCRIPT, null, null,
                            15 * 60 * 1000L, new LinuxSandbox.Output() {
                                @Override public void onLine(String line) {
                                    if (line != null && !line.isEmpty()) append(line + "\n");
                                }
                            }, null);
                    if (r == null) append("\nتعذّر التشغيل.\n");
                    else if (r.setupError != null) append("\nخطأ في البيئة: " + r.setupError + "\n");
                    else {
                        append("\n— انتهى بكود " + r.exitCode
                                + (r.timedOut ? " (انتهت المهلة)" : "") + "\n");
                        if (r.exitCode == 0) append("✅ الأدوات مثبّتة — تقدر تبني مشاريع Gradle.\n");
                    }
                } catch (Throwable t) {
                    append("\nخطأ: " + t.getClass().getSimpleName() + " — " + t.getMessage() + "\n");
                } finally {
                    running = false;
                    keepAwake(false);
                }
            }
        }, "mm-buildtools").start();
    }

    /** ينسخ proot المدمج (jniLibs) إلى مساحة العمل ليصبح متاحًا داخل الساندبوكس. */
    static String ensureProotInWorkspace(android.content.Context c) {
        try {
            java.io.File src = new java.io.File(c.getApplicationInfo().nativeLibraryDir, "libproot.so");
            if (!src.exists()) return "";
            // نكتب في الموضعين المحتملين لضمان ظهوره داخل /workspace
            java.io.File[] dirs = {
                    new java.io.File(LinuxSandbox.workspaceDir(c), ".bin"),
                    new java.io.File(new java.io.File(LinuxSandbox.rootfsDir(c), "workspace"), ".bin")
            };
            boolean any = false;
            for (java.io.File d : dirs) {
                try {
                    if (!d.exists()) d.mkdirs();
                    java.io.File out = new java.io.File(d, "proot");
                    if (!out.exists() || out.length() != src.length()) {
                        java.io.FileInputStream in = new java.io.FileInputStream(src);
                        java.io.FileOutputStream fo = new java.io.FileOutputStream(out);
                        byte[] b = new byte[8192];
                        int n;
                        while ((n = in.read(b)) > 0) fo.write(b, 0, n);
                        in.close();
                        fo.flush();
                        fo.close();
                    }
                    out.setExecutable(true, false);
                    out.setReadable(true, false);
                    any = true;
                } catch (Throwable ignored) { }
            }
            return any ? "/workspace/.bin/proot" : "";
        } catch (Throwable t) {
            return "";
        }
    }


    /** يضمن وجود proot المدمج ثم يشغّل السكربت. */
    private LinuxSandbox.Exec runWithProot(android.content.Context c, String script,
                                           java.util.Map<String, String> files,
                                           long timeout, LinuxSandbox.Output out, String conv)
            throws Exception {
        try { ensureProotInWorkspace(c); } catch (Throwable ignored) { }
        return LinuxSandbox.runScript(c, script, null, files, timeout, out, null);
    }

}
