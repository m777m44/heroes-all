package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ExporterTest {

    @Test public void markdownHasTitle() {
        String md = Exporter.render(Exporter.MD, "عنوان", "نص", 0);
        assertTrue(md.startsWith("# عنوان"));
    }

    @Test public void htmlEscapesTags() {
        String html = Exporter.render(Exporter.HTML, "<b>", "a < b", 0);
        assertTrue(html.contains("&lt;b&gt;"));
        assertTrue(html.contains("&lt; b"));
    }

    @Test public void csvQuotesEscaped() {
        String csv = Exporter.render(Exporter.CSV, "t\"x", "b", 0);
        assertTrue(csv.contains("\"t\"\"x\""));
    }

    @Test public void safeNameStripsBadChars() {
        assertEquals("a_b_c", Exporter.safeName("a/b:c"));
        assertEquals("chat", Exporter.safeName("  "));
    }

    @Test public void extensionsAndMimes() {
        assertEquals(".html", Exporter.extension(Exporter.HTML));
        assertEquals("text/csv", Exporter.mime(Exporter.CSV));
        assertEquals(4, Exporter.formats().size());
        assertNotNull(Exporter.render(null, null, null, 0));
    }
}
