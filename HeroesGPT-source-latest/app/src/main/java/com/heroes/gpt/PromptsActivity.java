package com.heroes.gpt;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * مكتبة البرومبتات — 280 برومبت جاهز (صور + فيديو) مع بحث فوري، مفضلة،
 * ونسخ بضغطة. كل العناصر تتحرك بحركة دخول متتابعة، والكارت يتوسّع بسلاسة.
 */
public class PromptsActivity extends Activity {

    private static final String PREFS = "prompts_lib";
    private static final int PAGE = 60;
    private static final int COLLAPSED = 3;
    private static final int EXPANDED = 40;

    /** برومبت واحد من الملف المرفق. */
    static final class Item {
        final String type;
        final String en;
        final String ar;
        /** نص البحث الجاهز (حروف صغيرة) — بيتحسب مرة واحدة وقت التحميل بدل كل ضغطة مفتاح. */
        final String search;

        Item(String type, String en, String ar) {
            this.type = type == null ? "image" : type;
            this.en = en == null ? "" : en;
            this.ar = ar == null ? "" : ar;
            String title = this.ar.trim().isEmpty() ? this.en : this.ar;
            this.search = (title + "\n" + this.en).toLowerCase(Locale.ROOT);
        }

        String title() { return ar.trim().isEmpty() ? en : ar; }

        boolean matches(String q) {
            return q.isEmpty() || search.contains(q);
        }
    }

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final List<Item> all = new ArrayList<Item>();
    private final List<Item> shown = new ArrayList<Item>();

    private LinearLayout list;
    private ScrollView scroll;
    private EditText search;
    private TextView countLabel;
    private View emptyView;
    private View loadingView;
    private TextView moreButton;
    private TextView chipImage;
    private TextView chipVideo;
    private TextView chipFav;

    private SharedPreferences favs;
    private final java.util.HashSet<String> favSet = new java.util.HashSet<String>();
    private String category = "image";
    private String query = "";
    private int limit = PAGE;

