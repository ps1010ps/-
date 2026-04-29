# 微信群聊毒舌吐槽机器人

一个基于 `wx4py + Spring Boot + LLM` 的微信群聊机器人。它会监听你指定的微信群消息，并由 AI 自主判断是否值得回复；有价值的话题会生成偏吐槽风格的回怼，无意义消息会跳过。

## 项目结构

```text
微信吐槽机器人/
├── spring-boot-api/     # Spring Boot 后端，负责调用大模型并生成回复
├── wxauto-bot/          # Python 微信客户端，负责监听群消息并发送回复
├── CLAUDE.md            # 仓库协作说明
└── 操作手册.md           # 面向使用者的详细操作文档
```

## 运行步骤

### 1. 启动 Spring Boot 后端

```bash
cd spring-boot-api

# Linux / macOS
export LLM_BASE_URL=https://你的中转站地址/v1
export LLM_API_KEY=你的-api-key
export LLM_MODEL=deepseek-chat

# Windows PowerShell
$env:LLM_BASE_URL="https://你的中转站地址/v1"
$env:LLM_API_KEY="你的-api-key"
$env:LLM_MODEL="deepseek-chat"

mvn spring-boot:run
```

默认监听：`http://localhost:8080`

### 2. 启动 Python 机器人

```bash
cd wxauto-bot
pip install -r requirements.txt
python bot.py
```

运行时输入要监听的群名，多个群可用英文逗号分隔，例如：`摸鱼群,项目组,技术交流群`。

## 回复逻辑

- 监听指定群的所有消息
- 每个群 10 秒内最多触发一次 AI 判断
- 服务端决定回复或跳过，不再依赖固定关键词
- 发送前随机延迟 1 到 3 秒
- 回复内容会经过敏感词过滤

## 注意事项

- 请先启动 `spring-boot-api`，再启动 `wxauto-bot`
- `wxauto-bot` 仅支持 Windows + 微信 PC 客户端
- 微信窗口必须保持可见，不能缩到系统托盘
- 建议使用小号运行，降低账号风险
- 不要在文档或源码中硬编码 API Key
