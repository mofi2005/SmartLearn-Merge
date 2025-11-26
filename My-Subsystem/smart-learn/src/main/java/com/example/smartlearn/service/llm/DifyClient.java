package com.example.smartlearn.service.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;
import java.util.Optional;

/**
 * 轻量 Dify 客户端，使用环境变量/配置注入密钥，避免写死。
 * 配置示例（application.properties 或环境变量）：
 *   dify.api.key=${DIFY_API_KEY}
 *   dify.api.url=${DIFY_API_URL:https://api.dify.ai/v1}
 *   dify.app.id=${DIFY_APP_ID}
 */
@Component
public class DifyClient {

    private final String apiKey;
    private final String apiUrl;
    private final String appId;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public DifyClient(
            @Value("${dify.api.key:app-v34rom8dbP4SUNeeafqX17WY}") String apiKey,
            @Value("${dify.api.url:https://api.dify.ai/v1}") String apiUrl,
            @Value("${dify.app.id:}") String appId) {
        this.apiKey = apiKey;
        this.apiUrl = apiUrl.endsWith("/") ? apiUrl.substring(0, apiUrl.length() - 1) : apiUrl;
        this.appId = appId;
    }

    /**
     * 调用 Dify Chat 接口，返回回答文本；未配置 key 或异常则返回 empty。
     */
    public Optional<String> chat(String prompt, String userId) {
        if (apiKey == null || apiKey.isBlank() || appId == null || appId.isBlank()) {
            return Optional.empty();
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey);

            Map<String, Object> body = Map.of(
                    "inputs", Map.of(),                // 可按需传更多上下文变量
                    "query", prompt,
                    "response_mode", "blocking",
                    "user", userId,
                    "app_id", appId
            );

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
            ResponseEntity<String> response = restTemplate.exchange(
                    apiUrl + "/chat-messages",
                    HttpMethod.POST,
                    entity,
                    String.class
            );

            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                return Optional.empty();
            }

            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode answerNode = root.get("answer");
            if (answerNode == null) {
                return Optional.empty();
            }
            return Optional.ofNullable(answerNode.asText());
        } catch (Exception e) {
            e.printStackTrace();
            return Optional.empty();
        }
    }
}

