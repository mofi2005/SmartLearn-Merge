package com.example.smartlearn.dto.request;

import lombok.Data;
import lombok.Builder;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class AddConceptRequest {
    private List<String> new_file_paths;
    private List<String> existing_concepts;
    private List<String> existing_hierarchy;  // 或 List<String> 根据你的实际数据结构
}