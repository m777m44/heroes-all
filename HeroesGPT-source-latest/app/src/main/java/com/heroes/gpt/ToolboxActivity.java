package com.heroes.gpt;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * صندوق أدوات المطوّر: Base64، SHA-256/MD5، URL، تنسيق JSON، UUID، تحويل الوقت.
 * كل الحسابات محلية أوفلاين وبدون أي مكتبة.
 */
public class ToolboxActivity extends Activity {

    private static final String[] OPS = {
            "Base64 تشفير", "Base64 فك", "SHA-256", "MD5",
            "URL تشفير", "URL فك", "JSON تنسيق", "JSON ضغط",
            "UUID", "وقت ← تاريخ", "تاريخ ← وقت", "LaTeX → صورة", "🔊 نطق النص"
    };

    private final java.util.concurrent.ExecutorService io =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
    private android.widget.ImageView image;
    private EditText input;
    private TextView output;
    private LinearLayout chips;
    private int op = 0;


    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.mm_toolbox);

        input = (EditText) findViewById(R.id.mm_toolInput);
        image = (android.widget.ImageView) findViewById(R.id.mm_tool_image);
        output = (TextView) findViewById(R.id.mm_toolOutput);
        chips = (LinearLayout) findViewById(R.id.mm_toolChips);
        output.setTextIsSelectable(true);

        findViewById(R.id.mm_toolBack).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.mm_toolCopy).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("toolbox", output.getText().toString()));
                    Toast.makeText(ToolboxActivity.this, "تم النسخ", Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) { }
            }
        });
        findViewById(R.id.mm_toolRun).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { run(); }
        });

        buildChips();
        paintChips();
    }

    private void buildChips() {
        for (int i = 0; i < OPS.length; i++) {
            final int idx = i;
            TextView chip = new TextView(this);
            chip.setText(OPS[i]);
            chip.setTextSize(11);
            chip.setSingleLine(true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(12), dp(7), dp(12), dp(7));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(8));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    op = idx;
                    paintChips();
                    if (input.getText().length() > 0) run();
                }
            });
            chips.addView(chip);
        }
    }

    private void paintChips() {
        for (int i = 0; i < chips.getChildCount(); i++) {
            TextView c = (TextView) chips.getChildAt(i);
            boolean on = i == op;
            c.setBackgroundResource(on ? R.drawable.mm_chip_on : R.drawable.mm_chip_off);
            c.setTextColor(on ? getResources().getColor(R.color.accent) : getResources().getColor(R.color.text_dim));
        }
    }

    private void run() {
        String in = input.getText().toString();
        String res;
        try {
            switch (op) {
                case 0: res = DevKit.b64Encode(in); break;
                case 1: res = DevKit.b64Decode(in); break;
                case 2: res = DevKit.sha256(in); break;
                case 3: res = DevKit.md5(in); break;
                case 4: res = DevKit.urlEncode(in); break;
                case 5: res = DevKit.urlDecode(in); break;
                case 6: res = DevKit.jsonPretty(in); break;
                case 7: res = DevKit.jsonMinify(in); break;
                case 8: res = DevKit.uuid(); break;
                case 9: res = DevKit.tsToDate(Long.parseLong(in.trim())); break;
                case 10: res = String.valueOf(DevKit.dateToTs(in)); break;
                case 11: renderLatex(in); return;
                default: speak(in); return;
            }
        } catch (NumberFormatException e) {
            res = "خطأ: اكتب رقمًا صحيحًا (ثواني Unix)";
        } catch (IllegalArgumentException e) {
            res = "خطأ: " + e.getMessage();
        } catch (Throwable t) {
            res = "خطأ غير متوقع: " + t.getClass().getSimpleName();
        }
        output.setText(res == null ? "" : res);
    }

    /** يرسم صيغة LaTeX على صورة في الخلفية. */
    private void renderLatex(final String latex) {
        if (image != null) image.setVisibility(View.GONE);
        output.setText("بنجهّز الصيغة…");
        io.execute(new Runnable() {
            @Override public void run() {
                final android.graphics.Bitmap bmp =
                        MmLatex.render(ToolboxActivity.this, latex, 42, 0xFFF2F6FF);
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (bmp == null) {
                            output.setText("الصيغة غير مفهومة — تأكد من أقواس LaTeX");
                            return;
                        }
                        output.setText("تم رسم الصيغة (" + bmp.getWidth() + "×" + bmp.getHeight() + ")");
                        if (image != null) {
                            image.setImageBitmap(bmp);
                            image.setVisibility(View.VISIBLE);
                        }
                    }
                });
            }
        });
    }

    /** ينطق النص بالعربي (أو الإنجليزي لو العربي غير مثبت). */
    private void speak(String text) {
        MmVoice.speak(this, text, new MmVoice.Done() {
            @Override public void onDone(boolean ok, String error) {
                output.setText(ok ? "بينطق…" : ("تعذّر النطق: " + (error == null ? "غير معروف" : error)));
            }
        });
    }

    private int color(int attr) {
        android.util.TypedValue tv = new android.util.TypedValue();
        if (getTheme().resolveAttribute(attr, tv, true)) return tv.data;
        return 0xFFFFFFFF;
    }

    private int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }
}
