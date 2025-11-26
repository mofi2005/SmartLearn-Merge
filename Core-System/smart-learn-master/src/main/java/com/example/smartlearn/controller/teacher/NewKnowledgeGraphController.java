package com.example.smartlearn.controller.teacher;

import com.example.smartlearn.dto.KnowledgeGraphDTO;
import com.example.smartlearn.dto.NewKnowledgeGraphErrorResponse;
import com.example.smartlearn.service.teacher.NewKnowledgeGraphService;
import com.example.smartlearn.service.teacher.KnowledgePointService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 新的知识图谱控制器
 * 提供支持多父节点的知识图谱读取和更新API
 */
@RestController
@RequestMapping("/api/teachers/{teacherId}/new-knowledge-graph")
@CrossOrigin(origins = "*")
public class NewKnowledgeGraphController {

    private static final Logger logger = LoggerFactory.getLogger(NewKnowledgeGraphController.class);
    private final NewKnowledgeGraphService newKnowledgeGraphService;
    private final KnowledgePointService knowledgePointService;
    public NewKnowledgeGraphController(NewKnowledgeGraphService newKnowledgeGraphService,
                                       KnowledgePointService knowledgePointService) {
        this.newKnowledgeGraphService = newKnowledgeGraphService;
        this.knowledgePointService = knowledgePointService;
        logger.info("========== NewKnowledgeGraphController 已初始化 ==========");
        logger.info("Controller路径: /api/teachers/{teacherId}/new-knowledge-graph");
        logger.info("测试端点: /api/teachers/{teacherId}/new-knowledge-graph/test");
        logger.info("获取图谱端点: /api/teachers/{teacherId}/new-knowledge-graph/course/{courseId}");
    }

    /**
     * 测试端点 - 验证Controller是否被加载
     * 不需要路径参数，更容易测试
     */
    @GetMapping("/test")
    public ResponseEntity<Map<String, Object>> test(@PathVariable(required = false) Long teacherId) {
        logger.info("========== 测试端点被调用 ==========");
        logger.info("teacherId: {}", teacherId);
        Map<String, Object> response = new java.util.HashMap<>();
        response.put("status", "success");
        response.put("message", "NewKnowledgeGraphController is working!");
        response.put("controller", "NewKnowledgeGraphController");
        response.put("timestamp", LocalDateTime.now());
        response.put("teacherId", teacherId);
        return ResponseEntity.ok(response);
    }
    
    /**
     * 更简单的测试端点 - 不依赖路径参数
     * 注意：由于RequestMapping包含{teacherId}，这个端点仍然需要路径参数
     */
    @GetMapping("/ping")
    public ResponseEntity<Map<String, Object>> ping(@PathVariable Long teacherId) {
        logger.info("========== Ping端点被调用 ==========");
        logger.info("teacherId: {}", teacherId);
        Map<String, Object> response = new java.util.HashMap<>();
        response.put("status", "ok");
        response.put("message", "NewKnowledgeGraphController is alive!");
        response.put("timestamp", LocalDateTime.now());
        response.put("teacherId", teacherId);
        return ResponseEntity.ok(response);
    }

