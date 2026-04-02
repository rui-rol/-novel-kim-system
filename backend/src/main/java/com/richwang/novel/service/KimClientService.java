package com.richwang.novel.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.richwang.novel.common.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Kimi 客户端封装：统一处理请求、重试、超时与兜底返回。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KimClientService {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .connectTimeout(Duration.ofSeconds(20))
            .readTimeout(Duration.ofSeconds(120))
            .writeTimeout(Duration.ofSeconds(30))
            .callTimeout(Duration.ofSeconds(150))
            .build();

    @Value("${kim.base-url}")
    private String baseUrl;

    @Value("${kim.api-key:}")
    private String apiKey;

    @Value("${kim.model}")
    private String model;

    public record ChatMessage(String role, String content) {}

    /**
     * 统一聊天入口：支持指定温度、是否强制 JSON。
     */
    public String chat(List<ChatMessage> messages, Double temperature, boolean requireJson) {
        if (apiKey == null || apiKey.isBlank()) {
            return mockResponse(messages, requireJson);
        }

        try {
            String response = doCall(messages, temperature, requireJson);
            if (response == null || response.isBlank()) {
                throw new BusinessException("Kimi响应为空");
            }
            return response;
        } catch (Exception e) {
            log.warn("Kimi调用失败，进行一次重试: {}", e.getMessage());
            try {
                return doCall(messages, temperature, requireJson);
            } catch (Exception ex) {
                log.error("Kimi调用二次失败，启用兜底文案: {}", ex.getMessage());
                return mockResponse(messages, requireJson);
            }
        }
    }

    private String doCall(List<ChatMessage> messages, Double temperature, boolean requireJson) throws IOException {
        List<Map<String, String>> msgList = new ArrayList<>();
        for (ChatMessage m : messages) {
            msgList.add(Map.of("role", m.role(), "content", m.content()));
        }
        String body = objectMapper.writeValueAsString(Map.of(
                "model", model,
                "temperature", temperature,
                "messages", msgList,
                "response_format", requireJson ? Map.of("type", "json_object") : Map.of("type", "text")
        ));

        Request request = new Request.Builder()
                .url(baseUrl + "/chat/completions")
                .addHeader("Authorization", "Bearer " + apiKey)
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(body, MediaType.get("application/json")))
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new BusinessException("Kimi调用失败: HTTP " + response.code());
            }
            String result = response.body() != null ? response.body().string() : "";
            JsonNode node = objectMapper.readTree(result);
            JsonNode contentNode = node.path("choices").get(0).path("message").path("content");
            if (contentNode.isMissingNode()) {
                throw new BusinessException("Kimi返回格式异常");
            }
            return contentNode.asText();
        }
    }

    private String mockResponse(List<ChatMessage> messages, boolean requireJson) {
        String userMsg = messages.isEmpty() ? "" : messages.get(messages.size() - 1).content();
        if (!requireJson) {
            return "【模拟Kimi】已根据你的输入生成建议：" + userMsg;
        }
        try {
            // 这里用对象序列化保证 JSON 永远合法，避免 MySQL JSON 字段写入失败。
            return objectMapper.writeValueAsString(Map.of(
                    "assistantReply", "已完成微调建议，请确认同步。",
                    "outline", List.of("序章：异变前夜", "第一幕：能力觉醒", "第二幕：组织冲突", "第三幕：真相揭晓"),
                    "world", "近未来海港城，企业与地下组织并存。",
                    "characters", List.of(
                            Map.of("name", "林彻", "goal", "查清父亲失踪真相"),
                            Map.of("name", "苏璃", "goal", "守护城市能源核心")
                    ),
                    "relations", List.of(Map.of("source", "林彻", "target", "苏璃", "label", "合作与试探")),
                    "map", List.of(
                            Map.of("region", "旧港区", "feature", "黑市与情报点"),
                            Map.of("region", "中枢塔", "feature", "能源核心")
                    ),
                    "inspirations", List.of("双线叙事", "科技伦理冲突"),
                    "generatedAt", LocalDateTime.now().toString()
            ));
        } catch (Exception e) {
            return "{\"assistantReply\":\"模型暂时不可用，请稍后重试\"}";
        }
    }
}
