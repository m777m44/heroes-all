package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class EventsTest {

    @Test public void recordsAndReads() {
        Events.clear();
        Events.start("run");
        Events.done("finished");
        assertEquals(2, Events.size());
        assertTrue(Events.recent(1).get(0).text.contains("finished"));
    }

    @Test public void errorsAreFiltered() {
        Events.clear();
        Events.error("boom");
        Events.done("ok");
        assertEquals(1, Events.errors(5).size());
    }

    @Test public void clearEmpties() {
        Events.clear();
        assertEquals(0, Events.size());
        assertEquals("لا أحداث.", Events.report(10));
    }

    @Test public void capsAtMax() {
        Events.clear();
        for (int i = 0; i < 350; i++) Events.tool("t" + i);
        assertEquals(300, Events.size());
    }
}
