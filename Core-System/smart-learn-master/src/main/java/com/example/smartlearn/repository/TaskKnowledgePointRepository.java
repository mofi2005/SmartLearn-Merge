package com.example.smartlearn.repository;

import com.example.smartlearn.model.TaskKnowledgePoint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface TaskKnowledgePointRepository extends JpaRepository<TaskKnowledgePoint, Long> {

    /** 根据任务ID查找关联 */
    List<TaskKnowledgePoint> findByTaskId(Long taskId);

    /** 根据任务ID删除关联 */
    @Modifying
    @Transactional
    @Query("DELETE FROM TaskKnowledgePoint tkp WHERE tkp.task.id = :taskId")
    void deleteByTaskId(@Param("taskId") Long taskId);

    /** 检查任务和知识点是否已关联 */
    boolean existsByTaskIdAndKnowledgePointId(Long taskId, Long knowledgePointId);
}