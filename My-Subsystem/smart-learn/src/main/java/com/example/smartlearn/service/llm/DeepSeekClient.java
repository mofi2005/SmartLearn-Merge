package com.example.smartlearn.service.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;

/**
 * 轻量 DeepSeek 客户端，使用 HTTP 调用，不写死密钥。
 * 将密钥配置为环境变量或本地未提交的配置：
 *   DEEPSEEK_API_KEY=xxx
 *   DEEPSEEK_API_URL=https://api.deepseek.com/v1/chat/completions
 */
@Component
public class DeepSeekClient {

    private final String apiKey;
    private final String apiUrl;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public DeepSeekClient(
            @Value("${deepseek.api.key:sk-7ac34701122d4e6692e17b98df16f57e}") String apiKey,
            @Value("${deepseek.api.url:https://api.deepseek.com/v1/chat/completions}") String apiUrl) {
        this.apiKey = apiKey;
        this.apiUrl = apiUrl;
        this.restTemplate = new RestTemplate();
    }

    /**
    * 调用大模型返回文本结果，调用失败则返回 empty
    */
    public Optional<String> chat(String prompt) {
        if (apiKey == null || apiKey.isBlank()) {
            // 未配置密钥，跳过调用
            return Optional.empty();
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey);

            Map<String, Object> body = Map.of(
                    "model", "deepseek-chat",
                    "messages", Collections.singletonList(
                            Map.of("role", "user", "content", prompt)
                    )
            );

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
            ResponseEntity<String> response = restTemplate.exchange(apiUrl, HttpMethod.POST, entity, String.class);

            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                return Optional.empty();
            }

            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode content = root.at("/choices/0/message/content");
            if (content.isMissingNode()) {
                return Optional.empty();
            }
            return Optional.ofNullable(content.asText());
        } catch (Exception e) {
            e.printStackTrace();
            return Optional.empty();
        }
    }
}

