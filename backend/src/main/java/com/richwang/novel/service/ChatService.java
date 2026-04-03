package com.richwang.novel.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.richwang.novel.common.BusinessException;
import com.richwang.novel.dto.chat.ChatSendResponse;
import com.richwang.novel.entity.AiChatRecord;
import com.richwang.novel.entity.NovelConceive;
import com.richwang.novel.mapper.AiChatRecordMapper;
import com.richwang.novel.mapper.NovelConceiveMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 对话微调服务：处理聊天、补丁同步、会话记录。
 */
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ConceiveService conceiveService;
    private final NovelConceiveMapper conceiveMapper;
    private final AiChatRecordMapper aiChatRecordMapper;
    private final KimClientService kimClientService;
    private final RedisSupportService redisSupportService;
    private final ObjectMapper objectMapper;

    /**
     * 发送微调指令：带上下文调用模型，返回回复与 patch。
     */
    public ChatSendResponse send(Long userId, Long conceiveId, String message, int maxDailyCalls) {
        long count = redisSupportService.increaseDailyCount("kim:daily", userId);
        if (count > maxDailyCalls) {
            throw new BusinessException(429, "今日Kimi调用次数已达上限");
        }

        NovelConceive conceive = conceiveService.checkOwner(userId, conceiveId);
        String ctxKey = "kim:chat:ctx:" + conceiveId;
        List<String> context = redisSupportService.getContext(ctxKey);

        String prompt = """
                当前构思JSON如下：
                %s

                历史微调上下文：%s
                用户指令：%s

                请严格返回 JSON 对象，格式必须为：
                {
                  "assistantReply": "简短说明",
                  "patch": { ...仅包含要修改的字段... }
                }

                约束：
                - 只允许改动和小说构思相关字段（如 world/characters/relations/map/inspirations/mainLine/factions/foreshadows 等）
                - patch 必须是对象，禁止返回 null、字符串、数组
                - 如无可改动内容，patch 返回 {} 并在 assistantReply 说明原因
                - 不要输出 markdown，不要加代码块
                """.formatted(conceive.getAiResultJson(), context, message);

        String aiJson = kimClientService.chat(List.of(
                new KimClientService.ChatMessage("system", "你是小说设定微调助手，必须基于已有设定，不得脱离世界观。"),
                new KimClientService.ChatMessage("user", prompt)
        ), 0.5, true);

        Object parsed = conceiveService.parseOrRaw(aiJson);
        String reply;
        Object patch;
        if (parsed instanceof Map<?, ?> rawMap) {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = (Map<String, Object>) rawMap;
            Object replyObj = map.get("assistantReply");
            if (replyObj == null || String.valueOf(replyObj).isBlank()) {
                replyObj = map.get("reply");
            }
            if (replyObj == null || String.valueOf(replyObj).isBlank()) {
                replyObj = map.get("fieldReply");
            }
            reply = replyObj == null ? "已生成微调建议" : String.valueOf(replyObj);
            patch = resolvePatch(map);
        } else {
            reply = "已生成微调建议";
            patch = new LinkedHashMap<>();
        }

        AiChatRecord record = new AiChatRecord();
        record.setConceiveId(conceiveId);
        record.setUserMsg(message);
        record.setAiReply(reply);
        record.setChatType("ADJUST");
        aiChatRecordMapper.insert(record);

        context.add("U:" + message);
        context.add("A:" + reply);
        if (context.size() > 20) {
            context = context.subList(context.size() - 20, context.size());
        }
        redisSupportService.saveContext(ctxKey, context, Duration.ofHours(2));

        return new ChatSendResponse(reply, patch);
    }

    private Object resolvePatch(Map<String, Object> map) {
        Object patchCandidate = map.get("patch");
        if (isMeaningfulPatch(patchCandidate)) {
            return patchCandidate;
        }

        Map<String, Object> fallback = new LinkedHashMap<>(map);
        fallback.remove("assistantReply");
        fallback.remove("reply");
        fallback.remove("fieldReply");
        fallback.remove("patch");

        if (!fallback.isEmpty()) {
            return fallback;
        }
        return new LinkedHashMap<>();
    }

    private boolean isMeaningfulPatch(Object patch) {
        if (patch == null) {
            return false;
        }
        if (patch instanceof Map<?, ?> mapPatch) {
            return !mapPatch.isEmpty();
        }
        if (patch instanceof List<?> listPatch) {
            return !listPatch.isEmpty();
        }
        if (patch instanceof String text) {
            return !text.isBlank();
        }
        return true;
    }

    public List<AiChatRecord> records(Long userId, Long conceiveId) {
        conceiveService.checkOwner(userId, conceiveId);
        return aiChatRecordMapper.selectList(
                new LambdaQueryWrapper<AiChatRecord>()
                        .eq(AiChatRecord::getConceiveId, conceiveId)
                        .orderByAsc(AiChatRecord::getCreateTime));
    }

    /**
     * 用户点击“确认同步”后，将合并结果落库并提升版本号。
     */
    public void sync(Long userId, Long conceiveId, Object aiResult) {
        NovelConceive conceive = conceiveService.checkOwner(userId, conceiveId);
        try {
            conceive.setAiResultJson(objectMapper.writeValueAsString(aiResult));
        } catch (JsonProcessingException e) {
            throw new BusinessException("同步失败：JSON格式错误");
        }
        conceive.setUpdateVersion((conceive.getUpdateVersion() == null ? 1 : conceive.getUpdateVersion()) + 1);
        conceiveMapper.updateById(conceive);

        AiChatRecord record = new AiChatRecord();
        record.setConceiveId(conceiveId);
        record.setUserMsg("[SYNC]");
        record.setAiReply("用户确认并同步微调内容");
        record.setChatType("SYNC");
        aiChatRecordMapper.insert(record);
    }
}
