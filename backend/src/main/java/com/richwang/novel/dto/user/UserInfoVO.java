package com.richwang.novel.dto.user;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class UserInfoVO {
    private Long id;
    private String username;
    private String nickname;
}
