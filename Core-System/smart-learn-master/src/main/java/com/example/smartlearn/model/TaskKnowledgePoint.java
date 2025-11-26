package com.example.smartlearn.model;

import jakarta.persistence.*;
        import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "task_knowledge_points",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"task_id", "knowledge_point_id"})
        })
@Data
public class TaskKnowledgePoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "task_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_task_knowledge_point_task_id"))
    private Task task;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "knowledge_point_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_task_knowledge_point_kp_id"))
    private KnowledgePoint knowledgePoint;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    // 为了方便操作，可以添加一些构造方法
    public TaskKnowledgePoint() {}

    public TaskKnowledgePoint(Task task, KnowledgePoint knowledgePoint) {
        this.task = task;
        this.knowledgePoint = knowledgePoint;
    }

    // Lombok的@Data注解会自动生成getter/setter等方法
    // 如果需要自定义逻辑，可以重写这些方法
}