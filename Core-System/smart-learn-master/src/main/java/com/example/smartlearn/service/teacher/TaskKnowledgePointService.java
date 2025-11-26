package com.example.smartlearn.service.teacher;

import com.example.smartlearn.exception.ResourceNotFoundException;
import com.example.smartlearn.model.KnowledgePoint;
import com.example.smartlearn.model.Task;
import com.example.smartlearn.model.TaskKnowledgePoint;
import com.example.smartlearn.model.TaskKnowledgePointRecommendation;
import com.example.smartlearn.repository.KnowledgePointRepository;
import com.example.smartlearn.repository.TaskKnowledgePointRepository;
import com.example.smartlearn.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class TaskKnowledgePointService {

    private final TaskKnowledgePointRepository taskKnowledgePointRepository;
    private final KnowledgePointRepository knowledgePointRepository;
    private final TaskRepository taskRepository;
    private final TaskKnowledgePointRecommendationService recommendationService;

    public TaskKnowledgePointService(
            TaskKnowledgePointRepository taskKnowledgePointRepository,
            KnowledgePointRepository knowledgePointRepository,
            TaskRepository taskRepository,
            TaskKnowledgePointRecommendationService recommendationService) {
        this.taskKnowledgePointRepository = taskKnowledgePointRepository;
        this.knowledgePointRepository = knowledgePointRepository;
        this.taskRepository = taskRepository;
        this.recommendationService = recommendationService;
    }

    /**
     * 获取任务已关联的知识点ID列表
     */
    public List<Long> getKnowledgePointIds(Long taskId) {
        List<TaskKnowledgePoint> associations = taskKnowledgePointRepository.findByTaskId(taskId);
        return associations.stream()
                .map(assoc -> assoc.getKnowledgePoint().getId())
                .collect(Collectors.toList());
    }

    /**
     * 更新任务的知识点关联（用户确认后的最终关联）
     */
    @Transactional
    public void updateTaskKnowledgePoints(Long taskId, List<Long> selectedKpIds) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("任务不存在: " + taskId));

        // 1. 删除现有的关联
        taskKnowledgePointRepository.deleteByTaskId(taskId);

        // 2. 创建新的关联
        for (Long kpId : selectedKpIds) {
            KnowledgePoint kp = knowledgePointRepository.findById(kpId)
                    .orElseThrow(() -> new ResourceNotFoundException("知识点不存在: " + kpId));

            TaskKnowledgePoint association = new TaskKnowledgePoint(task, kp);
            taskKnowledgePointRepository.save(association);
        }
    }

    /**
     * 智能推荐并关联知识点
     */
    @Transactional
    public List<TaskKnowledgePointRecommendation> recommendAndAssociate(Long taskId, List<Long> acceptedKpIds) {
        // 1. 生成推荐
        List<TaskKnowledgePointRecommendation> recommendations = recommendationService.generateRecommendations(taskId);

        // 2. 如果用户直接提供了接受的知识点ID，则直接关联
        if (acceptedKpIds != null && !acceptedKpIds.isEmpty()) {
            updateTaskKnowledgePoints(taskId, acceptedKpIds);
        }

        return recommendations;
    }

    /**
     * 获取任务所属课程的所有知识点
     */
    public List<KnowledgePoint> getCourseKnowledgePoints(Long taskId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("任务不存在: " + taskId));

        return knowledgePointRepository.findByCourse_CourseId(task.getCourse().getCourseId());
    }
}
