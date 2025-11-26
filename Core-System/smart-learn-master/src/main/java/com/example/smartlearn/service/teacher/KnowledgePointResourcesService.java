package com.example.smartlearn.service.teacher;
import com.example.smartlearn.dto.response.RecommendResponse;
import com.example.smartlearn.exception.ResourceNotFoundException;
import com.example.smartlearn.model.ClassResource;
import com.example.smartlearn.model.KnowledgePoint;
import com.example.smartlearn.model.KnowledgePointResource;
import com.example.smartlearn.model.ResourceKnowledgePointRecommendation;
import com.example.smartlearn.repository.ClassResourceRepository;
import com.example.smartlearn.repository.KnowledgePointRepository;
import com.example.smartlearn.repository.KnowledgePointResourcesRepository;
import com.example.smartlearn.repository.ResourceKnowledgePointRecommendationRepository;
import com.example.smartlearn.util.KnowledgePointExtractor;
import com.example.smartlearn.service.teacher.Class_ResourceService;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class KnowledgePointResourcesService {

    private final KnowledgePointResourcesRepository kprRepo;
    private final KnowledgePointRepository kpRepo;
    private final ClassResourceRepository resourceRepo;
    private final ResourceKnowledgePointRecommendationRepository recRepo;
    private final Class_ResourceService resourceService;

    public KnowledgePointResourcesService(
            KnowledgePointResourcesRepository kprRepo,
            KnowledgePointRepository kpRepo,
            ClassResourceRepository resourceRepo,
            ResourceKnowledgePointRecommendationRepository recRepo,   // ← 新增
            Class_ResourceService resourceService
    ) {
        this.kprRepo = kprRepo;
        this.kpRepo = kpRepo;
        this.resourceRepo = resourceRepo;
        this.recRepo = recRepo;   // ← 新增
        this.resourceService = resourceService;
    }


    /** ① 获取某资源已关联的知识点 ID */
    public List<Long> getKnowledgePointIds(Long resourceId) {
        return kprRepo.findKnowledgePointIdsByResourceId(resourceId);
    }

    /** ② 获取课程的所有知识点 */
    public List<KnowledgePoint> getKnowledgePointsByCourse(Long courseId) {
        return kpRepo.findByCourse_CourseId(courseId);
    }

    /** ③ 更新资源的知识点关联（自动新增 + 自动删除） */
    @Transactional
    public void updateResourceKnowledgePoints(Long resourceId, List<Long> selectedKpIds) {

        // 找资源
        ClassResource resource = resourceRepo.findByResourceId(resourceId)
                .orElseThrow(() -> new ResourceNotFoundException("资源不存在"));

        // 已有关联
        List<Long> oldKpIds = getKnowledgePointIds(resourceId);

        // 需要新增的
        List<Long> toAdd = selectedKpIds.stream()
                .filter(id -> !oldKpIds.contains(id))
                .collect(Collectors.toList());

        // 需要删除的
        List<Long> toDelete = oldKpIds.stream()
                .filter(id -> !selectedKpIds.contains(id))
                .collect(Collectors.toList());

        // 删除
        toDelete.forEach(kpId ->
                kprRepo.deleteByResourceIdAndKnowledgePointId(resourceId, kpId));

        // 新增
        for (Long kpId : toAdd) {
            KnowledgePoint kp = kpRepo.findById(kpId)
                    .orElseThrow(() -> new RuntimeException("知识点不存在"));

            KnowledgePointResource kpr = new KnowledgePointResource();
            kpr.setKnowledgePoint(kp);
            kpr.setResource(resource);
            kpr.setLinkedAt(new Date());

            kprRepo.save(kpr);
        }

        // 这里不自动修改 is_new，交给单独接口处理
    }

    /** ④ 设置资源 is_new 标记（AI 是否重新分析） */
    @Transactional
    public void updateIsNewFlag(Long resourceId, boolean value) {

        ClassResource resource = resourceRepo.findByResourceId(resourceId)
                .orElseThrow(() -> new ResourceNotFoundException("资源不存在"));

        resource.setIsNew(value ? 1 : 0);

        resourceRepo.save(resource);
    }

    public List<KnowledgePoint> searchKnowledgePoints(Long courseId, String keyword) {
        return kpRepo.findByCourse_CourseIdAndNameContaining(courseId, keyword);
    }
    @Transactional
    //AI部分============================================================================
    public List<ResourceKnowledgePointRecommendation> getPendingRecommendations(Long resourceId, Long courseId) {
        List<Long> resourceIds = new ArrayList<>();
        resourceIds.add(resourceId);
        try {
            ClassResource resource = resourceRepo.findByResourceId(resourceId).orElseThrow();
            List<String> resourceUrl = resourceService.getCourseResourcePathByIds(resourceIds);
            List<KnowledgePoint> knowledgePoints = kpRepo.findByCourse_CourseId(courseId);

            List<String> concepts = new ArrayList<>();
            for (KnowledgePoint knowledgePoint : knowledgePoints) {
                concepts.add(knowledgePoint.getName());
            }
            System.out.println("推荐过程中获得的原有concepts: " + concepts);

            RecommendResponse recommendResponse = KnowledgePointExtractor.recommendKnowledge(resourceUrl, concepts);

            // 👇 添加空值检查
            if (recommendResponse == null || recommendResponse.getConcepts() == null) {
                System.err.println("推荐响应为空或没有推荐结果");
                return new ArrayList<>();
            }

            List<String> recommendPoints = recommendResponse.getConcepts();
            List<Double> recommendPointScore = recommendResponse.getScores();

            System.out.println("推荐的知识点: " + recommendPoints);
            System.out.println("推荐的分数: " + recommendPointScore);

            List<ResourceKnowledgePointRecommendation> recommendations = new ArrayList<>();

            for (int i = 0; i < recommendPoints.size(); i++) {
                try {
                    String pointName = recommendPoints.get(i);
                    System.out.println("正在处理第 " + (i + 1) + " 个推荐: " + pointName);

                    // 👇 查找知识点
                    KnowledgePoint knowledgePoint = kpRepo.findByNameAndCourse_CourseId(
                            pointName,
                            courseId
                    );

                    // 👇 关键：检查是否找到
                    if (knowledgePoint == null) {
                        System.err.println("警告: 找不到知识点 '" + pointName + "' (courseId=" + courseId + ")");
                        continue; // 跳过这条，继续处理下一条
                    }

                    ResourceKnowledgePointRecommendation recommendation = new ResourceKnowledgePointRecommendation();
                    recommendation.setResourceId(resource.getResourceId());
                    recommendation.setName(pointName);
                    recommendation.setCourseId(resource.getCourseId().longValue());
                    recommendation.setScore(recommendPointScore.get(i));
                    recommendation.setKpId(knowledgePoint.getId());

                    recRepo.save(recommendation);
                    recommendations.add(recommendation);

                    System.out.println("成功保存推荐: " + pointName + " (score=" + recommendPointScore.get(i) + ")");

                } catch (Exception e) {
                    System.err.println("处理第 " + (i + 1) + " 个推荐时出错: " + e.getMessage());
                    e.printStackTrace();
                    // 继续处理下一条
                }
            }

            System.out.println("总共成功保存 " + recommendations.size() + " 条推荐");
            return recommendations;

        } catch (Exception e) {
            System.err.println("获取推荐失败: " + e.getMessage());
            e.printStackTrace();
            throw e;
        }
    }
    @Transactional
    public void clearRecommendations(Long resourceId) {
        recRepo.deleteByResourceId(resourceId);
    }

    @Transactional
    public void updateRecommendationStatus(Long recId,
                                           ResourceKnowledgePointRecommendation.Status status) {
        recRepo.updateStatus(recId, status);
    }



}