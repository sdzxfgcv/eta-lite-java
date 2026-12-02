package com.etalite.app;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

/**
 * 模型目录动态加载器。
 * 数据源优先级：磁盘缓存 → models.dev/api.json（gzip）→ 内置精简目录兜底。
 * 相比预打包，能拿到全部 provider 和实时更新的模型；缓存 24 小时。
 */
final class CatalogLoader {
    private static final String URL_MODELS_DEV = "https://models.dev/api.json";
    private static final long CACHE_TTL = 24L * 60 * 60 * 1000;

    interface Callback {
        void onLoaded(JSONObject catalog, String source);
        void onError(String msg);
    }

    private final Context ctx;
    CatalogLoader(Context ctx) { this.ctx = ctx; }

    /** 同步加载：优先缓存，其次网络，最后内置兜底 */
    JSONObject load() {
        JSONObject cached = loadCache();
        if (cached != null && cached.length() > 0) return cached;
        JSONObject net = fetch();
        if (net != null && net.length() > 0) { saveCache(net.toString()); return net; }
        return fallback();
    }

    /** 异步强制刷新（设置页下拉刷新用） */
    void refresh(Callback cb) {
        new Thread(() -> {
            try {
                JSONObject net = fetch();
                if (net == null || net.length() == 0) { cb.onError("拉取失败，保留现有目录"); return; }
                saveCache(net.toString());
                cb.onLoaded(net, "models.dev/api.json (实时)");
            } catch (Throwable t) { cb.onError(t.toString()); }
        }).start();
    }

    private JSONObject fetch() {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(URL_MODELS_DEV).openConnection();
            c.setRequestMethod("GET");
            c.setConnectTimeout(20000);
            c.setReadTimeout(120000);
            // 不主动设置 Accept-Encoding；服务器默认 gzip，手动解压
            if (c.getResponseCode() != 200) return null;
            byte[] raw = readAll(c.getInputStream());
            String encoding = c.getContentEncoding();
            String json;
            if (encoding != null && encoding.toLowerCase().contains("gzip")) {
                java.io.ByteArrayInputStream bin = new java.io.ByteArrayInputStream(raw);
                GZIPInputStream gz = new GZIPInputStream(bin);
                json = new String(readAll(gz), StandardCharsets.UTF_8);
                gz.close();
            } else {
                json = new String(raw, StandardCharsets.UTF_8);
            }
            c.disconnect();
            return new JSONObject(json);
        } catch (Throwable t) { return null; }
    }

    private byte[] readAll(java.io.InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[16384]; int n;
        while ((n = in.read(buf)) != -1) bos.write(buf, 0, n);
        in.close();
        return bos.toByteArray();
    }

    private File cacheFile() { return new File(ctx.getCacheDir(), "models_catalog.json"); }

    private JSONObject loadCache() {
        try {
            File f = cacheFile();
            if (!f.exists() || System.currentTimeMillis() - f.lastModified() > CACHE_TTL) return null;
            FileInputStream in = new FileInputStream(f);
            String s = new String(readAll(in), StandardCharsets.UTF_8);
            return new JSONObject(s);
        } catch (Throwable t) { return null; }
    }

    private void saveCache(String json) {
        try {
            FileOutputStream out = new FileOutputStream(cacheFile());
            out.write(json.getBytes(StandardCharsets.UTF_8)); out.close();
        } catch (Throwable ignored) {}
    }

    private JSONObject fallback() {
        try { return new JSONObject(ConfigStore.readAsset(ctx, "catalog_fallback.json")); }
        catch (Throwable t) { return new JSONObject(); }
    }

    /** 把 models.dev 的 provider 数据规范化为客户端易用的结构 */
    static JSONObject simplify(JSONObject catalog) {
        JSONObject out = new JSONObject();
        JSONArray names = catalog.names();
        if (names == null) return out;
        try {
            for (int i = 0; i < names.length(); i++) {
                String pid = names.getString(i);
                JSONObject p = catalog.getJSONObject(pid);
                JSONObject sp = new JSONObject();
                String npm = p.optString("npm", "");
                String proto;
                if (npm.contains("anthropic")) proto = "anthropic";
                else if (npm.contains("google") || npm.contains("gemini") || npm.contains("vertex")) proto = "gemini";
                else proto = "openai";
                sp.put("name", p.optString("name", pid));
                sp.put("api", p.optString("api", ""));
                sp.put("env", new JSONArray(p.optJSONArray("env") == null ? new JSONArray() : p.optJSONArray("env")));
                sp.put("protocol", proto);
                JSONArray models = new JSONArray();
                JSONObject mm = p.optJSONObject("models");
                if (mm != null) {
                    JSONArray mn = mm.names();
                    if (mn != null) for (int j = 0; j < mn.length(); j++) {
                        JSONObject m = mm.getJSONObject(mn.getString(j));
                        JSONObject sm = new JSONObject();
                        sm.put("id", m.optString("id", mn.getString(j)));
                        sm.put("name", m.optString("name", ""));
                        sm.put("tool", m.optBoolean("tool_call", false));
                        sm.put("img", m.optBoolean("attachment", false));
                        sm.put("ctx", (m.optJSONObject("limit") == null ? 0 : m.optJSONObject("limit").optInt("context", 0)));
                        models.put(sm);
                    }
                }
                sp.put("models", models);
                out.put(pid, sp);
            }
        } catch (Throwable ignored) {}
        return out;
    }
}
