package com.richwang.novel.controller;

import com.richwang.novel.common.ApiResponse;
import com.richwang.novel.entity.NovelCharacterStatus;
import com.richwang.novel.service.CharacterStatusService;
import com.richwang.novel.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/character")
@RequiredArgsConstructor
public class CharacterController {

    private final CharacterStatusService characterStatusService;

    @GetMapping("/status/{cid}")
    public ApiResponse<List<NovelCharacterStatus>> status(@PathVariable("cid") Long conceiveId) {
        return ApiResponse.ok(characterStatusService.list(SecurityUtil.currentUserId(), conceiveId));
    }
}
