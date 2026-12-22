package android.content;

import android.content.res.AssetManager;

/** Minimal host-side signature stub for JVM-only logic tests. */
public abstract class Context {
    public abstract AssetManager getAssets();
}
