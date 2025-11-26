package com.example.smartlearn.repository;

import com.example.smartlearn.model.KnowledgePointResource;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface KnowledgePointResourcesRepository extends JpaRepository<KnowledgePointResource, Long> {

    // 查询指定课程的资源数量（使用DISTINCT确保去重）
    @Query("SELECT COUNT(DISTINCT kpr.resource.resourceId) " +
            "FROM KnowledgePointResource kpr " +
            "WHERE kpr.knowledgePoint.id IN (SELECT kp.id FROM KnowledgePoint kp WHERE kp.course.courseId = :courseId)")
    int countDistinctResourcesByCourseId(@Param("courseId") Long courseId);
    /** 查询某资源绑定的所有知识点 */
    @Query("SELECT kpr FROM KnowledgePointResource kpr WHERE kpr.resource.resourceId = :resourceId")
    List<KnowledgePointResource> findByResourceId(@Param("resourceId") Long resourceId);

    /** 检查是否已绑定 */
    @Query("SELECT COUNT(kpr)>0 FROM KnowledgePointResource kpr " +
            "WHERE kpr.resource.resourceId = :resourceId AND kpr.knowledgePoint.id = :kpId")
    boolean existsByResourceIdAndKnowledgePointId(
            @Param("resourceId") Long resourceId,
            @Param("kpId") Long knowledgePointId
    );

    /** 删除某个资源的所有知识点绑定（用于重新设置） */
    @Modifying
    @Transactional
    @Query("DELETE FROM KnowledgePointResource kpr WHERE kpr.resource.resourceId = :resourceId")
    void deleteByResourceId(@Param("resourceId") Long resourceId);

    // ① 查询某资源已关联的所有知识点
    List<KnowledgePointResource> findByResource_ResourceId(Long resourceId);

    // ② 删除某个资源与知识点的关联（用于取消勾选）
    @Modifying
    @Query("DELETE FROM KnowledgePointResource kpr WHERE kpr.resource.resourceId = :resourceId AND kpr.knowledgePoint.id = :kpId")
    void deleteByResourceIdAndKnowledgePointId(
            @Param("resourceId") Long resourceId,
            @Param("kpId") Long kpId
    );

    /** 查询某资源关联的知识点 ID 列表（只返回 ID，提高性能） */
    @Query("SELECT kpr.knowledgePoint.id FROM KnowledgePointResource kpr " +
            "WHERE kpr.resource.resourceId = :resourceId")
    List<Long> findKnowledgePointIdsByResourceId(@Param("resourceId") Long resourceId);

}