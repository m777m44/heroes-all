package com.heroes.gpt;

import android.Manifest;
import android.app.Activity;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** HEROES attachment panel: private in-app photo grid plus an optional document picker. */
public class BubbleAttachActivity extends Activity {

    private static final int REQ_DOCUMENT = 4411;
    private static final int REQ_PHOTO_PERMISSION = 4412;
    private static final int MAX_PHOTOS = 120;

    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private final ExecutorService thumbnails = Executors.newFixedThreadPool(3);
    private final List<Photo> photos = new ArrayList<>();
    private LinearLayout page;
    private GridLayout photoGrid;
    private TextView status;
    private TextView grantPhotosButton;
    private boolean loading = false;

    private static final class Photo {
        final Uri uri;
        final String name;
        final String mime;
        Photo(Uri uri, String name, String mime) {
            this.uri = uri;
            this.name = name;
            this.mime = mime;
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { BuddyTheme.applyWindowBars(this); } catch (Throwable ignored) { }
        setContentView(buildPanel());
        if (hasPhotoPermission()) loadPhotos();
        else showPhotoPermissionCard(false);
    }

    private View buildPanel() {
        final int dp = BuddyTheme.dp(this, 1);
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setPadding(12 * dp, 12 * dp, 12 * dp, 12 * dp);
        shell.setBackgroundColor(BuddyTheme.bg(this));

        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(16 * dp, 14 * dp, 16 * dp, 14 * dp);
        page.setBackground(BuddyTheme.round(BuddyTheme.surface(this), BuddyTheme.border(this), 24 * dp, dp));
        page.setElevation(12 * dp);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.mipmap.ic_mahdi_foreground);
        mark.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mark.setBackground(BuddyTheme.round(BuddyTheme.surface2(this), BuddyTheme.border(this), 16 * dp, dp));
        mark.setPadding(2 * dp, 2 * dp, 2 * dp, 2 * dp);
        header.addView(mark, new LinearLayout.LayoutParams(48 * dp, 48 * dp));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = label("صور الفقاعة", 17f, BuddyTheme.text(this), true);
        TextView subtitle = label("اختر صورة لتظهر معاينتها داخل محادثتك", 11.5f,
                BuddyTheme.textDim(this), false);
        titles.addView(title);
        titles.addView(subtitle);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, -2, 1f);
        titleLp.leftMargin = 12 * dp;
        header.addView(titles, titleLp);

        TextView close = action("×", BuddyTheme.surface2(this), BuddyTheme.text(this));
        close.setContentDescription("إغلاق لوحة المرفقات");
        close.setOnClickListener(v -> finish());
        header.addView(close, new LinearLayout.LayoutParams(42 * dp, 42 * dp));
        page.addView(header);

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setPadding(0, 12 * dp, 0, 6 * dp);
        TextView photosTab = action("▦  الصور", BuddyTheme.withAlpha(BuddyTheme.accent(this), 40),
                BuddyTheme.text(this));
        photosTab.setBackground(BuddyTheme.round(BuddyTheme.withAlpha(BuddyTheme.accent(this), 36),
                BuddyTheme.withAlpha(BuddyTheme.accent(this), 125), 12 * dp, dp));
        actions.addView(photosTab, new LinearLayout.LayoutParams(0, 42 * dp, 1f));
        TextView filesTab = action("📁  ملف آخر", BuddyTheme.surface2(this), BuddyTheme.textDim(this));
        LinearLayout.LayoutParams filesLp = new LinearLayout.LayoutParams(0, 42 * dp, 1f);
        filesLp.leftMargin = 8 * dp;
        filesTab.setOnClickListener(v -> openDocumentPicker());
        actions.addView(filesTab, filesLp);
        page.addView(actions);

        status = label("جارٍ تجهيز الصور…", 12f, BuddyTheme.textDim(this), false);
        status.setPadding(4 * dp, 8 * dp, 4 * dp, 8 * dp);
        page.addView(status);

