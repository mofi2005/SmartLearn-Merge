package com.example.smartlearn.dto;

import lombok.Data;
//个人中心使用
@Data
public class UserProfileDTO {
    private Long userId;
    private String account;
    private String nickName;
    private String role;

    // 学生特有字段
    private Long studentId;
    private String studentName;
    private String className;

    // 教师特有字段
    private Long teacherId;
    private String teacherName;
    private String department;
    private String avatarUrl;
}