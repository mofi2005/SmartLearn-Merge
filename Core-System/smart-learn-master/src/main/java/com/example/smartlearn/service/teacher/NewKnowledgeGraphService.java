package com.example.smartlearn.service.teacher;

import com.example.smartlearn.dto.KnowledgeGraphDTO;
import com.example.smartlearn.dto.KnowledgeGraphEdgeDTO;
import com.example.smartlearn.dto.KnowledgeGraphNodeDTO;
import com.example.smartlearn.dto.ResourceDTO;
import com.example.smartlearn.model.Course;
import com.example.smartlearn.model.KnowledgePoint;
import com.example.smartlearn.model.KnowledgePointResource;
import com.example.smartlearn.repository.CourseRepository;
import com.example.smartlearn.repository.KnowledgePointResourceRepository;
import com.example.smartlearn.repository.NewKnowledgePointRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 新的知识图谱服务类
 * 支持从 parent_id 字符串（格式："序号,序号,序号"）读取多个父节点关系
 */
@Service
@RequiredArgsConstructor
@Transactional
public class NewKnowledgeGraphService {
    private static final Logger logger = LoggerFactory.getLogger(NewKnowledgeGraphService.class);
    private final NewKnowledgePointRepository pointRepository;
    private final KnowledgePointResourceRepository resourceRepo;
    private final CourseRepository courseRepository;
    
    // 初始化日志
    {
        logger.info("========== NewKnowledgeGraphService 已初始化 ==========");
    }

    /**
     * 获取课程知识图谱
     * 从数据库读取知识点，从 parent_id 字符串解析多个父节点，生成边集合，并去重
     * 注意：此方法只需要 courseId 参数，不需要传入节点或边数据
     * 
     * @param courseId 课程ID（唯一必需参数）
     * @return 知识图谱DTO，包含节点集合和边集合
     * @throws IllegalArgumentException 如果课程不存在或参数无效
     */
    @Transactional(readOnly = true)
    public KnowledgeGraphDTO getCourseKnowledgeGraph(Long courseId) {
        logger.debug("开始获取课程知识图谱 - courseId: {}", courseId);
        
        // 验证课程是否存在
        if (!courseRepository.existsById(courseId)) {
            String errorMsg = String.format("课程不存在: courseId=%d", courseId);
            logger.error(errorMsg);
            throw new IllegalArgumentException(errorMsg);
        }
        
        // 获取所有知识点
        List<KnowledgePoint> points = pointRepository.findByCourseCourseId(courseId);
        logger.debug("找到 {} 个知识点", points.size());
        
        // 转换为节点DTO
        List<KnowledgeGraphNodeDTO> nodes = points.stream()
                .map(this::convertToNodeDTO)
                .collect(Collectors.toList());

        // 解析 parent_id 字符串，生成边集合
        List<KnowledgeGraphEdgeDTO> edges = new ArrayList<>();
        for (KnowledgePoint point : points) {
            if (point.getParentId() != null && !point.getParentId().trim().isEmpty()) {
                // 解析 parent_id 字符串（格式："1,2,3"）
                List<Long> parentIds = parseParentIds(point.getParentId());
                
                // 为每个父节点创建一条边
                for (Long parentId : parentIds) {
                    edges.add(new KnowledgeGraphEdgeDTO(
                            "knowledge_" + parentId,
                            "knowledge_" + point.getId(),
                            "subtopic"
                    ));
                }
            }
        }

        // 去重边（根据 source 和 target 去重）
        List<KnowledgeGraphEdgeDTO> uniqueEdges = removeDuplicateEdges(edges);

        return new KnowledgeGraphDTO(nodes, uniqueEdges);
    }

