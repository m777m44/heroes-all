package com.heroes.gpt;

import android.animation.ValueAnimator;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.net.Uri;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Floating Buddy-style mascot bubble + expandable "Heroes All" dark overlay sheet.
 * Matches the 4 reference screenshots:
 * - Translucent draggable bubble with Buddy's smiling/thinking/paused vector face
 *   (`bubble_face*.xml`) + live status pill ("Using your phone · Reading the screen…").
 * - Expands directly over ANY active app into a sleek rounded dark sheet with:
 *   • Title bar + Stop button (red circle) + History / + New Chat / × Close pills
 *   • User & assistant chat bubbles + collapsible monospace step logs (`· Reading the screen`)
 *   • Smooth 60fps ThinkingView with sculpted "M" shatter/reassemble + color-cycling "Thinking"
 *   • Prominent "NEEDS YOUR OK" approval card with Deny, Change (editable!), and Approve buttons
 *   • Bottom input bar with quick Read Screen / Mic + bold circular up-arrow Send button
 *
 * Uses TYPE_APPLICATION_OVERLAY when Draw over other apps is granted, or gracefully falls
 * back to TYPE_ACCESSIBILITY_OVERLAY via BuddyAccessibilityService if active.
 */
public class FloatingBubbleService extends Service implements BuddyGuard.ApprovalUi {

    public static final String ACTION_START = "com.heroes.gpt.BUBBLE_START";
    public static final String ACTION_STOP = "com.heroes.gpt.BUBBLE_STOP";
    public static final String ACTION_EXPAND = "com.heroes.gpt.BUBBLE_EXPAND";
    private static final String CHANNEL_ID = "heroes_buddy_bubble";
    private static final int NOTIF_ID = 1201;

    private static volatile boolean running = false;
    private static volatile FloatingBubbleService instance;

    private WindowManager wm;
    private View bubbleRoot;
    private WindowManager.LayoutParams bubbleParams;
    private ImageView bubbleFace;
    private TextView bubbleStatusPill;

    private View sheetRoot;
    private WindowManager.LayoutParams sheetParams;
    private LinearLayout chatContainer;
    /** معرّف محادثة الفقاعة داخل سجل التطبيق. */
    private String bubbleChatId = null;
    private ScrollView chatScroll;
    private ThinkingView sheetThinking;
    private LinearLayout approvalBox;
    private TextView approvalTitle;
    private TextView approvalDetail;
    private EditText approvalEdit;
    private TextView approvalDeny;
    private TextView approvalChange;
    private TextView approvalApprove;
    private EditText inputEdit;
    private LinearLayout bubbleAttachmentPreview;
    private ImageView bubbleAttachmentThumb;
    private TextView bubbleAttachmentLabel;
    private String bubbleAttachmentUri = "";
    private String bubbleAttachmentName = "";
    private String pendingBubbleAttachmentDraft = "";
    private boolean bubbleAttachmentProcessing = false;
    private View stopBtn;
    private TextView titleView;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<String> contextLog = new ArrayList<>();
    private boolean expanded = false;
    private boolean minimized = false;
    private float bubbleAlpha = 1f;
    private View dropZone;
    private HeroesCloseTarget closeTarget;
    private View completionOrbit;
    private ValueAnimator completionAnimator;
    private Runnable completionRemove;
    private boolean draggingLook = false;
    private ProgressRingView progressRing;
    private TearView tearView;
    private boolean usingAccessibilityOverlay = false;
    private String currentApprovalId = null;
    private static final String[] BUBBLE_PETS = {"mahdi", "capy", "hoot", "inky", "nibble", "pip", "sprout"};
    private static final String[] BUBBLE_PET_NAMES = {"Mahdi · مهدي", "Capy · كابي", "Hoot · هوت", "Inky · إنكي",
            "Nibble · نيبل", "Pip · بيب", "Sprout · سبراوت"};
    private static final String[] BUBBLE_PET_EMOJI = {"💻", "🦫", "🦉", "🐙", "🐹", "🐧", "🌱"};
    private static final String[] BUBBLE_PET_STATES = {"idle", "thinking", "working", "drag", "error", "sleeping"};
    private final Map<String, Bitmap> bubblePetBitmaps = new HashMap<>();
    private String bubblePetId = "";
    private int bubblePetGeneration = 0;

    public static boolean isRunning() {
        return running;
    }

    public static boolean canShowOverlay(Context c) {
        if (Build.VERSION.SDK_INT < 23) return true;
        return Settings.canDrawOverlays(c) || BuddyAccessibilityService.isConnected();
    }

    public static void start(Context c, boolean openExpanded) {
        Intent i = new Intent(c, FloatingBubbleService.class);
        i.setAction(openExpanded ? ACTION_EXPAND : ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) {
            c.startForegroundService(i);
        } else {
            c.startService(i);
        }
    }

