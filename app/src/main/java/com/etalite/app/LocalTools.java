package com.etalite.app;

import org.json.JSONArray;
import org.json.JSONObject;

/** 极简本地工具集：时间、计算器、笔记记忆。对应 Eta 的 tool-calling 能力的精简版。 */
final class LocalTools {
    private final android.content.Context ctx;

    LocalTools(android.content.Context ctx) { this.ctx = ctx; }

    JSONArray schemas() {
        JSONArray tools = new JSONArray();
        try {
            tools.put(schema("get_current_time", "获取当前日期和时间"));
            tools.put(schema("calculate", "计算数学表达式，如 2+3*4"));
            tools.put(schema("save_note", "保存一条笔记到手机本地"));
            tools.put(schema("recall_notes", "读取已保存的笔记列表"));
        } catch (Exception e) {}
        return tools;
    }

    private JSONObject schema(String name, String desc) throws Exception {
        JSONObject o = new JSONObject();
        o.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", name); f.put("description", desc);
        JSONObject params = new JSONObject();
        params.put("type", "object");
        if (name.equals("calculate") || name.equals("save_note")) {
            params.put("properties", new JSONObject().put(
                name.equals("calculate") ? "expression" : "text",
                new JSONObject().put("type", "string")));
        }
        f.put("parameters", params);
        o.put("function", f);
        return o;
    }

    String execute(String name, JSONObject args) {
        try {
            switch (name) {
                case "get_current_time":
                    return java.text.DateFormat.getDateTimeInstance().format(new java.util.Date());
                case "calculate": {
                    String expr = args.optString("expression", "");
                    return eval(expr);
                }
                case "save_note": {
                    String text = args.optString("text", "");
                    java.io.File dir = new java.io.File(ctx.getFilesDir(), "notes");
                    dir.mkdirs();
                    java.io.File f = new java.io.File(dir, System.currentTimeMillis() + ".txt");
                    java.io.FileOutputStream out = new java.io.FileOutputStream(f);
                    out.write(text.getBytes("UTF-8")); out.close();
                    return "saved:" + f.getName();
                }
                case "recall_notes": {
                    java.io.File dir = new java.io.File(ctx.getFilesDir(), "notes");
                    java.io.File[] fs = dir.listFiles();
                    if (fs == null || fs.length == 0) return "(no notes)";
                    StringBuilder sb = new StringBuilder();
                    for (java.io.File f : fs) {
                        java.io.FileInputStream in = new java.io.FileInputStream(f);
                        byte[] b = new byte[(int) f.length()]; in.read(b); in.close();
                        sb.append(new String(b, "UTF-8")).append("\n");
                    }
                    return sb.toString();
                }
                default: return "unknown tool: " + name;
            }
        } catch (Exception e) { return "error: " + e.getMessage(); }
    }

    /** 递归下降计算器，纯 Java，无第三方依赖 */
    private static String eval(String expr) {
        try { return String.valueOf(doubleEval(expr)); }
        catch (Throwable t) { return "invalid: " + expr; }
    }
    private static double doubleEval(String s) {
        final String[] src = {s.replaceAll("\\s+", "")};
        class P {
            int i;
            double expr() { double v = term(); while (i < src[0].length() && (src[0].charAt(i)=='+'||src[0].charAt(i)=='-')) { char op=src[0].charAt(i++); double r=term(); v = op=='+'?v+r:v-r; } return v; }
            double term() { double v = fact(); while (i < src[0].length() && (src[0].charAt(i)=='*'||src[0].charAt(i)=='/')) { char op=src[0].charAt(i++); double r=fact(); v = op=='*'?v*r:v/r; } return v; }
            double fact() {
                if (i < src[0].length() && src[0].charAt(i)=='(') { i++; double v=expr(); if(i<src[0].length()) i++; return v; }
                int st=i; while(i<src[0].length() && (Character.isDigit(src[0].charAt(i))||src[0].charAt(i)=='.')) i++;
                return Double.parseDouble(src[0].substring(st,i));
            }
        }
        return new P().expr();
    }
}
