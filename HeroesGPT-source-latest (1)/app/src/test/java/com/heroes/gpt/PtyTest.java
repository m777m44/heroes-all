package com.heroes.gpt;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PtyTest {

    @Test public void startsClosed() {
        Pty p = new Pty();
        assertFalse(p.running());
        assertTrue(p.all().isEmpty());
    }

    @Test public void execWithoutOpenFails() {
        Pty p = new Pty();
        assertFalse(p.exec("ls"));
    }

    @Test public void forbiddenCommandBlocked() {
        Pty p = new Pty();
        assertFalse(p.exec("rm -rf /"));
    }

    @Test public void tailAndClearAreSafe() {
        Pty p = new Pty();
        assertNotNull(p.tail(10));
        p.clear();
        assertTrue(p.all().isEmpty());
        p.close();
    }
}
