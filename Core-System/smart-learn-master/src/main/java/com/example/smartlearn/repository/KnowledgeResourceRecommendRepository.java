package com.example.smartlearn.repository;
import com.example.smartlearn.model.ResourceKnowledgePointRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface KnowledgeResourceRecommendRepository extends JpaRepository<ResourceKnowledgePointRecommendation,Long>{
    List<ResourceKnowledgePointRecommendation> findByResourceId(Long resourceId);
}
