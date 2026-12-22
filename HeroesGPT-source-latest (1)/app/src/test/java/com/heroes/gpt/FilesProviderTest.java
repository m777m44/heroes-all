package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FilesProviderTest {

    @Test public void mimeTypes() {
        assertEquals("text/html", FilesProvider.mime("index.html"));
        assertEquals("image/png", FilesProvider.mime("a.PNG"));
        assertEquals("application/zip", FilesProvider.mime("x.zip"));
        assertEquals("application/octet-stream", FilesProvider.mime("file.xyz"));
        assertEquals("application/octet-stream", FilesProvider.mime(null));
    }

    @Test public void nullDirIsSafe() {
        assertTrue(FilesProvider.list(null, null).isEmpty());
    }

    @Test public void deleteOutsideIsRefused() {
        assertFalse(FilesProvider.delete(null, null));
    }
}
