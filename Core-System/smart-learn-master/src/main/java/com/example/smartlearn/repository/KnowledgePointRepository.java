package com.example.smartlearn.repository;

import com.example.smartlearn.model.KnowledgePoint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 该Repository接口用于知识点数据访问功能。
 * 提供知识点的基本CRUD操作。
 */
@Repository
public interface KnowledgePointRepository extends JpaRepository<KnowledgePoint, Long> {
    List<KnowledgePoint> findByCourseCourseId(Long courseId);
    // 查找 parent_id 字符串中包含指定ID的知识点（支持多父节点格式："1,2,3"）
    // 将 Long 类型的 parentId 转换为 String 进行匹配
    // 使用原生SQL查询，因为JPQL不支持类型转换函数
    @Query(value = "SELECT * FROM knowledge_points WHERE parent_id LIKE CONCAT('%', CAST(:parentId AS CHAR), '%')", nativeQuery = true)
    List<KnowledgePoint> findByParentId(@Param("parentId") Long parentId);


    // 按知识点ID和资源ID删除关联
    @Modifying
    @Query("DELETE FROM KnowledgePoint k WHERE k.course.courseId = :courseId")
    void deleteAllByCourseId(@Param("courseId") Long courseId);
    List<KnowledgePoint> findByCourse_CourseId(Long courseId);
    List<KnowledgePoint> findByCourse_CourseIdAndNameContaining(Long courseId, String name);


    boolean existsByNameAndCourse_CourseId(String name, Long courseId);
    KnowledgePoint findByNameAndCourse_CourseId(String name, Long courseId);
} 