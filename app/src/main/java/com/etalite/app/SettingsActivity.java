package com.etalite.app;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;

/** 设置界面：Provider / 模型 / API Key / 协议 / 技能开关，全部原生控件。
 *  模型目录运行时从 models.dev 拉取，支持一键刷新。 */
public class SettingsActivity extends Activity {
    private ConfigStore cfg;
    private Spinner providerSpin, modelSpin;
    private EditText baseUrl, apiKey, modelCustom, protoField;
    private CheckBox skills;
    private TextView catalogInfo;
    private Button refreshBtn;
    private final ArrayList<String> providerIds = new ArrayList<>();
    private final ArrayList<String> modelIds = new ArrayList<>();
    private final ArrayList<String> presetIds = new ArrayList<>();
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("设置");
        cfg = new ConfigStore(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 24, 24, 24);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));
        setContentView(scroll);

        // 目录状态 + 刷新按钮
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        catalogInfo = new TextView(this);
        catalogInfo.setTextSize(12);
        catalogInfo.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        refreshBtn = new Button(this);
        refreshBtn.setText("刷新模型列表");
        refreshBtn.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        refreshBtn.setOnClickListener(v -> refreshCatalog());
        topBar.addView(catalogInfo);
        topBar.addView(refreshBtn);
        root.addView(topBar);
        updateCatalogInfo("已加载");

        // Eta 内置预设（来自 Eta 的 BuiltinProviders 配置，12 家国内+海外服务）
        root.addView(label("Eta 内置预设（一键填入 URL/协议/模型）"));
        Spinner presetSpin = new Spinner(this);
        presetIds.clear();
        try {
            JSONArray ps = cfg.presets().getJSONArray("presets");
            for (int i = 0; i < ps.length(); i++)
                presetIds.add(ps.getJSONObject(i).optString("name") + " (" + ps.getJSONObject(i).optString("id") + ")");
        } catch (Throwable ignored) {}
        presetSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, presetIds));
        presetSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { applyPreset(pos); }
            public void onNothingSelected(AdapterView<?> p) {}
        });
        root.addView(presetSpin);

        root.addView(label("Provider（动态目录）"));
        providerSpin = new Spinner(this);
        providerSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, providerIds));
        providerSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (pos < providerIds.size()) loadModels(providerIds.get(pos));
            }
            public void onNothingSelected(AdapterView<?> p) {}
        });
        root.addView(providerSpin);

        root.addView(label("Model"));
        modelSpin = new Spinner(this);
        modelSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, modelIds));
        root.addView(modelSpin);

        root.addView(label("Base URL（OpenAI 兼容填 /v1）"));
        baseUrl = new EditText(this); baseUrl.setHint("https://api.openai.com/v1");
        baseUrl.setText(cfg.getBaseUrl()); root.addView(baseUrl);

        root.addView(label("API Key"));
        apiKey = new EditText(this); apiKey.setHint("sk-..."); apiKey.setText(cfg.getApiKey());
        root.addView(apiKey);

        root.addView(label("协议（openai / anthropic / gemini，选 Provider 自动推断）"));
        protoField = new EditText(this); protoField.setText(cfg.getProtocol());
        root.addView(protoField);

        root.addView(label("自定义模型 ID（覆盖下拉选择）"));
        modelCustom = new EditText(this); modelCustom.setHint("留空则用下拉选择");
        root.addView(modelCustom);

        skills = new CheckBox(this); skills.setText("启用内置 Skills 提示词");
        skills.setChecked(cfg.skillsEnabled()); root.addView(skills);

        Button save = new Button(this); save.setText("保存");
        save.setOnClickListener(v -> {
            if (!providerIds.isEmpty())
                cfg.setProvider(providerIds.get(providerSpin.getSelectedItemPosition()));
            cfg.setBaseUrl(baseUrl.getText().toString().trim());
            cfg.setApiKey(apiKey.getText().toString().trim());
            cfg.setProtocol(protoField.getText().toString().trim().toLowerCase());
            String m = modelCustom.getText().toString().trim();
            if (m.isEmpty() && modelSpin.getSelectedItem()!=null) m = modelSpin.getSelectedItem().toString();
            if (!m.isEmpty()) cfg.setModel(m);
            cfg.setSkills(skills.isChecked());
            Toast.makeText(this, "已保存", Toast.LENGTH_SHORT).show();
            finish();
        });
        root.addView(save);

        fillProviders();
    }

    private TextView label(String s) {
        TextView t = new TextView(this); t.setText(s); t.setPadding(0,16,0,4); return t;
    }

    private void updateCatalogInfo(String suffix) {
        int pc = 0, mc = 0;
        try {
            JSONObject cat = cfg.catalog();
            pc = cat.length();
            for (int i = 0; i < cat.length(); i++) {
                JSONArray ms = cat.names();
                if (ms != null) mc += cat.getJSONObject(ms.getString(i)).optJSONArray("models").length();
            }
        } catch (Throwable ignored) {}
        catalogInfo.setText("目录: " + pc + " provider / " + mc + " 模型 · " + suffix);
    }

    private void applyPreset(int pos) {
        if (pos < 0 || pos >= presetIds.size()) return;
        try {
            JSONObject pr = cfg.presets().getJSONArray("presets").getJSONObject(pos);
            baseUrl.setText(pr.optString("baseUrl"));
            protoField.setText(pr.optString("protocol"));
            JSONArray ms = pr.optJSONArray("models");
            if (ms != null && ms.length() > 0 && modelCustom != null)
                modelCustom.setHint("推荐: " + ms.getString(0));
        } catch (Throwable ignored) {}
    }

    private void fillProviders() {
        providerIds.clear();
        try {
            JSONArray keys = cfg.catalog().names();
            if (keys != null) {
                java.util.List<String> sorted = new ArrayList<>();
                for (int i=0;i<keys.length();i++) sorted.add(keys.getString(i));
                java.util.Collections.sort(sorted);
                providerIds.addAll(sorted);
            }
        } catch (Throwable ignored) {}
        providerSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, providerIds));
        int idx = providerIds.indexOf(cfg.getProvider());
        if (idx >= 0) providerSpin.setSelection(idx);
        if (!providerIds.isEmpty()) loadModels(providerIds.get(providerSpin.getSelectedItemPosition()));
    }

    private void loadModels(String pid) {
        modelIds.clear();
        try {
            JSONObject p = cfg.catalog().getJSONObject(pid);
            String api = p.optString("api", "");
            String proto = p.optString("protocol", "openai");
            if (!api.isEmpty() && baseUrl != null) baseUrl.setText(api.replace("${CLOUDFLARE_ACCOUNT_ID}","xxxx"));
            if (protoField != null) protoField.setText(proto);
            JSONArray ms = p.optJSONArray("models");
            if (ms != null) for (int i=0;i<ms.length();i++) modelIds.add(ms.getJSONObject(i).optString("id"));
        } catch (Throwable ignored) {}
        if (modelSpin != null) {
            modelSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, modelIds));
            int mi = modelIds.indexOf(cfg.getModel()); if (mi>=0) modelSpin.setSelection(mi);
        }
    }

    private void refreshCatalog() {
        refreshBtn.setEnabled(false);
        catalogInfo.setText("正在拉取 models.dev/api.json …");
        new CatalogLoader(this).refresh(new CatalogLoader.Callback() {
            @Override public void onLoaded(JSONObject raw, String source) {
                ui.post(() -> {
                    cfg.setCatalog(CatalogLoader.simplify(raw));
                    fillProviders();
                    updateCatalogInfo(source);
                    refreshBtn.setEnabled(true);
                    Toast.makeText(SettingsActivity.this, "模型列表已更新", Toast.LENGTH_SHORT).show();
                });
            }
            @Override public void onError(String msg) {
                ui.post(() -> {
                    updateCatalogInfo("刷新失败");
                    refreshBtn.setEnabled(true);
                    Toast.makeText(SettingsActivity.this, msg, Toast.LENGTH_LONG).show();
                });
            }
        });
    }
}
