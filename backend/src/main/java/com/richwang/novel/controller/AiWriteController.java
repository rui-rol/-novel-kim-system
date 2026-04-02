package com.richwang.novel.controller;

import com.richwang.novel.common.ApiResponse;
import com.richwang.novel.dto.ai.AiWriteRequest;
import com.richwang.novel.service.AiWriteService;
import com.richwang.novel.util.SecurityUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 写作辅助接口：续写、润色。
 */
@RestController
@RequestMapping("/api/ai/write")
@RequiredArgsConstructor
public class AiWriteController {

    private final AiWriteService aiWriteService;

    @PostMapping("/continue")
    public ApiResponse<Map<String, Object>> continueWrite(@Valid @RequestBody AiWriteRequest request) {
        return ApiResponse.ok(aiWriteService.continueWrite(SecurityUtil.currentUserId(), request.getConceiveId(), request.getText(), request.getInstruction()));
    }

    @PostMapping("/polish")
    public ApiResponse<Map<String, Object>> polish(@Valid @RequestBody AiWriteRequest request) {
        return ApiResponse.ok(aiWriteService.polish(SecurityUtil.currentUserId(), request.getConceiveId(), request.getText(), request.getInstruction()));
    }
}
