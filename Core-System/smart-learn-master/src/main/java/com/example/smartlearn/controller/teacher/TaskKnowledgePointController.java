package com.example.smartlearn.controller.teacher;

import com.example.smartlearn.dto.response.KnowledgePointResponse;
import com.example.smartlearn.model.KnowledgePoint;
import com.example.smartlearn.model.TaskKnowledgePointRecommendation;
import com.example.smartlearn.service.teacher.KnowledgePointService;
import com.example.smartlearn.service.teacher.TaskKnowledgePointRecommendationService;
import com.example.smartlearn.service.teacher.TaskKnowledgePointService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/tasks/{taskId}/knowledge-points")
public class
TaskKnowledgePointController {

    private final TaskKnowledgePointService taskKpService;
    private final TaskKnowledgePointRecommendationService recommendationService;
    private final KnowledgePointService knowledgePointService;

    public TaskKnowledgePointController(
            TaskKnowledgePointService taskKpService,
            TaskKnowledgePointRecommendationService recommendationService,
            KnowledgePointService knowledgePointService) {
        this.taskKpService = taskKpService;
        this.recommendationService = recommendationService;
        this.knowledgePointService = knowledgePointService;
    }

    /** ① 获取任务已关联的知识点ID列表 */
    @GetMapping("/linked")
    public ResponseEntity<List<Long>> getLinkedKnowledgePoints(@PathVariable Long taskId) {
        return ResponseEntity.ok(taskKpService.getKnowledgePointIds(taskId));
    }

    /** ② 获取课程下的所有知识点（用于手动选择） */
    @GetMapping("/course-knowledge-points")
    public ResponseEntity<List<KnowledgePointResponse>> getCourseKnowledgePoints(@PathVariable Long taskId) {
        List<KnowledgePoint> knowledgePoints = taskKpService.getCourseKnowledgePoints(taskId);
        List<KnowledgePointResponse> responses = knowledgePoints.stream()
                .map(kp -> new KnowledgePointResponse(kp.getId(), kp.getName(), kp.getDescription()))
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    /** ③ 智能推荐知识点 */
    @PostMapping("/recommend")
    public ResponseEntity<?> recommendKnowledgePoints(
            @PathVariable Long taskId,
            @RequestBody(required = false) List<Long> preAcceptedKpIds) {

        List<TaskKnowledgePointRecommendation> recommendations =
                taskKpService.recommendAndAssociate(taskId, preAcceptedKpIds);

        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", recommendations,
                "message", "知识点推荐生成成功"
        ));
    }

    /** ④ 获取待处理的推荐列表 */
    @GetMapping("/recommendations/pending")
    public ResponseEntity<?> getPendingRecommendations(@PathVariable Long taskId) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", recommendationService.getPendingRecommendations(taskId)
        ));
    }

    /** ⑤ 更新推荐状态 */
    @PutMapping("/recommendations/{recId}/status")
    public ResponseEntity<?> updateRecommendationStatus(
            @PathVariable Long taskId,
            @PathVariable Long recId,
            @RequestParam String status) {

        recommendationService.updateRecommendationStatus(
                recId,
                TaskKnowledgePointRecommendation.Status.valueOf(status)
        );

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "推荐状态更新成功"
        ));
    }

    /** ⑥ 批量确认推荐并关联 */
    @PostMapping("/confirm-recommendations")
    public ResponseEntity<?> confirmRecommendations(
            @PathVariable Long taskId,
            @RequestBody List<Long> acceptedRecIds) {

        // 获取这些推荐对应的知识点ID
        List<Long> kpIds = recommendationService.getKpIdsByRecommendationIds(acceptedRecIds);

        // 更新任务知识点关联
        taskKpService.updateTaskKnowledgePoints(taskId, kpIds);

        // 更新推荐状态为已接受
        for (Long recId : acceptedRecIds) {
            recommendationService.updateRecommendationStatus(
                    recId,
                    TaskKnowledgePointRecommendation.Status.ACCEPTED
            );
        }

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "知识点关联确认成功"
        ));
    }

    /** ⑦ 手动更新知识点关联 */
    @PostMapping("/manual-associate")
    public ResponseEntity<?> manualAssociateKnowledgePoints(
            @PathVariable Long taskId,
            @RequestBody List<Long> kpIds) {

        taskKpService.updateTaskKnowledgePoints(taskId, kpIds);

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "知识点关联更新成功"
        ));
    }

    /** ⑧ 清空推荐记录 */
    @DeleteMapping("/recommendations")
    public ResponseEntity<?> clearRecommendations(@PathVariable Long taskId) {
        recommendationService.clearRecommendations(taskId);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "推荐记录已清空"
        ));
    }


    /** 获取知识点详情 */
    @PostMapping("/details")
    public ResponseEntity<List<KnowledgePointResponse>> getKnowledgePointDetails(@RequestBody KnowledgePointDetailsRequest request) {
        List<KnowledgePointResponse> details = knowledgePointService.getKnowledgePointDetails(request.getKpIds());
        return ResponseEntity.ok(details);
    }

    public static class KnowledgePointDetailsRequest {
        private List<Long> kpIds;

        public List<Long> getKpIds() { return kpIds; }
        public void setKpIds(List<Long> kpIds) { this.kpIds = kpIds; }
    }
}