    /**
     * 获取课程知识图谱（新版本）
     * 支持从 parent_id 字符串（格式："序号,序号,序号"）读取多个父节点关系
     * 只需要 courseId 路径参数，不需要请求体
     * 
     * @param teacherId 教师ID（路径参数，仅用于路由，不进行严格验证）
     * @param courseId 课程ID（必填）
     * @return 知识图谱DTO，包含节点集合和去重后的边集合
     */
    @GetMapping("/course/{courseId}")
    public ResponseEntity<?> getCourseKnowledgeGraph(
            @PathVariable Long teacherId,
            @PathVariable Long courseId) {
        
        String requestPath = String.format("/api/teachers/%d/new-knowledge-graph/course/%d", teacherId, courseId);
        logger.info("收到获取知识图谱请求 - teacherId: {}, courseId: {}", teacherId, courseId);
        
        try {
            // 只验证 courseId（必填参数）
            if (courseId == null || courseId <= 0) {
                logger.warn("无效的courseId: {}", courseId);
                return ResponseEntity.badRequest().body(createErrorResponse(
                    "INVALID_COURSE_ID",
                    "课程ID无效",
                    String.format("courseId必须为正整数，当前值: %s", courseId),
                    requestPath
                ));
            }
//            knowledgePointService.saveKnowledgePointaAI(courseId, resources);
            System.out.println("数据已写入数据库中");
            // 调用服务层（只需要 courseId）
            KnowledgeGraphDTO graph = newKnowledgeGraphService.getCourseKnowledgeGraph(courseId);
            
            logger.info("成功获取知识图谱 - courseId: {}, 节点数: {}, 边数: {}", 
                courseId, 
                graph.getNodes() != null ? graph.getNodes().size() : 0,
                graph.getEdges() != null ? graph.getEdges().size() : 0);
            
            return ResponseEntity.ok(graph);
            
        } catch (IllegalArgumentException e) {
            logger.error("参数错误 - courseId: {}, 错误: {}", courseId, e.getMessage(), e);
            return ResponseEntity.badRequest().body(createErrorResponse(
                "INVALID_PARAMETER",
                "参数错误",
                e.getMessage(),
                requestPath
            ));
            
        } catch (Exception e) {
            logger.error("获取知识图谱失败 - courseId: {}, 错误: {}", courseId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(createErrorResponse(
                "INTERNAL_ERROR",
                "获取知识图谱失败",
                String.format("服务器内部错误: %s", e.getMessage()),
                requestPath
            ));
        }
    }

    /**
     * 更新课程知识图谱
     * 对比新旧知识图谱，找出差异并更新数据库
     * 注意：此方法需要传入完整的知识图谱数据（包含 nodes 和 edges）
     * 
     * @param teacherId 教师ID（路径参数，仅用于路由）
     * @param courseId 课程ID（必填）
     * @param newGraph 新的知识图谱结构（必须包含 nodes 和 edges，Content-Type: application/json）
     * @return 更新结果统计（包含新增、修改、删除的节点和边数量）
     */
    @PutMapping(value = "/course/{courseId}", consumes = "application/json", produces = "application/json")
    public ResponseEntity<?> updateCourseKnowledgeGraph(
            @PathVariable Long teacherId,
            @PathVariable Long courseId,
            @RequestBody(required = true) KnowledgeGraphDTO newGraph) {
        
        String requestPath = String.format("/api/teachers/%d/new-knowledge-graph/course/%d", teacherId, courseId);
        logger.info("========== 收到更新知识图谱请求 ==========");
        logger.info("teacherId: {}, courseId: {}", teacherId, courseId);
        logger.info("请求体 - nodes数量: {}, edges数量: {}", 
            newGraph != null && newGraph.getNodes() != null ? newGraph.getNodes().size() : 0,
            newGraph != null && newGraph.getEdges() != null ? newGraph.getEdges().size() : 0);
        
        try {
            // 参数验证
            if (courseId == null || courseId <= 0) {
                logger.warn("无效的courseId: {}", courseId);
                return ResponseEntity.badRequest().body(createErrorResponse(
                    "INVALID_COURSE_ID",
                    "课程ID无效",
                    String.format("courseId必须为正整数，当前值: %s", courseId),
                    requestPath
                ));
            }
            
            if (newGraph == null) {
                logger.warn("请求体为空 - 更新知识图谱必须提供 nodes 和 edges 数据");
                return ResponseEntity.badRequest().body(createErrorResponse(
                    "MISSING_REQUEST_BODY",
                    "请求体缺失",
                    "更新知识图谱必须提供请求体，包含 nodes 和 edges 字段。请确保：1) 使用 PUT 方法 2) 设置 Content-Type: application/json 3) 在请求体中包含完整的知识图谱数据",
                    requestPath
                ));
            }
            
            // 验证 nodes 和 edges 字段是否存在（即使为空列表也可以）
            if (newGraph.getNodes() == null) {
                logger.warn("nodes 字段为 null，将视为空列表");
            }
            if (newGraph.getEdges() == null) {
                logger.warn("edges 字段为 null，将视为空列表");
            }
            
            // 调用服务层
            Map<String, Object> result = newKnowledgeGraphService.updateCourseKnowledgeGraph(courseId, newGraph);
            
            logger.info("========== 成功更新知识图谱 ==========");
            logger.info("courseId: {}, 结果: {}", courseId, result);
            
            return ResponseEntity.ok(result);
            
        } catch (IllegalArgumentException e) {
            logger.error("参数错误 - courseId: {}, 错误: {}", courseId, e.getMessage(), e);
            return ResponseEntity.badRequest().body(createErrorResponse(
                "INVALID_PARAMETER",
                "参数错误",
                e.getMessage(),
                requestPath
            ));
            
        } catch (Exception e) {
            logger.error("更新知识图谱失败 - courseId: {}, 错误: {}", courseId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(createErrorResponse(
                "INTERNAL_ERROR",
                "更新知识图谱失败",
                String.format("服务器内部错误: %s", e.getMessage()),
                requestPath
            ));
        }
    }
    
    /**
     * 创建错误响应
     */
    private NewKnowledgeGraphErrorResponse createErrorResponse(
            String errorCode, String message, String detail, String path) {
        return NewKnowledgeGraphErrorResponse.builder()
                .errorCode(errorCode)
                .message(message)
                .detail(detail)
                .path(path)
                .timestamp(LocalDateTime.now())
                .build();
    }
    //利用老师打标记的资源更新知识图谱
    @GetMapping("/course/{courseId}/update_graph")
    public ResponseEntity<?> updateCourseKnowledgeGraph(
            @PathVariable Long courseId
    ) {
        knowledgePointService.updateKnowledgePoint(courseId);
        System.out.println("数据已写入数据库中");
        // 调用服务层（只需要 courseId）
        KnowledgeGraphDTO graph = newKnowledgeGraphService.getCourseKnowledgeGraph(courseId);
        return ResponseEntity.ok(graph);
    }
}

