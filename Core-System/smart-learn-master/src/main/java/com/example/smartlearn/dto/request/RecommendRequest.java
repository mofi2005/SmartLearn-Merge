package com.example.smartlearn.dto.request;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class RecommendRequest {
    private List<String> file_path;
    private List<String> knowledge_points;
}
