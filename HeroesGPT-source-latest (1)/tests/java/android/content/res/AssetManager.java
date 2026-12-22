package android.content.res;

import java.io.IOException;
import java.io.InputStream;

/** Minimal host-side signature stub; no Android assets are loaded by unit tests. */
public class AssetManager {
    public InputStream open(String name) throws IOException {
        throw new IOException("Assets are unavailable in JVM tests: " + name);
    }
}
