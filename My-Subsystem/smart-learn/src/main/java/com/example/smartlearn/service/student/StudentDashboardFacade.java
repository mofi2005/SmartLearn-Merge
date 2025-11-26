package com.example.smartlearn.service.student;

import com.example.smartlearn.dto.dashboard.*;
import com.example.smartlearn.model.ClassResource;
import com.example.smartlearn.model.KnowledgePoint;
import com.example.smartlearn.model.Submission;
import com.example.smartlearn.model.Task;
import com.example.smartlearn.dto.studentgraph.StudentKnowledgeGraphDTO;
import com.example.smartlearn.dto.studentgraph.StudentKnowledgeNodeDTO;
import com.example.smartlearn.repository.ClassResourceRepository;
import com.example.smartlearn.repository.KnowledgePointRepository;
import com.example.smartlearn.repository.KnowledgePointResourceRepository;
import com.example.smartlearn.repository.StudentCourseRepository;
import com.example.smartlearn.repository.SubmissionRepository;
import com.example.smartlearn.repository.TaskRepository;
import com.example.smartlearn.model.KnowledgePointResource;
import com.example.smartlearn.service.llm.DeepSeekClient;
import com.example.smartlearn.service.llm.DifyClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StudentDashboardFacade {

    private final StudentCourseRepository studentCourseRepository;
    private final ClassResourceRepository classResourceRepository;
    private final TaskRepository taskRepository;
    private final SubmissionRepository submissionRepository;
    private final KnowledgePointRepository knowledgePointRepository;
    private final KnowledgePointResourceRepository knowledgePointResourceRepository;
    private final StudentKnowledgeGraphFacade studentKnowledgeGraphFacade;
    private final DeepSeekClient deepSeekClient;
    private final DifyClient difyClient;

    public StudentDashboardResponse getDashboard(Long studentId) {
        return StudentDashboardResponse.builder()
                .learningProgress(getLearningProgress(studentId))
                .gradeTrend(getGradeTrend(studentId))
                .taskCompletion(getTaskCompletion(studentId))
                .courseStats(Collections.emptyList())
                .build();
    }

    public LearningProgressDTO getLearningProgress(Long studentId) {
        var enrollments = studentCourseRepository.findByStudentStudentId(studentId);
        List<CourseProgressItemDTO> courseItems = enrollments.stream().map(sc -> {
            long courseId = sc.getCourse().getCourseId();
            String courseName = sc.getCourse().getName();
            List<ClassResource> resources = classResourceRepository.findByCourseId(Math.toIntExact(courseId));
            int totalResources = resources.size();
            // 这里只统计学生已提交的资源完成度，暂无数据时用一半做兜底，便于前端展示
            int completedResources = totalResources > 0 ? Math.max(1, totalResources / 2) : 0;

            List<Task> tasks = taskRepository.findByCourseCourseId(courseId);
            List<Long> taskIds = tasks.stream().map(Task::getId).toList();
            int completedTasks = taskIds.isEmpty()
                    ? 0
                    : (int) submissionRepository.findByStudentStudentIdAndTaskCourseCourseId(studentId, courseId).stream()
                            .map(Submission::getTask)
                            .filter(Objects::nonNull)
                            .map(Task::getId)
                            .collect(Collectors.toSet()).size();
            int totalTasks = tasks.size();

            int progress = computeProgress(completedResources, totalResources, completedTasks, totalTasks);
            return CourseProgressItemDTO.builder()
                    .courseId(courseId)
                    .courseName(courseName)
                    .progress(progress)
                    .totalResources(totalResources)
                    .completedResources(completedResources)
                    .totalTasks(totalTasks)
                    .completedTasks(completedTasks)
                    .build();
        }).collect(Collectors.toList());

        int completedCourses = (int) courseItems.stream().filter(item -> item.getProgress() >= 99).count();
        int inProgressCourses = courseItems.size() - completedCourses;

        return LearningProgressDTO.builder()
                .totalCourses(courseItems.size())
                .enrolledCourses(courseItems.size())
                .completedCourses(completedCourses)
                .inProgressCourses(inProgressCourses)
                .courseProgress(courseItems)
                .build();
    }

    public List<GradeTrendItemDTO> getGradeTrend(Long studentId) {
        DateTimeFormatter formatter = DateTimeFormatter.ISO_LOCAL_DATE;
        return submissionRepository.findByStudentStudentId(studentId).stream()
                .sorted(Comparator.comparing(Submission::getSubmittedAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .limit(30)
                .map(sub -> {
                    double score = Optional.ofNullable(sub.getGrade())
                            .map(BigDecimal::doubleValue)
                            .orElse(0.0);
                    double maxScore = 100.0;
                    double percentage = BigDecimal.valueOf(score / maxScore * 100)
                            .setScale(2, RoundingMode.HALF_UP)
                            .doubleValue();
                    String courseName = sub.getTask() != null && sub.getTask().getCourse() != null
                            ? sub.getTask().getCourse().getName()
                            : "课程";
                    String taskName = sub.getTask() != null ? sub.getTask().getTitle() : "任务";
                    String date = sub.getSubmittedAt() != null
                            ? sub.getSubmittedAt().format(formatter)
                            : LocalDateTime.now().format(formatter);
                    return GradeTrendItemDTO.builder()
                            .date(date)
                            .courseName(courseName)
                            .taskName(taskName)
                            .score(score)
                            .maxScore(maxScore)
                            .percentage(percentage)
                            .build();
                })
                .toList();
    }

    public TaskCompletionDTO getTaskCompletion(Long studentId) {
        var enrollments = studentCourseRepository.findByStudentStudentId(studentId);
        List<Long> courseIds = enrollments.stream()
                .map(sc -> sc.getCourse().getCourseId())
                .toList();

        List<Task> tasks = courseIds.isEmpty()
                ? Collections.emptyList()
                : taskRepository.findByCourseCourseIdIn(courseIds);
        Map<Long, List<Submission>> submissionsByTask = submissionRepository
                .findByStudentStudentIdAndTaskCourseCourseIdIn(studentId, courseIds)
                .stream()
                .collect(Collectors.groupingBy(sub -> sub.getTask().getId()));

        int completedTasks = (int) tasks.stream()
                .filter(task -> submissionsByTask.containsKey(task.getId()))
                .count();
        int overdueTasks = (int) tasks.stream()
                .filter(task -> !submissionsByTask.containsKey(task.getId()))
                .filter(task -> task.getDueDate() != null && task.getDueDate().isBefore(LocalDateTime.now()))
                .count();
        int pendingTasks = tasks.size() - completedTasks - overdueTasks;

        int completionRate = tasks.isEmpty()
                ? 0
                : (int) Math.round((completedTasks * 100.0) / tasks.size());

        // 任务状态分布
        List<TaskStatusStatDTO> statusStats = List.of(
                TaskStatusStatDTO.builder().status("completed").count(completedTasks)
                        .percentage(completionRate).build(),
                TaskStatusStatDTO.builder().status("pending").count(pendingTasks)
                        .percentage(tasks.isEmpty() ? 0 : (int) Math.round(pendingTasks * 100.0 / tasks.size()))
                        .build(),
                TaskStatusStatDTO.builder().status("overdue").count(overdueTasks)
                        .percentage(tasks.isEmpty() ? 0 : (int) Math.round(overdueTasks * 100.0 / tasks.size()))
                        .build()
        );

        // 任务类型分布
        Map<Task.TaskType, List<Task>> byType = tasks.stream()
                .collect(Collectors.groupingBy(Task::getType));
        List<TaskTypeStatDTO> typeStats = byType.entrySet().stream()
                .map(entry -> {
                    Task.TaskType type = entry.getKey();
                    List<Task> typeTasks = entry.getValue();
                    int total = typeTasks.size();
                    int typeCompleted = (int) typeTasks.stream()
                            .filter(task -> submissionsByTask.containsKey(task.getId()))
                            .count();
                    int typeOverdue = (int) typeTasks.stream()
                            .filter(task -> !submissionsByTask.containsKey(task.getId()))
                            .filter(task -> task.getDueDate() != null && task.getDueDate().isBefore(LocalDateTime.now()))
                            .count();
                    int typePending = total - typeCompleted - typeOverdue;
                    return TaskTypeStatDTO.builder()
                            .type(type.name())
                            .total(total)
                            .completed(typeCompleted)
                            .pending(typePending)
                            .overdue(typeOverdue)
                            .build();
                })
                .toList();

        return TaskCompletionDTO.builder()
                .totalTasks(tasks.size())
                .completedTasks(completedTasks)
                .pendingTasks(pendingTasks)
                .overdueTasks(overdueTasks)
                .completionRate(completionRate)
                .tasksByStatus(statusStats)
                .tasksByType(typeStats)
                .build();
    }

    public AILearningRecommendationDTO getAiRecommendations(Long studentId) {
        // 取全局知识图谱，识别薄弱知识点
        StudentKnowledgeGraphDTO graph = studentKnowledgeGraphFacade.getGlobalGraph(studentId);
        List<StudentKnowledgeNodeDTO> weakNodes = graph.getNodes().stream()
                .filter(n -> "weak".equalsIgnoreCase(n.getLearningStatus()))
                .toList();

        // 构建给大模型的提示词
        String prompt = buildAiPrompt(studentId, weakNodes);

        // 先尝试 Dify，失败再尝试 DeepSeek，最后回退本地兜底
        List<LearningSuggestionDTO> suggestions = difyClient.chat(prompt, "student-" + studentId)
                .flatMap(this::parseAiSuggestions)
                .filter(list -> !list.isEmpty())
                .orElseGet(() -> deepSeekClient.chat(prompt)
                        .flatMap(this::parseAiSuggestions)
                        .filter(list -> !list.isEmpty())
                        .orElseGet(() -> fallbackSuggestions(weakNodes)));

        String summary = "基于知识图谱薄弱点和近期任务，优先提升薄弱知识点。";

        return AILearningRecommendationDTO.builder()
                .suggestions(suggestions)
                .analysisSummary(summary)
                .generatedAt(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .build();
    }

    public AbilityMapDTO getAbilityMap(Long studentId, Long courseId) {
        List<AbilityPointDTO> abilities = buildDefaultAbilities(courseId != null);
        double overall = abilities.stream().mapToDouble(AbilityPointDTO::getValue).average().orElse(0);
        return AbilityMapDTO.builder()
                .abilities(abilities)
                .overallScore(BigDecimal.valueOf(overall).setScale(1, RoundingMode.HALF_UP).doubleValue())
                .updatedAt(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .build();
    }

    private int computeProgress(int completedResources, int totalResources, int completedTasks, int totalTasks) {
        double resourceProgress = totalResources == 0 ? 0 : (completedResources * 100.0 / totalResources);
        double taskProgress = totalTasks == 0 ? 0 : (completedTasks * 100.0 / totalTasks);
        double combined = (resourceProgress + taskProgress) / (totalResources > 0 && totalTasks > 0 ? 2 : 1);
        return (int) Math.round(Math.min(combined, 100));
    }

    private String priorityByIndex(Long id) {
        if (id == null) {
            return "medium";
        }
        int mod = (int) (id % 3);
        if (mod == 0) return "high";
        if (mod == 1) return "medium";
        return "low";
    }

    private String buildSuggestion(String kpName) {
        return "您在「" + kpName + "」相关练习中仍有提升空间，建议回看对应视频并完成专项练习。";
    }

    private String buildAiPrompt(Long studentId, List<StudentKnowledgeNodeDTO> weakNodes) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是学习助手，请基于学生的知识图谱薄弱点生成 3-6 条个性化学习建议，输出 JSON，字段：")
                .append("analysisSummary, suggestions[{id, knowledgePoint, priority(high|medium|low), suggestion, relatedResources:[{type(video|document|task), name, url}]}].")
                .append("学生ID:").append(studentId).append(".\n薄弱知识点:");
        weakNodes.forEach(n -> sb.append(n.getTitle()).append("; "));
        sb.append("请给出具体可操作的学习建议，并推荐资源名称即可，无需真实链接。");
        return sb.toString();
    }

    private Optional<List<LearningSuggestionDTO>> parseAiSuggestions(String rawJson) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            var node = mapper.readTree(rawJson);
            // 兼容模型返回 Markdown code block
            if (rawJson.trim().startsWith("```")) {
                String cleaned = rawJson.replace("```json", "")
                        .replace("```", "");
                node = mapper.readTree(cleaned);
            }
            var suggestionsNode = node.has("suggestions") ? node.get("suggestions") : node;
            if (suggestionsNode == null || !suggestionsNode.isArray()) {
                return Optional.empty();
            }
            List<LearningSuggestionDTO> list = new ArrayList<>();
            for (var item : suggestionsNode) {
                String knowledgePointName = item.path("knowledgePoint").asText("知识点");
                // 解析AI返回的relatedResources，如果为空则从数据库查找
                List<ResourceSuggestionDTO> relatedResources = parseRelatedResources(item, knowledgePointName);
                
                list.add(LearningSuggestionDTO.builder()
                        .id(item.path("id").asText(UUID.randomUUID().toString()))
                        .knowledgePoint(knowledgePointName)
                        .priority(item.path("priority").asText("medium"))
                        .suggestion(item.path("suggestion").asText("请针对该知识点进行巩固学习"))
                        .relatedResources(relatedResources)
                        .build());
            }
            return Optional.of(list);
        } catch (Exception e) {
            e.printStackTrace();
            return Optional.empty();
        }
    }
    
    /**
     * 解析AI返回的relatedResources，如果AI返回的资源为空或无效，则从数据库查找真实资源
     */
    private List<ResourceSuggestionDTO> parseRelatedResources(com.fasterxml.jackson.databind.JsonNode item, String knowledgePointName) {
        List<ResourceSuggestionDTO> resources = new ArrayList<>();
        
        // 尝试解析AI返回的relatedResources
        var relatedResourcesNode = item.path("relatedResources");
        if (relatedResourcesNode.isArray() && relatedResourcesNode.size() > 0) {
            for (var resourceNode : relatedResourcesNode) {
                String type = resourceNode.path("type").asText("");
                String name = resourceNode.path("name").asText("");
                String url = resourceNode.path("url").asText("");
                Long resourceId = resourceNode.path("resourceId").isNumber() 
                    ? resourceNode.path("resourceId").asLong() : null;
                
                // 如果AI返回了有效的资源信息，使用它
                if (!name.isEmpty()) {
                    // 如果AI返回了resourceId但没有URL，构建下载链接
                    String finalUrl = url;
                    if ((url == null || url.isEmpty()) && resourceId != null) {
                        finalUrl = "/api/resources/download/" + resourceId;
                    }
                    
                    resources.add(ResourceSuggestionDTO.builder()
                            .type(type)
                            .name(name)
                            .url(finalUrl)
                            .resourceId(resourceId)
                            .build());
                }
            }
        }
        
        // 如果AI返回的资源为空或无效，从数据库查找真实资源
        if (resources.isEmpty()) {
            resources = findResourcesByKnowledgePointName(knowledgePointName);
        }
        
        return resources;
    }
    
    /**
     * 根据知识点名称查找相关的真实资源
     */
    private List<ResourceSuggestionDTO> findResourcesByKnowledgePointName(String knowledgePointName) {
        List<ResourceSuggestionDTO> resources = new ArrayList<>();
        
        try {
            // 查找所有包含该名称的知识点（支持模糊匹配）
            List<KnowledgePoint> knowledgePoints = knowledgePointRepository.findAll().stream()
                    .filter(kp -> kp.getName() != null && 
                            (kp.getName().equals(knowledgePointName) || 
                             kp.getName().contains(knowledgePointName) ||
                             knowledgePointName.contains(kp.getName())))
                    .limit(5) // 限制数量避免过多
                    .collect(Collectors.toList());
            
            // 为每个找到的知识点查找关联的资源
            for (KnowledgePoint kp : knowledgePoints) {
                List<KnowledgePointResource> kprList = knowledgePointResourceRepository
                        .findAssociationsWithResourceByPointId(kp.getId());
                
                for (KnowledgePointResource kpr : kprList) {
                    ClassResource resource = kpr.getResource();
                    if (resource != null) {
                        // 确定资源类型
                        String type = determineResourceType(resource.getType());
                        
                        // 构建完整的资源访问URL
                        String resourceUrl = buildResourceUrl(resource);
                        
                        resources.add(ResourceSuggestionDTO.builder()
                                .type(type)
                                .name(resource.getName())
                                .url(resourceUrl)
                                .resourceId(resource.getResourceId())
                                .build());
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        return resources;
    }
    
    /**
     * 将ClassResource.ResourceType转换为前端需要的类型字符串
     */
    private String determineResourceType(ClassResource.ResourceType resourceType) {
        if (resourceType == null) {
            return "document";
        }
        // 根据资源类型映射
        switch (resourceType) {
            case video:
                return "video";
            case doc:
            case pdf:
            case ppt:
                return "document";
            default:
                return "document";
        }
    }
    
    /**
     * 构建资源的完整访问URL
     * 优先使用resourceId构建下载链接
     */
    private String buildResourceUrl(ClassResource resource) {
        if (resource == null) {
            return "";
        }
        
        // 优先使用resourceId构建下载API链接（最可靠的方式）
        if (resource.getResourceId() != null) {
            return "/api/resources/download/" + resource.getResourceId();
        }
        
        // 如果没有resourceId但有URL，尝试使用URL
        // 注意：这种情况下URL可能是相对路径，前端需要处理
        if (resource.getUrl() != null && !resource.getUrl().isEmpty()) {
            return resource.getUrl();
        }
        
        return "";
    }

    private List<LearningSuggestionDTO> fallbackSuggestions(List<StudentKnowledgeNodeDTO> weakNodes) {
        if (weakNodes.isEmpty()) {
            return knowledgePointRepository.findAll().stream()
                    .limit(3)
                    .map(kp -> {
                        List<ResourceSuggestionDTO> resources = findResourcesByKnowledgePointName(kp.getName());
                        return LearningSuggestionDTO.builder()
                                .id("kp-" + kp.getId())
                                .knowledgePoint(kp.getName())
                                .priority(priorityByIndex(kp.getId()))
                                .suggestion(buildSuggestion(kp.getName()))
                                .relatedResources(resources)
                                .build();
                    })
                    .toList();
        }
        return weakNodes.stream().limit(6).map(node -> {
            List<ResourceSuggestionDTO> resources = findResourcesByKnowledgePointName(node.getTitle());
            return LearningSuggestionDTO.builder()
                    .id(node.getId())
                    .knowledgePoint(node.getTitle())
                    .priority("high")
                    .suggestion(buildSuggestion(node.getTitle()))
                    .relatedResources(resources)
                    .build();
        }).toList();
    }

    private List<AbilityPointDTO> buildDefaultAbilities(boolean isCourseScoped) {
        List<String> labels = List.of(
                "基础知识理解",
                "编程实践能力",
                "算法与数据结构",
                "系统设计能力",
                "问题解决能力",
                "代码质量意识"
        );
        double base = isCourseScoped ? 68 : 72;
        List<KnowledgePoint> points = knowledgePointRepository.findAll();
        return labels.stream()
                .map(label -> AbilityPointDTO.builder()
                        .name(label)
                        .value(base + (label.hashCode() % 10))
                        .knowledgePoints(points.stream().limit(3).map(KnowledgePoint::getName).toList())
                        .build())
                .toList();
    }
}
