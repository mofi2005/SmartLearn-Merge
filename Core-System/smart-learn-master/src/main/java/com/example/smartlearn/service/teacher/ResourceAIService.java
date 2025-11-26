package com.example.smartlearn.service.teacher;
import com.example.smartlearn.model.ClassResource;
import com.example.smartlearn.model.KnowledgePoint;
import com.example.smartlearn.model.ResourceKnowledgePointRecommendation;
import com.example.smartlearn.repository.ClassResourceRepository;
import com.example.smartlearn.repository.KnowledgePointRepository;
import com.example.smartlearn.repository.ResourceKnowledgePointRecommendationRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

@Service
public class ResourceAIService {

    private final ResourceKnowledgePointRecommendationRepository recRepo;
    private final ClassResourceRepository resourceRepo;
    private final KnowledgePointRepository kpRepo;

    public ResourceAIService(
            ResourceKnowledgePointRecommendationRepository recRepo,
            ClassResourceRepository resourceRepo,
            KnowledgePointRepository kpRepo) {
        this.recRepo = recRepo;
        this.resourceRepo = resourceRepo;
        this.kpRepo = kpRepo;
    }

    /** Mock AI 推荐逻辑：从真实知识点表中随机挑选 */
    @Transactional
    public void mockAIAnalyze(Long resourceId) {

        // ① 找到资源（取课程 ID）
        ClassResource resource = resourceRepo.findByResourceId(resourceId)
                .orElseThrow(() -> new RuntimeException("资源不存在"));

        Long courseId = resource.getCourseId().longValue();

        // ② 获取该课程的全部知识点
        List<KnowledgePoint> kpList =
                kpRepo.findByCourse_CourseId(courseId);

        // ③ 无论有无新推荐，先删掉旧推荐（保证每次都是全新结果）
        recRepo.deleteByResourceId(resourceId);

        // ④ 如果没有知识点，结束（此时 delete 已执行）
        if (kpList.isEmpty()) {
            System.out.println("⚠ 课程暂无知识点，已清空旧推荐");
            return;
        }

        // ⑤ 随机挑选最多 3 个知识点作为“AI 推荐”
        Collections.shuffle(kpList);
        List<KnowledgePoint> selected = kpList.stream()
                .limit(3)
                .toList();

        // ⑥ 保存成推荐记录
        for (KnowledgePoint kp : selected) {

            ResourceKnowledgePointRecommendation rec =
                    new ResourceKnowledgePointRecommendation();

            rec.setResourceId(resourceId);
            rec.setCourseId(courseId);
            rec.setKpId(kp.getId());
            rec.setName(kp.getName());
            rec.setScore(Math.random());
            rec.setStatus(ResourceKnowledgePointRecommendation.Status.PENDING);

            recRepo.save(rec);
        }

        System.out.println("AI Mock 推荐生成完毕，共 " + selected.size() + " 条");
    }

}
