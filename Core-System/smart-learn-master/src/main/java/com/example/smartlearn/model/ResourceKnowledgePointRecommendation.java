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
@Table(name = "class_resources_knowledge_point_recommendations")

public class ResourceKnowledgePointRecommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "resource_id", nullable = false)
    private Long resourceId;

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
        PENDING,
        ACCEPTED,
        REJECTED
    }

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

}