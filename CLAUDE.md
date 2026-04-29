# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 项目概述

这是一个微信群聊吐槽机器人项目，当前只保留两部分：

- `spring-boot-api/`：共享后端服务，负责调用 LLM、判断是否回复、过滤敏感词
- `wxauto-bot/`：Python 微信客户端，基于 `wx4py` 监听群消息并调用后端 API

系统流程：

```text
微信群消息 -> wxauto-bot -> Spring Boot API -> LLM API -> 回复文本
```

`wechat-bot/` 已删除，后续修改不要再假设仓库中存在 Node.js / Wechaty 实现。

## 开发命令

### Spring Boot API

```bash
cd spring-boot-api

# Linux / macOS
export LLM_BASE_URL=https://your-api-gateway/v1
export LLM_API_KEY=your-api-key
export LLM_MODEL=deepseek-chat

# Windows PowerShell
$env:LLM_BASE_URL="https://your-api-gateway/v1"
$env:LLM_API_KEY="your-api-key"
$env:LLM_MODEL="deepseek-chat"

# 启动
mvn spring-boot:run

# 打包
mvn clean package

# 测试
mvn test
```

默认地址：`http://localhost:8080`

### Python 机器人

```bash
cd wxauto-bot

pip install -r requirements.txt
python bot.py
```

运行前需要确保 Windows 微信 PC 客户端已登录，且窗口可见。

## 架构说明

### 消息处理流程

1. `wxauto-bot/bot.py` 监听指定微信群消息
2. 每个群应用 10 秒限流
3. 命中后调用 `POST /api/bot/reply`
4. `BotService` 调用 LLM，决定回复文本或跳过
5. `SensitiveWordFilter` 对回复内容做过滤
6. Python 客户端随机延迟 1 到 3 秒后发送消息

### Spring Boot API 结构

```text
spring-boot-api/src/main/java/com/niuma/roaster/
├── RoasterApplication.java
├── config/LlmConfig.java
├── controller/BotController.java
├── dto/ReplyRequest.java
├── dto/ReplyResponse.java
└── service/
    ├── BotService.java
    └── SensitiveWordFilter.java
```

关键点：

- `BotController` 暴露 `/api/bot/reply`
- `ReplyRequest` 字段为 `{groupName, fromName, text, isAtMe}`
- `BotService` 负责 prompt、LLM 调用、降级回复
- `SensitiveWordFilter` 负责输出安全过滤

### Python 机器人结构

```text
wxauto-bot/
├── bot.py
├── requirements.txt
└── wx4py.log
```

关键点：

- `SPRING_BOOT_URL` 指向后端接口
- `RATE_LIMIT_SECONDS` 控制每群冷却时间
- 所有消息都会发送到 API，由 AI 决定是否值得回复

## 配置说明

### Spring Boot 环境变量

配置文件：`spring-boot-api/src/main/resources/application.yml`

- `LLM_BASE_URL`：OpenAI 兼容接口地址
- `LLM_API_KEY`：模型服务密钥
- `LLM_MODEL`：模型名，例如 `deepseek-chat`、`gpt-4o-mini`

优先使用环境变量覆盖，不要把真实密钥写入仓库。

### Python 侧配置

位于 `wxauto-bot/bot.py`：

```python
SPRING_BOOT_URL = "http://localhost:8080/api/bot/reply"
RATE_LIMIT_SECONDS = 10
```

## 安全机制

1. 每个群 10 秒限流，防止连续刷屏
2. 发送前随机延迟 1 到 3 秒，降低行为过于机械的风险
3. 服务端统一做敏感词过滤
4. LLM 可以返回跳过结果，避免无意义消息强行回复
5. LLM 调用失败时使用预设吐槽语句降级

## 技术栈

### 后端

- Spring Boot 2.7.18
- Java 8
- Maven
- OkHttp 3.14.9
- Jackson

### 客户端

- Python 3.x
- wx4py
- requests

## 重要注意事项

- 先启动 `spring-boot-api`，再启动 `wxauto-bot`
- `wxauto-bot` 仅支持 Windows + 微信 PC 客户端
- 群名必须与微信中显示的名称完全一致
- 日志和截图可能包含群名、聊天内容等敏感信息，分享前先检查
- 不要再新增或恢复针对 `wechat-bot` 的说明，除非该目录被重新引入

## 常见修改位置

### 修改机器人性格和回复策略

- `spring-boot-api/src/main/java/com/niuma/roaster/service/BotService.java`

### 修改敏感词列表

- `spring-boot-api/src/main/java/com/niuma/roaster/service/SensitiveWordFilter.java`

### 修改限流时间

- `wxauto-bot/bot.py` 中的 `RATE_LIMIT_SECONDS`

### 修改发送前延迟范围

- `wxauto-bot/bot.py` 中的 `random.uniform(1, 3)`

## 排障建议

### API 调用失败

1. 检查 `LLM_BASE_URL`、`LLM_API_KEY`、`LLM_MODEL`
2. 检查模型服务是否可访问、额度是否正常
3. 查看 Spring Boot 启动日志和异常栈

### 机器人不回复

1. 确认后端已启动并监听 `8080`
2. 确认微信 PC 客户端已登录且窗口可见
3. 确认群名输入正确
4. 检查是否仍处于 10 秒冷却期
5. 检查 API 是否返回空回复或跳过结果

### 端口占用

```bash
netstat -ano | findstr 8080
taskkill /F /PID <PID>
```
