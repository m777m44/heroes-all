package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WidgetActionsTest {

    @Test public void defaultsAreFour() {
        String[] a = WidgetActions.chosen(null);
        assertEquals(4, a.length);
        assertEquals(WidgetActions.OPEN_APP, a[0]);
        assertEquals(WidgetActions.BUBBLE, a[1]);
    }

    @Test public void validatesIds() {
        assertTrue(WidgetActions.valid(WidgetActions.BACKUP));
        assertFalse(WidgetActions.valid("nope"));
        assertFalse(WidgetActions.valid(null));
    }

    @Test public void labelsExist() {
        for (String id : WidgetActions.IDS) assertNotNull(WidgetActions.label(id));
        assertEquals("فتح التطبيق", WidgetActions.label(WidgetActions.OPEN_APP));
    }

    @Test public void setChosenIgnoresBadSlot() {
        WidgetActions.setChosen(null, 9, WidgetActions.SHELL);   // لا يرمي
        WidgetActions.setChosen(null, 0, "bad");                 // يرفض
        assertNotNull(WidgetActions.chosen(null));
    }
}
