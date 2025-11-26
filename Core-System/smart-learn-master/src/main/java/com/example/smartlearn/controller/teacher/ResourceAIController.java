package com.example.smartlearn.controller.teacher;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.example.smartlearn.service.teacher.ResourceAIService;

import java.util.Map;


@RestController
@RequestMapping("/api/resource-ai")
public class ResourceAIController {

    private final ResourceAIService aiService;

    public ResourceAIController(ResourceAIService aiService) {
        this.aiService = aiService;
    }

    /** 前端点击“智能推荐”按钮调用的接口 （要返回JSON格式！！！)*/
    @PostMapping("/{resourceId}/analyze")
    public ResponseEntity<?> analyze(@PathVariable Long resourceId) {
        aiService.mockAIAnalyze(resourceId);

        return ResponseEntity.ok(
                Map.of("message", "AI 分析已完成（Mock）")
        );
    }

}