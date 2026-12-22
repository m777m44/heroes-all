package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class ChatCardsTest {

    @Test public void extractsCodeBlock() {
        List<ChatCards.Card> c = ChatCards.parse("نص\n```java\nint x = 1;\n```\nبعد");
        assertEquals(3, c.size());
        assertEquals(ChatCards.CODE, c.get(1).kind);
        assertEquals("JAVA", c.get(1).title);
        assertTrue(c.get(1).body.contains("int x"));
    }

    @Test public void detectsTable() {
        String t = "| a | b |\n|---|---|\n| 1 | 2 |";
        assertTrue(ChatCards.looksLikeTable(t));
    }

    @Test public void detectsImage() {
        List<ChatCards.Card> c = ChatCards.parse("![x](https://e.com/a.png)");
        assertEquals(ChatCards.IMAGE, c.get(0).kind);
    }

    @Test public void detectsFileLink() {
        List<ChatCards.Card> c = ChatCards.parse("[تقرير](https://e.com/r.pdf)");
        assertEquals(ChatCards.FILE, c.get(0).kind);
    }

    @Test public void plainTextStaysText() {
        List<ChatCards.Card> c = ChatCards.parse("مرحبا كيف حالك");
        assertEquals(1, c.size());
        assertEquals(ChatCards.TEXT, c.get(0).kind);
    }

    @Test public void htmlRendersCodeAndEscapes() {
        String html = ChatCards.renderHtml("```js\nvar a = 1 < 2;\n```");
        assertTrue(html.contains("<pre>"));
        assertTrue(html.contains("&lt; 2"));
        assertTrue(html.contains("dir=\"rtl\""));
    }

    @Test public void htmlRendersTable() {
        String html = ChatCards.renderHtml("| a | b |\n|---|---|\n| 1 | 2 |");
        assertTrue(html.contains("<table>"));
        assertTrue(html.contains("<th>a</th>"));
    }

    @Test public void htmlIsSafeForEmpty() {
        assertTrue(ChatCards.renderHtml(null).contains("</html>"));
    }

    @Test public void emptyIsSafe() {
        assertTrue(ChatCards.parse(null).isEmpty());
        assertEquals("نص فقط", ChatCards.summary(null));
    }

    @Test public void summaryCounts() {
        String s = "```js\nvar a=1\n```\n| a | b |\n|---|---|\n| 1 | 2 |";
        assertTrue(ChatCards.summary(s).contains("كود"));
    }
}
