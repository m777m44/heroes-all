package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Test;

public class PrivateLeftTest {

    @Test public void nullContextIsSafe() {
        assertTrue(PrivateLeft.scan(null).isEmpty());
        assertEquals(0L, PrivateLeft.total(null));
        assertNotNull(PrivateLeft.report(null));
    }

    @Test public void missingFileIsZero() {
        assertEquals(0L, PrivateLeft.sizeOf(null));
        assertEquals(0L, PrivateLeft.sizeOf(new File("/لا/يوجد")));
    }
}