    /**
     * 解析 parent_id 字符串为 Long 列表
     * 格式："1,2,3" -> [1, 2, 3]
     * 
     * @param parentIdStr 父节点ID字符串，格式："序号,序号,序号"
     * @return 父节点ID列表
     */
    private List<Long> parseParentIds(String parentIdStr) {
        if (parentIdStr == null || parentIdStr.trim().isEmpty()) {
            return new ArrayList<>();
        }
        
        try {
            return Arrays.stream(parentIdStr.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(Long::parseLong)
                    .collect(Collectors.toList());
        } catch (NumberFormatException e) {
            // 如果解析失败，返回空列表
            return new ArrayList<>();
        }
    }

    /**
     * 去除重复的边
     * 根据 source 和 target 判断是否重复
     * 
     * @param edges 边列表
     * @return 去重后的边列表
     */
    private List<KnowledgeGraphEdgeDTO> removeDuplicateEdges(List<KnowledgeGraphEdgeDTO> edges) {
        Set<String> seen = new HashSet<>();
        List<KnowledgeGraphEdgeDTO> uniqueEdges = new ArrayList<>();
        
        for (KnowledgeGraphEdgeDTO edge : edges) {
            String key = edge.getSource() + "->" + edge.getTarget();
            if (!seen.contains(key)) {
                seen.add(key);
                uniqueEdges.add(edge);
            }
        }
        
        return uniqueEdges;
    }

    /**
     * 知识点转节点DTO
     * 复用原有逻辑
     */
    private KnowledgeGraphNodeDTO convertToNodeDTO(KnowledgePoint point) {
        KnowledgeGraphNodeDTO node = new KnowledgeGraphNodeDTO();
        node.setId("knowledge_" + point.getId());
        node.setTitle(point.getName());
        node.setDescription(point.getDescription());
        node.setCourseId(point.getCourse().getCourseId());
        node.setPositionX(point.getPositionX());
        node.setPositionY(point.getPositionY());
        node.setResources(getPointResources(point.getId()));
        return node;
    }

    /**
     * 获取知识点资源
     * 复用原有逻辑
     */
    private List<ResourceDTO> getPointResources(Long pointId) {
        List<KnowledgePointResource> associations = resourceRepo.findAssociationsWithResourceByPointId(pointId);

        return associations.stream()
                .map(assoc -> {
                    ResourceDTO dto = new ResourceDTO();
                    dto.setId(assoc.getResource().getResourceId());
                    dto.setName(assoc.getResource().getName());
                    dto.setType(assoc.getResource().getType().name());
                    dto.setUrl(assoc.getResource().getUrl());
                    dto.setLinkedAt(assoc.getLinkedAt().toString());
                    return dto;
                })
                .collect(Collectors.toList());
    }

    /**
     * 更新课程知识图谱
     * 对比新旧知识图谱，找出差异并更新数据库
     * 注意：此方法需要传入完整的知识图谱数据（包含 nodes 和 edges）
     * 
     * @param courseId 课程ID
     * @param newGraph 新的知识图谱结构（必须包含 nodes 和 edges）
     * @return 更新结果统计（包含新增、修改、删除的节点和边数量）
     * @throws IllegalArgumentException 如果课程不存在或 newGraph 为空
     */
    @Transactional
    public Map<String, Object> updateCourseKnowledgeGraph(Long courseId, KnowledgeGraphDTO newGraph) {
        logger.debug("开始更新课程知识图谱 - courseId: {}", courseId);
        
        // 验证课程存在
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> {
                    String errorMsg = String.format("课程不存在: courseId=%d", courseId);
                    logger.error(errorMsg);
                    return new IllegalArgumentException(errorMsg);
                });
        
        // 验证请求数据
        if (newGraph == null) {
            String errorMsg = "知识图谱数据不能为空";
            logger.error(errorMsg);
            throw new IllegalArgumentException(errorMsg);
        }
        
        if (newGraph.getNodes() == null) {
            logger.warn("节点列表为空，将清空所有节点");
        }
        
        if (newGraph.getEdges() == null) {
            logger.warn("边列表为空，将清空所有关系");
        }

        // 获取当前数据库中的知识点
        List<KnowledgePoint> currentPoints = pointRepository.findByCourseCourseId(courseId);
        Map<Long, KnowledgePoint> currentPointsMap = new HashMap<>();
        for (KnowledgePoint point : currentPoints) {
            currentPointsMap.put(point.getId(), point);
        }

        // 统计变化
        int nodesCreated = 0;
        int nodesUpdated = 0;
        int nodesDeleted = 0;
        int edgesUpdated = 0;

        // 虚拟ID到真实ID的映射（用于处理v_1这样的虚拟ID）
        Map<String, Long> virtualIdToRealIdMap = new HashMap<>();
        
        // 1. 处理节点变化
        Set<Long> processedNodeIds = new HashSet<>();

        // 1.1 新增或更新节点
        if (newGraph.getNodes() != null) {
            for (KnowledgeGraphNodeDTO newNode : newGraph.getNodes()) {
                String nodeIdStr = newNode.getId();
                if (nodeIdStr == null || nodeIdStr.trim().isEmpty()) {
                    continue; // 跳过无效的节点ID
                }

                // 判断是否为虚拟ID（v_开头的ID）
                boolean isVirtualId = nodeIdStr.startsWith("v_");
                Long nodeId = null;
                KnowledgePoint point = null;

                if (isVirtualId) {
                    // 虚拟ID：创建新节点
                    // 注意：使用数据库自增ID（AUTO_INCREMENT）机制，保证ID唯一性
                    // 即使多个API同时创建节点，数据库也会自动分配不同的ID，不会重复
                    point = new KnowledgePoint();
                    point.setName(newNode.getTitle());
                    point.setDescription(newNode.getDescription());
                    point.setCourse(course);
                    point.setPositionX(newNode.getPositionX());
                    point.setPositionY(newNode.getPositionY());
                    point.setParentId(null); // 初始化为空，边会在后面处理
                    
                    // 保存到数据库，数据库会自动分配唯一ID（AUTO_INCREMENT）
                    // 这个操作是线程安全的，即使并发也不会产生重复ID
                    point = pointRepository.save(point);
                    
                    // 保存虚拟ID到真实ID的映射
                    // 数据库已自动分配了唯一ID，无需担心与其他API冲突
                    nodeId = point.getId();
                    virtualIdToRealIdMap.put(nodeIdStr, nodeId);
                    processedNodeIds.add(nodeId);
                    nodesCreated++;
                    
                    logger.info("创建新节点 - 虚拟ID: {}, 数据库分配的真实ID: {}, 名称: {}", 
                        nodeIdStr, nodeId, newNode.getTitle());
                } else {
                    // 真实ID：提取数字ID
                    nodeId = extractIdFromNodeId(nodeIdStr);
                    if (nodeId == null) {
                        logger.warn("无法解析节点ID: {}", nodeIdStr);
                        continue; // 跳过无效的节点ID
                    }

                    processedNodeIds.add(nodeId);
                    point = currentPointsMap.get(nodeId);

                    if (point == null) {
                        // 节点不存在，创建新节点
                        // 注意：使用数据库自增ID（AUTO_INCREMENT）机制，保证ID唯一性
                        point = new KnowledgePoint();
                        point.setName(newNode.getTitle());
                        point.setDescription(newNode.getDescription());
                        point.setCourse(course);
                        point.setPositionX(newNode.getPositionX());
                        point.setPositionY(newNode.getPositionY());
                        point.setParentId(null); // 初始化为空，边会在后面处理
                        
                        // 保存到数据库，数据库会自动分配唯一ID（AUTO_INCREMENT）
                        // 这个操作是线程安全的，即使并发也不会产生重复ID
                        point = pointRepository.save(point);
                        nodesCreated++;
                        logger.info("创建新节点 - 数据库分配的真实ID: {}, 名称: {}", point.getId(), newNode.getTitle());
                    } else {
                        // 更新节点
                        boolean updated = false;
                        if (newNode.getTitle() != null && !newNode.getTitle().equals(point.getName())) {
                            point.setName(newNode.getTitle());
                            updated = true;
                        }
                        if (newNode.getDescription() != null && !Objects.equals(newNode.getDescription(), point.getDescription())) {
                            point.setDescription(newNode.getDescription());
                            updated = true;
                        }
                        if (newNode.getPositionX() != null && !Objects.equals(newNode.getPositionX(), point.getPositionX())) {
                            point.setPositionX(newNode.getPositionX());
                            updated = true;
                        }
                        if (newNode.getPositionY() != null && !Objects.equals(newNode.getPositionY(), point.getPositionY())) {
                            point.setPositionY(newNode.getPositionY());
                            updated = true;
                        }
                        if (updated) {
                            pointRepository.save(point);
                            nodesUpdated++;
                        }
                    }
                }
            }
        }

        // 1.2 删除不存在的节点
        for (Long nodeId : currentPointsMap.keySet()) {
            if (!processedNodeIds.contains(nodeId)) {
                // 删除节点（注意：需要先处理关联关系）
                resourceRepo.deleteByKnowledgePointId(nodeId);
                pointRepository.deleteById(nodeId);
                nodesDeleted++;
            }
        }

        // 2. 处理边（关系）变化
        // 2.1 构建每个节点的父节点列表（从新边中提取）
        // 注意：需要将虚拟ID转换为真实ID
        Map<Long, Set<Long>> nodeParentMap = new HashMap<>();

        if (newGraph.getEdges() != null) {
            for (KnowledgeGraphEdgeDTO edge : newGraph.getEdges()) {
                // 处理target（子节点）
                Long targetId = null;
                String targetIdStr = edge.getTarget();
                if (targetIdStr != null) {
                    if (targetIdStr.startsWith("v_")) {
                        // 虚拟ID，从映射中获取真实ID
                        targetId = virtualIdToRealIdMap.get(targetIdStr);
                        if (targetId == null) {
                            logger.warn("边中的虚拟ID未找到映射: {}", targetIdStr);
                            continue;
                        }
                    } else {
                        targetId = extractIdFromNodeId(targetIdStr);
                    }
                }

                // 处理source（父节点）
                Long sourceId = null;
                String sourceIdStr = edge.getSource();
                if (sourceIdStr != null) {
                    if (sourceIdStr.startsWith("v_")) {
                        // 虚拟ID，从映射中获取真实ID
                        sourceId = virtualIdToRealIdMap.get(sourceIdStr);
                        if (sourceId == null) {
                            logger.warn("边中的虚拟ID未找到映射: {}", sourceIdStr);
                            continue;
                        }
                    } else {
                        sourceId = extractIdFromNodeId(sourceIdStr);
                    }
                }

                if (targetId != null && sourceId != null) {
                    nodeParentMap.computeIfAbsent(targetId, k -> new HashSet<>()).add(sourceId);
                    logger.debug("添加边关系 - source: {}, target: {}", sourceId, targetId);
                } else {
                    logger.warn("边关系无效 - source: {}, target: {}", sourceIdStr, targetIdStr);
                }
            }
        }

        // 2.2 更新每个节点的 parent_id 字段（字符串格式："序号,序号,序号"）
        for (Map.Entry<Long, Set<Long>> entry : nodeParentMap.entrySet()) {
            Long nodeId = entry.getKey();
            Set<Long> parentIds = entry.getValue();

            KnowledgePoint point = pointRepository.findById(nodeId).orElse(null);
            if (point != null) {
                String newParentIdStr = parentIdsToString(new ArrayList<>(parentIds));
                String currentParentIdStr = point.getParentId();

                if (!Objects.equals(newParentIdStr, currentParentIdStr)) {
                    point.setParentId(newParentIdStr);
                    pointRepository.save(point);
                    edgesUpdated++;
                }
            }
        }

        // 2.3 处理被删除的边（节点存在但没有父节点关系了）
        List<KnowledgePoint> allPoints = pointRepository.findByCourseCourseId(courseId);
        for (KnowledgePoint point : allPoints) {
            if (!nodeParentMap.containsKey(point.getId())) {
                // 该节点在新图谱中没有父节点，清空 parent_id
                if (point.getParentId() != null && !point.getParentId().trim().isEmpty()) {
                    point.setParentId(null);
                    pointRepository.save(point);
                    edgesUpdated++;
                }
            }
        }

        // 返回更新结果
        Map<String, Object> result = new HashMap<>();
        result.put("nodesCreated", nodesCreated);
        result.put("nodesUpdated", nodesUpdated);
        result.put("nodesDeleted", nodesDeleted);
        result.put("edgesUpdated", edgesUpdated);
        result.put("message", "知识图谱更新成功");
        
        // 如果有虚拟ID映射，返回映射关系（前端可以用这个更新节点ID）
        if (!virtualIdToRealIdMap.isEmpty()) {
            // 将映射转换为前端友好的格式
            Map<String, String> idMapping = new HashMap<>();
            for (Map.Entry<String, Long> entry : virtualIdToRealIdMap.entrySet()) {
                idMapping.put(entry.getKey(), "knowledge_" + entry.getValue());
            }
            result.put("virtualIdMapping", idMapping);
            logger.info("返回虚拟ID映射 - 映射数量: {}", virtualIdToRealIdMap.size());
        }

        return result;
    }

