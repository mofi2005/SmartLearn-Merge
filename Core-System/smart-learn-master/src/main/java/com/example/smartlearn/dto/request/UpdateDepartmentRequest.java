package com.example.smartlearn.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class UpdateDepartmentRequest {
    @NotBlank(message = "部门不能为空")
    private String department;
}