package com.heroes.gpt;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * طرفية bash داخلية: بتنفّذ أوامر شل حقيقية على الجهاز عبر /system/bin/sh،
 * مع أوامر سريعة، تاريخ أوامر، تفريغ، ونسخ المخرجات.
 */
public class TerminalActivity extends Activity {

    private static final int TIMEOUT_MS = 15000;
    private static final int MAX_BUFFER = 120_000;

    private static final String[] QUICK = {
            "uname -a", "pwd", "ls -la", "df -h", "id",
            "getprop ro.build.version.release", "date", "ps -A | head -20",
            "cat /proc/cpuinfo | head -12", "echo $PATH"
    };

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final StringBuilder buffer = new StringBuilder();

    private TextView out;
    private EditText input;
    private ScrollView scroll;
    private TextView runButton;
    private LinearLayout chipRow;
    private volatile boolean busy = false;
    private final StringBuilder pending = new StringBuilder();
    private boolean flushQueued = false;
    private final ArrayList<String> history = new ArrayList<String>();


    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.mm_terminal);

        out = (TextView) findViewById(R.id.mm_termOut);
        input = (EditText) findViewById(R.id.mm_termInput);
        scroll = (ScrollView) findViewById(R.id.mm_termScroll);
        runButton = (TextView) findViewById(R.id.mm_termRun);
        chipRow = (LinearLayout) findViewById(R.id.mm_termChips);

        out.setTextIsSelectable(true);
        out.setTypeface(android.graphics.Typeface.MONOSPACE);

        findViewById(R.id.mm_termBack).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.mm_termClear).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                buffer.setLength(0);
                out.setText("");
            }
        });
        findViewById(R.id.mm_termCopy).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { copyOutput(); }
        });
        runButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { submit(); }
        });

        input.setImeOptions(EditorInfo.IME_ACTION_GO);
        input.setRawInputType(InputType.TYPE_CLASS_TEXT);
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent e) {
                submit();
                return true;
            }
        });

        findViewById(R.id.mm_termHistory).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showHistory(); }
        });

        loadHistory();
        buildChips();
        banner();
    }

    private void banner() {
        append("Models MAHDI 2 — طرفية bash\n");
        append("شل: " + Shell.ANDROID_SH + " · مهل زمنية " + (TIMEOUT_MS / 1000) + "ث للأمر\n");
        append("──────────────────────────────\n");
    }

    private void buildChips() {
        for (int i = 0; i < QUICK.length; i++) {
            final String cmd = QUICK[i];
            TextView chip = new TextView(this);
            chip.setText(cmd);
            chip.setTextSize(11);
            chip.setSingleLine(true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(12), dp(7), dp(12), dp(7));
            chip.setBackgroundResource(R.drawable.mm_chip_off);
            chip.setTextColor(getResources().getColor(R.color.accent));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(8));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    input.setText(cmd);
                    input.setSelection(cmd.length());
                    submit();
                }
            });
            chipRow.addView(chip);
        }
    }

    private void submit() {
        if (busy) {
            Toast.makeText(this, "استنى الأمر اللي شغال", Toast.LENGTH_SHORT).show();
            return;
        }
        final String cmd = input.getText().toString().trim();
        if (cmd.isEmpty()) return;
        input.setText("");
        hideKeyboard();
        remember(cmd);
        append("\n$ " + cmd + "\n");
        busy = true;
        runButton.setAlpha(0.5f);

        io.execute(new Runnable() {
            @Override public void run() {
                final int code = Shell.stream(Shell.ANDROID_SH, cmd, TIMEOUT_MS, new Shell.Sink() {
                    @Override public void onLine(String line) {
                        queue(line + "\n");
                    }
                });
                flushNow();
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (code >= 0) append("[انتهى · كود " + code + "]\n");
                        busy = false;
                        runButton.setAlpha(1f);
                    }
                });
            }
        });
    }

    /** بيجمّع المخرجات ويبعتها للواجهة على دفعات — بدل رسالة لكل سطر. */
    private void queue(String text) {
        synchronized (pending) {
            pending.append(text);
            if (pending.length() > 32_000) flushNow();
        }
        if (!flushQueued) {
            flushQueued = true;
            ui.postDelayed(new Runnable() {
                @Override public void run() {
                    flushQueued = false;
                    flushNow();
                }
            }, 60);
        }
    }

    private void flushNow() {
        final String chunk;
        synchronized (pending) {
            if (pending.length() == 0) return;
            chunk = pending.toString();
            pending.setLength(0);
        }
        ui.post(new Runnable() {
            @Override public void run() { append(chunk); }
        });
    }

    private void loadHistory() {
        try {
            String raw = getSharedPreferences("term", MODE_PRIVATE).getString("history", "");
            if (raw != null && raw.length() > 0) {
                for (String line : raw.split("\n")) if (line.trim().length() > 0) history.add(line);
            }
        } catch (Throwable ignored) { }
    }

    private void saveHistory() {
        try {
            StringBuilder sb = new StringBuilder();
            for (String h : history) sb.append(h).append('\n');
            getSharedPreferences("term", MODE_PRIVATE).edit().putString("history", sb.toString()).apply();
        } catch (Throwable ignored) { }
    }

    private void remember(String cmd) {
        history.remove(cmd);
        history.add(0, cmd);
        while (history.size() > 30) history.remove(history.size() - 1);
        saveHistory();
    }

    private void showHistory() {
        if (history.isEmpty()) {
            Toast.makeText(this, "مفيش أوامر سابقة لسه", Toast.LENGTH_SHORT).show();
            return;
        }
        final String[] items = history.toArray(new String[0]);
        new android.app.AlertDialog.Builder(this)
                .setTitle("سجل الأوامر")
                .setItems(items, new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int which) {
                        input.setText(items[which]);
                        input.setSelection(input.getText().length());
                        submit();
                    }
                })
                .setNegativeButton("إغلاق", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (runButton != null && !busy) runButton.setAlpha(1f);
    }

    private void append(String text) {
        buffer.append(text);
        if (buffer.length() > MAX_BUFFER) buffer.delete(0, buffer.length() - MAX_BUFFER);
        out.setText(buffer.toString());
        scroll.post(new Runnable() {
            @Override public void run() { scroll.fullScroll(View.FOCUS_DOWN); }
        });
    }

    private void copyOutput() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("terminal", buffer.toString()));
            Toast.makeText(this, "تم نسخ المخرجات", Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) { }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        } catch (Throwable ignored) { }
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
