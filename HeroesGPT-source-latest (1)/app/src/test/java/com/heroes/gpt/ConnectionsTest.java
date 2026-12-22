package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ConnectionsTest {

    @Test public void nullProviderIsNotReady() {
        assertFalse(Connections.ready(null));
    }

    @Test public void keylessProviderIsReady() {
        Provider p = new Provider();
        p.noKeyNeeded = true;
        assertTrue(Connections.ready(p));
    }

    @Test public void emptyKeyIsNotReady() {
        Provider p = new Provider();
        p.noKeyNeeded = false;
        p.key = "   ";
        assertFalse(Connections.ready(p));
    }

    @Test public void redactHidesSecrets() {
        String out = Connections.redact("key=sk-abcdefghijklmnop and hf_1234567890xyz");
        assertFalse(out.contains("abcdefghijklmnop"));
        assertFalse(out.contains("1234567890xyz"));
    }

    @Test public void reportAndExportAreSafe() {
        assertNotNull(Connections.report(null));
        assertEquals("[]", Connections.export(null));
    }
}