    public static void stop(Context c) {
        c.stopService(new Intent(c, FloatingBubbleService.class));
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        try {
            String fromConsole = currentChatIdRef;
            String stored = getSharedPreferences(BUBBLE_LOG_PREFS, MODE_PRIVATE)
                    .getString("active_chat_id", "");
            bubbleChatId = fromConsole != null ? fromConsole : (stored.isEmpty() ? null : stored);
        } catch (Throwable ignored) { }
        running = true;
        ensureNotificationChannel();
        Notification notif = buildNotification("Heroes All bubble active · tap to open");
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notif, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, notif);
        }
        BuddyMcpServer.ensureStarted(this);
        BuddyGuard.attachBubbleUi(this);
        BuddyAccessibilityService.setStatusListener((text, active) -> updatePill(text, active));
        attachBubbleView();
        restoreBubblePet();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (intent != null && ACTION_EXPAND.equals(intent.getAction())) {
            main.post(this::expandSheet);
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        instance = null;
        BuddyGuard.detachBubbleUi(this);
        BuddyAccessibilityService.setStatusListener(null);
        removeOverlays();
        executor.shutdownNow();
        super.onDestroy();
    }

    private int overlayWindowType() {
        if (Build.VERSION.SDK_INT >= 23 && Settings.canDrawOverlays(this)) {
            usingAccessibilityOverlay = false;
            return Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
        }
        if (BuddyAccessibilityService.isConnected()) {
            usingAccessibilityOverlay = true;
            return WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY;
        }
        return Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
    }

    private WindowManager resolveWindowManager() {
        if (usingAccessibilityOverlay && BuddyAccessibilityService.get() != null) {
            return (WindowManager) BuddyAccessibilityService.get().getSystemService(WINDOW_SERVICE);
        }
        return (WindowManager) getSystemService(WINDOW_SERVICE);
    }

    private void attachBubbleView() {
        try {
            int type = overlayWindowType();
            wm = resolveWindowManager();
            if (wm == null) return;

            int dp = BuddyTheme.dp(this, 1);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            // Live status pill (matches screenshot #4: "Using your phone · Taking a screen...")
            bubbleStatusPill = new TextView(this);
            bubbleStatusPill.setTextColor(Color.WHITE);
            bubbleStatusPill.setTextSize(12f);
            bubbleStatusPill.setTypeface(BuddyTheme.sans(this));
            bubbleStatusPill.setMaxLines(1);
            bubbleStatusPill.setEllipsize(TextUtils.TruncateAt.END);
            bubbleStatusPill.setMaxWidth(210 * dp);
            bubbleStatusPill.setPadding(12 * dp, 7 * dp, 12 * dp, 7 * dp);
            bubbleStatusPill.setBackground(BuddyTheme.round(
                    BuddyTheme.withAlpha(BuddyTheme.approveBlue(this), 232),
                    BuddyTheme.withAlpha(Color.WHITE, 45), 999 * dp, dp));
            bubbleStatusPill.setVisibility(View.GONE);
            // أيقونة الفقاعة بدل كلمة "Using your phone"
            try {
                android.graphics.drawable.Drawable face = getResources().getDrawable(R.drawable.bubble_face, getTheme());
                int ic = 16 * dp;
                face.setBounds(0, 0, ic, ic);
                bubbleStatusPill.setCompoundDrawablesRelative(face, null, null, null);
                bubbleStatusPill.setCompoundDrawablePadding(6 * dp);
            } catch (Throwable ignored) { }
            bubbleStatusPill.setOnClickListener(v -> expandSheet());

            // Circular Buddy face bubble
            FrameLayout circle = new FrameLayout(this);
            int sz = 56 * dp;
            GradientDrawable ring = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{BuddyTheme.accent(this), BuddyTheme.blend(BuddyTheme.accent(this), 0xFF000000, 0.22f)});
            // v81.0: خلفية الفقاعة = تدرّج أيقونة HEROESGPT (أخضر → أزرق)
            circle.setBackgroundResource(R.drawable.bubble_heroes_bg);
            ring.setShape(GradientDrawable.OVAL);
            ring.setStroke(2 * dp, BuddyTheme.withAlpha(Color.WHITE, 72));
            circle.setElevation(10 * dp);

            bubbleFace = new ImageView(this);
            if (FacePicture.has(this)) {
                try {
                    bubbleFace.setImageURI(android.net.Uri.fromFile(FacePicture.file(this)));
                } catch (Throwable t) {
                    bubbleFace.setImageResource(R.drawable.bf_bubble_face);
                }
            } else {
                bubbleFace.setImageResource(R.drawable.bf_bubble_face);
            }
            bubbleFace.setPadding(10 * dp, 10 * dp, 10 * dp, 10 * dp);
            circle.addView(bubbleFace, new FrameLayout.LayoutParams(sz, sz));

            progressRing = new ProgressRingView(this);
            circle.addView(progressRing, new FrameLayout.LayoutParams(sz, sz));

            tearView = new TearView(this);
            circle.addView(tearView, new FrameLayout.LayoutParams(sz, sz));

            LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(-2, -2);
            pillLp.rightMargin = 8 * dp;
            row.addView(bubbleStatusPill, pillLp);
            row.addView(circle, new LinearLayout.LayoutParams(sz, sz));

            DisplayMetrics dm = getResources().getDisplayMetrics();
            bubbleParams = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
            );
            bubbleParams.gravity = Gravity.TOP | Gravity.START;
            bubbleParams.x = Math.max(0, dm.widthPixels - sz - 14 * dp);
            bubbleParams.y = (int) (dm.heightPixels * 0.22f);

            setupDragTouch(circle, dm, sz);
            setupDragTouch(row, dm, sz);
            bubbleRoot = row;
            wm.addView(bubbleRoot, bubbleParams);
        } catch (Throwable t) {
            Toast.makeText(this, "Grant 'Display over other apps' or Accessibility to show floating bubble.", Toast.LENGTH_LONG).show();
            stopSelf();
        }
    }

    private void setupDragTouch(View target, DisplayMetrics dm, int sz) {
        final float[] downRaw = new float[2];
        final int[] startPos = new int[2];
        final boolean[] moved = {false};
        final long[] lastTap = {0L};
        final Runnable[] longPress = {null};
        final int slop = BuddyTheme.dp(this, 12);

        target.setOnTouchListener((v, e) -> {
            if (bubbleParams == null || wm == null) return false;
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    downRaw[0] = e.getRawX();
                    downRaw[1] = e.getRawY();
                    startPos[0] = bubbleParams.x;
                    startPos[1] = bubbleParams.y;
                    moved[0] = false;
                    if (longPress[0] != null) main.removeCallbacks(longPress[0]);
                    longPress[0] = () -> {
                        if (!moved[0]) showQuickMenu();
                    };
                    startHoldRing();   // v81.3: قوس يمتلئ أثناء الضغط
                    main.postDelayed(longPress[0], 480);
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dx = e.getRawX() - downRaw[0];
                    float dy = e.getRawY() - downRaw[1];
                    if (Math.hypot(dx, dy) > slop) {
                        moved[0] = true;
                        if (longPress[0] != null) { main.removeCallbacks(longPress[0]); longPress[0] = null; }
                    }
                    if (moved[0]) {
                        animateFaceForDrag(dx, dy);   // v81.0: تعابير تتفاعل مع السحب
                        int rowW = bubbleRoot != null && bubbleRoot.getWidth() > 0 ? bubbleRoot.getWidth() : sz;
                        bubbleParams.x = Math.max(0, Math.min(Math.max(0, dm.widthPixels - rowW), (int) (startPos[0] + dx)));
                        bubbleParams.y = Math.max(40, Math.min(dm.heightPixels - sz - 40, (int) (startPos[1] + dy)));
                        applySide(dm, rowW);
                        try { wm.updateViewLayout(bubbleRoot, bubbleParams); } catch (Throwable ignored) {}
                        boolean over = overDropZone(e.getRawX(), e.getRawY(), dm);
                        if (over && dropZone == null) showDropZone(dm);
                        if (!over && dropZone != null) hideDropZone();
                        // قرب الفقاعة من هدف الإغلاق 0..1 → الهدف بيكبر ويلمع بسلاسة
                        if (closeTarget != null) {
                            float dist = Math.abs(e.getRawY() - (dm.heightPixels - 140 * BuddyTheme.dp(this, 1)));
                            float prox = 1f - Math.min(1f, dist / (260f * BuddyTheme.dp(this, 1)));
                            closeTarget.setProximity(prox);
                        }
                        // السحب بدون أي تعبير غضب — الوجه يبقى كما هو
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    stopHoldRing();    // v81.3
                    settleFace();   // v81.0: عودة مرنة بعد السحب
                case MotionEvent.ACTION_CANCEL: {
                    if (longPress[0] != null) { main.removeCallbacks(longPress[0]); longPress[0] = null; }
                    boolean closeNow = e.getAction() == MotionEvent.ACTION_UP && moved[0]
                            && overDropZone(e.getRawX(), e.getRawY(), dm);
                    hideDropZone();
                    resetDragLook();
                    if (closeNow) {
                        fullScreenFlash(dm);
                        lightningClose();
                        return true;
                    }
                    if (moved[0]) {
                        magneticSnap(dm, sz);
                        return true;
                    }
                    if (e.getAction() == MotionEvent.ACTION_UP) {
                        long now = SystemClock.uptimeMillis();
                        boolean doubleTap = now - lastTap[0] <= 300;
                        lastTap[0] = now;
                        // Single tap opens (or restores) the sheet; a double tap does too.
                        if (doubleTap || sheetRoot == null || !expanded) expandSheet();
                    }
                    return true;
                }
            }
            return false;
        });
    }

    /** v52: the glowing ❌ drop zone shown while dragging the bubble downward. */
    private boolean overDropZone(float rawX, float rawY, DisplayMetrics dm) {
        int dp = BuddyTheme.dp(this, 1);
        return rawY > dm.heightPixels - 190 * dp
                && Math.abs(rawX - dm.widthPixels / 2f) < dm.widthPixels * 0.35f;
    }

    private void showDropZone(DisplayMetrics dm) {
        if (dropZone != null || wm == null) return;
        int dp = BuddyTheme.dp(this, 1);
        HeroesCloseTarget target = new HeroesCloseTarget(this);
        try {
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    210 * dp, 210 * dp, overlayWindowType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            lp.y = 30 * dp;
            target.setAlpha(0f);
            target.setScaleX(0.75f);
            target.setScaleY(0.75f);
            wm.addView(target, lp);
            dropZone = target;
            closeTarget = target;
            target.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).start();
        } catch (Throwable ignored) { }
    }

    /** يرجّع أيقونة الفقاعة لشكلها الطبيعي بعد السحب. */
    private Runnable dragShake;

    /** اهتزاز غاضب للفقاعة أثناء السحب. */
    private void startDragShake() {
        stopDragShake();
        dragShake = new Runnable() {
            @Override public void run() {
                if (!draggingLook || bubbleFace == null) return;
                try {
                    bubbleFace.animate().rotation(6f).setDuration(90)
                            .withEndAction(new Runnable() {
                                @Override public void run() {
                                    if (bubbleFace == null || !draggingLook) return;
                                    bubbleFace.animate().rotation(-6f).setDuration(90).start();
                                }
                            }).start();
                } catch (Throwable ignored) { }
                main.postDelayed(this, 190);
            }
        };
        main.postDelayed(dragShake, 60);
    }

    private void stopDragShake() {
        if (dragShake != null) { main.removeCallbacks(dragShake); dragShake = null; }
        try { if (bubbleFace != null) bubbleFace.setRotation(0f); } catch (Throwable ignored) { }
    }

    private void resetDragLook() {
        if (!draggingLook) return;
        draggingLook = false;
        stopDragShake();
        stopDragFaces();
        stopRageBreath();
        try { if (tearView != null) tearView.stop(); } catch (Throwable ignored) { }
        try {
            if (bubbleFace != null) {
                bubbleFace.clearColorFilter();
                bubbleFace.setImageResource(R.drawable.bubble_face);
                bubbleFace.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
            }
        } catch (Throwable ignored) { }
    }

    /** وميض برق بنفسجي يغطّي الشاشة لحظة الإغلاق ثم يختفي. */
    private void fullScreenFlash(DisplayMetrics dm) {
        try {
            if (wm == null) return;
            final android.view.View flash = HeroesCloseTarget.makeFlash(this);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    dm.widthPixels, dm.heightPixels, overlayWindowType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            wm.addView(flash, lp);
            main.postDelayed(() -> {
                try { wm.removeView(flash); } catch (Throwable ignored) { }
            }, 480);
        } catch (Throwable ignored) { }
    }

    private void hideDropZone() {
        if (dropZone != null && wm != null) {
            try { wm.removeView(dropZone); } catch (Throwable ignored) { }
            dropZone = null;
            closeTarget = null;
        }
    }

    /** v52: magnetic edge snap with a springy settle after every drop. */
    /** يقلب ترتيب [الشريط][الدائرة] حسب الجهة: الدائرة دايمًا في ناحية الحرف. */
    private void applySide(DisplayMetrics dm, int rowW) {
        if (bubbleRoot == null || bubbleParams == null) return;
        boolean right = bubbleParams.x + rowW / 2 >= dm.widthPixels / 2;
        int dir = right ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL;
        try {
            if (bubbleRoot.getLayoutDirection() != dir) bubbleRoot.setLayoutDirection(dir);
        } catch (Throwable ignored) { }
    }

    private void magneticSnap(DisplayMetrics dm, int sz) {
        if (bubbleParams == null || bubbleRoot == null || wm == null) return;
        int margin = 8 * BuddyTheme.dp(this, 1);
        int rowW = bubbleRoot.getWidth() > 0 ? bubbleRoot.getWidth() : sz;
        int targetX = bubbleParams.x + sz / 2 < dm.widthPixels / 2
                ? margin : Math.max(margin, dm.widthPixels - rowW - margin);
        applySide(dm, rowW);
        ValueAnimator a = ValueAnimator.ofInt(bubbleParams.x, targetX);
        a.setDuration(280);
        a.setInterpolator(new DecelerateInterpolator(1.4f));
        a.addUpdateListener(anim -> {
            if (bubbleParams == null || bubbleRoot == null || wm == null) return;
            bubbleParams.x = (int) anim.getAnimatedValue();
            try { wm.updateViewLayout(bubbleRoot, bubbleParams); } catch (Throwable ignored) { }
        });
        a.start();
    }

    /** v52: purple thunderbolt burst, then a clean service shutdown. */
    private void lightningClose() {
        hideDropZone();
        try {
            Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (v != null) {
                if (Build.VERSION.SDK_INT >= 26) {
                    v.vibrate(VibrationEffect.createOneShot(90, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    v.vibrate(90);
                }
            }
        } catch (Throwable ignored) { }
        final LightningView bolt = new LightningView(this);
        boolean added = false;
        try {
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                    overlayWindowType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                    PixelFormat.TRANSLUCENT);
            wm.addView(bolt, lp);
            added = true;
        } catch (Throwable ignored) { }
        // v54: thunder shake — quick horizontal oscillation while the bolt strikes (video parity).
        if (bubbleRoot != null) {
            bubbleRoot.setPivotX(bubbleRoot.getWidth() / 2f);
            final View shakeView = bubbleRoot;
            for (int i = 0; i < 6; i++) {
                float dx = (i % 2 == 0 ? 1 : -1) * (14f - i * 2f) * BuddyTheme.dp(this, 1);
                main.postDelayed(() -> {
                    try { shakeView.setTranslationX(dx); } catch (Throwable ignored) { }
                }, i * 28L);
            }
            main.postDelayed(() -> {
                try { shakeView.setTranslationX(0f); } catch (Throwable ignored) { }
            }, 190L);
        }
        Runnable end = () -> {
            if (bubbleRoot != null) {
                bubbleRoot.animate().alpha(0f).scaleX(0.25f).scaleY(0.25f).setDuration(220).start();
            }
            main.postDelayed(this::stopSelf, 260);
        };
        if (added) bolt.start(680, end);
        else main.postDelayed(end, 160);
    }

    /** v52: glass quick menu on long-press. */
    private void showQuickMenu() {
        if (wm == null || bubbleRoot == null) return;
        boolean ar = AppLocale.isArabic(this);
        int dp = BuddyTheme.dp(this, 1);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(BuddyTheme.round(
                BuddyTheme.withAlpha(BuddyTheme.bg(this), 242),
                BuddyTheme.border(this), 20 * dp, dp));
        box.setPadding(8 * dp, 8 * dp, 8 * dp, 8 * dp);
        box.setElevation(16 * dp);

        Runnable dismiss = () -> {
            try { wm.removeView(box); } catch (Throwable ignored) { }
        };
        String[] labels = {
                ar ? "📂 فتح التطبيق" : "📂 Open app",
                ar ? "🧠 تبديل النموذج" : "🧠 Switch model",
                ar ? "⏸ إيقاف الوكيل مؤقتًا" : "⏸ Pause the agent",
                ar ? "🌗 دورة الشفافية" : "🌗 Cycle opacity",
                ar ? "📋 نسخ آخر رد" : "📋 Copy last answer",
                ar ? "🐾 تغيير الرفيق" : "🐾 Change companion",
                ar ? "⏹ / إيقاف النطق" : "⏹ / Stop speech"
        };
        Runnable[] actions = {
                () -> {
                    dismiss.run();
                    Intent i = new Intent(this, ConsoleActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    try { startActivity(i); } catch (Throwable ignored) { }
                },
                () -> { dismiss.run(); showModelPicker(); },
                () -> {
                    dismiss.run();
                    boolean nowPaused = !BuddyAccessibilityService.isPaused();
                    BuddyAccessibilityService.setPaused(nowPaused);
                    Toast.makeText(this, nowPaused
                            ? (ar ? "⏸ تم إيقاف الوكيل مؤقتًا" : "⏸ Agent paused")
                            : (ar ? "▶️ تم استئناف الوكيل" : "▶️ Agent resumed"),
                            Toast.LENGTH_SHORT).show();
                },
                () -> {
                    dismiss.run();
                    bubbleAlpha = bubbleAlpha > 0.85f ? 0.72f : bubbleAlpha > 0.6f ? 0.45f : 1f;
                    if (bubbleRoot != null) bubbleRoot.setAlpha(bubbleAlpha);
                    if (sheetRoot != null) sheetRoot.setAlpha(bubbleAlpha);
                },
                () -> {
                    dismiss.run();
                    copyLastAnswer();
                },
                () -> {
                    dismiss.run();
                    showPetMenu();
                },
                () -> {
                    dismiss.run();
                    String r = AgentTools.voiceStop();
                    Toast.makeText(this, r, Toast.LENGTH_SHORT).show();
                }
        };
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView item = new TextView(this);
            item.setText(labels[i]);
            item.setTextColor(BuddyTheme.text(this));
            item.setTextSize(13.5f);
            item.setTypeface(BuddyTheme.sans(this));
            item.setPadding(14 * dp, 11 * dp, 14 * dp, 11 * dp);
            item.setBackgroundResource(android.R.drawable.list_selector_background);
            item.setOnClickListener(v -> actions[idx].run());
            box.addView(item, new LinearLayout.LayoutParams(-1, -2));
        }
        try {
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    overlayWindowType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            DisplayMetrics dm = getResources().getDisplayMetrics();
            lp.x = Math.max(8 * dp, Math.min(dm.widthPixels - 230 * dp, bubbleParams.x));
            lp.y = Math.max(40 * dp, Math.min(dm.heightPixels - 320 * dp, bubbleParams.y + 60 * dp));
            box.setScaleX(0.86f);
            box.setScaleY(0.86f);
            box.setAlpha(0f);
            wm.addView(box, lp);
            box.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(150).start();
            box.postDelayed(dismiss, 6000);
        } catch (Throwable ignored) { }
    }

    private void showModelPicker() {
        if (wm == null || bubbleRoot == null) return;
        boolean ar = AppLocale.isArabic(this);
        final int dp = BuddyTheme.dp(this, 1);
        String selectedSetting = Stores.setting(this, "bubble_provider_id");
        final String current = selectedSetting == null || selectedSetting.isEmpty() ? "auto" : selectedSetting;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(BuddyTheme.round(BuddyTheme.withAlpha(BuddyTheme.bg(this), 248),
                BuddyTheme.border(this), 20 * dp, dp));
        box.setPadding(12 * dp, 10 * dp, 12 * dp, 8 * dp);
        box.setElevation(18 * dp);

        TextView title = new TextView(this);
        title.setText(ar ? "🧠 اختر النموذج للفقاعة" : "🧠 Choose the bubble model");
        title.setTextColor(BuddyTheme.text(this));
        title.setTextSize(15f);
        title.setTypeface(BuddyTheme.sans(this), android.graphics.Typeface.BOLD);
        title.setPadding(8 * dp, 7 * dp, 8 * dp, 9 * dp);
        box.addView(title, new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(this);
        LinearLayout options = new LinearLayout(this);
        options.setOrientation(LinearLayout.VERTICAL);
        addModelOption(options, box, "auto", ar ? "⚡ تلقائي · عقل HEROES" : "⚡ Auto · HEROES brain", current, dp);
        try {
            Stores.ensureRecommendedFreeProviders(this);
            for (Provider p : Stores.providers(this)) {
                if (p == null || p.id == null || p.id.trim().isEmpty() || !p.enabled) continue;
                boolean ready = p.noKeyNeeded || (p.key != null && !p.key.trim().isEmpty());
                if (!ready) continue;
                String label = (p.name == null || p.name.trim().isEmpty() ? "Model" : p.name.trim());
                if (p.model != null && !p.model.trim().isEmpty()) label += " · " + p.model.trim();
                addModelOption(options, box, p.id, "✦ " + label, current, dp);
            }
        } catch (Throwable ignored) { }
        scroll.addView(options);
        box.addView(scroll, new LinearLayout.LayoutParams(-1, 330 * dp));

        try {
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    overlayWindowType(), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            DisplayMetrics dm = getResources().getDisplayMetrics();
            lp.x = Math.max(8 * dp, Math.min(dm.widthPixels - 285 * dp, bubbleParams.x - 200 * dp));
            lp.y = Math.max(32 * dp, Math.min(dm.heightPixels - 390 * dp, bubbleParams.y + 48 * dp));
            box.setScaleX(0.92f);
            box.setScaleY(0.92f);
            box.setAlpha(0f);
            wm.addView(box, lp);
            box.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(160).start();
            box.postDelayed(() -> { try { wm.removeView(box); } catch (Throwable ignored) { } }, 15000);
        } catch (Throwable ignored) { }
    }

    private void addModelOption(LinearLayout parent, LinearLayout box, String id, String label,
                                String selected, int dp) {
        TextView item = new TextView(this);
        item.setText(label + (id.equals(selected) ? "   ✓" : ""));
        item.setTextColor(BuddyTheme.text(this));
        item.setTextSize(13.5f);
        item.setTypeface(BuddyTheme.sans(this));
        item.setPadding(14 * dp, 10 * dp, 14 * dp, 10 * dp);
        item.setBackgroundResource(android.R.drawable.list_selector_background);
        item.setOnClickListener(v -> {
            try { wm.removeView(box); } catch (Throwable ignored) { }
            Stores.setSetting(this, "bubble_provider_id", id);
            String shown = label.replace("⚡ ", "").replace("✦ ", "");
            Toast.makeText(this, (AppLocale.isArabic(this) ? "نموذج الفقاعة: " : "Bubble model: ") + shown,
                    Toast.LENGTH_SHORT).show();
        });
        parent.addView(item, new LinearLayout.LayoutParams(-1, -2));
    }

    private Provider resolveBubbleProvider() {
        String id = Stores.setting(this, "bubble_provider_id");
        if (id == null || id.isEmpty() || "auto".equals(id)) return null;
        try {
            for (Provider p : Stores.providers(this)) {
                if (p != null && id.equals(p.id) && p.enabled
                        && (p.noKeyNeeded || (p.key != null && !p.key.trim().isEmpty()))) return p;
            }
        } catch (Throwable ignored) { }
        return null;
    }

    private void restoreBubblePet() {
        String id = Stores.setting(this, "bubble_pet_id");
        if (isBubblePet(id)) {
            bubblePetId = id;
            setBubblePetFace("idle");
        } else {
            // Mahdi is the branded default; users can still choose any of the existing pets.
            bubblePetId = "mahdi";
            setBubblePetFace("idle");
        }
    }

    private static boolean isBubblePet(String id) {
        if (id == null) return false;
        for (String pet : BUBBLE_PETS) if (pet.equals(id)) return true;
        return false;
    }

    private void showPetMenu() {
        if (wm == null || bubbleRoot == null) return;
        boolean ar = AppLocale.isArabic(this);
        int dp = BuddyTheme.dp(this, 1);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(BuddyTheme.round(BuddyTheme.withAlpha(BuddyTheme.bg(this), 246),
                BuddyTheme.border(this), 20 * dp, dp));
        box.setPadding(12 * dp, 10 * dp, 12 * dp, 8 * dp);
        box.setElevation(18 * dp);

        TextView title = new TextView(this);
        title.setText(ar ? "🐾 اختر رفيق الفقاعة" : "🐾 Choose a bubble companion");
        title.setTextColor(BuddyTheme.text(this));
        title.setTextSize(15f);
        title.setTypeface(BuddyTheme.sans(this), android.graphics.Typeface.BOLD);
        title.setPadding(8 * dp, 7 * dp, 8 * dp, 9 * dp);
        box.addView(title, new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(this);
        LinearLayout options = new LinearLayout(this);
        options.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < BUBBLE_PETS.length; i++) {
            final String id = BUBBLE_PETS[i];
            TextView item = new TextView(this);
            item.setText(BUBBLE_PET_EMOJI[i] + "  " + BUBBLE_PET_NAMES[i]
                    + (id.equals(bubblePetId) ? "   ✓" : ""));
            item.setTextColor(BuddyTheme.text(this));
            item.setTextSize(14f);
            item.setTypeface(BuddyTheme.sans(this));
            item.setPadding(14 * dp, 10 * dp, 14 * dp, 10 * dp);
            item.setBackgroundResource(android.R.drawable.list_selector_background);
            item.setOnClickListener(v -> {
                try { wm.removeView(box); } catch (Throwable ignored) { }
                chooseBubblePet(id);
            });
            options.addView(item, new LinearLayout.LayoutParams(-1, -2));
        }
        TextView reset = new TextView(this);
        reset.setText(ar ? "🙂  استخدام الوجه الافتراضي" : "🙂  Use the default face");
        reset.setTextColor(BuddyTheme.text(this));
        reset.setTextSize(14f);
        reset.setTypeface(BuddyTheme.sans(this));
        reset.setPadding(14 * dp, 10 * dp, 14 * dp, 10 * dp);
        reset.setBackgroundResource(android.R.drawable.list_selector_background);
        reset.setOnClickListener(v -> {
            try { wm.removeView(box); } catch (Throwable ignored) { }
            chooseBubblePet("");
        });
        options.addView(reset, new LinearLayout.LayoutParams(-1, -2));
        scroll.addView(options);
        box.addView(scroll, new LinearLayout.LayoutParams(-1, 320 * dp));

        TextView credit = new TextView(this);
        credit.setText("AntiGem pet packs · CC BY 4.0");
        credit.setTextColor(BuddyTheme.withAlpha(BuddyTheme.text(this), 170));
        credit.setTextSize(10.5f);
        credit.setPadding(8 * dp, 6 * dp, 8 * dp, 2 * dp);
        box.addView(credit, new LinearLayout.LayoutParams(-1, -2));

        try {
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    overlayWindowType(), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            DisplayMetrics dm = getResources().getDisplayMetrics();
            lp.x = Math.max(8 * dp, Math.min(dm.widthPixels - 280 * dp, bubbleParams.x));
            lp.y = Math.max(32 * dp, Math.min(dm.heightPixels - 470 * dp, bubbleParams.y + 48 * dp));
            box.setScaleX(0.9f);
            box.setScaleY(0.9f);
            box.setAlpha(0f);
            wm.addView(box, lp);
            box.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(170).start();
            box.postDelayed(() -> { try { wm.removeView(box); } catch (Throwable ignored) { } }, 12000);
        } catch (Throwable ignored) { }
    }

    private void chooseBubblePet(String id) {
        if (!id.isEmpty() && !isBubblePet(id)) return;
        bubblePetId = id;
        bubblePetGeneration++;
        synchronized (bubblePetBitmaps) { bubblePetBitmaps.clear(); }
        Stores.setSetting(this, "bubble_pet_id", id);
        if (id.isEmpty()) {
            if (bubbleFace != null) bubbleFace.setImageResource(R.drawable.bubble_face);
            Toast.makeText(this, AppLocale.isArabic(this) ? "تمت استعادة الوجه الافتراضي" : "Default face restored",
                    Toast.LENGTH_SHORT).show();
        } else {
            if (bubbleFace != null) bubbleFace.setImageResource(R.drawable.bubble_face);
            setBubblePetFace("idle");
            String toast = "mahdi".equals(id)
                    ? (AppLocale.isArabic(this) ? "تم تفعيل رفيق مهدي 💻" : "Mahdi companion activated 💻")
                    : (AppLocale.isArabic(this) ? "جارٍ تجهيز الرفيق…" : "Preparing companion…");
            Toast.makeText(this, toast,
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void setBubblePetFace(String state) {
        final String id = bubblePetId;
        if (!isBubblePet(id) || bubbleFace == null) return;
        final String wantedState = isBubblePetState(state) ? state : "idle";
        final int generation = bubblePetGeneration;
        if ("mahdi".equals(id)) {
            bubbleFace.animate().cancel();
            bubbleFace.setImageResource(R.mipmap.ic_mahdi_foreground);
            bubbleFace.setAlpha(0.92f);
            bubbleFace.setScaleX(0.92f);
            bubbleFace.setScaleY(0.92f);
            bubbleFace.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration("thinking".equals(wantedState) || "working".equals(wantedState) ? 240L : 170L)
                    .setInterpolator(new DecelerateInterpolator()).start();
            return;
        }
        final String cacheKey = id + ":" + wantedState;
        Bitmap cached;
        synchronized (bubblePetBitmaps) { cached = bubblePetBitmaps.get(cacheKey); }
        if (cached != null) {
            bubbleFace.setImageBitmap(cached);
            return;
        }
        try {
            executor.execute(() -> {
                try {
                    File dir = new File(getFilesDir(), "heroes-pets/" + id);
                    extractBubblePetStates(id, dir);
                    File image = new File(dir, wantedState + ".png");
                    if (!image.isFile()) image = new File(dir, "idle.png");
                    BitmapFactory.Options options = new BitmapFactory.Options();
                    options.inSampleSize = 4;
                    Bitmap decoded = BitmapFactory.decodeFile(image.getAbsolutePath(), options);
                    if (decoded == null) return;
                    synchronized (bubblePetBitmaps) {
                        if (bubblePetBitmaps.size() >= 12) bubblePetBitmaps.clear();
                        bubblePetBitmaps.put(cacheKey, decoded);
                    }
                    main.post(() -> {
                        if (bubbleFace != null && bubblePetGeneration == generation && id.equals(bubblePetId)) {
                            bubbleFace.setImageBitmap(decoded);
                        }
                    });
                } catch (Throwable ignored) { }
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) { }
    }

    private static boolean isBubblePetState(String state) {
        for (String candidate : BUBBLE_PET_STATES) if (candidate.equals(state)) return true;
        return false;
    }

    private void extractBubblePetStates(String id, File dir) throws Exception {
        boolean complete = true;
        for (String state : BUBBLE_PET_STATES) {
            if (!new File(dir, state + ".png").isFile()) { complete = false; break; }
        }
        if (complete) return;
        if (!dir.isDirectory() && !dir.mkdirs()) throw new java.io.IOException("Cannot create pet folder");
        String prefix = "antigem_pets_assets/pets/" + id + "/pack/";
        try (InputStream asset = getAssets().open("repos/antigem-ecosystem-bundle.tar.xz");
             XZCompressorInputStream xz = new XZCompressorInputStream(asset);
             TarArchiveInputStream tar = new TarArchiveInputStream(xz)) {
            TarArchiveEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = tar.getNextTarEntry()) != null) {
                String name = entry.getName();
                if (!entry.isFile() || name == null || !name.startsWith(prefix)) continue;
                String fileName = name.substring(prefix.length());
                if (fileName.contains("/") || !fileName.endsWith(".png")) continue;
                String state = fileName.substring(0, fileName.length() - 4);
                if (!isBubblePetState(state) || entry.getSize() > 1024 * 1024) continue;
                try (FileOutputStream output = new FileOutputStream(new File(dir, fileName))) {
                    int n;
                    while ((n = tar.read(buffer)) > 0) output.write(buffer, 0, n);
                }
            }
        }
    }

    private void updatePill(String text, boolean active) {
        if (progressRing != null) progressRing.setActive(active);
        if (bubbleStatusPill != null) bubbleStatusPill.setVisibility(View.GONE);   // مفيش كلام جنب الفقاعة
        if (bubbleFace == null) return;
        if (active && !BuddyAccessibilityService.isPaused()) {
            if (isBubblePet(bubblePetId)) setBubblePetFace("thinking");
            startFaceCycle();          // تعابير متغيّرة أثناء الشغل
        } else {
            stopFaceCycle();           // يرجع لشكله الطبيعي عند الانتهاء
            if (isBubblePet(bubblePetId)) {
                setBubblePetFace(BuddyAccessibilityService.isPaused() ? "sleeping" : "idle");
            } else {
                bubbleFace.setImageResource(BuddyAccessibilityService.isPaused()
                        ? R.drawable.bubble_face_paused
                        : R.drawable.bubble_face);
            }
        }
    }


    // ===== تنفّس غاضب + تعابير متحركة =====
    private Runnable rageBreath;
    private Runnable dragFaces;
    private static final int[] RAGE_FACES = {
            R.drawable.bubble_face_sad,
            
    };

    /** نبض «تنفّس غاضب»: يكبر ويصغر بسرعة مع اهتزاز خفيف. */
    private void startRageBreath() {
        stopRageBreath();
        rageBreath = new Runnable() {
            private boolean big = false;
            @Override public void run() {
                try {
                    if (bubbleFace == null) return;
                    big = !big;
                    float s = big ? 1.16f : 1.0f;
                    bubbleFace.animate().scaleX(s).scaleY(s)
                            .setDuration(big ? 320 : 420)
                            .setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator())
                            .start();
                } catch (Throwable ignored) { }
                try { main.postDelayed(this, big ? 340 : 440); } catch (Throwable ignored) { }
            }
        };
        main.post(rageBreath);
    }

    private void stopRageBreath() {
        if (rageBreath != null) {
            try { main.removeCallbacks(rageBreath); } catch (Throwable ignored) { }
            rageBreath = null;
        }
    }

    /** تعابير تتغيّر بسرعة أثناء سحب الفقاعة. */
    private void startDragFaces() {
        stopDragFaces();
        dragFaces = new Runnable() {
            private int i = 0;
            @Override public void run() {
                try {
                    if (bubbleFace != null) {
                        if (isBubblePet(bubblePetId)) setBubblePetFace("drag");
                        else bubbleFace.setImageResource(RAGE_FACES[i % RAGE_FACES.length]);
                        i++;
                    }
                } catch (Throwable ignored) { }
                try { main.postDelayed(this, 200); } catch (Throwable ignored) { }
            }
        };
        main.post(dragFaces);
    }

    private void stopDragFaces() {
        if (dragFaces != null) {
            try { main.removeCallbacks(dragFaces); } catch (Throwable ignored) { }
            dragFaces = null;
        }
    }

    private static final int[] WORK_FACES = {
            R.drawable.bubble_face_thinking,
            R.drawable.bubble_face_laugh,
            R.drawable.bubble_face_wink,
            R.drawable.bubble_face_focus,
            R.drawable.bubble_face_brace,
            R.drawable.bubble_face_sleep
    };
    private Runnable faceCycler;
    private int faceIdx = 0;

    /** يبدّل تعبير الوجه كل 850ms أثناء العمل: تفكير · ضحك · غمزة · حاجب مرفوع. */
    private void startFaceCycle() {
        if (faceCycler != null) return;
        faceCycler = new Runnable() {
            @Override public void run() {
                if (bubbleFace == null || faceCycler == null) return;
                try {
                    int faceRes = WORK_FACES[faceIdx % WORK_FACES.length];
                    if (isBubblePet(bubblePetId)) {
                        setBubblePetFace(faceIdx % 2 == 0 ? "thinking" : "working");
                    } else {
                        bubbleFace.setImageResource(faceRes);
                        try {
                            if (tearView != null) {
                                if (faceRes == R.drawable.bubble_face_sad) tearView.start();
                                else tearView.stop();
                            }
                        } catch (Throwable ignored) { }
                    }
                    faceIdx++;
                } catch (Throwable ignored) { }
                main.postDelayed(this, 700);
            }
        };
        main.postDelayed(faceCycler, 0);
    }

    private void stopFaceCycle() {
        if (faceCycler != null) {
            main.removeCallbacks(faceCycler);
            faceCycler = null;
        }
        faceIdx = 0;
    }

    /** ينسخ آخر رد من المساعد إلى الحافظة. */
    private void copyLastAnswer() {
        try {
            String txt = Stores.setting(this, "bubble_last_answer");
            if (txt == null || txt.trim().isEmpty()) {
                android.widget.Toast.makeText(this, "مفيش رد لنسخه بعد", android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            android.content.ClipboardManager cm =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm == null) return;
            cm.setPrimaryClip(android.content.ClipData.newPlainText("HEROES", txt));
            android.widget.Toast.makeText(this, "تم نسخ آخر رد ✓", android.widget.Toast.LENGTH_SHORT).show();
            // نبضة تأكيد
            if (bubbleFace != null) {
                bubbleFace.animate().scaleX(1.18f).scaleY(1.18f).setDuration(110)
                        .withEndAction(new Runnable() {
                            @Override public void run() {
                                try { bubbleFace.animate().scaleX(1f).scaleY(1f).setDuration(110).start(); } catch (Throwable ignored) { }
                            }
                        }).start();
            }
        } catch (Throwable ignored) { }
    }

    private void expandSheet() {
        if (wm == null) return;
        if (sheetRoot != null) {
            // v52: the sheet is only minimized — restore it as-is, conversation fully intact.
            minimized = false;
            expanded = true;
            sheetRoot.setVisibility(View.VISIBLE);
            sheetRoot.setAlpha(0f);
            sheetRoot.setScaleX(0.88f);
            sheetRoot.setScaleY(0.88f);
            sheetRoot.animate().alpha(bubbleAlpha).scaleX(1f).scaleY(1f)
                    .setDuration(190).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            try {
                sheetParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                sheetParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
                wm.updateViewLayout(sheetRoot, sheetParams);
            } catch (Throwable ignored) { }
            return;
        }
        if (expanded) return;
        expanded = true;
        minimized = false;
        if (bubbleRoot != null) bubbleRoot.setVisibility(View.GONE);

        int dp = BuddyTheme.dp(this, 1);
        DisplayMetrics dm = getResources().getDisplayMetrics();

        // Outer translucent card frame matching screenshots #1–#3
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(BuddyTheme.round(
                BuddyTheme.withAlpha(BuddyTheme.bg(this), 245),
                BuddyTheme.border(this), 24 * dp, dp));
        card.setElevation(18 * dp);

        // Top Buddy sheet header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(14 * dp, 12 * dp, 12 * dp, 10 * dp);

        ImageView miniFace = new ImageView(this);
        miniFace.setImageResource("mahdi".equals(bubblePetId)
                ? R.mipmap.ic_mahdi_foreground : R.drawable.bubble_face);
        miniFace.setBackground(BuddyTheme.round(BuddyTheme.accent(this), 0, 999 * dp, 0));
        miniFace.setPadding(4 * dp, 4 * dp, 4 * dp, 4 * dp);
        header.addView(miniFace, new LinearLayout.LayoutParams(26 * dp, 26 * dp));

        titleView = new TextView(this);
        titleView.setText("Heroes All · هيروس الكل");
        titleView.setTextColor(BuddyTheme.text(this));
        titleView.setTextSize(14.5f);
        titleView.setTypeface(BuddyTheme.sans(this), android.graphics.Typeface.BOLD);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
        tlp.leftMargin = 10 * dp;
        header.addView(titleView, tlp);

        // Red circular Stop button (visible while running — screenshot #1/#2)
        TextView stopTv = new TextView(this);
        stopTv.setText("■");
        stopTv.setTextColor(Color.WHITE);
        stopTv.setTextSize(11f);
        stopTv.setGravity(Gravity.CENTER);
        stopTv.setBackground(BuddyTheme.round(0xFFE0524C, 0, 999 * dp, 0));
        stopTv.setVisibility(View.GONE);
        stopTv.setOnClickListener(v -> {
            BuddyAccessibilityService.takeBackControl();
            addStepLine("· ✕ Stopped — you have control");
            stopBtn.setVisibility(View.GONE);
            sheetThinking.stop();
        });
        stopBtn = stopTv;
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(30 * dp, 30 * dp);
        slp.rightMargin = 6 * dp;
        header.addView(stopTv, slp);

        // Open full app pill
        TextView fullBtn = pillIcon("↗");
        fullBtn.setOnClickListener(v -> {
            collapseSheet();
            Intent i = new Intent(this, ConsoleActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
        });
        header.addView(fullBtn, iconLp(dp));

        // + New chat pill
        TextView newBtn = pillIcon("+");
        newBtn.setOnClickListener(v -> {
            bubbleChatId = Stores.newChatId();
            currentChatIdRef = null;
            saveActiveBubbleChatId(bubbleChatId);
            synchronized (contextLog) { contextLog.clear(); }
            persistLog();
            reloadForChat(bubbleChatId);
        });
        header.addView(newBtn, iconLp(dp));

        // × Collapse to bubble pill
        TextView closeBtn = pillIcon("×");
        closeBtn.setOnClickListener(v -> collapseSheet());
        // v77.8: زر الإغلاق بنفس حجم الفقاعة وتأثيرها
        int bubbleSz = 56 * dp;
        closeBtn.setTextSize(20f);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setBackground(BuddyTheme.round(BuddyTheme.surface2(this), BuddyTheme.border(this), 999 * dp, dp));
        closeBtn.setElevation(10 * dp);
        closeBtn.setOnTouchListener((v, e) -> {
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).start();
            else if (e.getAction() == android.view.MotionEvent.ACTION_UP
                    || e.getAction() == android.view.MotionEvent.ACTION_CANCEL) v.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            return false;
        });
        LinearLayout.LayoutParams clp2 = new LinearLayout.LayoutParams(bubbleSz, bubbleSz);
        clp2.leftMargin = 6 * dp;
        header.addView(closeBtn, clp2);

        card.addView(header);

        View div = new View(this);
        div.setBackgroundColor(BuddyTheme.border(this));
        card.addView(div, new LinearLayout.LayoutParams(-1, dp));

        // Scrollable conversation log
        chatScroll = new ScrollView(this);
        chatScroll.setVerticalScrollBarEnabled(false);
        chatContainer = new LinearLayout(this);
        chatContainer.setOrientation(LinearLayout.VERTICAL);
        chatContainer.setPadding(12 * dp, 12 * dp, 12 * dp, 12 * dp);
        chatScroll.addView(chatContainer, new FrameLayout.LayoutParams(-1, -2));
        card.addView(chatScroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        reloadForChat(bubbleChatId);

        // 60fps ThinkingView with sculpted "M" shatter/reassemble + color-cycling "Thinking"
        sheetThinking = new ThinkingView(this);
        sheetThinking.setCompact(true);
        sheetThinking.setVisibility(View.GONE);
        card.addView(sheetThinking, new LinearLayout.LayoutParams(-1, 46 * dp));

        // Prominent "NEEDS YOUR OK" Approval Card (matches screenshot #2!)
        approvalBox = new LinearLayout(this);
        approvalBox.setOrientation(LinearLayout.VERTICAL);
        approvalBox.setPadding(14 * dp, 12 * dp, 14 * dp, 12 * dp);
        approvalBox.setBackground(BuddyTheme.round(0xFF12141C, 0xFF2E405E, 18 * dp, (int) (1.3f * dp)));
        approvalBox.setVisibility(View.GONE);

        TextView badge = new TextView(this);
        badge.setText(AppLocale.t(this, "NEEDS YOUR OK", "يتطلب موافقتك"));
        badge.setTextColor(BuddyTheme.approveBlue(this));
        badge.setTextSize(10.5f);
        badge.setLetterSpacing(0.10f);
        badge.setTypeface(BuddyTheme.sans(this), android.graphics.Typeface.BOLD);
        approvalBox.addView(badge);

        approvalTitle = new TextView(this);
        approvalTitle.setTextColor(BuddyTheme.text(this));
        approvalTitle.setTextSize(14.5f);
        approvalTitle.setTypeface(BuddyTheme.sans(this), android.graphics.Typeface.BOLD);
        approvalTitle.setPadding(0, 4 * dp, 0, 2 * dp);
        approvalBox.addView(approvalTitle);

        approvalDetail = new TextView(this);
        approvalDetail.setTextColor(BuddyTheme.textDim(this));
        approvalDetail.setTextSize(12.5f);
        approvalDetail.setTypeface(BuddyTheme.mono(this));
        approvalDetail.setPadding(0, 0, 0, 8 * dp);
        approvalBox.addView(approvalDetail);

        approvalEdit = new EditText(this);
        approvalEdit.setTextColor(BuddyTheme.text(this));
        approvalEdit.setHintTextColor(BuddyTheme.textFaint(this));
        approvalEdit.setTextSize(13f);
        approvalEdit.setPadding(10 * dp, 8 * dp, 10 * dp, 8 * dp);
        approvalEdit.setBackground(BuddyTheme.round(BuddyTheme.surface2(this), BuddyTheme.border(this), 10 * dp, dp));
        approvalEdit.setVisibility(View.GONE);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-1, -2);
        elp.bottomMargin = 8 * dp;
        approvalBox.addView(approvalEdit, elp);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);

        approvalDeny = new TextView(this);
        approvalDeny.setText(AppLocale.t(this, "Deny", "رفض"));
        approvalDeny.setTextColor(0xFFF09990);
        approvalDeny.setTextSize(13f);
        approvalDeny.setTypeface(BuddyTheme.sans(this), android.graphics.Typeface.BOLD);
        approvalDeny.setGravity(Gravity.CENTER);
        approvalDeny.setBackground(BuddyTheme.round(0xFF2E1D1B, 0xFF4B2C28, 999 * dp, dp));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, 40 * dp, 1f);
        dlp.rightMargin = 6 * dp;
        btnRow.addView(approvalDeny, dlp);

        approvalChange = new TextView(this);
        approvalChange.setText(AppLocale.t(this, "Change", "تعديل"));
        approvalChange.setTextColor(BuddyTheme.text(this));
        approvalChange.setTextSize(12.5f);
        approvalChange.setGravity(Gravity.CENTER);
        approvalChange.setBackground(BuddyTheme.round(BuddyTheme.surface2(this), BuddyTheme.border(this), 999 * dp, dp));
        approvalChange.setVisibility(View.GONE);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, 40 * dp, 0.9f);
        clp.rightMargin = 6 * dp;
        btnRow.addView(approvalChange, clp);

        approvalApprove = new TextView(this);
        approvalApprove.setText(AppLocale.t(this, "Approve", "موافقة"));
        approvalApprove.setTextColor(Color.WHITE);
        approvalApprove.setTextSize(13f);
        approvalApprove.setTypeface(BuddyTheme.sans(this), android.graphics.Typeface.BOLD);
        approvalApprove.setGravity(Gravity.CENTER);
        approvalApprove.setBackground(BuddyTheme.round(BuddyTheme.approveBlue(this), 0, 999 * dp, 0));
        btnRow.addView(approvalApprove, new LinearLayout.LayoutParams(0, 40 * dp, 1.15f));

        approvalBox.addView(btnRow);
        LinearLayout.LayoutParams abLp = new LinearLayout.LayoutParams(-1, -2);
        abLp.setMargins(12 * dp, 4 * dp, 12 * dp, 8 * dp);
        card.addView(approvalBox, abLp);

        // Quick action chips inside overlay
        LinearLayout quick = new LinearLayout(this);
        quick.setOrientation(LinearLayout.HORIZONTAL);
        quick.setPadding(12 * dp, 2 * dp, 12 * dp, 6 * dp);
        android.widget.HorizontalScrollView quickScroll = new android.widget.HorizontalScrollView(this);
        quickScroll.setHorizontalScrollBarEnabled(false);
        quick.setHorizontalScrollBarEnabled(false);
        quick.addView(quickChip(AppLocale.t(this, "👁 Read screen", "👁 قراءة الشاشة"), () -> sendPrompt("Read what is on my screen right now and summarize it.")));
        quick.addView(quickChip(AppLocale.t(this, "🔔 Notifs", "🔔 الإشعارات"), () -> sendPrompt("Check my recent notifications.")));
        quick.addView(quickChip(AppLocale.t(this, "📋 Paste", "📋 لصق"), this::pasteIntoInput));
        quick.addView(quickChip(AppLocale.t(this, "🕘 History", "🕘 السجل"), this::showBubbleHistory));
        quick.addView(quickChip(AppLocale.t(this, "🧹 Clear", "🧹 تفريغ"), this::clearBubbleChat));
        quick.addView(quickChip(AppLocale.t(this, "⬇ Hide", "⬇ إخفاء"), this::minimizeSheet));
        quickScroll.addView(quick);
        card.addView(quickScroll, new LinearLayout.LayoutParams(-1, -2));

        // Image/file thumbnail strip stays inside the floating conversation sheet.
        bubbleAttachmentPreview = new LinearLayout(this);
        bubbleAttachmentPreview.setOrientation(LinearLayout.HORIZONTAL);
        bubbleAttachmentPreview.setGravity(Gravity.CENTER_VERTICAL);
        bubbleAttachmentPreview.setPadding(8 * dp, 6 * dp, 6 * dp, 6 * dp);
        bubbleAttachmentPreview.setBackground(BuddyTheme.round(BuddyTheme.surface2(this),
                BuddyTheme.border(this), 16 * dp, dp));
        bubbleAttachmentPreview.setVisibility(View.GONE);
        bubbleAttachmentThumb = new ImageView(this);
        bubbleAttachmentThumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bubbleAttachmentThumb.setImageResource(android.R.drawable.ic_menu_gallery);
        bubbleAttachmentThumb.setBackground(BuddyTheme.round(BuddyTheme.withAlpha(BuddyTheme.accent(this), 40),
                BuddyTheme.border(this), 10 * dp, dp));
        bubbleAttachmentThumb.setClipToOutline(true);
        bubbleAttachmentPreview.addView(bubbleAttachmentThumb,
                new LinearLayout.LayoutParams(48 * dp, 48 * dp));
        bubbleAttachmentLabel = new TextView(this);
        bubbleAttachmentLabel.setTextColor(BuddyTheme.text(this));
        bubbleAttachmentLabel.setTextSize(11.5f);
        bubbleAttachmentLabel.setTypeface(BuddyTheme.sans(this), android.graphics.Typeface.BOLD);
        bubbleAttachmentLabel.setMaxLines(2);
        bubbleAttachmentLabel.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams attachLabelLp = new LinearLayout.LayoutParams(0, -2, 1f);
        attachLabelLp.leftMargin = 9 * dp;
        attachLabelLp.rightMargin = 5 * dp;
        bubbleAttachmentPreview.addView(bubbleAttachmentLabel, attachLabelLp);
        TextView removeAttachment = new TextView(this);
        removeAttachment.setText("×");
        removeAttachment.setTextColor(BuddyTheme.textDim(this));
        removeAttachment.setTextSize(19f);
        removeAttachment.setGravity(Gravity.CENTER);
        removeAttachment.setBackground(BuddyTheme.round(BuddyTheme.surface(this),
                BuddyTheme.border(this), 999 * dp, dp));
        removeAttachment.setContentDescription("إزالة المرفق");
        removeAttachment.setOnClickListener(v -> clearBubbleAttachmentPreview());
        bubbleAttachmentPreview.addView(removeAttachment,
                new LinearLayout.LayoutParams(34 * dp, 34 * dp));
        LinearLayout.LayoutParams attachPreviewLp = new LinearLayout.LayoutParams(-1, -2);
        attachPreviewLp.setMargins(12 * dp, 3 * dp, 12 * dp, 7 * dp);
        card.addView(bubbleAttachmentPreview, attachPreviewLp);
        if (!bubbleAttachmentName.isEmpty()) showBubbleAttachmentPreview(bubbleAttachmentName, bubbleAttachmentUri);

        // Bottom composer pill matching Buddy screenshots
        LinearLayout composer = new LinearLayout(this);
        composer.setOrientation(LinearLayout.HORIZONTAL);
        composer.setGravity(Gravity.CENTER_VERTICAL);
        composer.setPadding(10 * dp, 6 * dp, 6 * dp, 6 * dp);
        composer.setBackground(BuddyTheme.round(BuddyTheme.surface(this), BuddyTheme.border(this), 26 * dp, dp));

        inputEdit = new EditText(this);
        inputEdit.setHint(AppLocale.t(this, "Ask Heroes All…", "اسأل \u2066Heroes All\u2069…"));
        inputEdit.setHintTextColor(BuddyTheme.textFaint(this));
        inputEdit.setTextColor(BuddyTheme.text(this));
        inputEdit.setTextSize(14f);
        inputEdit.setBackgroundColor(Color.TRANSPARENT);
        inputEdit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        inputEdit.setMaxLines(4);
        inputEdit.setPadding(6 * dp, 6 * dp, 6 * dp, 6 * dp);
        composer.addView(inputEdit, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView attachBtn = new TextView(this);
        attachBtn.setText("📎");
        attachBtn.setTextSize(15f);
        attachBtn.setGravity(Gravity.CENTER);
        attachBtn.setBackground(BuddyTheme.round(BuddyTheme.surface2(this), BuddyTheme.border(this), 999 * dp, dp));
        attachBtn.setOnClickListener(v -> attachInBubble());
        LinearLayout.LayoutParams attLp = new LinearLayout.LayoutParams(34 * dp, 34 * dp);
        attLp.rightMargin = 4 * dp;
        composer.addView(attachBtn, attLp);

        TextView micBtn = new TextView(this);
        micBtn.setText("🎙");
        micBtn.setTextSize(16f);
        micBtn.setGravity(Gravity.CENTER);
        micBtn.setBackground(BuddyTheme.round(BuddyTheme.surface2(this), BuddyTheme.border(this), 999 * dp, dp));
        micBtn.setOnClickListener(v -> startBubbleVoice());
        LinearLayout.LayoutParams micLp = new LinearLayout.LayoutParams(34 * dp, 34 * dp);
        micLp.rightMargin = 4 * dp;
        composer.addView(micBtn, micLp);

        TextView sendBtn = new TextView(this);
        sendBtn.setText("↑");
        sendBtn.setTextColor(Color.WHITE);
        sendBtn.setTextSize(18f);
        sendBtn.setTypeface(TypefaceHelper.bold(this));
        sendBtn.setGravity(Gravity.CENTER);
        sendBtn.setBackground(BuddyTheme.round(BuddyTheme.approveBlue(this), 0, 999 * dp, 0));
        sendBtn.setOnClickListener(v -> {
            if (bubbleAttachmentProcessing) {
                Toast.makeText(this, AppLocale.t(this, "Preparing the image…", "جارٍ تجهيز الصورة…"),
                        Toast.LENGTH_SHORT).show();
                return;
            }
            String q = inputEdit.getText().toString().trim();
            if (!q.isEmpty()) {
                inputEdit.setText("");
                sendPrompt(q);
            }
        });
        composer.addView(sendBtn, new LinearLayout.LayoutParams(38 * dp, 38 * dp));

        LinearLayout.LayoutParams compLp = new LinearLayout.LayoutParams(-1, -2);
        compLp.setMargins(12 * dp, 0, 12 * dp, 12 * dp);
        card.addView(composer, compLp);
        int w = Math.min(dm.widthPixels - 24 * dp, BuddyTheme.dp(this, 440));
        int h = (int) (dm.heightPixels * 0.62f);
        sheetParams = new WindowManager.LayoutParams(
                w, h,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_DIM_BEHIND
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
        );
        sheetParams.dimAmount = 0.25f;
        sheetParams.gravity = Gravity.TOP | Gravity.LEFT;
        sheetParams.x = Math.max(0, (dm.widthPixels - w) / 2);
        sheetParams.y = 32 * dp;
        sheetParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;

        // v52: wrapper hosts the card + 8 free-resize handles (4 edges + 4 corners).
        FrameLayout wrap = new FrameLayout(this);
        wrap.addView(card, new FrameLayout.LayoutParams(-1, -1));
        addResizeHandles(wrap, dp, dm);
        sheetRoot = wrap;
        final float[] dragDown = new float[2];
        final int[] dragStart = new int[2];
        titleView.setContentDescription("Move floating panel");
        titleView.setOnTouchListener((v, e) -> {
            if (sheetRoot == null || sheetParams == null) return false;
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                dragDown[0] = e.getRawX(); dragDown[1] = e.getRawY();
                dragStart[0] = sheetParams.x; dragStart[1] = sheetParams.y;
                return true;
            }
            if (e.getAction() == MotionEvent.ACTION_MOVE) {
                DisplayMetrics bounds = getResources().getDisplayMetrics();
                sheetParams.x = Math.max(0, Math.min(Math.max(0, bounds.widthPixels - sheetParams.width), dragStart[0] + (int) (e.getRawX() - dragDown[0])));
                sheetParams.y = Math.max(0, Math.min(Math.max(0, bounds.heightPixels - sheetParams.height), dragStart[1] + (int) (e.getRawY() - dragDown[1])));
                try { wm.updateViewLayout(sheetRoot, sheetParams); } catch (RuntimeException ignored) {}
                return true;
            }
            return e.getAction() == MotionEvent.ACTION_UP;
        });
        try {
            wm.addView(sheetRoot, sheetParams);
            BuddyGuard.ApprovalRequest pending = BuddyGuard.getPending();
            if (pending != null) showApproval(pending);
        } catch (Throwable t) {
            expanded = false;
            if (bubbleRoot != null) bubbleRoot.setVisibility(View.VISIBLE);
        }
    }

    /**
     * v52: × and ⏸ now MINIMIZE instead of destroying the sheet. Every message, scroll
     * position, draft text and the running stream stay alive in memory; tapping the bubble
     * restores the exact same conversation instantly.
     */
    private void collapseSheet() {
        minimizeSheet();
    }

    private void minimizeSheet() {
        if (sheetRoot == null || wm == null) {
            expanded = false;
            if (bubbleRoot != null) bubbleRoot.setVisibility(View.VISIBLE);
            return;
        }
        minimized = true;
        expanded = false;
        try {
            sheetRoot.animate().alpha(0f).scaleX(0.9f).scaleY(0.9f).setDuration(140)
                    .withEndAction(() -> { try { sheetRoot.setVisibility(View.GONE); } catch (Throwable ignored) { } })
                    .start();
        } catch (Throwable ignored) { sheetRoot.setVisibility(View.GONE); }
        try {
            sheetParams.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            sheetParams.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            wm.updateViewLayout(sheetRoot, sheetParams);
        } catch (Throwable ignored) { }
        if (bubbleRoot != null) {
            bubbleRoot.setVisibility(View.VISIBLE);
            bubbleRoot.setAlpha(bubbleAlpha);
        }
    }

    /** v52: 8 free-resize handles — 4 edges + 4 corners — with safe min/max bounds. */
    private void addResizeHandles(FrameLayout wrap, int dp, DisplayMetrics dm) {
        int t = 12 * dp;
        int c = 26 * dp;
        int col = BuddyTheme.withAlpha(BuddyTheme.accent(this), 130);
        GradientDrawable edgeBg = new GradientDrawable();
        edgeBg.setColor(col);
        edgeBg.setCornerRadius(7 * dp);
        GradientDrawable cornerBg = new GradientDrawable();
        cornerBg.setColor(col);
        cornerBg.setCornerRadius(13 * dp);
        addResizeHandle(wrap, edgeBg, FrameLayout.LayoutParams.MATCH_PARENT, t, Gravity.TOP | Gravity.START, "n");
        addResizeHandle(wrap, edgeBg, FrameLayout.LayoutParams.MATCH_PARENT, t, Gravity.BOTTOM | Gravity.START, "s");
        addResizeHandle(wrap, edgeBg, t, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.START, "w");
        addResizeHandle(wrap, edgeBg, t, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END, "e");
        addResizeHandle(wrap, cornerBg, c, c, Gravity.TOP | Gravity.START, "nw");
        addResizeHandle(wrap, cornerBg, c, c, Gravity.TOP | Gravity.END, "ne");
        addResizeHandle(wrap, cornerBg, c, c, Gravity.BOTTOM | Gravity.START, "sw");
        addResizeHandle(wrap, cornerBg, c, c, Gravity.BOTTOM | Gravity.END, "se");
    }

    private void addResizeHandle(FrameLayout wrap, GradientDrawable bg, int w, int h,
                                 int gravity, final String mode) {
        int dp = BuddyTheme.dp(this, 1);
        View handle = new View(this);
        handle.setBackground(bg);
        handle.setContentDescription("Resize " + mode);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h, gravity);
        wrap.addView(handle, lp);
        final float[] down = new float[2];
        final int[] start = new int[4];
        final int minW = 260 * dp;
        final int minH = 320 * dp;
        handle.setOnTouchListener((v, e) -> {
            if (sheetRoot == null || sheetParams == null || wm == null) return false;
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    down[0] = e.getRawX();
                    down[1] = e.getRawY();
                    start[0] = sheetParams.x;
                    start[1] = sheetParams.y;
                    start[2] = sheetParams.width;
                    start[3] = sheetParams.height;
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    DisplayMetrics bounds = getResources().getDisplayMetrics();
                    int dx = (int) (e.getRawX() - down[0]);
                    int dy = (int) (e.getRawY() - down[1]);
                    int nx = start[0], ny = start[1], nw = start[2], nh = start[3];
                    if (mode.contains("e")) nw = Math.max(minW, start[2] + dx);
                    if (mode.contains("s")) nh = Math.max(minH, start[3] + dy);
                    if (mode.contains("w")) {
                        nx = Math.max(0, start[0] + dx);
                        nw = Math.max(minW, start[2] - (nx - start[0]));
                        if (nx + nw > bounds.widthPixels) nw = bounds.widthPixels - nx;
                    }
                    if (mode.contains("n")) {
                        ny = Math.max(0, start[1] + dy);
                        nh = Math.max(minH, start[3] - (ny - start[1]));
                        if (ny + nh > bounds.heightPixels) nh = bounds.heightPixels - ny;
                    }
                    if (mode.contains("e") && nx + nw > bounds.widthPixels) nw = bounds.widthPixels - nx;
                    if (mode.contains("s") && ny + nh > bounds.heightPixels) nh = bounds.heightPixels - ny;
                    sheetParams.x = nx;
                    sheetParams.y = ny;
                    sheetParams.width = nw;
                    sheetParams.height = nh;
                    try { wm.updateViewLayout(sheetRoot, sheetParams); } catch (RuntimeException ignored) { }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    return true;
            }
            return false;
        });
    }

    private void sendPrompt(String prompt) {
        BuddyAccessibilityService.setPaused(false);
        final String attachedUri = bubbleAttachmentUri;
        final String attachedName = bubbleAttachmentName;
        if (bubbleChatId == null || bubbleChatId.isEmpty()) {
            bubbleChatId = Stores.newChatId();
            saveActiveBubbleChatId(bubbleChatId);
        }
        final String runId = bubbleChatId;
        final List<String> runLog;
        synchronized (contextLog) {
            contextLog.add("User: " + prompt);
            runLog = new ArrayList<>(contextLog);
        }
        addUserBubble(prompt);
        if (attachedUri != null && !attachedUri.isEmpty()) addUserImageBubble(attachedName, attachedUri);
        clearBubbleAttachmentPreview();
        persistLog();
        persistBubbleChat(runId, runLog);
        stopBtn.setVisibility(View.VISIBLE);
        sheetThinking.start("Thinking");
        if (isBubbleChatActive(runId)) addAssistantBubble(AppLocale.t(this, "Writing the reply…", "يكتب الرد الآن…"));
        String ctx = String.join("\n", runLog.subList(Math.max(0, runLog.size() - 6), runLog.size()));
        final boolean fastChat = HeroesAllAgent.isChatMessage(prompt)
                && !HeroesAllAgent.looksLikeAgentTask(prompt);
        final String selectedMode = fastChat ? HeroesAllAgent.TEAM_CHAT : HeroesAllAgent.TEAM_SOLO;
        final StringBuilder streamed = new StringBuilder();
        final boolean[] streamFlushQueued = {false};
        final long[] lastStreamFlush = {0L};
        final Provider selectedProvider = resolveBubbleProvider();
        executor.execute(() -> HeroesAllAgent.run(this, selectedProvider, prompt, ctx, selectedMode,
                !fastChat, runId,
                new HeroesAllAgent.Callbacks() {
                    @Override public void onStep(String stepLine) {
                        main.post(() -> { if (isBubbleChatActive(runId)) addStepLine(stepLine); });
                    }
                    @Override public void onThinking(String statusLabel, String glyph) {
                        main.post(() -> {
                            if (!isBubbleChatActive(runId)) return;
                            if (sheetThinking != null) sheetThinking.start(statusLabel, glyph);
                            updatePill("Using your phone · " + statusLabel, true);
                        });
                    }
                    @Override public void onTeamUpdate(String member, String role, String colorHex, String snippet) {}
                    @Override public void onReset() {
                        synchronized (streamed) { streamed.setLength(0); }
                        main.post(() -> {
                            if (isBubbleChatActive(runId) && lastAssistantBubbleText != null) {
                                lastAssistantBubbleText.setText(AppLocale.t(FloatingBubbleService.this,
                                        "Trying another model…", "أجرّب نموذجًا آخر…"));
                            }
                        });
                    }
                    @Override public void onDelta(String chunk) {
                        if (chunk == null || chunk.isEmpty()) return;
                        synchronized (streamed) { streamed.append(chunk); }
                        long now = SystemClock.uptimeMillis();
                        if (streamFlushQueued[0] || now - lastStreamFlush[0] < 65L) return;
                        streamFlushQueued[0] = true;
                        main.post(() -> {
                            streamFlushQueued[0] = false;
                            lastStreamFlush[0] = SystemClock.uptimeMillis();
                            if (!isBubbleChatActive(runId) || lastAssistantBubbleText == null) return;
                            synchronized (streamed) {
                                if (streamed.length() > 0) lastAssistantBubbleText.setText(streamed.toString());
                            }
                        });
                    }
                    @Override public void onDone(String finalAnswer, List<String> steps) {
                        final String ans = (finalAnswer == null || finalAnswer.isEmpty()) ? "Done." : finalAnswer;
                        main.post(() -> {
                            runLog.add("Assistant: " + ans);
                            persistBubbleChat(runId, runLog);
                            if (isBubbleChatActive(runId)) {
                                synchronized (contextLog) {
                                    contextLog.clear();
                                    contextLog.addAll(runLog);
                                }
                                persistLog();
                                if (lastAssistantBubbleText != null) lastAssistantBubbleText.setText(ans);
                                lastAssistantText = ans;
                                if (sheetThinking != null) { sheetThinking.stopImmediate(); sheetThinking.setVisibility(View.GONE); }
                                if (stopBtn != null) stopBtn.setVisibility(View.GONE);
                                updatePill("", false);
                            }
                            notifyCompletion("تم إنجاز العمل", runId);
                        });
                    }
                    @Override public void onError(String message) {
                        main.post(() -> {
                            String failure = "⚠️ " + message;
                            runLog.add("Assistant: " + failure);
                            persistBubbleChat(runId, runLog);
                            if (isBubbleChatActive(runId)) {
                                synchronized (contextLog) {
                                    contextLog.clear();
                                    contextLog.addAll(runLog);
                                }
                                persistLog();
                                if (lastAssistantBubbleText != null) lastAssistantBubbleText.setText(failure);
                                lastAssistantText = failure;
                                if (sheetThinking != null) { sheetThinking.stopImmediate(); sheetThinking.setVisibility(View.GONE); }
                                if (stopBtn != null) stopBtn.setVisibility(View.GONE);
                                updatePill("", false);
                            }
                        });
                    }
                }));
    }

    private void addUserBubble(String text) {
        if (chatContainer == null) return;
        int dp = BuddyTheme.dp(this, 1);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.END);
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(BuddyTheme.text(this));
        tv.setTextSize(13.5f);
        tv.setTypeface(BuddyTheme.sans(this));
        tv.setPadding(12 * dp, 9 * dp, 12 * dp, 9 * dp);
        tv.setBackground(BuddyTheme.round(0xFF1A2B45, 0xFF284266, 16 * dp, dp));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = 38 * dp;
        lp.bottomMargin = 6 * dp;
        row.addView(tv, lp);
        chatContainer.addView(row);
        scrollBottom();
    }

    private void addAssistantBubble(String text) {
        if (chatContainer == null) return;
        int dp = BuddyTheme.dp(this, 1);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        TextView tv = new TextView(this);
        lastAssistantBubbleText = tv;
        tv.setText(text);
        tv.setTextColor(BuddyTheme.text(this));
        tv.setTextSize(13.5f);
        tv.setTypeface(BuddyTheme.sans(this));
        tv.setLineSpacing(2 * dp, 1.05f);
        tv.setPadding(12 * dp, 9 * dp, 12 * dp, 9 * dp);
        tv.setBackground(BuddyTheme.round(BuddyTheme.surface(this), BuddyTheme.border(this), 16 * dp, dp));
        tv.setTextIsSelectable(true);
        // ضغطة طويلة على الرسالة = نسخ فوري
        tv.setOnLongClickListener(v -> { copyBubble(tv.getText().toString()); return true; });
        box.addView(tv, new LinearLayout.LayoutParams(-2, -2));

        // زر نسخ بأيقونة أسفل الرسالة
        TextView copy = new TextView(this);
        copy.setText("📋 " + AppLocale.t(this, "Copy", "نسخ"));
        copy.setTextSize(11f);
        copy.setTextColor(BuddyTheme.accent(this));
        copy.setPadding(10 * dp, 4 * dp, 10 * dp, 4 * dp);
        copy.setBackground(BuddyTheme.round(BuddyTheme.withAlpha(BuddyTheme.accent(this), 26),
                BuddyTheme.withAlpha(BuddyTheme.accent(this), 90), 99 * dp, dp));
        copy.setOnClickListener(v -> copyBubble(tv.getText().toString()));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
        clp.leftMargin = 4 * dp;
        clp.topMargin = 3 * dp;
        box.addView(copy, clp);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = 20 * dp;
        lp.bottomMargin = 8 * dp;
        box.setAlpha(0f);
        box.setTranslationY(10 * dp);
        chatContainer.addView(box, lp);
        box.animate().alpha(1f).translationY(0f).setDuration(180)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        lastAssistantText = text;
        scrollBottom();
    }

    private String lastAssistantText = "";
    private TextView lastAssistantBubbleText;

    /** ينسخ نصًا إلى الحافظة ويُظهر تأكيدًا. */
    private void copyBubble(String text) {
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("HEROES", text));
            android.widget.Toast.makeText(this, AppLocale.t(this, "Copied", "تم النسخ"),
                    android.widget.Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) { }
    }

    /** The bubble remembers its conversation across service restarts and sheet open/close. */
    private static final String BUBBLE_LOG_PREFS = "bubble_log";

    private String bubbleLogKey() {
        String id = bubbleChatId == null || bubbleChatId.isEmpty() ? "new" : bubbleChatId;
        return "log_" + id.replaceAll("[^A-Za-z0-9_-]", "_");
    }

    private void saveActiveBubbleChatId(String chatId) {
        try {
            getSharedPreferences(BUBBLE_LOG_PREFS, MODE_PRIVATE).edit()
                    .putString("active_chat_id", chatId == null ? "" : chatId).apply();
        } catch (Throwable ignored) { }
    }

    private boolean isBubbleChatActive(String chatId) {
        return chatId != null && chatId.equals(bubbleChatId);
    }

    private void persistLog() {
        try {
            org.json.JSONArray arr = new org.json.JSONArray();
            synchronized (contextLog) {
                for (String line : contextLog) arr.put(line);
            }
            getSharedPreferences(BUBBLE_LOG_PREFS, MODE_PRIVATE)
                    .edit().putString(bubbleLogKey(), arr.toString()).apply();
        } catch (Throwable ignored) { }
    }

    private void renderWelcome() {
        addAssistantBubble(AppLocale.t(this,
                "Hi! I'm floating over your screen. Tap 👁 below or ask anything — destructive actions always pause for your OK.",
                "مرحبًا! أنا أطفو فوق شاشتك. اضغط 👁 بالأسفل أو اسأل أي شيء — الإجراءات الحساسة تتوقف دائمًا بانتظار موافقتك."));
    }

    private void addStepLine(String text) {
        if (chatContainer == null) return;
        int dp = BuddyTheme.dp(this, 1);
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(text.contains("✓") ? BuddyTheme.ok(this)
                : text.contains("✕") ? BuddyTheme.danger(this) : BuddyTheme.textDim(this));
        tv.setTextSize(11.5f);
        tv.setTypeface(BuddyTheme.mono(this));
        tv.setPadding(6 * dp, 2 * dp, 6 * dp, 2 * dp);
        chatContainer.addView(tv);
        scrollBottom();
    }

    private void scrollBottom() {
        if (chatScroll != null) {
            chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
        }
    }

    private TextView pillIcon(String glyph) {
        int dp = BuddyTheme.dp(this, 1);
        TextView tv = new TextView(this);
        tv.setText(glyph);
        tv.setTextColor(BuddyTheme.text(this));
        tv.setTextSize(15f);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(BuddyTheme.round(BuddyTheme.surface2(this), BuddyTheme.border(this), 999 * dp, dp));
        return tv;
    }

    private LinearLayout.LayoutParams iconLp(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(30 * dp, 30 * dp);
        lp.leftMargin = 6 * dp;
        return lp;
    }

    private TextView quickChip(String label, Runnable onClick) {
        int dp = BuddyTheme.dp(this, 1);
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(BuddyTheme.textDim(this));
        tv.setTextSize(11f);
        tv.setPadding(10 * dp, 5 * dp, 10 * dp, 5 * dp);
        tv.setBackground(BuddyTheme.round(BuddyTheme.surface2(this), BuddyTheme.border(this), 999 * dp, dp));
        tv.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = 6 * dp;
        tv.setLayoutParams(lp);
        return tv;
    }

    // ---- BuddyGuard.ApprovalUi ----

    @Override
    public void showApproval(BuddyGuard.ApprovalRequest req) {
        if (!expanded) expandSheet();
        if (approvalBox == null) return;
        currentApprovalId = req.id;
        approvalTitle.setText(req.title);
        approvalDetail.setText(req.detail);
        boolean editable = req.editableValue != null;
        approvalEdit.setVisibility(View.GONE);
        approvalEdit.setText(editable ? req.editableValue : "");
        approvalChange.setVisibility(editable ? View.VISIBLE : View.GONE);
        approvalBox.setVisibility(View.VISIBLE);
        if (bubbleFace != null) bubbleFace.setImageResource(R.drawable.bubble_face_brace);

        approvalDeny.setOnClickListener(v -> {
            approvalBox.setVisibility(View.GONE);
            req.resolve(BuddyGuard.Decision.deny("Denied from floating bubble"));
        });
        approvalChange.setOnClickListener(v -> {
            approvalEdit.setVisibility(View.VISIBLE);
            approvalEdit.requestFocus();
            approvalApprove.setText("Save & OK");
        });
        approvalApprove.setText("Approve");
        approvalApprove.setOnClickListener(v -> {
            approvalBox.setVisibility(View.GONE);
            if (approvalEdit.getVisibility() == View.VISIBLE) {
                req.resolve(BuddyGuard.Decision.change(approvalEdit.getText().toString()));
            } else {
                req.resolve(BuddyGuard.Decision.approve());
            }
        });
        scrollBottom();
    }

    @Override
    public void clearApproval(String id) {
        if (approvalBox != null && (id == null || id.equals(currentApprovalId))) {
            approvalBox.setVisibility(View.GONE);
            currentApprovalId = null;
        }
        if (bubbleFace != null) bubbleFace.setImageResource(R.drawable.bubble_face);
    }

    private void removeOverlays() {
        removeCompletionOrbit();
        hideDropZone();
        if (wm != null) {
            if (sheetRoot != null) { try { wm.removeView(sheetRoot); } catch (Throwable ignored) {} sheetRoot = null; }
            if (bubbleRoot != null) { try { wm.removeView(bubbleRoot); } catch (Throwable ignored) {} bubbleRoot = null; }
        }
    }

    /** إشعار إنجاز مرتبط بالمحادثة، يظهر على الفقاعة الحالية فقط. */
    static void notifyCompletion(String message, String chatId) {
        FloatingBubbleService svc = instance;
        if (svc == null) return;
        svc.runOnUiThreadSafely(() -> {
            boolean sameChat = chatId == null ? svc.bubbleChatId == null : chatId.equals(svc.bubbleChatId);
            if (sameChat) svc.showCompletionOrbit(message == null || message.trim().isEmpty()
                    ? "تم إنجاز العمل" : message);
        });
    }

    private void showCompletionOrbit(String message) {
        if (wm == null || bubbleParams == null) return;
        removeCompletionOrbit();
        int dp = BuddyTheme.dp(this, 1);
        int size = 118 * dp;
        CompletionOrbitView orbit = new CompletionOrbitView(this, message);
        completionOrbit = orbit;
        try {
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    size, size, overlayWindowType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.x = Math.max(0, bubbleParams.x - 31 * dp);
            lp.y = Math.max(0, bubbleParams.y - 31 * dp);
            wm.addView(orbit, lp);
            orbit.setAlpha(0f);
            orbit.animate().alpha(1f).setDuration(180).start();
            ValueAnimator spin = ValueAnimator.ofFloat(0f, 360f);
            completionAnimator = spin;
            spin.setDuration(1350L);
            spin.setRepeatCount(ValueAnimator.INFINITE);
            spin.setInterpolator(new android.view.animation.LinearInterpolator());
            spin.addUpdateListener(a -> orbit.setRotationDegrees((Float) a.getAnimatedValue()));
            spin.start();
            completionRemove = this::removeCompletionOrbit;
            main.postDelayed(completionRemove, 3000L);
        } catch (Throwable ignored) {
            removeCompletionOrbit();
        }
    }

    private void removeCompletionOrbit() {
        if (completionRemove != null) {
            main.removeCallbacks(completionRemove);
            completionRemove = null;
        }
        if (completionAnimator != null) {
            try { completionAnimator.cancel(); } catch (Throwable ignored) { }
            completionAnimator = null;
        }
        if (completionOrbit != null && wm != null) {
            try { wm.removeView(completionOrbit); } catch (Throwable ignored) { }
            completionOrbit = null;
        }
    }

    /** Touch-through animated confirmation ring shown for three seconds. */
    private final class CompletionOrbitView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String message;
        private float rotationDegrees;

        CompletionOrbitView(Context context, String message) {
            super(context);
            this.message = message;
            setLayerType(View.LAYER_TYPE_HARDWARE, null);
        }

        void setRotationDegrees(float value) {
            rotationDegrees = value;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float dp = getResources().getDisplayMetrics().density;
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float radius = Math.min(cx, cy) - 9f * dp;
            android.graphics.RectF bounds = new android.graphics.RectF(
                    cx - radius, cy - radius, cx + radius, cy + radius);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.2f * dp);
            paint.setColor(BuddyTheme.withAlpha(Color.WHITE, 55));
            canvas.drawCircle(cx, cy, radius, paint);

            canvas.save();
            canvas.rotate(rotationDegrees, cx, cy);
            paint.setStrokeWidth(4f * dp);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setShader(new android.graphics.SweepGradient(cx, cy,
                    new int[]{Color.TRANSPARENT, BuddyTheme.accent(FloatingBubbleService.this),
                            0xFF50E3C2, 0xFF9A7CFF, Color.TRANSPARENT}, null));
            canvas.drawArc(bounds, -64f, 112f, false, paint);
            paint.setShader(null);
            paint.setStrokeCap(Paint.Cap.BUTT);

            float dotAngle = (float) Math.toRadians(-64f + rotationDegrees);
            float dotX = cx + radius * (float) Math.cos(dotAngle);
            float dotY = cy + radius * (float) Math.sin(dotAngle);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(dotX, dotY, 2.6f * dp, paint);
            canvas.restore();

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
            paint.setTextSize(9.5f * dp);
            android.graphics.Path textPath = new android.graphics.Path();
            android.graphics.RectF textBounds = new android.graphics.RectF(
                    cx - radius + 5 * dp, cy - radius + 5 * dp,
                    cx + radius - 5 * dp, cy + radius - 5 * dp);
            textPath.addArc(textBounds, 205f, 130f);
            canvas.drawTextOnPath(message, textPath, 0f, -1f * dp, paint);
            paint.setTextSize(17f * dp);
            canvas.drawText("✓", cx, cy + 6f * dp, paint);
        }
    }

    private void ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Heroes All Floating Bubble",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Keeps the Heroes All floating bubble and local MCP bridge active.");
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    @SuppressWarnings("deprecation")
    private Notification buildNotification(String text) {
        PendingIntent openPi = PendingIntent.getActivity(this, 1,
                new Intent(this, ConsoleActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stopPi = PendingIntent.getService(this, 2,
                new Intent(this, FloatingBubbleService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        return b.setContentTitle("HEROESGPT · Heroes All")
                .setContentText(text)
                .setSmallIcon(R.drawable.bubble_face)
                .setContentIntent(openPi)
                .addAction(0, "Hide Bubble", stopPi)
                .setOngoing(true)
                .build();
    }

    /** v52: live progress ring drawn around the bubble while HEROES AGENTS work. */
    private static final class ProgressRingView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Handler h = new Handler(Looper.getMainLooper());
        private long phase = 0L;
        private boolean active = false;
        private final Runnable tick = new Runnable() {
            @Override public void run() {
                if (!active) return;
                phase += 6L;
                invalidate();
                h.postDelayed(this, 33);
            }
        };

        ProgressRingView(Context c) {
            super(c);
        }

        private float holdProgress = -1f;   // v81.3: 0..1 أثناء الضغط المطوّل، -1 = مخفي

        void setHoldProgress(float p) {
            if (holdProgress == p) return;
            holdProgress = p;
            invalidate();
        }

        void setActive(boolean on) {
            if (active == on) return;
            active = on;
            if (on) {
                h.post(tick);
            } else {
                h.removeCallbacks(tick);
                invalidate();
            }
        }

        @Override protected void onDraw(Canvas canvas) {
            // v81.3: قوس الضغط المطوّل — يمتلئ بسلاسة قبل فتح القائمة
            if (holdProgress >= 0f) {
                int w = getWidth(), hh = getHeight();
                float r = Math.min(w, hh) / 2f - 3 * getResources().getDisplayMetrics().density;
                Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
                hp.setStyle(Paint.Style.STROKE);
                hp.setStrokeWidth(4 * getResources().getDisplayMetrics().density);
                hp.setStrokeCap(Paint.Cap.ROUND);
                hp.setColor(0x66FFFFFF);
                android.graphics.RectF oval = new android.graphics.RectF(
                        w / 2f - r, hh / 2f - r, w / 2f + r, hh / 2f + r);
                canvas.drawArc(oval, -90, 360f * Math.min(1f, holdProgress), false, hp);
                hp.setColor(0xFFFFFFFF);
                canvas.drawArc(oval, -90, 360f * Math.min(1f, holdProgress), false, hp);
            }

            if (!active) return;
            float r = Math.min(getWidth(), getHeight()) / 2f - 5f;
            if (r <= 0) return;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(5f);
            paint.setColor(0xFF9D4EDD);
            float sweep = 70f + 50f * (float) Math.abs(Math.sin(phase / 38.0));
            canvas.drawArc(getWidth() / 2f - r, getHeight() / 2f - r,
                    getWidth() / 2f + r, getHeight() / 2f + r,
                    phase % 360, sweep, false, paint);
            paint.setStrokeWidth(2f);
            paint.setColor(0x66C77DFF);
            canvas.drawArc(getWidth() / 2f - r, getHeight() / 2f - r,
                    getWidth() / 2f + r, getHeight() / 2f + r,
                    (phase % 360) + sweep + 12, 26, false, paint);
        }

        @Override protected void onDetachedFromWindow() {
            active = false;
            h.removeCallbacks(tick);
            super.onDetachedFromWindow();
        }
    }

    /** v52: purple thunderbolt burst played when the bubble is dropped on the ❌ zone. */
    private static final class LightningView extends View {
        private final Paint bolt = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final java.util.Random rnd = new java.util.Random();
        private float progress = 1f;
        private Runnable onEnd;

        LightningView(Context c) {
            super(c);
        }

        void start(long ms, Runnable end) {
            onEnd = end;
            progress = 0f;
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(ms);
            a.addUpdateListener(anim -> {
                progress = (float) anim.getAnimatedValue();
                invalidate();
                if (progress >= 1f) {
                    detach();
                    if (onEnd != null) onEnd.run();
                }
            });
            a.start();
        }

        private void detach() {
            try {
                WindowManager w = (WindowManager) getContext().getSystemService(Context.WINDOW_SERVICE);
                w.removeView(this);
            } catch (Throwable ignored) { }
        }

        @Override protected void onDraw(Canvas canvas) {
            if (progress >= 1f) return;
            float w = getWidth();
            float h = getHeight();
            for (int layer = 0; layer < 3; layer++) {
                drawBolt(canvas, w / 2f + (rnd.nextFloat() - 0.5f) * w * 0.3f, h * 0.04f,
                        h * 0.92f, w * 0.08f, layer);
            }
            float flash = Math.max(0f, 1f - progress);
            glow.setStyle(Paint.Style.FILL);
            glow.setColor(Color.argb((int) (64 * flash), 157, 78, 221));
            canvas.drawRect(0, 0, w, h, glow);
        }

        private void drawBolt(Canvas canvas, float x, float y0, float y1, float spread, int layer) {
            path.reset();
            path.moveTo(x, y0);
            float yy = y0;
            float xx = x;
            int seg = 9;
            for (int i = 1; i <= seg; i++) {
                yy = y0 + (y1 - y0) * i / seg;
                xx = x + (rnd.nextFloat() - 0.5f) * spread * (0.4f + i / (float) seg);
                path.lineTo(xx, yy);
            }
            int alpha = (int) (210 * (1f - progress));
            int[] colors = {0xFFC77DFF, 0xFF9D4EDD, 0xFF7B2CBF};
            int col = colors[layer % colors.length];
            int r = Color.red(col);
            int g = Color.green(col);
            int b = Color.blue(col);
            bolt.setStyle(Paint.Style.STROKE);
            bolt.setStrokeWidth(18f);
            bolt.setColor(Color.argb(alpha / 3, r, g, b));
            canvas.drawPath(path, bolt);
            bolt.setStrokeWidth(6f);
            bolt.setColor(Color.argb(alpha, r, g, b));
            canvas.drawPath(path, bolt);
        }
    }

    private static final class TypefaceHelper {
        static android.graphics.Typeface bold(Context c) {
            return android.graphics.Typeface.create(BuddyTheme.sans(c), android.graphics.Typeface.BOLD);
        }
    }

    /** يخفي الفقاعة مؤقتًا (مثلاً داخل مركز الأدوات) حتى لا تلتهم اللمس. */
    static void hideFor() {
        FloatingBubbleService svc = instance;
        if (svc == null) return;
        try {
            if (svc.bubbleRoot == null || svc.wm == null) return;
            svc.bubbleRoot.setVisibility(android.view.View.GONE);
            // المهم: تصغير نافذة الفقاعة نفسها وجعلها غير قابلة للمس،
            // وإلا ظلت النافذة تبتلع اللمس رغم GONE.
            if (svc.bubbleParams != null) {
                svc.bubbleParams.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
                svc.bubbleParams.width = 1;
                svc.bubbleParams.height = 1;
                svc.wm.updateViewLayout(svc.bubbleRoot, svc.bubbleParams);
            }
        } catch (Throwable ignored) { }
    }

    static void showFor() {
        FloatingBubbleService svc = instance;
        if (svc == null) return;
        try {
            if (svc.bubbleRoot == null || svc.wm == null) return;
            if (svc.bubbleParams != null) {
                svc.bubbleParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                svc.bubbleParams.width = WindowManager.LayoutParams.WRAP_CONTENT;
                svc.bubbleParams.height = WindowManager.LayoutParams.WRAP_CONTENT;
                svc.wm.updateViewLayout(svc.bubbleRoot, svc.bubbleParams);
            }
            svc.bubbleRoot.setVisibility(android.view.View.VISIBLE);
        } catch (Throwable ignored) { }
    }


    /** لصق من الحافظة داخل حقل الفقاعة. */
    private void pasteIntoInput() {
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm == null || cm.getPrimaryClip() == null || cm.getPrimaryClip().getItemCount() == 0) return;
            CharSequence t = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
            if (t != null && inputEdit != null) {
                inputEdit.setText(t.toString());
                inputEdit.setSelection(inputEdit.getText().length());
            }
        } catch (Throwable ignored) { }
    }

    /** سجل محادثة الفقاعة في نافذة قابلة للنسخ. */
    private void showBubbleHistory() {
        try {
            StringBuilder sb = new StringBuilder();
            synchronized (contextLog) {
                for (String line : contextLog) sb.append(line).append("\n\n");
            }
            String all = sb.length() == 0 ? AppLocale.t(this, "No history yet.", "لا يوجد سجل بعد.") : sb.toString();
            new android.app.AlertDialog.Builder(this)
                    .setTitle(AppLocale.t(this, "Bubble history", "سجل الفقاعة"))
                    .setMessage(all)
                    .setPositiveButton(AppLocale.t(this, "Copy", "نسخ"), (d, w) -> copyBubble(all))
                    .setNegativeButton(AppLocale.t(this, "Close", "إغلاق"), null)
                    .show();
        } catch (Throwable ignored) { }
    }

    /** تفريغ محادثة الفقاعة. */
    private void clearBubbleChat() {
        try {
            if (chatContainer != null) chatContainer.removeAllViews();
            synchronized (contextLog) { contextLog.clear(); }
            persistLog();
        } catch (Throwable ignored) { }
    }

    /** إدخال صوتي داخل الفقاعة. */
    private void startBubbleVoice() {
        try {
            android.widget.Toast.makeText(this,
                    AppLocale.t(this, "Use the keyboard mic 🎙 to dictate",
                            "استخدم مايك لوحة المفاتيح 🎙 للإملاء"),
                    android.widget.Toast.LENGTH_SHORT).show();
            if (inputEdit != null) {
                inputEdit.requestFocus();
                android.view.inputmethod.InputMethodManager im = (android.view.inputmethod.InputMethodManager)
                        getSystemService(INPUT_METHOD_SERVICE);
                if (im != null) im.showSoftInput(inputEdit, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
            }
        } catch (Throwable ignored) { }
    }


    /** إرفاق ملف أو صورة من الفقاعة: يقرأ النص/الاسم ويرسله كسياق. */
    private void attachInBubble() {
        try {
            android.content.Intent i = new android.content.Intent(this, BubbleAttachActivity.class);
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable ignored) { }
    }

    /** يستلم الملف المختار من BubbleAttachActivity ويضعه في حقل الفقاعة. */
    static void deliverAttachment(String name, String text) {
        deliverAttachment(name, text, null);
    }

    static void deliverAttachment(String name, String text, String uriString) {
        deliverAttachmentUi(name, text, uriString, false, false);
    }

    static void deliverAttachmentPreview(String name, String uriString) {
        deliverAttachmentUi(name, "", uriString, true, false);
    }

    static void deliverAttachmentDescription(String name, String text, String uriString) {
        deliverAttachmentUi(name, text, uriString, false, true);
    }

    private static void deliverAttachmentUi(String name, String text, String uriString,
                                            boolean previewOnly, boolean updateOnlyIfUnedited) {
        FloatingBubbleService svc = instance;
        if (svc == null) return;
        try {
            svc.runOnUiThreadSafely(() -> {
                try {
                    String resolvedName = name == null ? "مرفق" : name;
                    String resolvedUri = uriString == null ? "" : uriString;
                    if (updateOnlyIfUnedited && !resolvedUri.equals(svc.bubbleAttachmentUri)) return;
                    svc.bubbleAttachmentName = resolvedName;
                    svc.bubbleAttachmentUri = resolvedUri;
                    svc.showBubbleAttachmentPreview(svc.bubbleAttachmentName, svc.bubbleAttachmentUri);
                    String attached = AppLocale.t(svc, "Attached: ", "مرفق: ") + resolvedName;
                    String body = previewOnly
                            ? attached + "\n\n" + AppLocale.t(svc, "Reading the image…", "جارٍ قراءة الصورة…")
                            : ((text == null || text.isEmpty()) ? attached : attached + "\n\n" + text);
                    if (svc.inputEdit != null) {
                        String current = svc.inputEdit.getText().toString();
                        boolean replace = !updateOnlyIfUnedited
                                || svc.pendingBubbleAttachmentDraft.isEmpty()
                                || current.equals(svc.pendingBubbleAttachmentDraft);
                        if (replace) {
                            svc.inputEdit.setText(body);
                            svc.inputEdit.setSelection(svc.inputEdit.getText().length());
                        }
                    }
                    svc.bubbleAttachmentProcessing = previewOnly;
                    svc.pendingBubbleAttachmentDraft = previewOnly ? body : "";
                } catch (Throwable ignored) { }
            });
        } catch (Throwable ignored) { }
    }

    private void showBubbleAttachmentPreview(String name, String uriString) {
        if (bubbleAttachmentPreview == null || bubbleAttachmentThumb == null || bubbleAttachmentLabel == null) return;
        bubbleAttachmentLabel.setText((uriString == null || uriString.isEmpty() ? "📄  " : "🖼  ") + name);
        bubbleAttachmentThumb.setImageResource(android.R.drawable.ic_menu_gallery);
        bubbleAttachmentPreview.setVisibility(View.VISIBLE);
        if (uriString == null || uriString.isEmpty()) return;
        final String expected = uriString;
        final Uri uri;
        try { uri = Uri.parse(uriString); } catch (Throwable badUri) { return; }
        new Thread(() -> {
            Bitmap bitmap = null;
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    bitmap = getContentResolver().loadThumbnail(uri,
                            new android.util.Size(BuddyTheme.dp(this, 1) * 72,
                                    BuddyTheme.dp(this, 1) * 72), null);
                } else {
                    BitmapFactory.Options bounds = new BitmapFactory.Options();
                    bounds.inJustDecodeBounds = true;
                    try (InputStream in = getContentResolver().openInputStream(uri)) {
                        BitmapFactory.decodeStream(in, null, bounds);
                    }
                    BitmapFactory.Options options = new BitmapFactory.Options();
                    options.inSampleSize = Math.max(1, Math.min(bounds.outWidth, bounds.outHeight) / 72);
                    try (InputStream in = getContentResolver().openInputStream(uri)) {
                        bitmap = BitmapFactory.decodeStream(in, null, options);
                    }
                }
            } catch (Throwable ignored) { }
            final Bitmap ready = bitmap;
            main.post(() -> {
                if (ready != null && expected.equals(bubbleAttachmentUri) && bubbleAttachmentThumb != null)
                    bubbleAttachmentThumb.setImageBitmap(ready);
            });
        }, "heroes-bubble-attachment-thumb").start();
    }

    private void clearBubbleAttachmentPreview() {
        bubbleAttachmentUri = "";
        bubbleAttachmentName = "";
        pendingBubbleAttachmentDraft = "";
        bubbleAttachmentProcessing = false;
        if (bubbleAttachmentPreview != null) bubbleAttachmentPreview.setVisibility(View.GONE);
    }

    private void addUserImageBubble(String name, String uriString) {
        if (chatContainer == null || uriString == null || uriString.isEmpty()) return;
        final int dp = BuddyTheme.dp(this, 1);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.END);
        FrameLayout tile = new FrameLayout(this);
        tile.setBackground(BuddyTheme.round(BuddyTheme.surface2(this), BuddyTheme.border(this), 16 * dp, dp));
        tile.setClipToOutline(true);
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setImageResource(android.R.drawable.ic_menu_gallery);
        tile.addView(image, new FrameLayout.LayoutParams(148 * dp, 112 * dp));
        TextView tag = new TextView(this);
        tag.setText("🖼  " + (name == null ? "صورة" : name));
        tag.setTextColor(Color.WHITE);
        tag.setTextSize(9.5f);
        tag.setSingleLine(true);
        tag.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        tag.setPadding(7 * dp, 4 * dp, 7 * dp, 4 * dp);
        tag.setBackground(BuddyTheme.round(BuddyTheme.withAlpha(Color.BLACK, 174), 0, 9 * dp, 0));
        FrameLayout.LayoutParams tagLp = new FrameLayout.LayoutParams(-2, -2,
                Gravity.BOTTOM | Gravity.START);
        tagLp.setMargins(5 * dp, 0, 5 * dp, 5 * dp);
        tile.addView(tag, tagLp);
        LinearLayout.LayoutParams tileLp = new LinearLayout.LayoutParams(-2, -2);
        tileLp.leftMargin = 52 * dp;
        tileLp.bottomMargin = 7 * dp;
        row.addView(tile, tileLp);
        chatContainer.addView(row);
        scrollBottom();

        final String expected = uriString;
        Uri uri;
        try { uri = Uri.parse(uriString); } catch (Throwable badUri) { return; }
        final Uri source = uri;
        new Thread(() -> {
            Bitmap bitmap = null;
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    bitmap = getContentResolver().loadThumbnail(source,
                            new android.util.Size(148 * dp, 112 * dp), null);
                } else {
                    BitmapFactory.Options bounds = new BitmapFactory.Options();
                    bounds.inJustDecodeBounds = true;
                    try (InputStream in = getContentResolver().openInputStream(source)) {
                        BitmapFactory.decodeStream(in, null, bounds);
                    }
                    BitmapFactory.Options options = new BitmapFactory.Options();
                    options.inSampleSize = Math.max(1, Math.min(bounds.outWidth, bounds.outHeight) / (148 * dp));
                    try (InputStream in = getContentResolver().openInputStream(source)) {
                        bitmap = BitmapFactory.decodeStream(in, null, options);
                    }
                }
            } catch (Throwable ignored) { }
            Bitmap ready = bitmap;
            main.post(() -> { if (ready != null && expected.equals(uriString)) image.setImageBitmap(ready); });
        }, "heroes-bubble-message-image").start();
    }

    /** يحفظ محادثة الفقاعة مع سجل JSON الصحيح داخل «المحادثات الأخيرة». */
    private void persistBubbleChat(String chatId, List<String> log) {
        if (chatId == null || chatId.isEmpty() || log == null || log.isEmpty()) return;
        try {
            StringBuilder transcript = new StringBuilder();
            String title = null;
            org.json.JSONArray arr = new org.json.JSONArray();
            for (String line : log) {
                if (line == null) continue;
                boolean user = line.startsWith("User: ");
                String body = user ? line.substring(6)
                        : (line.startsWith("Assistant: ") ? line.substring(11) : line);
                if (user && title == null) title = body.trim();
                transcript.append(user ? "You:\n" : "HEROESGPT:\n").append(body).append("\n\n");
                org.json.JSONObject item = new org.json.JSONObject();
                item.put("role", user ? "user" : "ai");
                item.put("text", body);
                arr.put(item);
            }
            if (transcript.length() == 0) return;
            if (title == null || title.trim().isEmpty()) title = "Floating chat";
            if (title.length() > 40) title = title.substring(0, 40) + "…";
            Stores.SavedChat existing = Stores.loadChat(this, chatId);
            if (existing != null && existing.title != null && !existing.title.trim().isEmpty()
                    && !"Floating chat".equals(existing.title)) title = existing.title;
            Stores.upsertChat(this, chatId, title, transcript.toString(), "chat", arr.toString());
        } catch (Throwable ignored) { }
    }


    /** يربط الفقاعة بالمحادثة الحالية في التطبيق (فقاعة لكل محادثة). */
    static void bindChatId(String chatId) {
        currentChatIdRef = chatId;
        FloatingBubbleService svc = instance;
        if (svc == null) return;
        svc.bubbleChatId = chatId;
        svc.saveActiveBubbleChatId(chatId);
        svc.runOnUiThreadSafely(() -> svc.reloadForChat(chatId));
    }

    private static String currentChatIdRef = null;

    private void runOnUiThreadSafely(Runnable r) {
        try { new android.os.Handler(getMainLooper()).post(r); } catch (Throwable ignored) { }
    }

    /** يعيد تحميل سجل المحادثة المرتبطة بالفقاعة. */
    private void reloadForChat(String chatId) {
        try {
            bubbleChatId = chatId;
            saveActiveBubbleChatId(chatId);
            if (chatContainer == null) return;
            if (sheetThinking != null) { sheetThinking.stopImmediate(); sheetThinking.setVisibility(View.GONE); }
            if (stopBtn != null) stopBtn.setVisibility(View.GONE);
            updatePill("", false);
            chatContainer.removeAllViews();
            synchronized (contextLog) { contextLog.clear(); }
            lastAssistantBubbleText = null;
            if (chatId == null || chatId.isEmpty()) {
                renderWelcome();
                persistLog();
                return;
            }
            Stores.SavedChat sc = Stores.loadChat(this, chatId);
            if (sc == null) { renderWelcome(); persistLog(); return; }
            String savedMessages = sc.messages == null || sc.messages.trim().isEmpty() ? "[]" : sc.messages;
            org.json.JSONArray arr = new org.json.JSONArray(savedMessages);
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                boolean user = "user".equalsIgnoreCase(item.optString("role", "ai"));
                String body = item.optString("text", "");
                synchronized (contextLog) {
                    contextLog.add((user ? "User: " : "Assistant: ") + body);
                }
            }
            if (arr.length() == 0 && sc.text != null && !sc.text.trim().isEmpty()) {
                String[] oldTurns = sc.text.split("(?m)(?=^(?:You:|HEROESGPT:|User: |Assistant: ))");
                for (String turn : oldTurns) {
                    String value = turn == null ? "" : turn.trim();
                    if (value.isEmpty()) continue;
                    boolean user = value.startsWith("You:") || value.startsWith("User: ");
                    if (value.startsWith("You:")) value = value.substring(4).trim();
                    else if (value.startsWith("HEROESGPT:")) value = value.substring(10).trim();
                    else if (value.startsWith("User: ")) value = value.substring(6).trim();
                    else if (value.startsWith("Assistant: ")) value = value.substring(11).trim();
                    synchronized (contextLog) { contextLog.add((user ? "User: " : "Assistant: ") + value); }
                }
                List<String> restored;
                synchronized (contextLog) {
                    int from = Math.max(0, contextLog.size() - 40);
                    restored = new ArrayList<>(contextLog.subList(from, contextLog.size()));
                }
                for (String turn : restored) {
                    if (turn.startsWith("User: ")) addUserBubble(turn.substring(6));
                    else addAssistantBubble(turn.substring(11));
                }
            } else {
                int from = Math.max(0, arr.length() - 40);
                for (int i = from; i < arr.length(); i++) {
                    org.json.JSONObject item = arr.optJSONObject(i);
                    if (item == null) continue;
                    String body = item.optString("text", "");
                    if ("user".equalsIgnoreCase(item.optString("role", "ai"))) addUserBubble(body);
                    else addAssistantBubble(body);
                }
            }
            if (arr.length() == 0 && (sc.text == null || sc.text.trim().isEmpty())) renderWelcome();
            persistLog();
        } catch (Throwable ignored) { }
    }


    /** v80.6: وجوه buddy الأصلية (خمس حالات) مع انتقال ناعم. */
    private void applyFace(int which) {
        try {
            if (bubbleFace == null) return;
            int res;
            switch (which) {
                case 1: res = R.drawable.bf_bubble_face_thinking; break;
                case 2: res = R.drawable.bf_bubble_face_paused; break;
                case 3: res = R.drawable.bf_bubble_face_fired; break;
                case 4: res = R.drawable.bf_bubble_face_brace; break;
                default: res = R.drawable.bf_bubble_face; break;
            }
            bubbleFace.animate().alpha(0f).setDuration(90).withEndAction(() -> {
                try {
                    bubbleFace.setImageResource(res);
                    bubbleFace.animate().alpha(1f).setDuration(140).start();
                } catch (Throwable ignored) { }
            }).start();
        } catch (Throwable ignored) { }
    }


    /** v81.0: تعابير الوجه تتفاعل مع السحب بسلاسة (ميل + انضغاط) ثم تعود. */
    private void animateFaceForDrag(float dx, float dy) {
        try {
            if (bubbleFace == null) return;
            float tilt = Math.max(-12f, Math.min(12f, dx * 0.35f));
            float squish = Math.min(0.10f, Math.abs(dy) * 0.0022f);
            bubbleFace.setRotation(tilt);
            bubbleFace.setScaleX(1f + squish);
            bubbleFace.setScaleY(1f - squish);
        } catch (Throwable ignored) { }
    }

    /** يعيد الوجه لوضعه الطبيعي بحركة مرنة. */
    private void settleFace() {
        try {
            if (bubbleFace == null) return;
            bubbleFace.animate().rotation(0f).scaleX(1f).scaleY(1f)
                    .setDuration(260)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.6f))
                    .start();
        } catch (Throwable ignored) { }
    }


    /** v81.3: شريط تقدّم الضغط المطوّل حول الفقاعة. */
    private void startHoldRing() {
        try {
            if (progressRing == null) return;
            final long dur = 480L;
            final long t0 = System.currentTimeMillis();
            final Runnable[] r = new Runnable[1];
            r[0] = () -> {
                long el = System.currentTimeMillis() - t0;
                float p = Math.min(1f, el / (float) dur);
                progressRing.setHoldProgress(p);
                if (p < 1f) main.postDelayed(r[0], 16);
            };
            main.post(r[0]);
        } catch (Throwable ignored) { }
    }

    private void stopHoldRing() {
        try { if (progressRing != null) progressRing.setHoldProgress(-1f); } catch (Throwable ignored) { }
    }

}
