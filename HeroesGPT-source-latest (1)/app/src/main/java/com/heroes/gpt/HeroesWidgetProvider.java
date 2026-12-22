package com.heroes.gpt;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** v79.5: ودجت الشاشة الرئيسية — فتح التطبيق · تشغيل الفقاعة · آخر رد. */
public class HeroesWidgetProvider extends AppWidgetProvider {

    @Override public void onUpdate(Context c, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_heroes);

            Intent open = new Intent(c, ConsoleActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent piOpen = PendingIntent.getActivity(c, 1, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            v.setOnClickPendingIntent(R.id.wg_open, piOpen);
            v.setOnClickPendingIntent(R.id.wg_title, piOpen);

            Intent bub = new Intent(c, FloatingBubbleService.class);
            PendingIntent piBub = PendingIntent.getService(c, 2, bub,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            v.setOnClickPendingIntent(R.id.wg_bubble, piBub);

            try {
                String last = Stores.setting(c, "last_answer_widget");
                if (last != null && !last.trim().isEmpty()) {
                    v.setTextViewText(R.id.wg_last, last.length() > 140
                            ? last.substring(0, 140) + "…" : last);
                }
            } catch (Throwable ignored) { }

            // v84.2: أزرار قابلة للتخصيص
            try {
                WidgetActions.bind(c, v, new int[]{R.id.wg_open, R.id.wg_bubble});
            } catch (Throwable ignored) { }

            mgr.updateAppWidget(id, v);
        }
    }
}
