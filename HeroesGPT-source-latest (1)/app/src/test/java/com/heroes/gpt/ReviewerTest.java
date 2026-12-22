package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class ReviewerTest {

    private static boolean has(String level, List<Reviewer.Finding> f) {
        for (Reviewer.Finding x : f) if (x.level.equals(level)) return true;
        return false;
    }

    @Test public void detectsExposedSecret() {
        List<Reviewer.Finding> f = Reviewer.review("String api_key = \"abcdef1234567890xyz\";");
        assertTrue(has("BLOCKER", f));
    }

    @Test public void detectsCleartextHttp() {
        List<Reviewer.Finding> f = Reviewer.review("fetch('http://example.com/api')");
        assertTrue(has("BLOCKER", f));
    }

    @Test public void localhostIsAllowed() {
        List<Reviewer.Finding> f = Reviewer.review("fetch('http://127.0.0.1:8787/x')");
        assertEquals(1, f.size());
        assertEquals("clean", f.get(0).rule);
    }

    @Test public void detectsEval() {
        assertTrue(has("BLOCKER", Reviewer.review("eval(userInput)")));
    }

    @Test public void detectsFloatMoney() {
        assertTrue(has("WARN", Reviewer.review("price = 19.99;")));
    }

    @Test public void detectsEmptyCatch() {
        assertTrue(has("WARN", Reviewer.review("try { x(); } catch (Exception e) { }")));
    }

    @Test public void detectsTodo() {
        assertEquals("todo", Reviewer.review("// TODO: fix this").get(0).rule);
    }

    @Test public void detectsHardcodedPath() {
        assertTrue(has("WARN", Reviewer.review("open('/sdcard/file.txt')")));
    }

    @Test public void detectsBlockingSleep() {
        assertTrue(has("WARN", Reviewer.review("Thread.sleep(5000);")));
    }

    @Test public void detectsNoTimeout() {
        assertTrue(has("WARN", Reviewer.review("conn.openConnection()")));
    }

    @Test public void cleanCodePasses() {
        assertEquals("clean", Reviewer.review("int x = 1;").get(0).rule);
    }
}
