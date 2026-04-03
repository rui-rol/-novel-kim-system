package com.richwang.novel.controller;

import com.richwang.novel.common.ApiResponse;
import com.richwang.novel.dto.conceive.*;
import com.richwang.novel.service.ConceiveService;
import com.richwang.novel.util.SecurityUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 构思接口：生成、保存、历史、详情。
 */
@RestController
@RequestMapping("/api/conceive")
@RequiredArgsConstructor
public class ConceiveController {

    private final ConceiveService conceiveService;

    // KIM调用次数限制
    @Value("${kim.max-daily-calls:200}")
    private int maxDailyCalls;


    @PostMapping("/generate")
    public ApiResponse<Map<String, Object>> generate(@Valid @RequestBody ConceiveGenerateRequest request) {
        return ApiResponse.ok(conceiveService.generate(SecurityUtil.currentUserId(), request, maxDailyCalls));
    }

    @PostMapping("/save")
    public ApiResponse<Void> save(@Valid @RequestBody ConceiveSaveRequest request) {
        conceiveService.saveResult(SecurityUtil.currentUserId(), request.getId(), request.getAiResult());
        return ApiResponse.ok("保存成功", null);
    }

    @GetMapping("/history")
    public ApiResponse<List<ConceiveHistoryItemVO>> history() {
        return ApiResponse.ok(conceiveService.history(SecurityUtil.currentUserId()));
    }

    @GetMapping("/detail/{id}")
    public ApiResponse<ConceiveDetailVO> detail(@PathVariable Long id) {
        return ApiResponse.ok(conceiveService.detail(SecurityUtil.currentUserId(), id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        conceiveService.delete(SecurityUtil.currentUserId(), id);
        return ApiResponse.ok("删除成功", null);
    }
}
