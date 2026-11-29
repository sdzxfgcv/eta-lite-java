package com.etalite.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;

/** 设置界面：Provider / 模型 / API Key / 协议 / 技能开关，全部原生控件。 */
public class SettingsActivity extends Activity {
    private ConfigStore cfg;
    private Spinner providerSpin, modelSpin;
    private EditText baseUrl, apiKey, modelCustom;
    private CheckBox skills;
    private final ArrayList<String> providerIds = new ArrayList<>();
    private final ArrayList<String> modelIds = new ArrayList<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("设置");
        cfg = new ConfigStore(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 24, 24, 24);
        int w = -1, h = -2;

        root.addView(label("Provider"));
        providerSpin = new Spinner(this);
        JSONObject cat = cfg.catalog();
        try {
            JSONArray keys = cat.names();
            if (keys != null) for (int i=0;i<keys.length();i++) providerIds.add(keys.getString(i));
        } catch (Exception e) {}
        providerSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, providerIds));
        providerSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { loadModels(providerIds.get(pos)); }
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

        root.addView(label("协议（openai / anthropic / gemini）"));
        protoField = new EditText(this); protoField.setText(cfg.getProtocol());
        root.addView(protoField);

        root.addView(label("自定义模型 ID（覆盖下拉选择）"));
        modelCustom = new EditText(this); modelCustom.setHint("留空则用下拉选择");
        root.addView(modelCustom);

        skills = new CheckBox(this); skills.setText("启用内置 Skills 提示词");
        skills.setChecked(cfg.skillsEnabled()); root.addView(skills);

        Button save = new Button(this); save.setText("保存");
        save.setOnClickListener(v -> {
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
        setContentView(root);

        int idx = providerIds.indexOf(cfg.getProvider());
        if (idx>=0) providerSpin.setSelection(idx); else loadModels(providerIds.isEmpty()?"":providerIds.get(0));
    }

    private TextView label(String s) { TextView t=new TextView(this); t.setText(s); t.setPadding(0,16,0,4); return t; }

    private void loadModels(String pid) {
        modelIds.clear();
        try {
            JSONObject p = cfg.catalog().getJSONObject(pid);
            String api = p.optString("api",""); String npm = p.optString("npm","");
            if (!api.isEmpty() && baseUrl != null) baseUrl.setText(api.replace("${CLOUDFLARE_ACCOUNT_ID}","xxxx"));
            if (npm.contains("anthropic")) protoFix("anthropic");
            else if (npm.contains("gemini") || "google".equals(pid)) protoFix("gemini");
            else protoFix("openai");
            JSONArray ms = p.getJSONArray("models");
            for (int i=0;i<ms.length();i++) modelIds.add(ms.getJSONObject(i).optString("id"));
        } catch (Exception e) {}
        if (modelSpin!=null) {
            android.widget.ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, modelIds);
            modelSpin.setAdapter(a);
            int mi = modelIds.indexOf(cfg.getModel()); if (mi>=0) modelSpin.setSelection(mi);
        }
    }
    private EditText protoField;
    private void protoFix(String v) { if (protoField != null) protoField.setText(v); }
}
