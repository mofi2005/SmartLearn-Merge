package com.example.smartlearn.repository;

import com.example.smartlearn.model.KnowledgePoint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 新的知识点Repository接口
 * 支持 parent_id 为 String 类型（格式："序号,序号,序号"）
 */
@Repository
public interface NewKnowledgePointRepository extends JpaRepository<KnowledgePoint, Long> {
    
    // 查找指定课程的所有知识点
    List<KnowledgePoint> findByCourseCourseId(Long courseId);
    
    // 查找 parent_id 字符串中包含指定ID的知识点（支持多父节点）
    // 例如：查找 parent_id 为 "1,2,3" 或 "1" 或 "2,1" 中包含 1 的知识点
    @Query("SELECT kp FROM KnowledgePoint kp WHERE kp.parentId LIKE CONCAT('%', :parentId, '%')")
    List<KnowledgePoint> findByParentIdContaining(@Param("parentId") String parentId);
    
    // 查找 parent_id 完全匹配的知识点（用于精确查找）
    List<KnowledgePoint> findByParentId(String parentId);
    
    // 查找指定课程的知识点
    List<KnowledgePoint> findByCourse_CourseId(Long courseId);
    
    // 按课程ID和名称模糊查询
    List<KnowledgePoint> findByCourse_CourseIdAndNameContaining(Long courseId, String name);
    
    // 检查知识点是否存在
    boolean existsByNameAndCourse_CourseId(String name, Long courseId);
    
    // 按名称和课程ID查找
    KnowledgePoint findByNameAndCourse_CourseId(String name, Long courseId);
    
    // 删除指定课程的所有知识点
    @Modifying
    @Transactional
    @Query("DELETE FROM KnowledgePoint k WHERE k.course.courseId = :courseId")
    void deleteAllByCourseId(@Param("courseId") Long courseId);
}

