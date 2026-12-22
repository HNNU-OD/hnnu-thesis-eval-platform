package com.hnnu.thesiseval.evaluation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hnnu.thesiseval.common.JsonUtils;
import com.hnnu.thesiseval.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * OpenAI 兼容的大模型客户端（DeepSeek / 通义千问 / OpenAI 等），仅用 JDK HttpClient 实现。
 */
@Component
public class LlmClient {
    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);
    private final AppProperties props;

    public LlmClient(AppProperties props) {
        this.props = props;
    }

    public boolean isAvailable() {
        return props.getLlm().isEnabled() && props.getLlm().getApiKey() != null && !props.getLlm().getApiKey().isBlank();
    }

    public String modelName() {
        return props.getLlm().getModel();
    }

    public String chat(String systemPrompt, String userPrompt) {
        if (!isAvailable()) throw new IllegalStateException("LLM 未启用或未配置 API Key");
        String base = props.getLlm().getBaseUrl();
        if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        String url = base.endsWith("/chat/completions") ? base : base + "/chat/completions";
        ObjectNode body = JsonUtils.objectNode();
        body.put("model", props.getLlm().getModel());
        body.put("temperature", 0.1);
        body.put("stream", false);
        ArrayNode messages = body.putArray("messages");
        ObjectNode sys = messages.addObject();
        sys.put("role", "system");
        sys.put("content", systemPrompt);
        ObjectNode usr = messages.addObject();
        usr.put("role", "user");
        usr.put("content", userPrompt);

        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(15))
                    .build();
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(props.getLlm().getTimeoutSeconds()))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + props.getLlm().getApiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(JsonUtils.toJson(body), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new IllegalStateException("LLM 接口返回 HTTP " + resp.statusCode() + "：" + truncate(resp.body(), 300));
            }
            JsonNode root = JsonUtils.mapper().readTree(resp.body());
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (content.isMissingNode() || content.asText().isBlank()) {
                throw new IllegalStateException("LLM 返回内容为空");
            }
            return content.asText();
        } catch (Exception e) {
            log.warn("LLM 调用失败：{}", e.getMessage());
            throw new IllegalStateException("LLM 调用失败：" + e.getMessage(), e);
        }
    }

    public static String extractJson(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.startsWith("```")) {
            int firstNl = s.indexOf('\n');
            if (firstNl > 0) s = s.substring(firstNl + 1);
            if (s.endsWith("```")) s = s.substring(0, s.length() - 3);
        }
        int start = s.indexOf('{');
        int end = s.lastIndexOf('}');
        if (start >= 0 && end > start) return s.substring(start, end + 1);
        return s.trim();
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}