# Eta Lite v0.3（Eta 配置资产版）

零第三方依赖，纯 Java + Android 原生控件，HttpURLConnection + org.json，R8 + 资源缩减。

## 从 Eta 提取并集成的配置资产

| 配置 | 来源 | 用途 |
|---|---|---|
| 12 个内置 Provider 预设 | `data/provider/BuiltinProviders.kt` | 一键填入 baseUrl / 协议 / 推荐模型，覆盖 OpenAI、Anthropic、百炼、DeepSeek、Kimi、MiMo、MiniMax、StepFun、硅基流动、OpenRouter、xAI、Gemini |
| Eta 系统提示词 | `BuiltinProviders.kt` | 中文助手人设："你是 Eta Lite…使用用户的语言，简洁、直接、自然" |
| 2 个内置 Skill | `assets/builtin_skills/` | skill-creator、skill-installer 的 SKILL.md，注入 system prompt |
| 模型目录 | `models.dev/api.json` | 运行时动态拉取 326 provider / 9793 模型（v0.2 起） |

## 功能

- 三协议流式聊天（OpenAI / Anthropic / Gemini SSE）
- 动态模型目录（24h 缓存 + 一键刷新 + 离线兜底）
- Eta 预设一键配置（国内服务 URL 与官方保持一致）
- 4 个本地工具（时间/计算/笔记存取）
- Skills 提示词注入

## 不含（系统级能力，配置无法复刻）

Xposed hook、GUI 自动化、Root shell、PRoot、个人数据 API、MCP、定时任务、角色卡、图像生成、Codex/Grok 订阅登录。

## 体积

debug APK（含签名）约 47 KB；release unsigned 约 34 KB。

## 构建

`github.com/sdzxfgcv/eta-lite-java`，GitHub Actions 自动构建双 APK。

## 许可说明

配置数据/文案提取自 Eta（GPL-3.0），复用请遵守原项目许可；模型目录来自 models.dev（MIT）。
