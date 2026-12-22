package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ChatHubTest {

    @Test public void nullContextIsSafe() {
        assertTrue(ChatHub.all(null).isEmpty());
        assertTrue(ChatHub.search(null, "x").isEmpty());
        assertTrue(ChatHub.tags(null).isEmpty());
        assertTrue(ChatHub.pinned(null).isEmpty());
        assertEquals(0, ChatHub.count(null));
    }

    @Test public void mutationsDoNotThrow() {
        ChatHub.togglePin(null, "c1");
        ChatHub.addTag(null, "c1", "عمل");
        ChatHub.removeTag(null, "c1", "عمل");
        assertNotNull(ChatHub.tags(null));
    }

    @Test public void emptyTagIgnored() {
        ChatHub.addTag(null, "c1", "   ");
        assertTrue(ChatHub.tags(null).isEmpty());
    }
}
