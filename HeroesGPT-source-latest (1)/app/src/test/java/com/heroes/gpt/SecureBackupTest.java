package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import java.io.File;

import org.junit.Test;

public class SecureBackupTest {

    @Test public void nullFileIsSafe() {
        assertNull(SecureBackup.encrypt(null, null, "x"));
        assertNull(SecureBackup.decrypt(null, "x"));
    }

    @Test public void shaOfMissingIsEmpty() {
        assertEquals("", SecureBackup.sha256(new File("/لا/يوجد")));
    }

    @Test public void detectsExtension() {
        assertFalse(SecureBackup.isEncrypted(null));
        assertFalse(SecureBackup.isEncrypted(new File("a.zip")));
    }

    @Test public void reviewerGateBlocksSecrets() {
        assertFalse(Reviewer.gate("api_key = \"abcdefghijklmnopqrst\""));
        assertFalse(Reviewer.blockReason("eval(x)").isEmpty());
    }

    @Test public void reviewerGateAllowsClean() {
        assertEquals(true, Reviewer.gate("int x = 1;"));
        assertEquals("", Reviewer.blockReason("int x = 1;"));
    }
}
