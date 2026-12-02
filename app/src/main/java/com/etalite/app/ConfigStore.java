package com.etalite.app;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** 配置仓库：SharedPreferences 存用户配置，assets/catalog.json 存模型目录，assets/skills 存技能。 */
final class ConfigStore {
    private static final String PREF = "etalite";
    private final SharedPreferences sp;
    private JSONObject catalog;
    private JSONObject presets;
    private final List<String> skillNames = new ArrayList<>();
    private final List<String> skillBodies = new ArrayList<>();
    private String systemPrompt = "You are a helpful assistant on Android.";

    ConfigStore(Context ctx) {
        sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        catalog = CatalogLoader.simplify(new CatalogLoader(ctx).load());
        try {
            presets = new JSONObject(readAsset(ctx, "eta_presets.json"));
            systemPrompt = presets.optString("systemPrompt", systemPrompt);
        } catch (Exception e) { presets = new JSONObject(); }
        loadSkills(ctx);
    }

    private void loadSkills(Context ctx) {
        try {
            JSONArray arr = new JSONArray(readAsset(ctx, "skills/manifest.json"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String path = o.optString("assetPath");
                String file = path.substring(path.lastIndexOf('/') + 1) + ".md";
                try {
                    skillNames.add(o.optString("name"));
                    skillBodies.add(readAsset(ctx, "skills/" + file));
                } catch (Exception ignored) {}
            }
        } catch (Exception e) {}
    }

    static String readAsset(Context ctx, String name) throws Exception {
        InputStream in = ctx.getAssets().open(name);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096]; int n;
        while ((n = in.read(buf)) != -1) bos.write(buf, 0, n);
        in.close();
        return bos.toString("UTF-8");
    }

    String getBaseUrl() { return sp.getString("baseUrl", "https://api.openai.com/v1"); }
    void setBaseUrl(String v) { sp.edit().putString("baseUrl", v).apply(); }
    String getApiKey() { return sp.getString("apiKey", ""); }
    void setApiKey(String v) { sp.edit().putString("apiKey", v).apply(); }
    String getModel() { return sp.getString("model", "gpt-4o-mini"); }
    void setModel(String v) { sp.edit().putString("model", v).apply(); }
    String getProvider() { return sp.getString("provider", "openai"); }
    void setProvider(String v) { sp.edit().putString("provider", v).apply(); }
    /** 协议：openai / anthropic / gemini，由 provider 推断，可被手动覆盖 */
    String getProtocol() { return sp.getString("protocol", "openai"); }
    void setProtocol(String v) { sp.edit().putString("protocol", v).apply(); }
    boolean skillsEnabled() { return sp.getBoolean("skills", true); }
    void setSkills(boolean v) { sp.edit().putBoolean("skills", v).apply(); }

    JSONObject catalog() { return catalog; }
    void setCatalog(JSONObject c) { this.catalog = c; }
    JSONObject presets() { return presets; }
    String systemPrompt() { return systemPrompt; }
    List<String> skillNames() { return skillNames; }
    List<String> skillBodies() { return skillBodies; }
}
