package com.etalite.app;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/** Provider 客户端：用 HttpURLConnection 实现 OpenAI / Anthropic / Gemini 三种协议的流式对话。
 *  对应 Eta 的 AgentProvider + OpenAiChatCompletionsProvider + AnthropicMessagesProvider + GeminiInteractionsProvider。
 */
final class ProviderClient {
    interface Callback {
        void onDelta(String text);       // 增量文本
        void onToolCall(String name, String args);
        void onDone();
        void onError(String msg);
    }

    private final ConfigStore cfg;
    ProviderClient(ConfigStore cfg) { this.cfg = cfg; }

    void chat(ArrayList<JSONObject> messages, Callback cb) {
        String proto = cfg.getProtocol();
        try {
            if ("anthropic".equals(proto)) chatAnthropic(messages, cb);
            else if ("gemini".equals(proto)) chatGemini(messages, cb);
            else chatOpenAI(messages, cb);
        } catch (Exception e) { cb.onError(e.toString()); }
    }

    /** 构造系统提示（含启用的 skills 正文） */
    private String systemPrompt() {
        StringBuilder sb = new StringBuilder("You are a helpful assistant on Android.");
        if (cfg.skillsEnabled()) {
            for (String s : cfg.skillBodies()) { sb.append("\n\n").append(s.length() > 3000 ? s.substring(0,3000) : s); }
        }
        return sb.toString();
    }

    private HttpURLConnection open(String urlStr) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(urlStr).openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(30000); c.setReadTimeout(120000);
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("Authorization", "Bearer " + cfg.getApiKey());
        return c;
    }

    /** OpenAI Chat Completions SSE */
    private void chatOpenAI(ArrayList<JSONObject> messages, Callback cb) throws Exception {
        JSONObject body = new JSONObject();
        body.put("model", cfg.getModel());
        body.put("stream", true);
        body.put("messages", buildOpenAIMessages(messages));
        body.put("tools", new LocalTools(null).schemas());
        HttpURLConnection c = open(cfg.getBaseUrl().replaceAll("/+$","") + "/chat/completions");
        send(c, body.toString());
        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
        String line;
        while ((line = r.readLine()) != null) {
            if (!line.startsWith("data:")) continue;
            String data = line.substring(5).trim();
            if (data.equals("[DONE]")) break;
            try {
                JSONObject o = new JSONObject(data);
                JSONArray choices = o.optJSONArray("choices");
                if (choices == null || choices.length() == 0) continue;
                JSONObject delta = choices.getJSONObject(0).optJSONObject("delta");
                if (delta == null) continue;
                String content = delta.optString("content", "");
                if (!content.isEmpty()) cb.onDelta(content);
                JSONArray tcs = delta.optJSONArray("tool_calls");
                if (tcs != null) for (int i=0;i<tcs.length();i++) {
                    JSONObject tc = tcs.getJSONObject(i);
                    JSONObject fn = tc.optJSONObject("function");
                    if (fn != null && !fn.optString("name","").isEmpty())
                        cb.onToolCall(fn.getString("name"), fn.optString("arguments","{}"));
                }
            } catch (Exception ignored) {}
        }
        r.close(); c.disconnect(); cb.onDone();
    }

    private JSONArray buildOpenAIMessages(ArrayList<JSONObject> msgs) throws Exception {
        JSONArray arr = new JSONArray();
        arr.put(new JSONObject().put("role","system").put("content", systemPrompt()));
        for (JSONObject m : msgs) arr.put(m);
        return arr;
    }

    /** Anthropic Messages SSE */
    private void chatAnthropic(ArrayList<JSONObject> messages, Callback cb) throws Exception {
        JSONObject body = new JSONObject();
        body.put("model", cfg.getModel());
        body.put("max_tokens", 4096);
        body.put("stream", true);
        body.put("system", systemPrompt());
        JSONArray msgs = new JSONArray();
        for (JSONObject m : messages) {
            JSONObject x = new JSONObject();
            x.put("role", m.optString("role"));
            x.put("content", m.optString("content"));
            msgs.put(x);
        }
        body.put("messages", msgs);
        HttpURLConnection c = open(cfg.getBaseUrl().replaceAll("/+$","") + "/v1/messages");
        c.setRequestProperty("x-api-key", cfg.getApiKey());
        c.setRequestProperty("anthropic-version", "2023-06-01");
        send(c, body.toString());
        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
        String line;
        while ((line = r.readLine()) != null) {
            if (!line.startsWith("data:")) continue;
            try {
                JSONObject o = new JSONObject(line.substring(5).trim());
                String type = o.optString("type");
                if ("content_block_delta".equals(type)) {
                    JSONObject d = o.optJSONObject("delta");
                    if (d != null) { String t = d.optString("text",""); if(!t.isEmpty()) cb.onDelta(t); }
                }
            } catch (Exception ignored) {}
        }
        r.close(); c.disconnect(); cb.onDone();
    }

    /** Gemini generateContent（streamGenerateContent） */
    private void chatGemini(ArrayList<JSONObject> messages, Callback cb) throws Exception {
        StringBuilder parts = new StringBuilder("[");
        for (int i=0;i<messages.size();i++) {
            if (i>0) parts.append(",");
            JSONObject m = messages.get(i);
            String role = "assistant".equals(m.optString("role")) ? "model" : "user";
            parts.append(new JSONObject().put("role", role)
                .put("parts", new JSONArray().put(new JSONObject().put("text", m.optString("content")))).toString());
        }
        parts.append("]");
        JSONObject body = new JSONObject();
        body.put("contents", new JSONArray(parts.toString()));
        String url = cfg.getBaseUrl().replaceAll("/+$","") + "/models/" + cfg.getModel()
                   + ":streamGenerateContent?key=" + cfg.getApiKey() + "&alt=sse";
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("POST"); c.setDoOutput(true);
        c.setConnectTimeout(30000); c.setReadTimeout(120000);
        c.setRequestProperty("Content-Type","application/json");
        send(c, body.toString());
        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
        String line;
        while ((line = r.readLine()) != null) {
            if (!line.startsWith("data:")) continue;
            try {
                JSONObject o = new JSONObject(line.substring(5).trim());
                JSONArray cand = o.optJSONArray("candidates");
                if (cand==null || cand.length()==0) continue;
                JSONObject content = cand.getJSONObject(0).optJSONObject("content");
                if (content==null) continue;
                JSONArray ps = content.optJSONArray("parts");
                if (ps==null) continue;
                for(int i=0;i<ps.length();i++) {
                    String t = ps.getJSONObject(i).optString("text","");
                    if(!t.isEmpty()) cb.onDelta(t);
                }
            } catch (Exception ignored) {}
        }
        r.close(); c.disconnect(); cb.onDone();
    }

    private void send(HttpURLConnection c, String payload) throws Exception {
        byte[] b = payload.getBytes(StandardCharsets.UTF_8);
        c.setFixedLengthStreamingMode(b.length);
        OutputStream os = c.getOutputStream(); os.write(b); os.flush(); os.close();
    }
}
