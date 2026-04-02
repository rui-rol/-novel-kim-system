package com.richwang.novel.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.richwang.novel.common.BusinessException;
import com.richwang.novel.dto.user.LoginRequest;
import com.richwang.novel.dto.user.LoginResponse;
import com.richwang.novel.dto.user.RegisterRequest;
import com.richwang.novel.dto.user.UserInfoVO;
import com.richwang.novel.entity.SysUser;
import com.richwang.novel.mapper.SysUserMapper;
import com.richwang.novel.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 用户业务服务：负责注册、登录、查询当前用户信息。
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    /**
     * 注册：校验用户名唯一后，使用 BCrypt 存储密码。
     */
    public void register(RegisterRequest request) {
        SysUser existing = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, request.getUsername()));
        if (existing != null) {
            throw new BusinessException(400, "用户名已存在");
        }
        SysUser user = new SysUser();
        user.setUsername(request.getUsername());
        user.setNickname(request.getNickname());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        sysUserMapper.insert(user);
    }

    /**
     * 登录：用户名+密码校验通过后签发 JWT。
     */
    public LoginResponse login(LoginRequest request) {
        SysUser user = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, request.getUsername()));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        return new LoginResponse(jwtUtil.createToken(user.getId(), user.getUsername()));
    }

    /**
     * 查询当前登录用户的基础信息。
     */
    public UserInfoVO info(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        return new UserInfoVO(user.getId(), user.getUsername(), user.getNickname());
    }
}
