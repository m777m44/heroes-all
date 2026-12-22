package com.heroes.gpt;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ShellRunnerTest {

    @Test public void blocksDestructiveCommands() {
        assertTrue(ShellRunner.isForbidden("rm -rf /"));
        assertTrue(ShellRunner.isForbidden("mkfs.ext4 /dev/x"));
        assertTrue(ShellRunner.isForbidden("reboot"));
        assertTrue(ShellRunner.isForbidden(null));
    }

    @Test public void allowsSafeCommands() {
        assertFalse(ShellRunner.isForbidden("ls -la"));
        assertFalse(ShellRunner.isForbidden("pwd"));
        assertFalse(ShellRunner.isForbidden("df -h"));
    }

    @Test public void emptyCommandIsRejected() {
        assertFalse(ShellRunner.run(null, "  ").ok());
    }

    @Test public void presetsExist() {
        assertTrue(ShellRunner.presets().size() >= 3);
    }
}
