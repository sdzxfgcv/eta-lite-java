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

/** 主聊天界面：原生控件 ListView + EditText + Button，零依赖。 */
public class MainActivity extends Activity {
    private ConfigStore cfg;
    private ArrayList<JSONObject> history = new ArrayList<>();
    private ArrayList<String> display = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private EditText input;
    private TextView status;
    private ListView list;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean busy = false;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cfg = new ConfigStore(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = 16;

        status = new TextView(this);
        status.setText("Eta Lite · " + cfg.getProvider() + " / " + cfg.getModel());
        status.setPadding(pad, 12, pad, 4);
        status.setTextSize(13);
        root.addView(status);

        list = new ListView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1f);
        list.setLayoutParams(lp);
        list.setDividerHeight(1);
        display.add("欢迎使用 Eta Lite\n配置 API Key 后即可对话。点右上角设置选择 Provider / 模型。");
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, display);
        list.setAdapter(adapter);
        root.addView(list);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        input = new EditText(this);
        input.setHint("输入消息…");
        input.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        bar.addView(input);
        Button send = new Button(this); send.setText("发送");
        send.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        send.setOnClickListener(v -> send());
        bar.addView(send);
        Button set = new Button(this); set.setText("设置");
        set.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        set.setOnClickListener(v -> startActivity(new android.content.Intent(this, SettingsActivity.class)));
        bar.addView(set);
        root.addView(bar);
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        status.setText("Eta Lite · " + cfg.getProvider() + " / " + cfg.getModel());
    }

    private void send() {
        if (busy) { Toast.makeText(this, "正在回复中…", Toast.LENGTH_SHORT).show(); return; }
        final String text = input.getText().toString().trim();
        if (text.isEmpty()) return;
        input.setText("");
        append("我: " + text);
        append("助手: ");   // 占位，后续增量更新这一行
        try { history.add(new JSONObject().put("role","user").put("content", text)); } catch(Exception e){}
        busy = true;
        status.setText("生成中…");
        final StringBuilder reply = new StringBuilder();
        final LocalTools tools = new LocalTools(this);

        new Thread(() -> {
            final ArrayList<String> pendingToolCalls = new ArrayList<>();
            new ProviderClient(cfg).chat(history, new ProviderClient.Callback() {
                @Override public void onDelta(String s) {
                    reply.append(s);
                    ui.post(() -> { if (display.size()>0) display.set(display.size()-1, "助手: " + reply); adapter.notifyDataSetChanged(); });
                }
                @Override public void onToolCall(String name, String args) { pendingToolCalls.add(name+"|"+args); }
                @Override public void onDone() {
                    for (String call : pendingToolCalls) {
                        String[] p = call.split("\\|", 2);
                        String result = tools.execute(p[0], safeJson(p[1]));
                        final String line = "\n[工具 " + p[0] + "] → " + result;
                        ui.post(() -> { reply.append(line); display.set(display.size()-1, "助手: " + reply); adapter.notifyDataSetChanged(); });
                        try { history.add(new JSONObject().put("role","assistant").put("content","[called "+p[0]+"]")); } catch(Exception e){}
                        try { history.add(new JSONObject().put("role","user").put("content","tool result: "+result)); } catch(Exception e){}
                    }
                    try { history.add(new JSONObject().put("role","assistant").put("content", reply.toString())); } catch(Exception e){}
                    ui.post(() -> { busy=false; status.setText("Eta Lite · " + cfg.getProvider() + " / " + cfg.getModel()); });
                }
                @Override public void onError(String msg) {
                    ui.post(() -> { busy=false; status.setText("错误"); append("错误: " + msg); });
                }
            });
        }).start();
    }

    private JSONObject safeJson(String s) {
        try { return new JSONObject(s); } catch(Exception e) { return new JSONObject(); }
    }
    private void append(String s) { display.add(s); adapter.notifyDataSetChanged(); list.setSelection(display.size()-1); }
}
