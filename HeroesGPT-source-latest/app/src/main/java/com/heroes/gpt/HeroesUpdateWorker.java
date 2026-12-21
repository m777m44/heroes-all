package com.heroes.gpt;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.concurrent.TimeUnit;

/**
 * فحص دوري للتحديثات في الخلفية (كل 6 ساعات) عبر WorkManager.
 * لو فيه إصدار أحدث بيظهر إشعار — والضغط عليه يفتح مركز MM مباشرة.
 */
public class HeroesUpdateWorker extends Worker {

    private static final String CHANNEL = "heroes_updates";
    private static final int NOTIF_ID = 7311;
    private static final String WORK = "heroes-update-check";

    public HeroesUpdateWorker(@NonNull Context ctx, @NonNull WorkerParameters params) {
        super(ctx, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        try {
            Updater.Info info = Updater.check();
            if (info != null && Updater.isNewer(getApplicationContext(), info)) {
                notifyUpdate(info);
            }
        } catch (Throwable ignored) {
            // فشل الشبكة مش سبب لإعادة المحاولة فورًا — الدورة الجاية هتجرب
        }
        return Result.success();
    }

    private void notifyUpdate(Updater.Info info) {
        try {
            Context ctx = getApplicationContext();
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(CHANNEL, "تحديثات HEROES", NotificationManager.IMPORTANCE_DEFAULT);
                ch.setDescription("إشعار عند نزول إصدار جديد");
                nm.createNotificationChannel(ch);
            }
            Intent open = new Intent(ctx, MmHubActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getActivity(ctx, 0, open, flags);

            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(ctx, CHANNEL)
                    : new Notification.Builder(ctx);
            b.setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle("إصدار جديد متاح · v" + info.versionName)
                    .setContentText("اضغط لفتح مركز MM والتحديث")
                    .setAutoCancel(true)
                    .setContentIntent(pi);
            nm.notify(NOTIF_ID, b.build());
        } catch (Throwable ignored) { }
    }

    /** يجدول الفحص الدوري مرة واحدة (لا يكرر الجدولة). */
    static void schedule(Context ctx) {
        try {
            Constraints c = new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
            PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(HeroesUpdateWorker.class, 15, TimeUnit.MINUTES)
                    .setConstraints(c)
                    .build();
            WorkManager.getInstance(ctx.getApplicationContext())
                    .enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req);
        } catch (Throwable ignored) { }
    }
}
