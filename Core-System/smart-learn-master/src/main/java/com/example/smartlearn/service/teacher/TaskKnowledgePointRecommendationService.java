package com.example.smartlearn.service.teacher;

import com.example.smartlearn.dto.response.RecommendResponse;
import com.example.smartlearn.exception.ResourceNotFoundException;
import com.example.smartlearn.model.KnowledgePoint;
import com.example.smartlearn.model.Task;
import com.example.smartlearn.model.TaskKnowledgePointRecommendation;
import com.example.smartlearn.model.Task_Resource;
import com.example.smartlearn.repository.*;
import com.example.smartlearn.util.KnowledgePointExtractor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class TaskKnowledgePointRecommendationService {

    private final TaskKnowledgePointRecommendationRepository recommendationRepository;
    private final KnowledgePointRepository knowledgePointRepository;
    private final TaskRepository taskRepository;
    private final Task_ResourceRepository taskResourceRepository;
    private final CourseRepository courseRepository;

    public TaskKnowledgePointRecommendationService(
            TaskKnowledgePointRecommendationRepository recommendationRepository,
            KnowledgePointRepository knowledgePointRepository,
            TaskRepository taskRepository,
            Task_ResourceRepository taskResourceRepository,
            CourseRepository courseRepository) {
        this.recommendationRepository = recommendationRepository;
        this.knowledgePointRepository = knowledgePointRepository;
        this.taskRepository = taskRepository;
        this.taskResourceRepository = taskResourceRepository;
        this.courseRepository = courseRepository;
    }


    /**
     * 为任务生成知识点推荐 - 处理所有文件
     */
    @Transactional
    public List<TaskKnowledgePointRecommendation> generateRecommendations(Long taskId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("任务不存在: " + taskId));

        Long courseId = task.getCourse().getCourseId();

        // 1. 获取任务相关内容 - 所有文件
        List<String> filePaths = getTaskContentFiles(taskId);

        // 2. 获取课程的所有知识点
        List<KnowledgePoint> knowledgePoints = knowledgePointRepository.findByCourse_CourseId(courseId);
        List<String> concepts = knowledgePoints.stream()
                .map(KnowledgePoint::getName)
                .collect(Collectors.toList());

        System.out.println("任务ID: " + taskId);
        System.out.println("任务文件数量: " + filePaths.size());
        System.out.println("课程知识点数量: " + concepts.size());

        // 3. 调用LLM API进行知识点匹配 - 使用所有文件
        List<TaskKnowledgePointRecommendation> recommendations = new ArrayList<>();

        if (!filePaths.isEmpty()) {
            // 使用所有文件进行推荐
            System.out.println("使用所有文件进行推荐: " + filePaths);

            RecommendResponse recommendResponse = KnowledgePointExtractor.recommendKnowledge(
                    filePaths, concepts);

            // 4. 清空旧的推荐记录
            recommendationRepository.deleteByTaskId(taskId);

            // 5. 保存新的推荐记录
            if (recommendResponse != null && recommendResponse.getConcepts() != null
                    && !recommendResponse.getConcepts().isEmpty()) {
                List<String> recommendPoints = recommendResponse.getConcepts();
                List<Double> recommendPointScore = recommendResponse.getScores();

                System.out.println("推荐的知识点: " + recommendPoints);
                System.out.println("推荐的分数: " + recommendPointScore);

                for (int i = 0; i < recommendPoints.size(); i++) {
                    try {
                        String pointName = recommendPoints.get(i);
                        System.out.println("正在处理第 " + (i + 1) + " 个推荐: " + pointName);

                        // 查找知识点
                        KnowledgePoint knowledgePoint = knowledgePointRepository.findByNameAndCourse_CourseId(
                                pointName, courseId);

                        if (knowledgePoint == null) {
                            System.err.println("警告: 找不到知识点 '" + pointName + "' (courseId=" + courseId + ")");
                            continue;
                        }

                        TaskKnowledgePointRecommendation recommendation = new TaskKnowledgePointRecommendation();
                        recommendation.setTaskId(taskId);
                        recommendation.setCourseId(courseId);
                        recommendation.setKpId(knowledgePoint.getId());
                        recommendation.setName(pointName);
                        recommendation.setScore(recommendPointScore.get(i));
                        recommendation.setStatus(TaskKnowledgePointRecommendation.Status.PENDING);

                        recommendationRepository.save(recommendation);
                        recommendations.add(recommendation);

                        System.out.println("成功保存推荐: " + pointName + " (score=" + recommendPointScore.get(i) + ")");

                    } catch (Exception e) {
                        System.err.println("处理第 " + (i + 1) + " 个推荐时出错: " + e.getMessage());
                        e.printStackTrace();
                    }
                }
            } else {
                System.out.println("没有生成推荐结果");
            }
        } else {
            System.out.println("任务没有可处理的内容文件");
        }

        System.out.println("总共成功保存 " + recommendations.size() + " 条推荐");
        return recommendations;
    }


    /**
     * 获取任务内容文件路径（包含任务描述和附件）
     */
    private List<String> getTaskContentFiles(Long taskId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("任务不存在: " + taskId));

        List<String> allFilePaths = new ArrayList<>();

        // 1. 将任务描述保存为临时文本文件
        try {
            String taskDescription = task.getDescription();
            if (taskDescription != null && !taskDescription.trim().isEmpty()) {
                String tempFilePath = "D:/SmartLearn/task_" + taskId + "_description.txt";
                java.nio.file.Files.write(java.nio.file.Paths.get(tempFilePath), taskDescription.getBytes());
                allFilePaths.add(tempFilePath);
                System.out.println("创建任务描述文件: " + tempFilePath);
            }
        } catch (Exception e) {
            System.err.println("保存任务描述到文件失败: " + e.getMessage());
        }

        // 2. 添加任务附件文件
        List<Task_Resource> resources = taskResourceRepository.findByTaskId(taskId);
        for (Task_Resource resource : resources) {
            String filePath = resource.getFilePath();
            // 将HTTP URL转换为本地文件路径
            if (filePath.startsWith("http://localhost:8080/uploads/")) {
                String localPath = filePath.replace("http://localhost:8080/uploads/", "D:/SmartLearn/");
                allFilePaths.add(localPath);
                System.out.println("添加任务附件文件: " + localPath);
            } else {
                allFilePaths.add(filePath);
            }
        }

        return allFilePaths;
    }

    /**
     * 获取任务的待处理推荐
     */
    public List<TaskKnowledgePointRecommendation> getPendingRecommendations(Long taskId) {
        return recommendationRepository.findPendingByTaskId(taskId);
    }

    /**
     * 更新推荐状态
     */
    @Transactional
    public void updateRecommendationStatus(Long recId, TaskKnowledgePointRecommendation.Status status) {
        recommendationRepository.updateStatus(recId, status);
    }

    /**
     * 清空任务的所有推荐
     */
    @Transactional
    public void clearRecommendations(Long taskId) {
        recommendationRepository.deleteByTaskId(taskId);
    }

    /**
     * 根据推荐ID获取知识点ID
     */
    public List<Long> getKpIdsByRecommendationIds(List<Long> recIds) {
        return recommendationRepository.findKpIdsByIdIn(recIds);
    }
}
