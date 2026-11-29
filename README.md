# Eta Lite (最小版)

从 Eta 项目提炼的"配置 + 简陋框架"最小实现：零第三方依赖，纯 Java + Android 原生控件，HttpURLConnection + org.json。R8 混淆 + 资源缩减已开启。

## 功能

- 多 Provider 聊天：OpenAI Chat Completions / Anthropic Messages / Gemini generateContent 三种协议
- SSE 流式输出（逐字显示）
- 模型目录：从 models.dev 提取 18 个主流 provider / 794 个模型，随 APK 打包
- 本地工具调用：get_current_time / calculate / save_note / recall_notes
- Skills 提示词注入：内置 skill-creator 文本注入 system prompt
- 设置页：Provider / 模型下拉、Base URL、API Key、协议切换、Skills 开关

## 不含（这些是 Eta 的系统级能力，配置无法复刻）

Xposed hook、电源键路由、无障碍 GUI 自动化、Root shell、PRoot Linux、后台虚拟显示、个人数据 API（短信/相册/健康）、MCP 远程工具、定时任务、角色卡。

## 使用

1. 安装 APK（debug 签名）
2. 打开 → 设置 → 选 Provider（如 openai / deepseek / openrouter），填 Base URL 与 API Key，选模型，选协议
3. 返回主界面对话

## 构建

GitHub Actions: `sdzxfgcv/eta-lite-java`，workflow 自动构建 release（unsigned）与 debug（signed）两个 APK。

## 体积

- debug APK（含签名）：约 41 KB
- release unsigned APK：约 29 KB
