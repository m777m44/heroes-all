package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNotNull;

import org.junit.Test;

public class BackupAutoTest {

    @Test public void defaultIntervalIsDaily() {
        assertEquals(24, Backup.intervalHours(null));
    }

    @Test public void keepCountIsAtLeastOne() {
        assertEquals(5, Backup.keepCount(null));
    }

    @Test public void firstRunIsDue() {
        // بلا سياق لا يوجد وقت سابق => مستحق (ما لم يُعطّل)
        assertTrue(Backup.isDue(null));
    }

    @Test public void lastAtDefaultsToZero() {
        assertEquals(0L, Backup.lastAt(null));
    }

    @Test public void statusIsSafe() {
        assertNotNull(Backup.status(null));
        assertNotNull(Backup.list(null));
    }
}
