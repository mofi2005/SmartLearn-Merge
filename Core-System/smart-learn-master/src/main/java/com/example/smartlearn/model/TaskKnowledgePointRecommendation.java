package com.example.smartlearn.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "task_knowledge_point_recommendations")
public class TaskKnowledgePointRecommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "task_id", nullable = false)
    private Long taskId;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    // 推荐的真实知识点
    @Column(name = "kp_id", nullable = false)
    private Long kpId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "score")
    private Double score;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.PENDING;

    public enum Status {
        PENDING,      // 待确认
        ACCEPTED,     // 已接受
        REJECTED      // 已拒绝
    }

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    // 为了方便使用，可以添加一些实用方法
    public TaskKnowledgePointRecommendation(Long taskId, Long courseId, Long kpId, String name, Double score) {
        this.taskId = taskId;
        this.courseId = courseId;
        this.kpId = kpId;
        this.name = name;
        this.score = score;
    }
}