    private final Runnable applyFilter = new Runnable() {
        @Override public void run() {
            limit = PAGE;
            render(false);   // البحث ما يحتاجش حركة دخول لكل حرف
        }
    };


    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.mm_prompts);
        favs = getSharedPreferences(PREFS, MODE_PRIVATE);
        loadFavourites();

        list = (LinearLayout) findViewById(R.id.mm_promptList);
        scroll = (ScrollView) findViewById(R.id.mm_promptScroll);
        search = (EditText) findViewById(R.id.mm_promptSearch);
        countLabel = (TextView) findViewById(R.id.mm_promptCount);
        emptyView = findViewById(R.id.mm_promptEmpty);
        loadingView = findViewById(R.id.mm_promptLoading);
        moreButton = (TextView) findViewById(R.id.mm_promptMore);
        chipImage = (TextView) findViewById(R.id.mm_chipImage);
        chipVideo = (TextView) findViewById(R.id.mm_chipVideo);
        chipFav = (TextView) findViewById(R.id.mm_chipFav);

        findViewById(R.id.mm_promptBack).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                tap(v);
                finish();
            }
        });
        chipImage.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { tap(v); setCategory("image"); }
        });
        chipVideo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { tap(v); setCategory("video"); }
        });
        chipFav.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { tap(v); setCategory("fav"); }
        });
        moreButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                tap(v);
                limit += PAGE;
                render(false);
            }
        });

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                query = s == null ? "" : s.toString().trim();
                ui.removeCallbacks(applyFilter);
                ui.postDelayed(applyFilter, 150);
            }
        });

        load();
    }

    /** يقرأ المكتبة من res/raw خارج الخيط الرئيسي. */
    private void load() {
        io.execute(new Runnable() {
            @Override public void run() {
                final List<Item> data = parse();
                ui.post(new Runnable() {
                    @Override public void run() {
                        all.clear();
                        all.addAll(data);
                        if (loadingView != null) loadingView.setVisibility(View.GONE);
                        render(true);
                    }
                });
            }
        });
    }

    private List<Item> parse() {
        List<Item> out = new ArrayList<Item>();
        InputStream in = null;
        try {
            in = getResources().openRawResource(R.raw.mm_prompts);
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] tmp = new byte[8192];
            int n;
            while ((n = in.read(tmp)) > 0) buf.write(tmp, 0, n);
            JSONObject root = new JSONObject(new String(buf.toByteArray(), "UTF-8"));
            JSONArray cats = root.names();
            if (cats == null) return out;
            for (int c = 0; c < cats.length(); c++) {
                String cat = cats.optString(c);
                JSONArray arr = root.optJSONArray(cat);
                if (arr == null) continue;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    Item it = new Item(cat, o.optString("prompt_en"), o.optString("prompt_ar"));
                    if (!it.title().isEmpty()) out.add(it);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) { }
        }
        return out;
    }

    private void setCategory(String c) {
        if (c.equals(category)) return;
        category = c;
        limit = PAGE;
        paintChips();
        if (scroll != null) scroll.smoothScrollTo(0, 0);
        render(true);
    }

    private void paintChips() {
        styleChip(chipImage, "image".equals(category));
        styleChip(chipVideo, "video".equals(category));
        styleChip(chipFav, "fav".equals(category));
    }

    private void styleChip(TextView chip, boolean on) {
        if (chip == null) return;
        chip.setBackgroundResource(on ? R.drawable.mm_chip_on : R.drawable.mm_chip_off);
        chip.setTextColor(on ? getResources().getColor(R.color.accent) : getResources().getColor(R.color.text_dim));
    }

    private void render(boolean animate) {
        shown.clear();
        final String q = query.toLowerCase(Locale.ROOT);
        for (int i = 0; i < all.size(); i++) {
            Item it = all.get(i);
            if ("fav".equals(category)) {
                if (!isFav(it)) continue;
            } else if (!it.type.equals(category)) {
                continue;
            }
            if (!it.matches(q)) continue;
            shown.add(it);
        }

        LayoutInflater inf = LayoutInflater.from(this);
        final int n = Math.min(shown.size(), limit);
        // بنعيد استخدام الكروت الموجودة بدل ما نعمل inflate لـ60 كارت مع كل حرف
        while (list.getChildCount() < n) {
            list.addView(inf.inflate(R.layout.mm_item_prompt, list, false));
        }
        for (int i = 0; i < list.getChildCount(); i++) {
            View row = list.getChildAt(i);
            if (i >= n) {
                row.setVisibility(View.GONE);
                continue;
            }
            row.setVisibility(View.VISIBLE);
            bind(row, shown.get(i));
            if (animate) {
                row.setAlpha(0f);
                row.setTranslationY(dp(16));
                row.animate().alpha(1f).translationY(0f)
                        .setDuration(260)
                        .setStartDelay(Math.min(i, 12) * 24L)
                        .setInterpolator(new DecelerateInterpolator())
                        .start();
            }
        }

        if (emptyView != null) emptyView.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        if (moreButton != null) moreButton.setVisibility(shown.size() > n ? View.VISIBLE : View.GONE);
        if (countLabel != null) {
            countLabel.setText(shown.isEmpty()
                    ? "مفيش برومبت مطابق"
                    : shown.size() + " برومبت جاهز — اضغط كارت يتوسّع، و«نسخ» ياخده");
        }
        paintChips();
    }

    private void bind(View row, final Item it) {
        final TextView text = (TextView) row.findViewById(R.id.mm_prText);
        final TextView badge = (TextView) row.findViewById(R.id.mm_prBadge);
        final TextView star = (TextView) row.findViewById(R.id.mm_prStar);
        TextView copy = (TextView) row.findViewById(R.id.mm_prCopy);

        badge.setText("video".equals(it.type) ? "🎬 فيديو" : "🖼️ صورة");
        text.setText(it.title());
        text.setMaxLines(COLLAPSED);
        star.setText(isFav(it) ? "★" : "☆");

        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                tap(v);
                TransitionManager.beginDelayedTransition(list, new AutoTransition().setDuration(220));
                text.setMaxLines(text.getMaxLines() == COLLAPSED ? EXPANDED : COLLAPSED);
            }
        });

        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                tap(v);
                copyToClipboard(it.title());
                pulse(v);
            }
        });

        star.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                tap(v);
                toggleFav(it);
                star.setText(isFav(it) ? "★" : "☆");
                pulse(star);
                if ("fav".equals(category)) {
                    ui.postDelayed(new Runnable() {
                        @Override public void run() { render(false); }
                    }, 220);
                }
            }
        });
    }

    private void copyToClipboard(String text) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("prompt", text));
            Toast.makeText(this, "تم نسخ البرومبت", Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) { }
    }

    private void pulse(View v) {
        v.animate().scaleX(1.12f).scaleY(1.12f).setDuration(90)
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(140)
                                .setInterpolator(new OvershootInterpolator(1.4f)).start();
                    }
                }).start();
    }

    private void tap(View v) {
        try { v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); } catch (Throwable ignored) { }
    }

    /** بيقرا المفضلة مرة واحدة بدل قراءة لكل كارت في كل رسم. */
    private void loadFavourites() {
        try {
            java.util.Map<String, ?> all = favs.getAll();
            for (String k : all.keySet()) {
                Object v = all.get(k);
                if (k.startsWith("p") && Boolean.TRUE.equals(v)) favSet.add(k);
            }
        } catch (Throwable ignored) { }
    }

    private String favKey(Item it) {
        return "p" + Integer.toHexString(it.title().hashCode());
    }

    private boolean isFav(Item it) {
        return favSet.contains(favKey(it));
    }

    private void toggleFav(Item it) {
        String k = favKey(it);
        boolean now;
        if (favSet.contains(k)) { favSet.remove(k); now = false; }
        else { favSet.add(k); now = true; }
        try { favs.edit().putBoolean(k, now).apply(); } catch (Throwable ignored) { }
    }

    private int color(int attr) {
        TypedValue tv = new TypedValue();
        if (getTheme().resolveAttribute(attr, tv, true)) return tv.data;
        return 0xFFFFFFFF;
    }

    private int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
        try { overridePendingTransition(R.anim.mm_close_in, R.anim.mm_close_in); } catch (Throwable ignored) { }
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacks(applyFilter);
        io.shutdownNow();
        super.onDestroy();
    }
}
