package com.example.smartlearn.util;

import com.example.smartlearn.dto.response.KnowldegePointGet;
import com.example.smartlearn.dto.request.AddConceptRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.smartlearn.dto.response.RecommendResponse;
import com.example.smartlearn.dto.request.RecommendRequest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class KnowledgePointExtractor {
    private static final String API_URL = "http://127.0.0.1:5000/extract";
    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final String UPDATE_API_URL = "http://127.0.0.1:5000/add_concept";
    private static final String RECOMMEND_API_URL= "http://127.0.0.1:5000/recommend";

    //资源知识点推荐
    public static RecommendResponse recommendKnowledge(List<String> filePaths,List<String> concepts){
        try {
            System.out.println("开始调取知识点推荐的API");
            List<String> paths = new ArrayList<>();
            for (int i = 0; i < filePaths.size(); i++) {
                String escapedPath = filePaths.get(i)
                        .replace("\\", "\\\\")
                        .replace("\"", "\\\"");
                paths.add(escapedPath);
            }

            RecommendRequest recommendRequest = RecommendRequest.builder().file_path(paths).knowledge_points(concepts).build();
            String requestBody = OBJECT_MAPPER.writeValueAsString(recommendRequest);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(RECOMMEND_API_URL))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofMinutes(5))  // 设置超时时间
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();
            HttpResponse<String> response = HTTP_CLIENT.send(request,HttpResponse.BodyHandlers.ofString());
            System.out.println("API响应状态码: " + response.statusCode());

            // 检查响应状态
            if (response.statusCode() != 200) {
                System.err.println("API返回错误: " + response.body());
                return new RecommendResponse(null,null);
            }
            // 解析响应
            RecommendResponse result = OBJECT_MAPPER.readValue(
                    response.body(),
                    RecommendResponse.class
            );

            System.out.println("推荐的知识点数: " + result.getConcepts().size());
            return result;

        }catch (Exception e) {
            System.err.println("知识图谱更新失败: " + e.getMessage());
            e.printStackTrace();
            return new RecommendResponse(null,null);
        }
    }

    //更新知识图谱
    public static KnowldegePointGet updateGraph(List<String> filePaths, List<String>concepts, List<String> hierarchy) {
        try {
            System.out.println("开始调取更新的API");
            List<String> paths = new ArrayList<>();
            for (int i = 0; i < filePaths.size(); i++) {
                String escapedPath = filePaths.get(i)
                        .replace("\\", "\\\\")
                        .replace("\"", "\\\"");
                paths.add(escapedPath);
            }

            AddConceptRequest requestDto = AddConceptRequest.builder()
                    .new_file_paths(paths)
                    .existing_concepts(concepts)
                    .existing_hierarchy(hierarchy).build();
            String requestBody = OBJECT_MAPPER.writeValueAsString(requestDto);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(UPDATE_API_URL))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofMinutes(5))  // 设置超时时间
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();
            HttpResponse<String> response = HTTP_CLIENT.send(request,HttpResponse.BodyHandlers.ofString());
            System.out.println("API响应状态码: " + response.statusCode());

            // 检查响应状态
            if (response.statusCode() != 200) {
                System.err.println("API返回错误: " + response.body());
                return new KnowldegePointGet(null);
            }

            // 解析响应
            KnowldegePointGet result = OBJECT_MAPPER.readValue(
                    response.body(),
                    KnowldegePointGet.class
            );

            System.out.println("更新后知识点数: " + result.getConcepts().size());
            return result;

        } catch (Exception e) {
            System.err.println("知识图谱更新失败: " + e.getMessage());
            e.printStackTrace();
            return new KnowldegePointGet(null);
        }
    }

    /**
     * 从多个文件提取知识点
     */
    public static KnowldegePointGet extractFromFiles(List<String> filePaths) {
        try {
            System.out.println("开始调取python封装的API");
            // 构建请求体
            String requestBody = buildRequestBody(filePaths);

            // 创建HTTP请求
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(API_URL))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            // 发送请求并获取响应
            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            System.out.println("返回: " + response.body());
            // 检查响应状态
            if (response.statusCode() != 200) {
                return new KnowldegePointGet(null); // 返回空对象
            }

            // 解析响应
            return OBJECT_MAPPER.readValue(response.body(), KnowldegePointGet.class);

        } catch (Exception e) {
            // 记录错误日志
            System.err.println("知识提取失败: " + e.getMessage());
            return new KnowldegePointGet(null); // 返回空对象
        }
    }

    /**
     * 构建JSON请求体
     */
    private static String buildRequestBody(List<String> filePaths) {
        StringBuilder sb = new StringBuilder("{\"file_path\":[");
        for (int i = 0; i < filePaths.size(); i++) {
            String escapedPath = filePaths.get(i)
                    .replace("\\", "\\\\")
                    .replace("\"", "\\\"");
            sb.append("\"").append(escapedPath).append("\"");
            if (i < filePaths.size() - 1) {
                sb.append(",");
            }
        }
        sb.append("]}");
        return sb.toString();
    }


    /**
     * 自定义异常
     */
    public static class ExtractionException extends Exception {
        public ExtractionException(String message) {
            super(message);
        }

        public ExtractionException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
