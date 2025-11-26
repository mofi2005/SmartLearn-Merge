package com.example.smartlearn.controller.teacher;
import com.example.smartlearn.dto.response.KnowledgePointResponse;
import com.example.smartlearn.model.ResourceKnowledgePointRecommendation;
import com.example.smartlearn.service.teacher.KnowledgePointResourcesService;
import com.example.smartlearn.service.teacher.KnowledgePointService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/resource-bind")
public class KnowledgePointResourcesController {

    private final KnowledgePointResourcesService kprService;
    private final KnowledgePointService kpService;

    public KnowledgePointResourcesController(
            KnowledgePointResourcesService kprService,
            KnowledgePointService kpService
    ) {
        this.kprService = kprService;
        this.kpService = kpService;
    }

    /** ① 获取某资源已关联的知识点 ID 列表 */
    @GetMapping("/{resourceId}/knowledge-points")
    public ResponseEntity<List<Long>> getLinkedKpIds(@PathVariable Long resourceId) {
        return ResponseEntity.ok(kprService.getKnowledgePointIds(resourceId));
    }

    /** ② 获取课程下全部知识点 */
    @GetMapping("/course/{courseId}/knowledge-points")
    public ResponseEntity<List<KnowledgePointResponse>> getCourseKnowledgePoints(
            @PathVariable Long courseId
    ) {
        return ResponseEntity.ok(kpService.getByCourseId(courseId));
    }

    /** ③ 更新某资源的知识点关联 */
    @PostMapping("/update/{resourceId}/knowledge-points")
    public ResponseEntity<?> updateResourceKnowledgePoints(
            @PathVariable Long resourceId,
            @RequestBody List<Long> selectedKpIds
    ) {
        kprService.updateResourceKnowledgePoints(resourceId, selectedKpIds);

        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "message", "知识点关联更新成功"
                )
        );
    }

    /** ④ 设置 is_new */
    @PutMapping("/{resourceId}/is-new")
    public ResponseEntity<?> updateIsNew(
            @PathVariable Long resourceId,
            @RequestParam boolean value
    ) {
        kprService.updateIsNewFlag(resourceId, value);

        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "message", "is_new 更新成功",
                        "is_new", value ? 1 : 0
                )
        );
    }

    /** ⑤ 搜索知识点 */
    @GetMapping("/course/{courseId}/knowledge-points/search")
    public ResponseEntity<List<KnowledgePointResponse>> searchKnowledgePoints(
            @PathVariable Long courseId,
            @RequestParam String keyword
    ) {
        return ResponseEntity.ok(
                kpService.searchByCourseIdAndName(courseId, keyword)
        );
    }

    // ========================= AI 区域 ========================= //

    /** ⑥ 获取 AI 推荐列表 */
    @GetMapping("/{resourceId}/recommendations/{courseId}")
    public ResponseEntity<?> getRecommendations(
            @PathVariable Long resourceId,
            @PathVariable Long courseId) {
        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "data", kprService.getPendingRecommendations(resourceId,courseId)
                )
        );
    }

    /** ⑦ 更新推荐状态 */
    @PutMapping("/recommendations/{recId}/status")
    public ResponseEntity<?> updateRecStatus(
            @PathVariable Long recId,
            @RequestParam String status
    ) {
        kprService.updateRecommendationStatus(
                recId,
                ResourceKnowledgePointRecommendation.Status.valueOf(status)
        );

        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "message", "状态更新成功"
                )
        );
    }

    /** ⑧ 清空推荐项 */
    @DeleteMapping("/{resourceId}/recommendations")
    public ResponseEntity<?> clearRecommendations(@PathVariable Long resourceId) {
        kprService.clearRecommendations(resourceId);
        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "message", "推荐记录已清空"
                )
        );
    }
}