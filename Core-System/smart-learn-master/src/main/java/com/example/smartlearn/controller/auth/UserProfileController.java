package com.example.smartlearn.controller.auth;

import com.example.smartlearn.dto.request.UpdateDepartmentRequest;
import com.example.smartlearn.dto.request.UpdateNicknameRequest;
import com.example.smartlearn.dto.UserProfileDTO;
import com.example.smartlearn.service.auth.UserProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
public class UserProfileController {

    private final UserProfileService userProfileService;

    /**
     * 获取当前用户个人信息
     * GET /api/profile
     */
    @GetMapping("/{userId}")
    public ResponseEntity<UserProfileDTO> getProfile(@PathVariable Long userId) {
        // 从 Spring Security 上下文获取当前用户ID
//        Long userId = getCurrentUserId(authentication);

        UserProfileDTO profile = userProfileService.getUserProfile(userId);
        return ResponseEntity.ok(profile);
    }

    /**
     * 修改昵称
     * PUT /api/profile/nickname
     */
    @PutMapping("/nickname/{userId}")
    public ResponseEntity<String> updateNickname(
            @Valid @RequestBody UpdateNicknameRequest request,
            @PathVariable Long userId) {

//        Long userId = getCurrentUserId(authentication);
        userProfileService.updateNickname(userId, request);

        return ResponseEntity.ok("昵称修改成功");
    }

    /**
     * 修改教师部门
     * PUT /api/profile/department
     */
    @PutMapping("/department/{userId}")
    public ResponseEntity<String> updateDepartment(
            @Valid @RequestBody UpdateDepartmentRequest request,
            @PathVariable Long userId ){

//        Long userId = getCurrentUserId(authentication);

        try {
            userProfileService.updateTeacherDepartment(userId, request);
            return ResponseEntity.ok("部门修改成功");
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * 从 Authentication 中提取用户ID
     * 根据你的实际认证方式调整
     */
    private Long getCurrentUserId(Authentication authentication) {
        // 方式1：如果你使用的是自定义 UserDetails
        // UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        // return userDetails.getUserId();

        // 方式2：如果你在 JWT 中存储了 userId
        // return Long.parseLong(authentication.getName());

        // 方式3：临时测试用（实际项目中应该从认证信息中获取）
        return 1L; // 替换为实际的用户ID获取逻辑
    }
}