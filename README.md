# Eta Lite v0.2（动态模型目录）

零第三方依赖，纯 Java + Android 原生控件，HttpURLConnection + org.json，R8 + 资源缩减。

## v0.2 新特性：运行时动态拉取模型列表

不再依赖预打包的静态目录。启动时从 `https://models.dev/api.json` 拉取（gzip 传输约 695 KB），解析后按 npm 包自动推断协议（openai / anthropic / gemini）。

- **数据源**：models.dev/api.json（实测 326 provider / 9793 模型，11 月版本为 223/8173，说明实时更新有效）
- **缓存**：磁盘缓存 24 小时，离线可用
- **降级**：网络失败时用内置 `catalog_fallback.json`（18 provider / 794 模型）
- **手动刷新**：设置页「刷新模型列表」按钮强制拉取
- **状态显示**：设置页顶部显示当前目录的 provider / 模型数量与来源

## 功能

- 三协议流式聊天（OpenAI / Anthropic / Gemini SSE）
- 模型目录下拉（326 provider，协议自动推断，Base URL 自动填）
- 4 个本地工具（时间/计算/笔记存取）
- Skills 提示词注入

## 不含

Xposed hook、GUI 自动化、Root shell、PRoot、个人数据 API、MCP、定时任务、角色卡。

## 体积

debug APK（含签名）约 45 KB；release unsigned 约 32 KB。模型数据不在包内，随用随取。

## 仓库与构建

`github.com/sdzxfgcv/eta-lite-java`，GitHub Actions 自动构建双 APK。
