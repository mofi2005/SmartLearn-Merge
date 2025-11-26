package com.example.smartlearn.dto.request;

import lombok.Data;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

@Data
public class UpdateNicknameRequest {
    @NotBlank(message = "昵称不能为空")
    @Size(min = 1, max = 50, message = "昵称长度必须在1-50个字符之间")
    private String nickName;
}