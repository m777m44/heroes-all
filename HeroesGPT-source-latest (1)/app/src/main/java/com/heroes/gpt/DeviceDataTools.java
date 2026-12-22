package com.heroes.gpt;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CallLog;
import android.provider.MediaStore;
import android.provider.Telephony;
import android.provider.CalendarContract;

/**
 * v80.5: أدوات بيانات الجهاز المدمجة من buddy-android —
 * المكالمات · الرسائل · الوسائط · الموقع · التقويم · التصوير.
 */
final class DeviceDataTools {

    private DeviceDataTools() { }

    /** آخر المكالمات. */
    static String callLog(Context c, int limit) {
        try {
            StringBuilder sb = new StringBuilder();
            Cursor cur = c.getContentResolver().query(CallLog.Calls.CONTENT_URI, null, null, null,
                    CallLog.Calls.DATE + " DESC");
            int n = 0;
            if (cur != null) {
                while (cur.moveToNext() && n++ < limit) {
                    String num = cur.getString(cur.getColumnIndexOrThrow(CallLog.Calls.NUMBER));
                    String type = cur.getString(cur.getColumnIndexOrThrow(CallLog.Calls.TYPE));
                    String dur = cur.getString(cur.getColumnIndexOrThrow(CallLog.Calls.DURATION));
                    String date = cur.getString(cur.getColumnIndexOrThrow(CallLog.Calls.DATE));
                    sb.append(n).append(". ").append(num).append(" · type=").append(type)
                      .append(" · ").append(dur).append("s · ").append(date).append('\n');
                }
                cur.close();
            }
            return sb.length() == 0 ? "لا سجل مكالمات متاح (أو الإذن غير ممنوح)." : sb.toString();
        } catch (Throwable t) {
            return "تعذّر قراءة سجل المكالمات: " + t.getClass().getSimpleName();
        }
    }

    /** آخر الرسائل النصية. */
    static String smsList(Context c, int limit) {
        try {
            StringBuilder sb = new StringBuilder();
            Cursor cur = c.getContentResolver().query(Telephony.Sms.CONTENT_URI, null, null, null,
                    Telephony.Sms.DATE + " DESC");
            int n = 0;
            if (cur != null) {
                while (cur.moveToNext() && n++ < limit) {
                    String addr = cur.getString(cur.getColumnIndexOrThrow(Telephony.Sms.ADDRESS));
                    String body = cur.getString(cur.getColumnIndexOrThrow(Telephony.Sms.BODY));
                    if (body != null && body.length() > 120) body = body.substring(0, 120) + "…";
                    sb.append(n).append(". ").append(addr).append(": ").append(body).append('\n');
                }
                cur.close();
            }
            return sb.length() == 0 ? "لا رسائل متاحة (أو الإذن غير ممنوح)." : sb.toString();
        } catch (Throwable t) {
            return "تعذّر قراءة الرسائل: " + t.getClass().getSimpleName();
        }
    }

    /** آخر الوسائط (صور/فيديو). */
    static String media(Context c, int limit) {
        try {
            StringBuilder sb = new StringBuilder();
            Uri uri = MediaStore.Files.getContentUri("external");
            Cursor cur = c.getContentResolver().query(uri,
                    new String[]{MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.MIME_TYPE,
                            MediaStore.MediaColumns.DATE_MODIFIED},
                    null, null, MediaStore.MediaColumns.DATE_MODIFIED + " DESC");
            int n = 0;
            if (cur != null) {
                while (cur.moveToNext() && n++ < limit) {
                    String name = cur.getString(0);
                    String mime = cur.getString(1);
                    if (mime == null || !(mime.startsWith("image/") || mime.startsWith("video/"))) continue;
                    sb.append(n).append(". ").append(name).append(" · ").append(mime).append('\n');
                }
                cur.close();
            }
            return sb.length() == 0 ? "لا وسائط متاحة (أو الإذن غير ممنوح)." : sb.toString();
        } catch (Throwable t) {
            return "تعذّر قراءة الوسائط: " + t.getClass().getSimpleName();
        }
    }

    /** آخر موقع معروف (بلا طلب تحديث مباشر). */
    static String location(Context c) {
        try {
            android.location.LocationManager lm = (android.location.LocationManager)
                    c.getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return "خدمة الموقع غير متاحة.";
            android.location.Location loc = null;
            for (String p : new String[]{android.location.LocationManager.GPS_PROVIDER,
                    android.location.LocationManager.NETWORK_PROVIDER}) {
                try {
                    android.location.Location l = lm.getLastKnownLocation(p);
                    if (l != null && (loc == null || l.getTime() > loc.getTime())) loc = l;
                } catch (Throwable ignored) { }
            }
            if (loc == null) return "لا موقع معروف (أو الإذن غير ممنوح).";
            return "lat=" + loc.getLatitude() + " lon=" + loc.getLongitude()
                    + " accuracy=" + loc.getAccuracy() + "m time=" + loc.getTime();
        } catch (Throwable t) {
            return "تعذّر قراءة الموقع: " + t.getClass().getSimpleName();
        }
    }

    /** أحداث التقويم القادمة. */
    static String calendarEvents(Context c, int days) {
        try {
            long now = System.currentTimeMillis();
            long end = now + days * 86_400_000L;
            Uri.Builder b = CalendarContract.Events.CONTENT_URI.buildUpon();
            CalendarContract.Events.CONTENT_URI.buildUpon();
            Cursor cur = c.getContentResolver().query(CalendarContract.Events.CONTENT_URI,
                    new String[]{CalendarContract.Events.TITLE, CalendarContract.Events.DTSTART},
                    CalendarContract.Events.DTSTART + " BETWEEN ? AND ?",
                    new String[]{String.valueOf(now), String.valueOf(end)},
                    CalendarContract.Events.DTSTART + " ASC");
            StringBuilder sb = new StringBuilder();
            int n = 0;
            if (cur != null) {
                while (cur.moveToNext() && n++ < 20) {
                    sb.append("• ").append(cur.getString(0)).append(" @ ")
                      .append(new java.util.Date(cur.getLong(1))).append('\n');
                }
                cur.close();
            }
            return sb.length() == 0 ? "لا أحداث قادمة." : sb.toString();
        } catch (Throwable t) {
            return "تعذّر قراءة التقويم: " + t.getClass().getSimpleName();
        }
    }

    /** إضافة حدث تقويم عبر نيّة النظام (بلا كتابة مباشرة). */
    static String addCalendarEvent(Context c, String title, String location, long beginMs, long endMs) {
        try {
            Intent i = new Intent(Intent.ACTION_INSERT);
            i.setData(CalendarContract.Events.CONTENT_URI);
            i.putExtra(CalendarContract.Events.TITLE, title);
            if (location != null && !location.isEmpty()) i.putExtra(CalendarContract.Events.EVENT_LOCATION, location);
            i.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginMs);
            i.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return "فُتح نموذج إضافة الحدث: " + title;
        } catch (Throwable t) {
            return "تعذّر فتح التقويم: " + t.getClass().getSimpleName();
        }
    }

    /** فتح الكاميرا لالتقاط صورة. */
    static String takePhoto(Context c) {
        try {
            Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return "فُتحت الكاميرا.";
        } catch (Throwable t) {
            return "تعذّر فتح الكاميرا: " + t.getClass().getSimpleName();
        }
    }
}