    /**
     * 从节点ID字符串中提取数字ID
     * 支持两种格式：
     * - "knowledge_123" -> 123
     * - "123" -> 123
     * 
     * @param nodeIdStr 节点ID字符串
     * @return 数字ID，如果格式不正确返回null
     */
    private Long extractIdFromNodeId(String nodeIdStr) {
        if (nodeIdStr == null || nodeIdStr.trim().isEmpty()) {
            return null;
        }
        try {
            // 如果以"knowledge_"开头，提取后面的数字
            if (nodeIdStr.startsWith("knowledge_")) {
                String idStr = nodeIdStr.substring("knowledge_".length());
                return Long.parseLong(idStr.trim());
            }
            // 否则直接解析为数字（支持纯数字格式）
            return Long.parseLong(nodeIdStr.trim());
        } catch (NumberFormatException | StringIndexOutOfBoundsException e) {
            return null;
        }
    }

    /**
     * 将父节点ID列表转换为逗号分隔的字符串
     * 格式：[1, 2, 3] -> "1,2,3"
     * 
     * @param parentIds 父节点ID列表
     * @return 逗号分隔的字符串，如果列表为空返回null
     */
    private String parentIdsToString(List<Long> parentIds) {
        if (parentIds == null || parentIds.isEmpty()) {
            return null;
        }
        return parentIds.stream()
                .map(String::valueOf)
                .collect(Collectors.joining(","));
    }
}