        grantPhotosButton = action("عرض صور الجهاز داخل هذه اللوحة", BuddyTheme.accent(this), Color.WHITE);
        grantPhotosButton.setVisibility(View.GONE);
        grantPhotosButton.setOnClickListener(v -> requestPhotoPermission());
        LinearLayout.LayoutParams grantLp = new LinearLayout.LayoutParams(-1, 44 * dp);
        grantLp.bottomMargin = 8 * dp;
        page.addView(grantPhotosButton, grantLp);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.setClipToPadding(false);
        photoGrid = new GridLayout(this);
        photoGrid.setColumnCount(3);
        photoGrid.setAlignmentMode(GridLayout.ALIGN_MARGINS);
        photoGrid.setUseDefaultMargins(false);
        scroll.addView(photoGrid, new ScrollView.LayoutParams(-1, -2));
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        TextView foot = label("الصور تبقى على جهازك؛ لا تُرفع قبل إرسال رسالتك.", 10.5f,
                BuddyTheme.textFaint(this), false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, 9 * dp, 0, 1 * dp);
        page.addView(foot);
        shell.addView(page, new LinearLayout.LayoutParams(-1, -1));
        return shell;
    }

    private void showPhotoPermissionCard(boolean denied) {
        grantPhotosButton.setVisibility(View.VISIBLE);
        status.setText(denied
                ? "لم يُسمح بعرض مكتبة الصور. يمكنك منح الإذن أو اختيار صورة من منتقي النظام."
                : "اسمح بالوصول للصور كي تظهر هنا كمعرض داخل التطبيق.");
        photoGrid.removeAllViews();
        if (denied) {
            TextView systemPicker = action("فتح منتقي الصور", BuddyTheme.surface2(this), BuddyTheme.text(this));
            systemPicker.setOnClickListener(v -> openSystemPhotoPicker());
            photoGrid.addView(systemPicker, new GridLayout.LayoutParams());
        }
    }

    private boolean hasPhotoPermission() {
        if (Build.VERSION.SDK_INT >= 34) {
            return granted(Manifest.permission.READ_MEDIA_IMAGES)
                    || granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED);
        }
        if (Build.VERSION.SDK_INT >= 33) return granted(Manifest.permission.READ_MEDIA_IMAGES);
        return granted(Manifest.permission.READ_EXTERNAL_STORAGE);
    }

    private boolean granted(String permission) {
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestPhotoPermission() {
        if (Build.VERSION.SDK_INT >= 34) {
            requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED}, REQ_PHOTO_PERMISSION);
        } else if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES}, REQ_PHOTO_PERMISSION);
        } else {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, REQ_PHOTO_PERMISSION);
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(requestCode, permissions, grants);
        if (requestCode != REQ_PHOTO_PERMISSION) return;
        if (hasPhotoPermission()) loadPhotos();
        else showPhotoPermissionCard(true);
    }

    private void loadPhotos() {
        if (loading) return;
        loading = true;
        grantPhotosButton.setVisibility(View.GONE);
        status.setText("جارٍ عرض أحدث الصور…");
        photoGrid.removeAllViews();
        new Thread(() -> {
            List<Photo> found = new ArrayList<>();
            String[] columns = {MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME,
                    MediaStore.Images.Media.MIME_TYPE};
            try (Cursor cursor = getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    columns, null, null, MediaStore.Images.Media.DATE_ADDED + " DESC")) {
                if (cursor != null) {
                    int idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID);
                    int nameCol = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME);
                    int mimeCol = cursor.getColumnIndex(MediaStore.Images.Media.MIME_TYPE);
                    while (cursor.moveToNext() && found.size() < MAX_PHOTOS) {
                        long id = cursor.getLong(idCol);
                        Uri uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id);
                        String name = nameCol >= 0 ? cursor.getString(nameCol) : "صورة";
                        String mime = mimeCol >= 0 ? cursor.getString(mimeCol) : "image/*";
                        found.add(new Photo(uri, name == null ? "صورة" : name,
                                mime == null ? "image/*" : mime));
                    }
                }
            } catch (SecurityException denied) {
                main.post(() -> { loading = false; showPhotoPermissionCard(true); });
                return;
            } catch (Throwable error) {
                main.post(() -> { loading = false; status.setText("تعذّر تحميل الصور. جرّب اختيار ملف يدويًا."); });
                return;
            }
            main.post(() -> {
                loading = false;
                photos.clear();
                photos.addAll(found);
                if (photos.isEmpty()) status.setText("لا توجد صور ظاهرة. استخدم «ملف آخر» لاختيار صورة.");
                else status.setText(photos.size() + " صورة حديثة · اضغط صورة لإرفاقها");
                renderPhotoGrid();
            });
        }, "heroes-bubble-photo-query").start();
    }

    private void renderPhotoGrid() {
        if (photoGrid == null) return;
        photoGrid.removeAllViews();
        int dp = BuddyTheme.dp(this, 1);
        int width = getResources().getDisplayMetrics().widthPixels;
        int cell = Math.max(78 * dp, (width - 72 * dp) / 3);
        for (Photo photo : photos) {
            FrameLayout tile = new FrameLayout(this);
            tile.setBackground(BuddyTheme.round(BuddyTheme.surface2(this), BuddyTheme.border(this), 14 * dp, dp));
            tile.setClipToOutline(true);
            ImageView image = new ImageView(this);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setTag(photo.uri.toString());
            tile.addView(image, new FrameLayout.LayoutParams(-1, -1));

            TextView badge = new TextView(this);
            badge.setText("＋");
            badge.setTextSize(13f);
            badge.setTextColor(Color.WHITE);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(BuddyTheme.round(BuddyTheme.withAlpha(BuddyTheme.accent(this), 230),
                    BuddyTheme.withAlpha(Color.WHITE, 120), 999 * dp, dp));
            FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(28 * dp, 28 * dp,
                    Gravity.TOP | Gravity.END);
            badgeLp.setMargins(0, 6 * dp, 6 * dp, 0);
            tile.addView(badge, badgeLp);
            tile.setContentDescription("إرفاق " + photo.name);
            tile.setOnClickListener(v -> selectPhoto(photo));

            GridLayout.LayoutParams cellLp = new GridLayout.LayoutParams();
            cellLp.width = cell;
            cellLp.height = cell;
            cellLp.setMargins(3 * dp, 3 * dp, 3 * dp, 3 * dp);
            photoGrid.addView(tile, cellLp);
            loadThumbnail(photo, image, cell);
        }
    }

    private void loadThumbnail(Photo photo, ImageView target, int sizePx) {
        thumbnails.execute(() -> {
            Bitmap bitmap = null;
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    bitmap = getContentResolver().loadThumbnail(photo.uri,
                            new android.util.Size(sizePx, sizePx), null);
                } else {
                    BitmapFactory.Options bounds = new BitmapFactory.Options();
                    bounds.inJustDecodeBounds = true;
                    try (InputStream in = getContentResolver().openInputStream(photo.uri)) {
                        BitmapFactory.decodeStream(in, null, bounds);
                    }
                    BitmapFactory.Options options = new BitmapFactory.Options();
                    options.inSampleSize = Math.max(1, Math.min(bounds.outWidth, bounds.outHeight) / Math.max(1, sizePx));
                    try (InputStream in = getContentResolver().openInputStream(photo.uri)) {
                        bitmap = BitmapFactory.decodeStream(in, null, options);
                    }
                }
            } catch (Throwable ignored) { }
            final Bitmap ready = bitmap;
            main.post(() -> {
                if (ready != null && target.getTag() != null
                        && photo.uri.toString().equals(String.valueOf(target.getTag()))) target.setImageBitmap(ready);
            });
        });
    }

    private void selectPhoto(Photo photo) {
        status.setText("⏳ جارٍ قراءة الصورة وتجهيزها للفقاعة…");
        for (int i = 0; i < photoGrid.getChildCount(); i++) photoGrid.getChildAt(i).setEnabled(false);
        FloatingBubbleService.deliverAttachmentPreview(photo.name, photo.uri.toString());
        new Thread(() -> {
            String description = describeImage(photo.uri, photo.name);
            main.post(() -> {
                try {
                    FloatingBubbleService.deliverAttachmentDescription(photo.name, description, photo.uri.toString());
                    Toast.makeText(this, "ظهرت معاينة الصورة في الفقاعة", Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) { }
                finish();
            });
        }, "heroes-bubble-image-analysis").start();
    }

    private void openDocumentPicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.setType("*/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(intent, REQ_DOCUMENT);
        } catch (Throwable error) {
            Toast.makeText(this, "تعذّر فتح اختيار الملفات", Toast.LENGTH_SHORT).show();
        }
    }

    private void openSystemPhotoPicker() {
        try {
            Intent intent;
            if (Build.VERSION.SDK_INT >= 33) {
                intent = new Intent(MediaStore.ACTION_PICK_IMAGES);
            } else {
                intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
            }
            intent.setType("image/*");
            startActivityForResult(intent, REQ_DOCUMENT);
        } catch (Throwable error) {
            openDocumentPicker();
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_DOCUMENT || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            int flags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            if ((data.getFlags() & Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0)
                getContentResolver().takePersistableUriPermission(uri, flags & Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Throwable ignored) { }
        try { grantUriPermission(getPackageName(), uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Throwable ignored) { }
        String name = displayName(uri);
        String mime = getContentResolver().getType(uri);
        if (mime != null && mime.startsWith("image/")) {
            selectPhoto(new Photo(uri, name, mime));
        } else {
            readDocument(uri, name);
        }
    }

    private String displayName(Uri uri) {
        String name = "file";
        try (Cursor cursor = getContentResolver().query(uri,
                new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                String value = cursor.getString(0);
                if (value != null && !value.trim().isEmpty()) name = value;
            }
        } catch (Throwable ignored) { }
        return name;
    }

    private void readDocument(Uri uri, String name) {
        status.setText("جارٍ قراءة " + name + "…");
        new Thread(() -> {
            String text = "";
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in != null) {
                    byte[] buf = new byte[16384];
                    int n = in.read(buf);
                    if (n > 0) {
                        String value = new String(buf, 0, Math.min(n, 16000), "UTF-8");
                        int printable = 0;
                        for (int k = 0; k < value.length(); k++) {
                            char ch = value.charAt(k);
                            if (ch >= 32 || ch == '\n' || ch == '\r' || ch == '\t') printable++;
                        }
                        if (printable > value.length() * .85) text = value;
                    }
                }
            } catch (Throwable ignored) { }
            String content = text;
            if (!content.trim().isEmpty()) content = analyzeWithAgents(name, content);
            String finalContent = content;
            main.post(() -> {
                FloatingBubbleService.deliverAttachment(name, finalContent, null);
                finish();
            });
        }, "heroes-bubble-file-analysis").start();
    }

    private TextView label(String value, float size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextColor(color);
        text.setTextSize(size);
        text.setTypeface(BuddyTheme.sans(this), bold ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        return text;
    }

    private TextView action(String value, int background, int color) {
        TextView text = label(value, 13f, color, true);
        text.setGravity(Gravity.CENTER);
        int dp = BuddyTheme.dp(this, 1);
        text.setPadding(10 * dp, 7 * dp, 10 * dp, 7 * dp);
        text.setBackground(BuddyTheme.round(background, BuddyTheme.border(this), 12 * dp, dp));
        BuddyTheme.attachInteractive(text, .96f);
        return text;
    }

    @Override protected void onDestroy() {
        thumbnails.shutdownNow();
        super.onDestroy();
    }

    /** Describes an image through a vision-capable provider before passing it to the bubble. */
    private String describeImage(Uri uri, String name) {
        try {
            java.io.InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) return "";
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            byte[] bytes = bos.toByteArray();
            if (bytes.length > 3500000) return AppLocale.t(this, "Image too large (max 3.5MB).",
                    "الصورة كبيرة جدًا (الحد 3.5 ميجا).");
            String b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP);
            String mime = String.valueOf(getContentResolver().getType(uri));
            if (!mime.startsWith("image/")) mime = "image/jpeg";

            org.json.JSONArray content = new org.json.JSONArray();
            content.put(new org.json.JSONObject().put("type", "text").put("text",
                    AppLocale.t(this, "Describe this image in detail, in Arabic.", "صف هذه الصورة بالتفصيل بالعربية.")));
            content.put(new org.json.JSONObject().put("type", "image_url")
                    .put("image_url", new org.json.JSONObject().put("url", "data:" + mime + ";base64," + b64)));
            java.util.List<Provider> all = Stores.providers(this);
            Provider first = HeroesAllAgent.pickProvider(this, null);
            if (first != null) { all.remove(first); all.add(0, first); }
            for (Provider p : all) {
                try {
                    String out = Api.chatParts(p,
                            "You are a precise image describer. Answer in the user's language.", content);
                    if (out != null && !out.trim().isEmpty()) return out.trim();
                } catch (Throwable ignored) { }
            }
            return AppLocale.t(this, "No vision provider could read the image.",
                    "لم يتمكن أي مزوّد من قراءة الصورة.");
        } catch (Throwable t) {
            return AppLocale.t(this, "Could not read the image.", "تعذّر قراءة الصورة.");
        }
    }

    /** Analyze a text file using HEROES agents. */
    private String analyzeWithAgents(String name, String text) {
        try {
            final StringBuilder out = new StringBuilder();
            final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
            String prompt = AppLocale.t(this,
                    "Analyze the attached file and give a precise summary, key points, and any problems.\n\nFile: ",
                    "حلّل الملف المرفق وأعطني ملخصًا دقيقًا ونقاطًا مهمة وأي مشاكل.\n\nالملف: ")
                    + name + "\n\n" + (text.length() > 12000 ? text.substring(0, 12000) + "…" : text);
            Provider p = HeroesAllAgent.pickProvider(this, null);
            HeroesAllAgent.run(this, p, prompt, "", HeroesAllAgent.TEAM_HEROES, false,
                    new HeroesAllAgent.Callbacks() {
                        @Override public void onDelta(String chunk) { if (chunk != null) out.append(chunk); }
                        @Override public void onDone(String answer, List<String> steps) {
                            if (answer != null && !answer.trim().isEmpty()) { out.setLength(0); out.append(answer); }
                            latch.countDown();
                        }
                        @Override public void onThinking(String label, String icon) { }
                        @Override public void onError(String msg) { latch.countDown(); }
                        @Override public void onTeamUpdate(String a, String b, String c, String d) { }
                        @Override public void onStep(String stepLine) { }
                    });
            try { latch.await(90, java.util.concurrent.TimeUnit.SECONDS); } catch (Throwable ignored) { }
            String result = out.toString().trim();
            return result.isEmpty() ? text : result;
        } catch (Throwable t) {
            return text;
        }
    }
}
