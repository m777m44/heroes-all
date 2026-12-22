package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RemindersTest {

    @Test public void emptyByDefault() {
        assertTrue(Reminders.all(null).isEmpty());
        assertTrue(Reminders.upcoming(null).isEmpty());
    }

    @Test public void addWithoutContextIsSafe() {
        Reminders.add(null, "اختبار", System.currentTimeMillis() + 60000);
        assertNotNull(Reminders.report(null));
    }

    @Test public void removeAndCancelAreSafe() {
        Reminders.remove(null, "id");
        Reminders.cancel(null, "id");
        Reminders.schedule(null, "id", "نص", System.currentTimeMillis());
    }

    @Test public void labelFormats() {
        Reminders.Reminder r = new Reminders.Reminder("r1", "نص طويل جدًا للاختبار", System.currentTimeMillis());
        assertTrue(r.label().startsWith("⏰"));
        assertEquals("r1", r.id);
    }
}
