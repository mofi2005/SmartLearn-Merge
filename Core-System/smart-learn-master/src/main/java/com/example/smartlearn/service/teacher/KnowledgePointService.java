package com.example.smartlearn.service.teacher;

import com.example.smartlearn.dto.response.KnowldegePointGet;
import com.example.smartlearn.dto.response.KnowledgePointResponse;
import com.example.smartlearn.model.*;
import com.example.smartlearn.repository.ClassResourceRepository;
import com.example.smartlearn.repository.CourseRepository;
import com.example.smartlearn.repository.KnowledgePointRepository;
import com.example.smartlearn.repository.KnowledgePointResourceRepository;
import com.example.smartlearn.util.KnowledgePointExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class KnowledgePointService {

    private final KnowledgePointRepository knowledgePointRepository;
    private final Class_ResourceService class_ResourceService;
    private final ClassResourceRepository classResourceRepository;
    private final CourseRepository courseRepository;
    private final KnowledgePointResourceRepository knowledgePointResourceRepository;

    @Autowired
    public KnowledgePointService(KnowledgePointRepository knowledgePointRepository, Class_ResourceService class_ResourceService,
                                 CourseRepository courseRepository, ClassResourceRepository classResourceRepository,
                                 KnowledgePointResourceRepository knowledgePointResourceRepository) {
        this.knowledgePointRepository = knowledgePointRepository;
        this.class_ResourceService = class_ResourceService;
        this.classResourceRepository = classResourceRepository;
        this.knowledgePointResourceRepository = knowledgePointResourceRepository;
        this.courseRepository = courseRepository;

    }
    public List<KnowledgePointResponse> getKnowledgePointDetails(List<Long> kpIds) {
        return knowledgePointRepository.findAllById(kpIds).stream()
                .map(kp -> new KnowledgePointResponse(kp.getId(), kp.getName(), kp.getDescription()))
                .collect(Collectors.toList());
    }

    public List<KnowledgePointResponse> getByCourseId(Long courseId) {
        List<KnowledgePoint> list = knowledgePointRepository.findByCourse_CourseId(courseId);
        return list.stream()
                .map(kp -> new KnowledgePointResponse(kp.getId(), kp.getName(), kp.getDescription()))
                .collect(Collectors.toList());
    }

    public List<KnowledgePointResponse> searchByCourseIdAndName(Long courseId, String name) {
        List<KnowledgePoint> list = knowledgePointRepository.findByCourse_CourseIdAndNameContaining(courseId, name);
        return list.stream()
                .map(kp -> new KnowledgePointResponse(kp.getId(), kp.getName(), kp.getDescription()))
                .collect(Collectors.toList());
    }
    //初始化的时候保存
    @Transactional
    public void saveKnowledgePointaAI(Long courseId, List<Long> resourceIds) {
        List<KnowledgePoint> points = knowledgePointRepository.findByCourse_CourseId(courseId);
        List<Long> pointIds = new ArrayList<>();
        for (KnowledgePoint point : points) {
            pointIds.add(point.getId());
        }
        for (Long pointId : pointIds) {
            knowledgePointResourceRepository.deleteByKnowledgePointId(pointId);
        }

        knowledgePointRepository.deleteAllByCourseId(courseId);
        // 1. 获取文件路径
        List<String> filePaths = class_ResourceService.getCourseResourcePathByIds(resourceIds);
        System.out.println("文件路径: " + filePaths);

        if (filePaths == null || filePaths.isEmpty()) {
            throw new IllegalArgumentException("该课程没有可以处理的资源");
        }

        // 2. 提取知识点
        KnowldegePointGet knowldegePointGet = KnowledgePointExtractor.extractFromFiles(filePaths);
        List<String> concepts = knowldegePointGet.getConcepts();
        List<String> parents = knowldegePointGet.getHierarchy();
        List<String> urls = knowldegePointGet.getSources();
        List<String> descriptions = knowldegePointGet.getDescription();

        System.out.println("提取到的概念数: " + concepts.size());
        System.out.println("层级关系数: " + parents.size());
        System.out.println("提取到的描述："+ descriptions.size());

        // ✅ 检查数量是否匹配
        if (concepts.size() != parents.size()) {
            throw new IllegalStateException(
                    String.format("概念数量(%d)与层级关系数量(%d)不匹配",
                            concepts.size(), parents.size())
            );
        }

        // 3. 获取课程对象（只查询一次）
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new IllegalArgumentException("课程不存在: " + courseId));

        // 4. 第一阶段：保存所有新概念（使用 Map 缓存）
        // ✅ 明确指定泛型类型
        Map<String, KnowledgePoint> conceptMap = new HashMap<String, KnowledgePoint>();

        for (String concept : concepts) {
            KnowledgePoint knowledgePoint;

            if (knowledgePointRepository.existsByNameAndCourse_CourseId(concept, courseId)) {
                // 已存在，直接查询
                knowledgePoint = knowledgePointRepository
                        .findByNameAndCourse_CourseId(concept, courseId);
            } else {
                // 不存在，创建新的
                knowledgePoint = new KnowledgePoint();
                knowledgePoint.setName(concept);
                knowledgePoint.setCourse(course);
                knowledgePoint = knowledgePointRepository.save(knowledgePoint);
                System.out.println("创建新知识点: " + concept + ", ID: " + knowledgePoint.getId());
            }

            conceptMap.put(concept, knowledgePoint);
        }

        // ✅ 强制刷新到数据库，确保所有 ID 都已生成
        knowledgePointRepository.flush();

        // 5. 第二阶段：更新父节点关系和描述
        for (int i = 0; i < concepts.size(); i++) {
            String conceptName = concepts.get(i);
            String parentDataStr = parents.get(i);
            String description = descriptions.get(i);

            // ✅ 从缓存中获取当前知识点
            KnowledgePoint knowledgePoint = conceptMap.get(conceptName);
            knowledgePoint.setDescription(description);
            if (knowledgePoint == null) {
                System.err.println("警告：找不到知识点 " + conceptName);
                continue;
            }

            // ✅ 解析父节点名称（逗号分隔）
            List<String> parentNames = new ArrayList<>();

            if (parentDataStr != null && !parentDataStr.trim().isEmpty()) {
                // 按逗号分割父节点名称
                String[] nameArray = parentDataStr.split(",");
                for (String name : nameArray) {
                    String trimmedName = name.trim();
                    if (!trimmedName.isEmpty()) {
                        parentNames.add(trimmedName);
                    }
                }
            }

            // ✅ 查找所有父节点的 ID
            List<Long> parentIds = new ArrayList<>();

            for (String parentName : parentNames) {
                Long parentId = null;

                // 先从缓存中查找
                KnowledgePoint parentPoint = conceptMap.get(parentName);

                if (parentPoint != null) {
                    parentId = parentPoint.getId();
                } else {
                    // 缓存中没有，从数据库查找
                    KnowledgePoint dbParent = knowledgePointRepository
                            .findByNameAndCourse_CourseId(parentName, courseId);
                    if (dbParent != null) {
                        parentId = dbParent.getId();
                        // 可选：加入缓存
                        conceptMap.put(parentName, dbParent);
                    }
                }

                // 找到有效的父节点 ID
                if (parentId != null && parentId > 0) {
                    parentIds.add(parentId);
                    System.out.println(String.format("  找到父节点: %s -> %s (ID: %d)",
                            conceptName, parentName, parentId));
                } else {
                    System.out.println("  警告：知识点 " + conceptName + " 的父节点 " + parentName + " 未找到");
                }
            }

            // ✅ 将父节点 ID 列表转换为字符串格式 "1,2,3"
            if (!parentIds.isEmpty()) {
                String parentIdStr = parentIds.stream()
                        .map(String::valueOf)
                        .collect(Collectors.joining(","));

                knowledgePoint.setParentId(parentIdStr);
                knowledgePointRepository.save(knowledgePoint);

                System.out.println(String.format("✅ 更新层级关系: %s -> [%s] (IDs: %s)",
                        conceptName, String.join(", ", parentNames), parentIdStr));
            } else {
                // 没有找到任何父节点，设置为 null
                knowledgePoint.setParentId(null);
                knowledgePointRepository.save(knowledgePoint);
                System.out.println("知识点 " + conceptName + " 没有父节点");
            }
        }
        // ✅ 最后再次刷新
        knowledgePointRepository.flush();
        //第三阶段：建立资源和知识点之间的联系
        for (int i = 0; i < concepts.size(); i++) {
            try {
                // 1. 验证知识点存在
                KnowledgePoint knowledgePoint = knowledgePointRepository.findByNameAndCourse_CourseId(concepts.get(i), courseId);
                if (knowledgePoint == null) {
                    System.err.println("知识点不存在: " + concepts.get(i));
                    continue;
                }
                System.out.println("知识点ID: " + knowledgePoint.getId());

                // 2. 验证资源存在
                String url = class_ResourceService.convertLocalPathToUrl(urls.get(i));
                Optional<ClassResource> resourceOpt = classResourceRepository.findByUrl(url);
                if (!resourceOpt.isPresent()) {
                    System.err.println("资源不存在: " + url);
                    continue;
                }
                ClassResource classResource = resourceOpt.get();
                System.out.println("资源ID: " + classResource.getResourceId());

                // 3. 创建并保存关联
                KnowledgePointResource kpr = new KnowledgePointResource();
                kpr.setKnowledgePoint(knowledgePoint);
                kpr.setResource(classResource);
                kpr.setLinkedAt(new Date());
                kpr.setKnowledgePoint(knowledgePoint);
                kpr.setResource(classResource);

                // 4. 保存并立即刷新
                knowledgePointResourceRepository.save(kpr);

            } catch (Exception e) {
                System.err.println("保存过程中出错: ");
                e.printStackTrace();
            }
        }
//        return knowldegePointGet;
    }
    /**
     * 构建层级结构字典（用于调用 Python API）
     * 返回格式: {"子概念": "父概念1,父概念2"}
     */
    private List<String> buildHierarchyMap(Long courseId) {
        // 1. 查询所有知识点
        List<KnowledgePoint> allPoints = knowledgePointRepository.findByCourse_CourseId(courseId);
        // 2. 构建 ID -> Name 的映射（用于快速查找）
        Map<Long, String> idToNameMap = new HashMap<>();
        for (KnowledgePoint kp : allPoints) {
            idToNameMap.put(kp.getId(), kp.getName());
        }

        // 3. 构建层级字典
        List<String> hierarchy = new ArrayList<>();

        for (KnowledgePoint kp : allPoints) {
            // 如果有父节点，建立映射关系
            if (kp.getParentId() != null && !kp.getParentId().trim().isEmpty()) {
                // 解析父节点 ID 字符串 "1,2,3"
                String[] parentIdArray = kp.getParentId().split(",");
                List<String> parentNames = new ArrayList<>();

                for (String parentIdStr : parentIdArray) {
                    try {
                        Long parentId = Long.valueOf(parentIdStr.trim());
                        System.out.println("父节点ID: " + parentId);
                        String parentName = idToNameMap.get(parentId);

                        if (parentName != null) {
                            parentNames.add(parentName);
                        } else {
                            System.out.println("警告：找不到父节点 ID: " + parentId);
                        }
                    } catch (NumberFormatException e) {
                        System.err.println("警告：无效的父节点 ID 格式: " + parentIdStr);
                    }
                }
                System.out.println("父节点名称"+parentNames);

                // 将父节点名称用逗号拼接
                if (!parentNames.isEmpty()) {
                    String parentNamesStr = String.join(",", parentNames);
                    hierarchy.add(parentNamesStr);
                }
            }
        }

        System.out.println("构建的层级关系: " + hierarchy);
        return hierarchy;
    }
    // 在 Service 或 Repository 中
    private List<String> getConceptNamesByCourseId(Long courseId) {
        List<KnowledgePoint> knowledgePoints = knowledgePointRepository.findByCourse_CourseId(courseId);

        // 使用 Stream 提取 name 字段
        List<String> concepts = knowledgePoints.stream()
                .map(KnowledgePoint::getName)  // 提取 name
                .collect(Collectors.toList());
        System.out.println("提取到的概念");// 收集为 List
        System.out.println(concepts);
        return concepts;
    }
    //更新的时候保存
    @Transactional
    public void updateKnowledgePoint(Long courseId) {
        List<String> hierarchy = buildHierarchyMap(courseId);
        List<String> now_concepts = getConceptNamesByCourseId(courseId);
        List<KnowledgePoint> points = knowledgePointRepository.findByCourse_CourseId(courseId);

        // 1. 获取文件路径
        List<String> filePaths = class_ResourceService.getCourseResources(courseId.intValue());
        System.out.println("文件路径: " + filePaths);

        if (filePaths == null || filePaths.isEmpty()) {
            throw new IllegalArgumentException("该课程没有需要更新知识图谱的资源");
        }

        // 2. 提取知识点
        KnowldegePointGet knowldegePointGet = KnowledgePointExtractor.updateGraph(filePaths,now_concepts,hierarchy);
        List<String> concepts = knowldegePointGet.getConcepts();
        List<String> parents = knowldegePointGet.getHierarchy();
        List<String> urls = knowldegePointGet.getSources();
        List<String> descriptions = knowldegePointGet.getDescription();

        System.out.println("提取到的概念数: " + concepts.size());
        System.out.println("层级关系数: " + parents.size());
        System.out.println("提取到的描述" + descriptions.size());

        // ✅ 检查数量是否匹配
        if (concepts.size() != parents.size()) {
            throw new IllegalStateException(
                    String.format("概念数量(%d)与层级关系数量(%d)不匹配",
                            concepts.size(), parents.size())
            );
        }

        // 3. 获取课程对象（只查询一次）
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new IllegalArgumentException("课程不存在: " + courseId));

        // 4. 第一阶段：保存所有新概念（使用 Map 缓存）
        // ✅ 明确指定泛型类型
        Map<String, KnowledgePoint> conceptMap = new HashMap<String, KnowledgePoint>();

        for (String concept : concepts) {
            KnowledgePoint knowledgePoint;

            if (knowledgePointRepository.existsByNameAndCourse_CourseId(concept, courseId)) {
                // 已存在，直接查询
                knowledgePoint = knowledgePointRepository
                        .findByNameAndCourse_CourseId(concept, courseId);
            } else {
                // 不存在，创建新的
                knowledgePoint = new KnowledgePoint();
                knowledgePoint.setName(concept);
                knowledgePoint.setCourse(course);
                knowledgePoint = knowledgePointRepository.save(knowledgePoint);
                System.out.println("创建新知识点: " + concept + ", ID: " + knowledgePoint.getId());
            }

            conceptMap.put(concept, knowledgePoint);
        }

        // ✅ 强制刷新到数据库，确保所有 ID 都已生成
        knowledgePointRepository.flush();

        // 5. 第二阶段：更新父节点关系
        // 5. 第二阶段：更新父节点关系和描述
        for (int i = 0; i < concepts.size(); i++) {
            String conceptName = concepts.get(i);
            String parentDataStr = parents.get(i);
            String description = descriptions.get(i);

            // ✅ 从缓存中获取当前知识点
            KnowledgePoint knowledgePoint = conceptMap.get(conceptName);
            knowledgePoint.setDescription(description);
            if (knowledgePoint == null) {
                System.err.println("警告：找不到知识点 " + conceptName);
                continue;
            }

            // ✅ 解析父节点名称（逗号分隔）
            List<String> parentNames = new ArrayList<>();

            if (parentDataStr != null && !parentDataStr.trim().isEmpty()) {
                // 按逗号分割父节点名称
                String[] nameArray = parentDataStr.split(",");
                for (String name : nameArray) {
                    String trimmedName = name.trim();
                    if (!trimmedName.isEmpty()) {
                        parentNames.add(trimmedName);
                    }
                }
            }

            // ✅ 查找所有父节点的 ID
            List<Long> parentIds = new ArrayList<>();

            for (String parentName : parentNames) {
                Long parentId = null;

                // 先从缓存中查找
                KnowledgePoint parentPoint = conceptMap.get(parentName);

                if (parentPoint != null) {
                    parentId = parentPoint.getId();
                } else {
                    // 缓存中没有，从数据库查找
                    KnowledgePoint dbParent = knowledgePointRepository
                            .findByNameAndCourse_CourseId(parentName, courseId);
                    if (dbParent != null) {
                        parentId = dbParent.getId();
                        // 可选：加入缓存
                        conceptMap.put(parentName, dbParent);
                    }
                }

                // 找到有效的父节点 ID
                if (parentId != null && parentId > 0) {
                    parentIds.add(parentId);
                    System.out.println(String.format("  找到父节点: %s -> %s (ID: %d)",
                            conceptName, parentName, parentId));
                } else {
                    System.out.println("  警告：知识点 " + conceptName + " 的父节点 " + parentName + " 未找到");
                }
            }

            // ✅ 将父节点 ID 列表转换为字符串格式 "1,2,3"
            if (!parentIds.isEmpty()) {
                String parentIdStr = parentIds.stream()
                        .map(String::valueOf)
                        .collect(Collectors.joining(","));

                knowledgePoint.setParentId(parentIdStr);
                knowledgePointRepository.save(knowledgePoint);

                System.out.println(String.format("✅ 更新层级关系: %s -> [%s] (IDs: %s)",
                        conceptName, String.join(", ", parentNames), parentIdStr));
            } else {
                // 没有找到任何父节点，设置为 null
                knowledgePoint.setParentId(null);
                knowledgePointRepository.save(knowledgePoint);
                System.out.println("知识点 " + conceptName + " 没有父节点");
            }
        }
        // ✅ 最后再次刷新
        knowledgePointRepository.flush();
        for (int i = 0; i < concepts.size(); i++) {
            try {
                // 1. 验证知识点存在
                KnowledgePoint knowledgePoint = knowledgePointRepository.findByNameAndCourse_CourseId(concepts.get(i), courseId);
                if (knowledgePoint == null) {
                    System.err.println("知识点不存在: " + concepts.get(i));
                    continue;
                }
                System.out.println("知识点ID: " + knowledgePoint.getId());

                // 2. 验证资源存在
                String url = class_ResourceService.convertLocalPathToUrl(urls.get(i));
                Optional<ClassResource> resourceOpt = classResourceRepository.findByUrl(url);
                if (!resourceOpt.isPresent()) {
                    System.err.println("资源不存在: " + url);
                    continue;
                }
                ClassResource classResource = resourceOpt.get();
                System.out.println("资源ID: " + classResource.getResourceId());

                // 3. 创建并保存关联
                KnowledgePointResource kpr = new KnowledgePointResource();
                kpr.setKnowledgePoint(knowledgePoint);
                kpr.setResource(classResource);
                kpr.setLinkedAt(new Date());
                kpr.setKnowledgePoint(knowledgePoint);
                kpr.setResource(classResource);

                // 4. 保存并立即刷新
                knowledgePointResourceRepository.save(kpr);

            } catch (Exception e) {
                System.err.println("保存过程中出错: ");
                e.printStackTrace();
            }
        }
//        return knowldegePointGet;

    }

}