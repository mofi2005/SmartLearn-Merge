package com.example.smartlearn.repository;

import com.example.smartlearn.model.ResourceKnowledgePointRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ResourceKnowledgePointRecommendationRepository
        extends JpaRepository<ResourceKnowledgePointRecommendation, Long> {

    /** 查询某资源的所有推荐项 */
    @Query("SELECT r FROM ResourceKnowledgePointRecommendation r " +
            "WHERE r.resourceId = :resourceId")
    List<ResourceKnowledgePointRecommendation> findByResourceId(@Param("resourceId") Long resourceId);

    /** 查询某资源的 PENDING 推荐项（用于 UI 展示） */
    @Query("SELECT r FROM ResourceKnowledgePointRecommendation r " +
            "WHERE r.resourceId = :resourceId AND r.status = 'PENDING'")
    List<ResourceKnowledgePointRecommendation> findPendingByResourceId(@Param("resourceId") Long resourceId);

    /** 修改推荐状态（PENDING → ACCEPTED / REJECTED） */
    @Modifying
    @Transactional
    @Query("UPDATE ResourceKnowledgePointRecommendation r SET r.status = :status " +
            "WHERE r.id = :id")
    void updateStatus(@Param("id") Long id, @Param("status") ResourceKnowledgePointRecommendation.Status status);

    /** 删除某资源的所有推荐项（用于 AI 重新生成） */
    @Modifying
    @Transactional
    @Query(value = "DELETE FROM class_resources_knowledge_point_recommendations WHERE resource_id = :resourceId",
            nativeQuery = true)
    void deleteByResourceId(@Param("resourceId") Long resourceId);

}