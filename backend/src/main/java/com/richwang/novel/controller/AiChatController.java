package com.richwang.novel.controller;

import com.richwang.novel.common.ApiResponse;
import com.richwang.novel.dto.chat.ChatAdjustSyncRequest;
import com.richwang.novel.dto.chat.ChatSendRequest;
import com.richwang.novel.dto.chat.ChatSendResponse;
import com.richwang.novel.entity.AiChatRecord;
import com.richwang.novel.service.ChatService;
import com.richwang.novel.util.SecurityUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 微调对话接口：发送消息、查记录、确认同步。
 */
@RestController
@RequestMapping("/api/ai/chat")
@RequiredArgsConstructor
public class AiChatController {

    private final ChatService chatService;

    @Value("${kim.max-daily-calls:200}")
    private int maxDailyCalls;

    @PostMapping("/send")
    public ApiResponse<ChatSendResponse> send(@Valid @RequestBody ChatSendRequest request) {
        return ApiResponse.ok(chatService.send(SecurityUtil.currentUserId(), request.getConceiveId(), request.getMessage(), maxDailyCalls));
    }

    @GetMapping("/record/{cid}")
    public ApiResponse<List<AiChatRecord>> records(@PathVariable Long cid) {
        return ApiResponse.ok(chatService.records(SecurityUtil.currentUserId(), cid));
    }

    @PostMapping("/adjust/sync")
    public ApiResponse<Void> sync(@Valid @RequestBody ChatAdjustSyncRequest request) {
        chatService.sync(SecurityUtil.currentUserId(), request.getConceiveId(), request.getAiResult());
        return ApiResponse.ok("同步成功", null);
    }
}
