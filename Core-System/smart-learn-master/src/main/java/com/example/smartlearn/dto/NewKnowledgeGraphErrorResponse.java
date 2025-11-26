package com.example.smartlearn.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 新知识图谱API的错误响应DTO
 * 提供详细的错误信息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NewKnowledgeGraphErrorResponse {
    private String errorCode;           // 错误代码
    private String message;             // 错误消息
    private String detail;              // 详细错误信息
    private String path;                // 请求路径
    private LocalDateTime timestamp;    // 时间戳
    private Object data;                // 额外的错误数据
}

