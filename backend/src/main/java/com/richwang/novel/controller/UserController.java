package com.richwang.novel.controller;

import com.richwang.novel.common.ApiResponse;
import com.richwang.novel.dto.user.LoginRequest;
import com.richwang.novel.dto.user.LoginResponse;
import com.richwang.novel.dto.user.RegisterRequest;
import com.richwang.novel.dto.user.UserInfoVO;
import com.richwang.novel.service.UserService;
import com.richwang.novel.util.SecurityUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 用户接口：注册、登录、个人信息。
 */
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @PostMapping("/register")
    public ApiResponse<Void> register(@Valid @RequestBody RegisterRequest request) {
        userService.register(request);
        return ApiResponse.ok("注册成功", null);
    }

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(userService.login(request));
    }

    @GetMapping("/info")
    public ApiResponse<UserInfoVO> info() {
        return ApiResponse.ok(userService.info(SecurityUtil.currentUserId()));
    }
}
