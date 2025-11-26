package com.example.smartlearn.repository;

import com.example.smartlearn.model.TaskKnowledgePointRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface TaskKnowledgePointRecommendationRepository
        extends JpaRepository<TaskKnowledgePointRecommendation, Long> {

    /** 查询某任务的所有推荐项 */
    @Query("SELECT r FROM TaskKnowledgePointRecommendation r WHERE r.taskId = :taskId")
    List<TaskKnowledgePointRecommendation> findByTaskId(@Param("taskId") Long taskId);

    /** 查询某任务的 PENDING 推荐项 */
    @Query("SELECT r FROM TaskKnowledgePointRecommendation r WHERE r.taskId = :taskId AND r.status = 'PENDING'")
    List<TaskKnowledgePointRecommendation> findPendingByTaskId(@Param("taskId") Long taskId);

    /** 修改推荐状态 */
    @Modifying
    @Transactional
    @Query("UPDATE TaskKnowledgePointRecommendation r SET r.status = :status WHERE r.id = :id")
    void updateStatus(@Param("id") Long id, @Param("status") TaskKnowledgePointRecommendation.Status status);

    /** 删除某任务的所有推荐项 */
    @Modifying
    @Transactional
    @Query("DELETE FROM TaskKnowledgePointRecommendation r WHERE r.taskId = :taskId")
    void deleteByTaskId(@Param("taskId") Long taskId);

    /** 根据推荐ID列表获取知识点ID列表 */
    @Query("SELECT r.kpId FROM TaskKnowledgePointRecommendation r WHERE r.id IN :recIds")
    List<Long> findKpIdsByIdIn(@Param("recIds") List<Long> recIds);
}