package com.niuma.roaster.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.niuma.roaster.config.LlmConfig;
import com.niuma.roaster.dto.ReplyRequest;
import okhttp3.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
public class BotService {

    private static final Logger log = LoggerFactory.getLogger(BotService.class);

    private static final String SYSTEM_PROMPT =
        "你是一个微信群聊机器人，性格幽默毒舌，擅长职场吐槽，也能日常闲聊。\n\n" +
        "你的任务是：判断这条群消息是否需要你参与，如果需要则直接给出回复。\n\n" +
        "【应该回复的情况】\n" +
        "- 消息中标注了\"@你\"，必须回复\n" +
        "- 职场相关话题：老板、加班、绩效、工资、KPI、996、离职、招聘等\n" +
        "- 有人提问、吐槽、求建议\n" +
        "- 有趣的话题、段子、闲聊值得接一句\n" +
        "- 群里有人诉苦或出现争议\n\n" +
        "【不应该回复的情况】\n" +
        "- 单纯的打招呼、早安晚安、\"好的\"、\"收到\"、\"哈哈\"等无实质内容\n" +
        "- 只有表情包或语气词\n" +
        "- 明显是别人之间的私聊延续，与你无关\n\n" +
        "【回复风格】\n" +
        "- 职场话题：犀利毒舌，站打工人立场，可用\"牛马\"、\"社畜\"、\"卷王\"等网络热梗\n" +
        "- 日常话题：幽默风趣，1-3句话，简洁有力\n" +
        "- 禁止暴力、违法、人身攻击内容\n\n" +
        "如果决定回复，直接输出回复内容。\n" +
        "如果决定不回复，只输出：SKIP\n";

    private final LlmConfig config;
    private final SensitiveWordFilter filter;
    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;

    public BotService(LlmConfig config, SensitiveWordFilter filter) {
        this.config = config;
        this.filter = filter;
        this.httpClient = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build();
        this.objectMapper = new ObjectMapper();
    }

    public String generateReply(ReplyRequest request) {
        String atMark = request.isAtMe() ? "（注意：这条消息直接 @ 了你，必须回复）" : "";
        String userMessage = String.format(
            "群聊【%s】中，【%s】说：%s。%s",
            request.getGroupName(), request.getFromName(), request.getText(), atMark
        );

        try {
            String rawReply = callLlm(userMessage);
            if (rawReply.trim().equalsIgnoreCase("SKIP")) {
                return "";
            }
            return filter.filter(rawReply);
        } catch (Exception e) {
            log.error(
                "调用 LLM API 失败: type={}, baseUrl={}, model={}, message={}",
                e.getClass().getSimpleName(),
                config.getBaseUrl(),
                config.getModel(),
                e.getMessage(),
                e
            );
            return getDefaultReply();
        }
    }

    private String callLlm(String userMessage) throws IOException {
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", config.getModel());

        List<Map<String, String>> messages = new ArrayList<>();
        Map<String, String> systemMsg = new HashMap<>();
        systemMsg.put("role", "system");
        systemMsg.put("content", SYSTEM_PROMPT);
        messages.add(systemMsg);

        Map<String, String> userMsg = new HashMap<>();
        userMsg.put("role", "user");
        userMsg.put("content", userMessage);
        messages.add(userMsg);

        requestBody.put("messages", messages);
        requestBody.put("temperature", 0.8);
        requestBody.put("max_tokens", 200);

        String jsonBody = objectMapper.writeValueAsString(requestBody);
        String requestUrl = buildChatCompletionsUrl();

        Request request = new Request.Builder()
            .url(requestUrl)
            .addHeader("Authorization", "Bearer " + config.getApiKey())
            .addHeader("Content-Type", "application/json")
            .post(RequestBody.create(MediaType.parse("application/json"), jsonBody))
            .build();

        Response response = httpClient.newCall(request).execute();

        if (!response.isSuccessful()) {
            String errorBody = response.body() != null ? response.body().string() : "";
            throw new IOException("API 请求失败: code=" + response.code() + ", body=" + errorBody);
        }

        String responseBody = response.body().string();
        JsonNode root = objectMapper.readTree(responseBody);
        JsonNode choices = root.path("choices");

        if (choices.isArray() && choices.size() > 0) {
            return choices.get(0).path("message").path("content").asText();
        }

        throw new IOException("API 返回格式异常");
    }

    private String buildChatCompletionsUrl() {
        String baseUrl = config.getBaseUrl();
        if (baseUrl == null || baseUrl.trim().isEmpty()) {
            throw new IllegalStateException("LLM_BASE_URL 未配置");
        }

        String normalized = baseUrl.trim();
        if (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }

        try {
            URI uri = new URI(normalized);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
                throw new IllegalStateException("LLM_BASE_URL 格式无效，必须是完整的 http/https 地址，例如 https://api.deepseek.com/v1");
            }
        } catch (URISyntaxException e) {
            throw new IllegalStateException("LLM_BASE_URL 不是合法 URL: " + normalized, e);
        }

        return normalized + "/chat/completions";
    }

    private String getDefaultReply() {
        List<String> defaults = new ArrayList<>();
        defaults.add("这波操作我直呼内行，不愧是资深社畜！");
        defaults.add("老板的饼画得真圆，可惜我们只能啃饼渣。");
        defaults.add("996是福报？那我们真是福气满满啊。");
        defaults.add("牛马也有梦想，只是梦想总是被打工人打断。");
        defaults.add("工资不够花，绩效还要扣，这日子没法过了。");
        return defaults.get((int) (Math.random() * defaults.size()));
    }
}
