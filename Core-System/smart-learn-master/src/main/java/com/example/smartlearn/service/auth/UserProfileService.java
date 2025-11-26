package com.example.smartlearn.service.auth;
// UserProfileService.java

import com.example.smartlearn.dto.request.UpdateDepartmentRequest;
import com.example.smartlearn.dto.request.UpdateNicknameRequest;
import com.example.smartlearn.dto.UserProfileDTO;
import com.example.smartlearn.model.Student;
import com.example.smartlearn.model.Teacher;
import com.example.smartlearn.model.User;
import com.example.smartlearn.repository.StudentRepository;
import com.example.smartlearn.repository.TeacherRepository;
import com.example.smartlearn.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserProfileService {

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;

    /**
     * 获取用户个人信息
     */
    @Transactional(readOnly = true)
    public UserProfileDTO getUserProfile(Long userId) {
        // 1. 查询用户基本信息
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        UserProfileDTO dto = new UserProfileDTO();
        dto.setUserId(user.getUserId());
        dto.setAccount(user.getAccount());
        dto.setNickName(user.getNickName());
        dto.setRole(user.getRole());

        // 2. 根据角色查询详细信息
        if ("student".equals(user.getRole())) {
            Student student = studentRepository.findByUser_UserId(userId)
                    .orElseThrow(() -> new RuntimeException("学生信息不存在"));

            dto.setStudentId(student.getStudentId());
            dto.setStudentName(student.getStudentName());
            dto.setClassName(student.getClassName());

        } else if ("teacher".equals(user.getRole())) {
            Teacher teacher = teacherRepository.findByUser_UserId(userId)
                    .orElseThrow(() -> new RuntimeException("教师信息不存在"));

            dto.setTeacherId(teacher.getTeacherId());
            dto.setTeacherName(teacher.getName());
            dto.setDepartment(teacher.getDepartment());
            dto.setAvatarUrl(teacher.getAvatarUrl());
        }

        return dto;
    }

    /**
     * 修改昵称
     */
    @Transactional
    public void updateNickname(Long userId, UpdateNicknameRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        user.setNickName(request.getNickName());
        userRepository.save(user);
    }

    /**
     * 修改教师部门
     */
    @Transactional
    public void updateTeacherDepartment(Long userId, UpdateDepartmentRequest request) {
        // 1. 验证用户是否为教师
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        if (!"teacher".equals(user.getRole())) {
            throw new RuntimeException("只有教师可以修改部门信息");
        }

        // 2. 更新教师部门
        Teacher teacher = teacherRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("教师信息不存在"));

        teacher.setDepartment(request.getDepartment());
        teacherRepository.save(teacher);
    }
}