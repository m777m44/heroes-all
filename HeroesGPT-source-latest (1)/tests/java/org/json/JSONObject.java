package org.json;

/** Minimal host-side signature stub for methods not exercised by JVM logic tests. */
public class JSONObject {
    public JSONObject() { }
    public JSONObject(String json) { }
    public String optString(String key, String fallback) { return fallback; }
    public JSONArray optJSONArray(String key) { return null; }
}
