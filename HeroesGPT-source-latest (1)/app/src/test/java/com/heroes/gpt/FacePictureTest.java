package com.heroes.gpt;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class FacePictureTest {

    @Test public void noPictureByDefault() {
        assertFalse(FacePicture.has(null));
        assertNull(FacePicture.path(null));
    }

    @Test public void clearIsSafe() {
        FacePicture.clear(null);
    }

    @Test public void saveWithNullIsRefused() {
        assertFalse(FacePicture.save(null, null));
    }
}
